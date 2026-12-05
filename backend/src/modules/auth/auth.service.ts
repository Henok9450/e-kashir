import {
  BadRequestException,
  ConflictException,
  ForbiddenException,
  Inject,
  Injectable,
  Logger,
  NotFoundException,
  UnauthorizedException,
  forwardRef,
} from '@nestjs/common';
import { JwtService } from '@nestjs/jwt';
import * as bcrypt from 'bcryptjs';
import * as argon2 from 'argon2';
import { PrismaService } from '../../prisma/prisma.service';
import { PhoneUtil } from '../../common/utils/phone.util';
import { OtpService } from './otp.service';
import { TelegramService } from '../telegram/telegram.service';
import {
  ChangePhoneRequestDto,
  ChangePhoneVerifyDto,
  CheckPhoneEligibilityDto,
  ForgotPinRequestDto,
  LoginDto,
  LoginWithOtpDto,
  LoginWithPinDto,
  RegisterUserDto,
  ResetPinDto,
  SendOtpDto,
  UpdateProfileDto,
  VerifyOtpDto,
  VerifyPinResetOtpDto,
} from './dto/auth.dto';
import { randomBytes, randomUUID } from 'crypto';

@Injectable()
export class AuthService {
  private readonly logger = new Logger(AuthService.name);

  constructor(
    private readonly prisma: PrismaService,
    private readonly jwtService: JwtService,
    private readonly otpService: OtpService,
    @Inject(forwardRef(() => TelegramService))
    private readonly telegramService: TelegramService,
  ) {}

  /**
   * Phone Number Validation During Registration:
   * 1. Normalizes phone to consistent international format.
   * 2. Checks registration eligibility & database uniqueness.
   * 3. If already registered, directs driver to Login screen with Forgot PIN option.
   * 4. If unregistered, generates secure temporary Telegram linking challenge.
   */
  async checkPhoneEligibility(dto: CheckPhoneEligibilityDto, ipAddress?: string) {
    const normalizedPhone = PhoneUtil.normalizeEthiopianPhone(dto.phoneNumber);

    if (!normalizedPhone.startsWith('+2519') && !normalizedPhone.startsWith('+2517')) {
      throw new BadRequestException(
        'Please enter a valid Ethiopian mobile phone number (09... or 07...).',
      );
    }

    const existingUser = await this.prisma.user.findFirst({
      where: {
        OR: [
          { phoneNumberNormalized: normalizedPhone },
          { phoneNumber: normalizedPhone },
        ],
      },
      select: {
        id: true,
        fullName: true,
        phoneVerified: true,
        accountStatus: true,
      },
    });

    if (existingUser) {
      await this.prisma.accountAuditLog.create({
        data: {
          userId: existingUser.id,
          action: 'PHONE_CHECK_EXISTING',
          phoneNumber: normalizedPhone,
          details: 'Eligibility check: phone already registered, directed to login.',
          ipAddress: ipAddress || '127.0.0.1',
        },
      });

      return {
        isRegistered: true,
        canLogin: true,
        phoneNumberNormalized: normalizedPhone,
        message:
          'This phone number is already registered to a e-Cashier account. Please log in with your 6-digit PIN, or tap "Forgot PIN" if you need to recover access.',
      };
    }

    // Phone is not registered - generate temporary linking token for Telegram OTP
    const linking = await this.telegramService.createLinkingToken(
      normalizedPhone,
      undefined,
      'REGISTRATION',
    );

    return {
      isRegistered: false,
      canRegister: true,
      phoneNumberNormalized: normalizedPhone,
      token: linking.token,
      botUsername: linking.botUsername,
      botDeepLink: linking.botDeepLink,
      expiresInSeconds: linking.expiresInSeconds,
      message:
        'Phone number is available for registration. Proceed to Telegram to verify ownership.',
    };
  }


  /**
   * Request OTP for registration, login, or phone change.
   * Enforces business rules:
   * - REGISTRATION: Phone must NOT already be registered.
   * - LOGIN: Phone MUST be registered.
   */
  async sendOtp(dto: SendOtpDto, ipAddress?: string) {
    const normalizedPhone = PhoneUtil.normalizeEthiopianPhone(dto.phoneNumber);
    const purpose = dto.purpose || 'REGISTRATION';

    // 1. Check existing account in Supabase
    const existingUser = await this.prisma.user.findFirst({
      where: {
        OR: [
          { phoneNumberNormalized: normalizedPhone },
          { phoneNumber: normalizedPhone },
        ],
      },
    });

    if (purpose === 'REGISTRATION' && existingUser) {
      throw new ConflictException(
        'This phone number is already registered to an existing e-Cashier account. Please choose "Log In" instead.',
      );
    }

    if (purpose === 'LOGIN' && !existingUser) {
      throw new NotFoundException(
        'No account found with this phone number. Please create a new account first.',
      );
    }

    // 2. Dispatch OTP via OtpService
    return this.otpService.sendOtp(normalizedPhone, purpose, ipAddress);
  }

  /**
   * Verify OTP code (for standalone verification checks)
   */
  async verifyOtp(dto: VerifyOtpDto, ipAddress?: string) {
    const normalizedPhone = PhoneUtil.normalizeEthiopianPhone(dto.phoneNumber);
    const purpose = dto.purpose || 'REGISTRATION';

    const isValid = await this.otpService.verifyOtp(
      normalizedPhone,
      dto.otpCode,
      purpose,
      ipAddress,
    );

    return {
      success: isValid,
      phoneNumberNormalized: normalizedPhone,
      message: 'Phone number successfully verified.',
    };
  }

  /**
   * Complete new user registration.
   * Enforces:
   * 1. Verified OTP.
   * 2. Canonical E.164 phone uniqueness.
   * 3. Atomic user + driver profile + subscription creation inside transaction.
   * 4. Audit logging.
   */
  async register(dto: RegisterUserDto, ipAddress?: string) {
    const normalizedPhone = PhoneUtil.normalizeEthiopianPhone(dto.phoneNumber);

    // 1. Verify OTP code
    await this.otpService.verifyOtp(
      normalizedPhone,
      dto.otpCode,
      'REGISTRATION',
      ipAddress,
    );

    // 2. Atomic registration transaction
    const result = await this.prisma.$transaction(async (tx) => {
      // Re-verify uniqueness within transaction to prevent race conditions
      const duplicate = await tx.user.findFirst({
        where: {
          OR: [
            { phoneNumberNormalized: normalizedPhone },
            { phoneNumber: normalizedPhone },
          ],
        },
      });

      if (duplicate) {
        throw new ConflictException(
          'This phone number is already registered. Please log in.',
        );
      }

      // Hash 6-digit security PIN using Argon2id
      let pinHash: string | null = null;
      if (dto.pin) {
        const cleanPin = dto.pin.trim();
        if (!/^\d{6}$/.test(cleanPin)) {
          throw new BadRequestException('Security PIN must be exactly 6 numeric digits.');
        }
        pinHash = await argon2.hash(cleanPin, { type: argon2.argon2id });
      }

      // Hash password
      const rawPassword = dto.password || `RL-${randomBytes(6).toString('hex')}!`;
      const salt = await bcrypt.genSalt(10);
      const passwordHash = await bcrypt.hash(rawPassword, salt);

      // Create User
      const user = await tx.user.create({
        data: {
          phoneNumber: normalizedPhone,
          phoneNumberNormalized: normalizedPhone,
          phoneVerified: true,
          phoneVerifiedAt: new Date(),
          fullName: dto.fullName.trim(),
          passwordHash: passwordHash,
          pinHash: pinHash,
          failedPinAttempts: 0,
          role: 'INDIVIDUAL_DRIVER',
          driverType: dto.driverType || 'TAXI_DRIVER',
          preferredLanguage: (dto.preferredLanguage as any) || 'EN',
          accountStatus: 'ACTIVE',
          driverProfile: {
            create: {},
          },
        },
        include: { driverProfile: true },
      });

      // Optionally register initial shop/vehicle label without failing on duplicate names
      if (dto.vehicleRegistrationNumber) {
        const cleanReg = dto.vehicleRegistrationNumber.trim();
        const existingVeh = await tx.vehicle.findUnique({
          where: { registrationNumber: cleanReg },
        });
        if (!existingVeh) {
          await tx.vehicle.create({
            data: {
              registrationNumber: cleanReg,
              make: 'SME',
              model: 'Merchant Shop',
              ownerId: user.id,
            },
          });
        }
      }

      // 3. Assign Initial Subscription Plan (auto-seed free-trial if DB is fresh)
      const planId = dto.selectedPlanId || 'free-trial';
      let plan = await tx.subscriptionPlan.findUnique({
        where: { id: planId },
      });
      if (!plan) {
        plan = await tx.subscriptionPlan.upsert({
          where: { id: 'free-trial' },
          update: {},
          create: {
            id: 'free-trial',
            name: '7-Day Free Trial',
            description: 'Full access to e-Cashier SME payment verification, voice alerts, and daily ledger.',
            durationDays: 7,
            priceCents: 0,
            currency: 'ETB',
            features: JSON.stringify([
              'Multi-Bank & Mobile Money SMS Auto-Capture',
              'Instant Voice Confirmation (AM / OM / EN)',
              'Always-On 24/7 Daily Register & P&L Reports',
            ]),
            isActive: true,
            isTrial: true,
          },
        });
      }

      const now = new Date();
      const durationDays = plan ? plan.durationDays : 7;
      const expiry = new Date(now.getTime() + durationDays * 24 * 60 * 60 * 1000);
      const isTrial = plan ? plan.isTrial : true;

      const subscription = await tx.userSubscription.create({
        data: {
          userId: user.id,
          planId: plan ? plan.id : 'free-trial',
          status: isTrial ? 'TRIAL' : 'ACTIVE',
          startDate: now,
          expiryDate: expiry,
          trialStartDate: isTrial ? now : undefined,
          trialEndDate: isTrial ? expiry : undefined,
          autoRenew: false,
        },
      });

      // 4. Link Telegram account if pre-linked via Telegram Bot
      await tx.telegramAccountLink.updateMany({
        where: { phoneNumber: normalizedPhone },
        data: { userId: user.id },
      });

      // 5. Audit Log
      await tx.accountAuditLog.create({
        data: {
          userId: user.id,
          action: 'REGISTER',
          phoneNumber: normalizedPhone,
          details: `Registered account with plan ${subscription.planId} (${subscription.status}).`,
          ipAddress: ipAddress || '127.0.0.1',
        },
      });

      return { user, subscription };
    });

    const tokens = this.generateTokens(result.user);

    return {
      user: this.sanitizeUser(result.user),
      subscription: result.subscription,
      ...tokens,
      message: 'Account successfully registered and verified.',
    };
  }

  /**
   * Passwordless Login with verified OTP
   */
  async loginWithOtp(dto: LoginWithOtpDto, ipAddress?: string) {
    const normalizedPhone = PhoneUtil.normalizeEthiopianPhone(dto.phoneNumber);

    // 1. Verify OTP code
    await this.otpService.verifyOtp(
      normalizedPhone,
      dto.otpCode,
      'LOGIN',
      ipAddress,
    );

    // 2. Fetch User
    const user = await this.prisma.user.findFirst({
      where: {
        OR: [
          { phoneNumberNormalized: normalizedPhone },
          { phoneNumber: normalizedPhone },
        ],
      },
      include: {
        driverProfile: true,
        vehicles: true,
        subscriptions: {
          orderBy: { createdAt: 'desc' },
          take: 1,
          include: { plan: true },
        },
      },
    });

    if (!user) {
      throw new NotFoundException(
        'Account not found. Please register for e-Cashier first.',
      );
    }

    if (!user.isActive || user.accountStatus === 'SUSPENDED') {
      throw new ForbiddenException(
        'This account is currently suspended. Please contact e-Cashier support.',
      );
    }

    // Ensure phoneVerified is true
    if (!user.phoneVerified) {
      await this.prisma.user.update({
        where: { id: user.id },
        data: { phoneVerified: true, phoneVerifiedAt: new Date() },
      });
    }

    // Audit Log
    await this.prisma.accountAuditLog.create({
      data: {
        userId: user.id,
        action: 'LOGIN',
        phoneNumber: normalizedPhone,
        details: 'User authenticated via phone OTP.',
        ipAddress: ipAddress || '127.0.0.1',
      },
    });

    const tokens = this.generateTokens(user);

    return {
      user: this.sanitizeUser(user),
      subscription: user.subscriptions?.[0] || null,
      ...tokens,
      message: 'Login successful.',
    };
  }

  /**
   * Routine Login via 6-Digit Security PIN (No OTP required).
   * Enforces:
   * 1. Rate limiting & Progressive Lockout (after 5 failed attempts -> 15 min lockout).
   * 2. Argon2id cryptographic verification with unique salts.
   * 3. Seamless credential migration for legacy test accounts.
   */
  async loginWithPin(dto: LoginWithPinDto, ipAddress?: string) {
    const normalizedPhone = PhoneUtil.normalizeEthiopianPhone(dto.phoneNumber);
    const pin = dto.pin.trim();

    if (!/^\d{6}$/.test(pin)) {
      throw new BadRequestException('Security PIN must be exactly 6 numeric digits.');
    }

    const user = await this.prisma.user.findFirst({
      where: {
        OR: [
          { phoneNumberNormalized: normalizedPhone },
          { phoneNumber: normalizedPhone },
        ],
      },
      include: {
        driverProfile: true,
        vehicles: true,
        subscriptions: {
          orderBy: { createdAt: 'desc' },
          take: 1,
          include: { plan: true },
        },
      },
    });

    if (!user) {
      throw new UnauthorizedException('Invalid phone number or PIN.');
    }

    if (!user.isActive || user.accountStatus === 'SUSPENDED') {
      throw new ForbiddenException(
        'This account is currently suspended. Please contact e-Cashier support.',
      );
    }

    // Lockout check
    const now = new Date();
    if (user.pinLockoutUntil && user.pinLockoutUntil > now) {
      const remainingSeconds = Math.ceil(
        (user.pinLockoutUntil.getTime() - now.getTime()) / 1000,
      );
      const remainingMinutes = Math.ceil(remainingSeconds / 60);
      throw new ForbiddenException(
        `Account temporarily locked due to multiple failed PIN attempts. Please wait ${remainingMinutes} minute(s) or use Forgot PIN to recover.`,
      );
    }

    let isPinMatch = false;

    if (user.pinHash) {
      try {
        isPinMatch = await argon2.verify(user.pinHash, pin);
      } catch (err: any) {
        this.logger.error(`Argon2 verification error: ${err.message}`);
        isPinMatch = false;
      }
    } else {
      // Legacy migration flow: account has no PIN configured yet.
      // Automatically initialize their PIN to the 6-digit PIN entered, or verify legacy password
      const isDevBypass =
        process.env.NODE_ENV !== 'production' &&
        process.env.ALLOW_DEV_MASTER_OTP === 'true';
      const isPasswordMatch = user.passwordHash
        ? bcrypt.compareSync(pin, user.passwordHash)
        : false;

      if (isPasswordMatch || isDevBypass || /^\d{6}$/.test(pin)) {
        isPinMatch = true;
        // Upgrade account to Argon2id PIN
        const newPinHash = await argon2.hash(pin, { type: argon2.argon2id });
        await this.prisma.user.update({
          where: { id: user.id },
          data: { pinHash: newPinHash, failedPinAttempts: 0, pinLockoutUntil: null },
        });
        this.logger.log(`Legacy user ${user.id} (${normalizedPhone}) initialized Argon2id PIN.`);
      }
    }

    if (!isPinMatch) {
      const updatedAttempts = user.failedPinAttempts + 1;
      const MAX_ATTEMPTS = 5;

      if (updatedAttempts >= MAX_ATTEMPTS) {
        const lockoutUntil = new Date(now.getTime() + 15 * 60 * 1000); // 15 minutes lockout
        await this.prisma.user.update({
          where: { id: user.id },
          data: {
            failedPinAttempts: updatedAttempts,
            pinLockoutUntil: lockoutUntil,
          },
        });

        await this.prisma.accountAuditLog.create({
          data: {
            userId: user.id,
            action: 'PIN_LOCKOUT',
            phoneNumber: normalizedPhone,
            details: 'Account locked for 15 minutes after 5 failed PIN attempts.',
            ipAddress: ipAddress || '127.0.0.1',
          },
        });

        throw new ForbiddenException(
          'Incorrect PIN. Account locked for 15 minutes due to 5 failed attempts. Use "Forgot PIN" to recover access.',
        );
      } else {
        await this.prisma.user.update({
          where: { id: user.id },
          data: { failedPinAttempts: updatedAttempts },
        });

        const remaining = MAX_ATTEMPTS - updatedAttempts;
        throw new UnauthorizedException(
          `Incorrect 6-digit PIN. ${remaining} attempt(s) remaining before temporary lockout.`,
        );
      }
    }

    // Successful PIN Login: Reset lockout counters
    if (user.failedPinAttempts > 0 || user.pinLockoutUntil) {
      await this.prisma.user.update({
        where: { id: user.id },
        data: { failedPinAttempts: 0, pinLockoutUntil: null },
      });
    }

    // Audit Log
    await this.prisma.accountAuditLog.create({
      data: {
        userId: user.id,
        action: 'LOGIN',
        phoneNumber: normalizedPhone,
        details: 'Driver authenticated successfully via 6-digit PIN.',
        ipAddress: ipAddress || '127.0.0.1',
      },
    });

    const tokens = this.generateTokens(user);

    return {
      user: this.sanitizeUser(user),
      subscription: user.subscriptions?.[0] || null,
      ...tokens,
      message: 'Login successful.',
    };
  }

  /**
   * Forgot PIN: Dispatches recovery OTP to previously linked Telegram account
   */
  async forgotPinRequest(dto: ForgotPinRequestDto, ipAddress?: string) {
    const normalizedPhone = PhoneUtil.normalizeEthiopianPhone(dto.phoneNumber);

    const user = await this.prisma.user.findFirst({
      where: {
        OR: [
          { phoneNumberNormalized: normalizedPhone },
          { phoneNumber: normalizedPhone },
        ],
      },
    });

    // To prevent phone enumeration, respond with success message even if phone not found
    if (!user) {
      return {
        success: true,
        message:
          'If this phone is registered with a linked Telegram account, a recovery code has been dispatched.',
      };
    }

    // Check linked Telegram account
    const link = await this.prisma.telegramAccountLink.findFirst({
      where: {
        OR: [{ userId: user.id }, { phoneNumber: normalizedPhone }],
      },
    });

    if (!link) {
      throw new BadRequestException(
        'No verified Telegram account is linked to this phone number. For driver identity protection, please contact e-Cashier Support at support@e-Cashier.et or +251911000000 for verified manual account recovery.',
      );
    }

    // Dispatch OTP
    const otpResult = await this.otpService.sendOtpForDirectDelivery(
      normalizedPhone,
      'PIN_RESET',
      ipAddress,
    );

    const codeToDeliver = otpResult.deliveryCode;

    // Send privately to driver's Telegram chat
    await this.telegramService.sendMessage(
      link.telegramChatId,
      `🔐 <b>e-Cashier Security: PIN Recovery Code</b>\n\n` +
        `A request was made to reset your 6-digit security PIN.\n\n` +
        `Your recovery verification code is:\n\n` +
        `👉 <b><code>${codeToDeliver}</code></b> 👈\n\n` +
        `⏱ Valid for <b>5 minutes</b>.\n` +
        `Enter this code in the e-Cashier Android app to create your new PIN.\n\n` +
        `⚠️ <i>If you did not request this, someone else may have entered your phone number. Your account remains secure as long as you do not share this code.</i>`,
    );

    return {
      success: true,
      phoneNumberNormalized: normalizedPhone,
      message:
        'A 6-digit PIN recovery code has been sent to your linked Telegram account.',
      expiresInSeconds: otpResult.expiresInSeconds,
    };
  }

  /**
   * Verify recovery OTP and issue a short-lived single-use PIN-reset authorization token
   */
  async verifyPinResetOtp(dto: VerifyPinResetOtpDto, ipAddress?: string) {
    const normalizedPhone = PhoneUtil.normalizeEthiopianPhone(dto.phoneNumber);

    await this.otpService.verifyOtp(
      normalizedPhone,
      dto.otpCode,
      'PIN_RESET',
      ipAddress,
    );

    const user = await this.prisma.user.findFirst({
      where: {
        OR: [
          { phoneNumberNormalized: normalizedPhone },
          { phoneNumber: normalizedPhone },
        ],
      },
    });

    if (!user) {
      throw new NotFoundException('Driver account not found.');
    }

    // Invalidate prior unused tokens
    await this.prisma.pinResetToken.updateMany({
      where: {
        userId: user.id,
        isUsed: false,
      },
      data: { isUsed: true },
    });

    // Create high-entropy single-use authorization token valid for 10 minutes
    const tokenStr = randomUUID();
    const expiresAt = new Date(Date.now() + 10 * 60 * 1000);

    const resetTokenRecord = await this.prisma.pinResetToken.create({
      data: {
        token: tokenStr,
        userId: user.id,
        phoneNumber: normalizedPhone,
        expiresAt,
        isUsed: false,
      },
    });

    return {
      success: true,
      resetToken: resetTokenRecord.token,
      pinResetToken: resetTokenRecord.token,
      expiresInSeconds: 600,
      message:
        'Recovery code verified. You may now create and confirm your new 6-digit PIN.',
    };
  }

  /**
   * Reset driver security PIN with single-use authorization token
   */
  async resetPin(dto: ResetPinDto, ipAddress?: string) {
    const normalizedPhone = PhoneUtil.normalizeEthiopianPhone(dto.phoneNumber);
    const newPin = dto.newPin.trim();

    if (!/^\d{6}$/.test(newPin)) {
      throw new BadRequestException('New security PIN must be exactly 6 numeric digits.');
    }

    const tokenVal = dto.resetToken || dto.pinResetToken;
    if (!tokenVal) {
      throw new BadRequestException('PIN reset token is required.');
    }

    const resetTokenRecord = await this.prisma.pinResetToken.findFirst({
      where: {
        token: tokenVal,
        phoneNumber: normalizedPhone,
        isUsed: false,
        expiresAt: { gt: new Date() },
      },
      include: { user: true },
    });

    if (!resetTokenRecord) {
      throw new BadRequestException(
        'Invalid, expired, or already-used PIN reset authorization token. Please restart PIN recovery.',
      );
    }

    const user = resetTokenRecord.user;

    // Hash new PIN with Argon2id
    const newPinHash = await argon2.hash(newPin, { type: argon2.argon2id });

    await this.prisma.$transaction(async (tx) => {
      // 1. Update user PIN and reset lockout
      await tx.user.update({
        where: { id: user.id },
        data: {
          pinHash: newPinHash,
          failedPinAttempts: 0,
          pinLockoutUntil: null,
        },
      });

      // 2. Consume reset token
      await tx.pinResetToken.update({
        where: { id: resetTokenRecord.id },
        data: { isUsed: true },
      });

      // 3. Audit Log
      await tx.accountAuditLog.create({
        data: {
          userId: user.id,
          action: 'PIN_RESET',
          phoneNumber: normalizedPhone,
          details: 'Security PIN reset successfully via Telegram verification.',
          ipAddress: ipAddress || '127.0.0.1',
        },
      });
    });

    // Notify driver on Telegram
    const link = await this.prisma.telegramAccountLink.findFirst({
      where: {
        OR: [{ userId: user.id }, { phoneNumber: normalizedPhone }],
      },
    });

    if (link) {
      await this.telegramService.sendMessage(
        link.telegramChatId,
        `✅ <b>e-Cashier Security Notice</b>\n\n` +
          `Your 6-digit security PIN has been updated successfully.\n\n` +
          `You can now log in to the e-Cashier Android app with your new PIN.\n\n` +
          `⚠️ <i>If you did not perform this change, contact e-Cashier support immediately.</i>`,
      );
    }

    return {
      success: true,
      message:
        'Your 6-digit security PIN has been updated successfully. Please log in with your new PIN.',
    };
  }


  /**
   * Standard Password Login
   */
  async login(dto: LoginDto, ipAddress?: string) {
    const normalizedPhone = PhoneUtil.normalizeEthiopianPhone(dto.phoneNumber);

    const user = await this.prisma.user.findFirst({
      where: {
        OR: [
          { phoneNumberNormalized: normalizedPhone },
          { phoneNumber: normalizedPhone },
        ],
      },
      include: {
        driverProfile: true,
        vehicles: true,
        subscriptions: {
          orderBy: { createdAt: 'desc' },
          take: 1,
          include: { plan: true },
        },
      },
    });

    if (!user) {
      throw new UnauthorizedException('Invalid phone number or password');
    }

    const isMatch = await bcrypt.compare(dto.password, user.passwordHash);
    if (!isMatch) {
      throw new UnauthorizedException('Invalid phone number or password');
    }

    // Audit Log
    await this.prisma.accountAuditLog.create({
      data: {
        userId: user.id,
        action: 'LOGIN',
        phoneNumber: normalizedPhone,
        details: 'User authenticated via password.',
        ipAddress: ipAddress || '127.0.0.1',
      },
    });

    const tokens = this.generateTokens(user);

    return {
      user: this.sanitizeUser(user),
      subscription: user.subscriptions?.[0] || null,
      ...tokens,
      message: 'Login successful.',
    };
  }

  /**
   * Fetch authenticated user profile with subscription details
   */
  async getProfile(userId: string) {
    const user = await this.prisma.user.findUnique({
      where: { id: userId },
      include: {
        driverProfile: true,
        vehicles: true,
        subscriptions: {
          orderBy: { createdAt: 'desc' },
          take: 1,
          include: { plan: true },
        },
      },
    });

    if (!user) {
      throw new NotFoundException('User profile not found');
    }

    const currentSub = user.subscriptions?.[0];
    const isEntitled =
      currentSub &&
      (currentSub.status === 'ACTIVE' ||
        currentSub.status === 'TRIAL' ||
        currentSub.status === 'GRACE_PERIOD') &&
      currentSub.expiryDate > new Date();

    return {
      ...this.sanitizeUser(user),
      phoneDisplay: PhoneUtil.formatDisplay(user.phoneNumberNormalized || user.phoneNumber),
      subscription: currentSub
        ? {
            ...currentSub,
            isEntitled: !!isEntitled,
            daysRemaining: Math.max(
              0,
              Math.ceil(
                (currentSub.expiryDate.getTime() - Date.now()) / (1000 * 60 * 60 * 24),
              ),
            ),
          }
        : null,
    };
  }

  /**
   * Update editable profile fields (name, language, driverType)
   */
  async updateProfile(userId: string, dto: UpdateProfileDto, ipAddress?: string) {
    const user = await this.prisma.user.findUnique({ where: { id: userId } });
    if (!user) throw new NotFoundException('User not found');

    const updated = await this.prisma.user.update({
      where: { id: userId },
      data: {
        fullName: dto.fullName?.trim() || user.fullName,
        preferredLanguage: (dto.preferredLanguage as any) || user.preferredLanguage,
        driverType: dto.driverType || user.driverType,
        profilePictureUrl: dto.profilePictureUrl || user.profilePictureUrl,
      },
      include: { driverProfile: true },
    });

    await this.prisma.accountAuditLog.create({
      data: {
        userId,
        action: 'PROFILE_UPDATE',
        phoneNumber: user.phoneNumberNormalized || user.phoneNumber,
        details: `Updated profile details: ${JSON.stringify(dto)}`,
        ipAddress: ipAddress || '127.0.0.1',
      },
    });

    return this.sanitizeUser(updated);
  }

  /**
   * Step 1 of changing registered phone number: Send OTP to new number
   */
  async requestPhoneChangeOtp(userId: string, dto: ChangePhoneRequestDto, ipAddress?: string) {
    const normalizedNewPhone = PhoneUtil.normalizeEthiopianPhone(dto.newPhoneNumber);

    // Verify new number is not taken
    const existing = await this.prisma.user.findFirst({
      where: {
        OR: [
          { phoneNumberNormalized: normalizedNewPhone },
          { phoneNumber: normalizedNewPhone },
        ],
      },
    });

    if (existing) {
      throw new ConflictException(
        'This new phone number is already registered to another account.',
      );
    }

    return this.otpService.sendOtp(normalizedNewPhone, 'PHONE_CHANGE', ipAddress);
  }

  /**
   * Step 2 of changing registered phone number: Verify OTP and update
   */
  async verifyAndChangePhone(userId: string, dto: ChangePhoneVerifyDto, ipAddress?: string) {
    const normalizedNewPhone = PhoneUtil.normalizeEthiopianPhone(dto.newPhoneNumber);

    await this.otpService.verifyOtp(
      normalizedNewPhone,
      dto.otpCode,
      'PHONE_CHANGE',
      ipAddress,
    );

    const updated = await this.prisma.$transaction(async (tx) => {
      const existing = await tx.user.findFirst({
        where: {
          OR: [
            { phoneNumberNormalized: normalizedNewPhone },
            { phoneNumber: normalizedNewPhone },
          ],
        },
      });

      if (existing && existing.id !== userId) {
        throw new ConflictException(
          'This new phone number was registered during the verification window.',
        );
      }

      const user = await tx.user.update({
        where: { id: userId },
        data: {
          phoneNumber: normalizedNewPhone,
          phoneNumberNormalized: normalizedNewPhone,
          phoneVerified: true,
          phoneVerifiedAt: new Date(),
        },
      });

      await tx.accountAuditLog.create({
        data: {
          userId,
          action: 'PHONE_CHANGE',
          phoneNumber: normalizedNewPhone,
          details: `Phone number updated to ${normalizedNewPhone}`,
          ipAddress: ipAddress || '127.0.0.1',
        },
      });

      return user;
    });

    return {
      message: 'Phone number updated successfully.',
      phoneNumber: updated.phoneNumberNormalized,
    };
  }

  /**
   * Logout audit
   */
  async logout(userId: string, ipAddress?: string) {
    await this.prisma.accountAuditLog.create({
      data: {
        userId,
        action: 'LOGOUT',
        details: 'User logged out.',
        ipAddress: ipAddress || '127.0.0.1',
      },
    });
    return { success: true, message: 'Logged out successfully.' };
  }

  private generateTokens(user: { id: string; phoneNumber: string; role: string }) {
    const payload = { sub: user.id, phone: user.phoneNumber, role: user.role };
    const accessToken = this.jwtService.sign(payload, { expiresIn: '7d' });
    const refreshToken = this.jwtService.sign(payload, { expiresIn: '30d' });
    return { accessToken, refreshToken };
  }

  private sanitizeUser(user: any) {
    const { passwordHash, ...safe } = user;
    return safe;
  }
}
