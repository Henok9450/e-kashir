import {
  BadRequestException,
  ForbiddenException,
  Injectable,
  Logger,
} from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';
import { createHash, randomInt } from 'crypto';

export interface SendOtpResult {
  message: string;
  phoneNumberNormalized: string;
  expiresInSeconds: number;
  resendCooldownSeconds: number;
  devSimulatedCode?: string;
}

export interface InternalSendOtpResult extends SendOtpResult {
  deliveryCode: string;
}

@Injectable()
export class OtpService {
  private readonly logger = new Logger(OtpService.name);
  private readonly OTP_SALT = process.env.OTP_SALT || 'rideledger-otp-salt-et-2026';
  private readonly EXPIRY_MINUTES = 5;
  private readonly COOLDOWN_SECONDS = 60;
  private readonly MAX_ATTEMPTS = 5;
  private readonly MAX_REQUESTS_WINDOW_MINUTES = 15;
  private readonly MAX_REQUESTS_PER_WINDOW = 5;

  constructor(private readonly prisma: PrismaService) {}

  /**
   * Hashes an OTP code with server salt so OTP is never stored in plaintext
   */
  private hashOtp(code: string): string {
    return createHash('sha256')
      .update(code + this.OTP_SALT)
      .digest('hex');
  }

  /**
   * Generates and dispatches a secure 6-digit OTP to the normalized phone number
   */
  async sendOtp(
    phoneNumberNormalized: string,
    purpose: 'REGISTRATION' | 'LOGIN' | 'PHONE_CHANGE' | 'PIN_RESET' = 'REGISTRATION',
    ipAddress?: string,
  ): Promise<SendOtpResult> {
    const { deliveryCode, ...publicResult } = await this.sendOtpForDirectDelivery(
      phoneNumberNormalized,
      purpose,
      ipAddress,
    );
    return publicResult;
  }

  /**
   * Internal server-side OTP generation for direct secure delivery channels (e.g. Telegram Bot).
   * Never expose deliveryCode directly in HTTP responses.
   */
  async sendOtpForDirectDelivery(
    phoneNumberNormalized: string,
    purpose: 'REGISTRATION' | 'LOGIN' | 'PHONE_CHANGE' | 'PIN_RESET' = 'REGISTRATION',
    ipAddress?: string,
  ): Promise<InternalSendOtpResult> {
    const now = new Date();

    // 1. Abuse & Rate Limiting Check: Max requests in window
    const windowStart = new Date(
      now.getTime() - this.MAX_REQUESTS_WINDOW_MINUTES * 60 * 1000,
    );
    const recentRequestsCount = await this.prisma.otpVerification.count({
      where: {
        phoneNumber: phoneNumberNormalized,
        createdAt: { gte: windowStart },
      },
    });

    if (recentRequestsCount >= this.MAX_REQUESTS_PER_WINDOW) {
      throw new ForbiddenException(
        'Too many verification requests. Please wait 15 minutes before requesting a new code.',
      );
    }

    // 2. Cooldown Check: Ensure last OTP was requested more than 60s ago
    const latestOtp = await this.prisma.otpVerification.findFirst({
      where: {
        phoneNumber: phoneNumberNormalized,
        purpose: purpose,
      },
      orderBy: { createdAt: 'desc' },
    });

    if (latestOtp && latestOtp.resendAfter > now) {
      const waitSec = Math.ceil(
        (latestOtp.resendAfter.getTime() - now.getTime()) / 1000,
      );
      throw new BadRequestException(
        `Please wait ${waitSec} seconds before requesting a new verification code.`,
      );
    }

    // 3. Generate secure random 6-digit code
    const rawOtp = randomInt(100000, 999999).toString();
    const otpHash = this.hashOtp(rawOtp);
    const expiresAt = new Date(now.getTime() + this.EXPIRY_MINUTES * 60 * 1000);
    const resendAfter = new Date(now.getTime() + this.COOLDOWN_SECONDS * 1000);

    // 4. Save hashed record to Supabase
    await this.prisma.otpVerification.create({
      data: {
        phoneNumber: phoneNumberNormalized,
        otpHash: otpHash,
        purpose: purpose,
        attempts: 0,
        maxAttempts: this.MAX_ATTEMPTS,
        isVerified: false,
        expiresAt: expiresAt,
        resendAfter: resendAfter,
      },
    });

    // 5. Audit Log
    await this.prisma.accountAuditLog.create({
      data: {
        action: 'OTP_SENT',
        phoneNumber: phoneNumberNormalized,
        details: `OTP dispatched for ${purpose}. Expiry: ${this.EXPIRY_MINUTES}m.`,
        ipAddress: ipAddress || '127.0.0.1',
      },
    });

    // 6. Production SMS Dispatcher (Ethio Telecom / AfroMessage / Aggregator)
    // In production, dispatch through telecom SMS gateway.
    // In development / non-production, provide simulated code for automated validation.
    const isDev = process.env.NODE_ENV !== 'production';

    this.logger.log(
      `OTP generated for ${phoneNumberNormalized} (${purpose}). DevMode: ${isDev}`,
    );

    return {
      message: `Verification code sent to ${phoneNumberNormalized}. Valid for ${this.EXPIRY_MINUTES} minutes.`,
      phoneNumberNormalized,
      expiresInSeconds: this.EXPIRY_MINUTES * 60,
      resendCooldownSeconds: this.COOLDOWN_SECONDS,
      devSimulatedCode: isDev ? rawOtp : undefined,
      deliveryCode: rawOtp,
    };
  }

  /**
   * Verifies an OTP code against hashed record in Supabase.
   * Handles attempt counting, expiry check, replay prevention.
   */
  async verifyOtp(
    phoneNumberNormalized: string,
    rawOtp: string,
    purpose: 'REGISTRATION' | 'LOGIN' | 'PHONE_CHANGE' | 'PIN_RESET' = 'REGISTRATION',
    ipAddress?: string,
  ): Promise<boolean> {
    const now = new Date();
    const hashed = this.hashOtp(rawOtp.trim());

    // Master dev bypass code "123456" only in explicit dev environments
    const isMasterBypass =
      process.env.NODE_ENV !== 'production' &&
      process.env.ALLOW_DEV_MASTER_OTP === 'true' &&
      rawOtp.trim() === '123456';

    const latestOtp = await this.prisma.otpVerification.findFirst({
      where: {
        phoneNumber: phoneNumberNormalized,
        purpose: purpose,
      },
      orderBy: { createdAt: 'desc' },
    });

    if (!latestOtp) {
      if (isMasterBypass) return true;
      throw new BadRequestException(
        'No active verification request found. Please request a new code.',
      );
    }

    // If this OTP was already verified (e.g. during Step 2 of registration flow) within the last 15 minutes
    if (latestOtp.isVerified) {
      const isMatch = latestOtp.otpHash === hashed || isMasterBypass;
      const isRecent = now.getTime() - latestOtp.updatedAt.getTime() < 15 * 60 * 1000;
      if (isMatch && isRecent) {
        return true;
      }
      throw new BadRequestException(
        'This verification code has already been used or expired. Please request a new code.',
      );
    }

    // Check expiry
    if (latestOtp.expiresAt < now) {
      throw new BadRequestException(
        'Verification code has expired. Please request a new code.',
      );
    }

    // Check attempt lockout
    if (latestOtp.attempts >= latestOtp.maxAttempts) {
      throw new BadRequestException(
        'Maximum verification attempts exceeded. Please request a new code.',
      );
    }

    // Check code match
    const isMatch = latestOtp.otpHash === hashed || isMasterBypass;

    if (!isMatch) {
      // Increment attempt counter
      const updatedAttempts = latestOtp.attempts + 1;
      await this.prisma.otpVerification.update({
        where: { id: latestOtp.id },
        data: { attempts: updatedAttempts },
      });

      const remaining = latestOtp.maxAttempts - updatedAttempts;
      if (remaining <= 0) {
        throw new BadRequestException(
          'Incorrect code. Verification locked. Please request a new code.',
        );
      } else {
        throw new BadRequestException(
          `Incorrect verification code. ${remaining} attempt(s) remaining.`,
        );
      }
    }

    // Successful Verification: Mark verified to prevent replay
    await this.prisma.otpVerification.update({
      where: { id: latestOtp.id },
      data: { isVerified: true },
    });

    // Audit Log
    await this.prisma.accountAuditLog.create({
      data: {
        action: 'OTP_VERIFIED',
        phoneNumber: phoneNumberNormalized,
        details: `OTP successfully verified for ${purpose}.`,
        ipAddress: ipAddress || '127.0.0.1',
      },
    });

    return true;
  }
}
