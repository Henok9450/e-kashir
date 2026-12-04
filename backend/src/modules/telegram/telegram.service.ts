import {
  BadRequestException,
  ForbiddenException,
  Injectable,
  Logger,
  NotFoundException,
  OnModuleDestroy,
  OnModuleInit,
} from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';
import { OtpService } from '../auth/otp.service';
import {
  TelegramMessage,
  TelegramUpdate,
  TelegramUser,
} from './dto/telegram.dto';
import * as crypto from 'crypto';
import * as fs from 'fs';
import * as path from 'path';

export interface TelegramOutboundMessage {
  chatId: string;
  text: string;
  parseMode?: string;
  replyMarkup?: any;
  timestamp: Date;
}

@Injectable()
export class TelegramService implements OnModuleInit, OnModuleDestroy {
  private readonly logger = new Logger(TelegramService.name);
  private readonly botToken = process.env.TELEGRAM_BOT_TOKEN || '';
  private readonly botUsername = process.env.TELEGRAM_BOT_USERNAME || 'RideLedgerOfficialBot';
  private readonly webhookSecret = (
    process.env.TELEGRAM_WEBHOOK_SECRET || 'rideledger-telegram-secret-2026'
  )
    .replace(/[^a-zA-Z0-9_-]/g, '_')
    .slice(0, 256);
  private readonly apiUrl = 'https://api.telegram.org';
  private isPolling = false;

  // In-memory update duplicate protection (caches last 10,000 update_ids)
  private readonly processedUpdateIds = new Set<number>();

  // In-memory chat-to-pending-order tracking for receipt photo uploads
  private readonly activeUploadOrderForChat = new Map<string, string>();

  // Outbound message log for automated testing and auditing
  public readonly sentMessages: TelegramOutboundMessage[] = [];

  constructor(
    private readonly prisma: PrismaService,
    private readonly otpService: OtpService,
  ) {
    // Ensure receipts directory exists for evidence storage
    const receiptsDir = path.join(process.cwd(), 'uploads', 'receipts');
    if (!fs.existsSync(receiptsDir)) {
      fs.mkdirSync(receiptsDir, { recursive: true });
    }
  }

  async onModuleInit() {
    const webhookUrl =
      process.env.TELEGRAM_WEBHOOK_URL ||
      (process.env.RENDER_EXTERNAL_URL
        ? `${process.env.RENDER_EXTERNAL_URL.replace(/\/$/, '')}/api/v1/telegram/webhook`
        : '');

    if (this.botToken && (process.env.TELEGRAM_POLLING === 'true' || process.env.NODE_ENV !== 'production')) {
      this.startPollingWorker();
    } else if (this.botToken && webhookUrl) {
      await this.registerWebhook(webhookUrl);
    }
  }

  private async registerWebhook(webhookUrl: string) {
    try {
      this.logger.log(`Registering Telegram webhook to ${webhookUrl}...`);
      const res = await fetch(`${this.apiUrl}/bot${this.botToken}/setWebhook`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          url: webhookUrl,
          secret_token: this.webhookSecret,
          allowed_updates: ['message', 'callback_query'],
        }),
      });
      const data: any = await res.json();
      if (data.ok) {
        this.logger.log(`Telegram webhook registered successfully: ${webhookUrl}`);
      } else {
        this.logger.error(`Failed to register Telegram webhook: ${JSON.stringify(data)}`);
      }
    } catch (err: any) {
      this.logger.error(`Error registering Telegram webhook: ${err.message}`);
    }
  }

  onModuleDestroy() {
    this.isPolling = false;
  }

  private async startPollingWorker() {
    this.isPolling = true;
    this.logger.log(`Starting Telegram background polling worker for @${this.botUsername}...`);

    try {
      // Clear any conflicting webhook so getUpdates works smoothly
      await fetch(`${this.apiUrl}/bot${this.botToken}/deleteWebhook`, { method: 'POST' });
    } catch (e: any) {
      this.logger.warn(`Could not clear webhook: ${e.message}`);
    }

    let offset = 0;
    while (this.isPolling) {
      try {
        const res = await fetch(
          `${this.apiUrl}/bot${this.botToken}/getUpdates?offset=${offset}&timeout=15`,
        );
        if (res.ok) {
          const data: any = await res.json();
          if (data.ok && Array.isArray(data.result)) {
            for (const update of data.result) {
              offset = Math.max(offset, update.update_id + 1);
              try {
                await this.handleWebhookUpdate(update);
              } catch (upErr: any) {
                this.logger.error(`Error processing update ${update.update_id}: ${upErr.message}`);
              }
            }
          }
        } else {
          await new Promise((r) => setTimeout(r, 2000));
        }
      } catch (err: any) {
        // Suppress timeout errors during normal long polling
        if (!err.message?.includes('timeout') && !err.message?.includes('aborted')) {
          this.logger.warn(`Telegram polling warning: ${err.message}`);
        }
        await new Promise((r) => setTimeout(r, 2500));
      }
    }
  }


  getBotUsername(): string {
    return this.botUsername;
  }

  getWebhookSecret(): string {
    return this.webhookSecret;
  }

  /**
   * Normalizes Ethiopian phone numbers consistently to E.164: +2519... or +2517...
   */
  normalizeEthiopianPhone(rawPhone: string): string {
    if (!rawPhone) return '';
    let cleaned = rawPhone.trim().replace(/[\s\-\(\)]/g, '');
    if (cleaned.startsWith('09') || cleaned.startsWith('07')) {
      return '+251' + cleaned.substring(1);
    }
    if (cleaned.startsWith('251') && !cleaned.startsWith('+251')) {
      return '+' + cleaned;
    }
    if (cleaned.startsWith('+251')) {
      return cleaned;
    }
    if (cleaned.startsWith('9') && cleaned.length === 9) {
      return '+251' + cleaned;
    }
    if (cleaned.startsWith('7') && cleaned.length === 9) {
      return '+251' + cleaned;
    }
    return cleaned;
  }

  /**
   * Generates a secure, temporary, single-use Telegram linking token
   */
  async createLinkingToken(
    phoneNumber: string,
    userId?: string,
    purpose: 'REGISTRATION' | 'ACCOUNT_LINK' = 'REGISTRATION',
  ) {
    const normalized = this.normalizeEthiopianPhone(phoneNumber);
    if (!normalized.startsWith('+2519') && !normalized.startsWith('+2517')) {
      throw new BadRequestException(
        'Please enter a valid Ethiopian mobile number (09... or 07...).',
      );
    }

    const token = crypto.randomUUID();
    const expiresAt = new Date(Date.now() + 10 * 60 * 1000); // 10 minutes

    // Invalidate prior unused tokens for this phone & purpose
    await this.prisma.telegramLinkingToken.updateMany({
      where: {
        phoneNumber: normalized,
        purpose,
        isUsed: false,
      },
      data: { isUsed: true },
    });

    const record = await this.prisma.telegramLinkingToken.create({
      data: {
        token,
        phoneNumber: normalized,
        userId: userId || null,
        purpose,
        expiresAt,
        isUsed: false,
      },
    });

    const botDeepLink = `https://t.me/${this.botUsername}?start=${token}`;

    this.logger.log(
      `Telegram linking token created for ${normalized}: ${token} (expires in 10m)`,
    );

    return {
      token: record.token,
      phoneNumberNormalized: normalized,
      botUsername: this.botUsername,
      botDeepLink,
      expiresInSeconds: 600,
    };
  }

  /**
   * Sends an outbound Telegram message (calls API if botToken is present, records to sentMessages)
   */
  async sendMessage(
    chatId: string | number,
    text: string,
    options: {
      parseMode?: 'HTML' | 'Markdown';
      replyMarkup?: any;
    } = { parseMode: 'HTML' },
  ): Promise<boolean> {
    const chatStr = chatId.toString();
    this.sentMessages.push({
      chatId: chatStr,
      text,
      parseMode: options.parseMode,
      replyMarkup: options.replyMarkup,
      timestamp: new Date(),
    });

    if (this.sentMessages.length > 500) {
      this.sentMessages.shift();
    }

    if (!this.botToken) {
      this.logger.debug(
        `[MOCK TELEGRAM] Outbound to ${chatStr}: ${text.substring(0, 80)}...`,
      );
      return true;
    }

    try {
      const url = `${this.apiUrl}/bot${this.botToken}/sendMessage`;
      const response = await fetch(url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          chat_id: chatStr,
          text,
          parse_mode: options.parseMode || 'HTML',
          reply_markup: options.replyMarkup,
        }),
      });

      if (!response.ok) {
        const errBody = await response.text();
        this.logger.warn(`Telegram API error (${response.status}): ${errBody}`);
        return false;
      }
      return true;
    } catch (err: any) {
      this.logger.error(`Failed to send Telegram message: ${err.message}`);
      return false;
    }
  }

  /**
   * Webhook entry point with duplicate update protection
   */
  async handleWebhookUpdate(update: TelegramUpdate): Promise<{ ok: boolean; message?: string }> {
    if (!update || typeof update.update_id !== 'number') {
      return { ok: false, message: 'Invalid update payload' };
    }

    // Duplicate check
    if (this.processedUpdateIds.has(update.update_id)) {
      return { ok: true, message: 'Duplicate update ignored' };
    }
    this.processedUpdateIds.add(update.update_id);
    if (this.processedUpdateIds.size > 10000) {
      const first = this.processedUpdateIds.values().next().value;
      if (first !== undefined) this.processedUpdateIds.delete(first);
    }

    if (update.message) {
      await this.processIncomingMessage(update.message);
    }

    return { ok: true };
  }

  /**
   * Router for incoming Telegram messages
   */
  async processIncomingMessage(message: TelegramMessage) {
    const chatId = message.chat.id.toString();
    const fromUser = message.from;
    if (!fromUser) return;

    // 1. Handle Contact Sharing
    if (message.contact) {
      await this.handleContactSharing(chatId, fromUser, message.contact);
      return;
    }

    // 2. Handle Photo Attachments (Receipt submission)
    if (message.photo && message.photo.length > 0) {
      await this.handlePhotoSubmission(chatId, fromUser, message.photo, message.caption);
      return;
    }

    // 3. Handle Text Commands
    if (message.text) {
      const text = message.text.trim();

      if (text.startsWith('/start')) {
        const parts = text.split(/\s+/);
        const token = parts.length > 1 ? parts[1].trim() : undefined;
        await this.handleStartCommand(chatId, fromUser, token);
        return;
      }

      if (text === '/verify') {
        await this.handleVerifyCommand(chatId, fromUser);
        return;
      }

      if (text === '/account') {
        await this.handleAccountCommand(chatId);
        return;
      }

      if (text === '/subscription') {
        await this.handleSubscriptionCommand(chatId);
        return;
      }

      if (text === '/payment') {
        await this.handlePaymentCommand(chatId);
        return;
      }

      if (text === '/status') {
        await this.handleStatusCommand(chatId);
        return;
      }

      if (text === '/help') {
        await this.handleHelpCommand(chatId);
        return;
      }

      if (text === '/support') {
        await this.handleSupportCommand(chatId);
        return;
      }

      // Default fallback
      await this.sendMessage(
        chatId,
        `🤖 <b>RideLedger Assistant</b>\n\n` +
          `I didn't recognize that command. Here are the available commands:\n\n` +
          `• /verify – Start or complete phone verification\n` +
          `• /account – View your driver profile and vehicle\n` +
          `• /subscription – Check your active plan and remaining days\n` +
          `• /payment – View payment orders and submit receipts\n` +
          `• /status – Check manual payment verification status\n` +
          `• /help – Bot usage guide\n` +
          `• /support – Contact customer support`,
      );
    }
  }

  /**
   * /start command handler (supports deep-linking token)
   */
  async handleStartCommand(
    chatId: string,
    fromUser: TelegramUser,
    token?: string,
  ) {
    if (token) {
      // Validate linking token
      const linkingRecord = await this.prisma.telegramLinkingToken.findUnique({
        where: { token },
      });

      if (!linkingRecord || linkingRecord.isUsed || linkingRecord.expiresAt < new Date()) {
        await this.sendMessage(
          chatId,
          `⚠️ <b>Invalid or Expired Link</b>\n\n` +
            `This verification link has expired or has already been used.\n\n` +
            `Please return to the RideLedger Android app and tap <b>Send Verification Code</b> to get a fresh link.`,
        );
        return;
      }

      // Prompt user to securely share contact
      await this.sendMessage(
        chatId,
        `👋 <b>Welcome to RideLedger Official Bot, ${fromUser.first_name || 'Driver'}!</b>\n\n` +
          `We have received your verification request for phone: <code>${linkingRecord.phoneNumber}</code>.\n\n` +
          `To securely verify that you own this Telegram account and deliver your 6-digit OTP code, tap the button below 👇`,
        {
          replyMarkup: {
            keyboard: [
              [
                {
                  text: '📱 Share Phone Contact with RideLedger',
                  request_contact: true,
                },
              ],
            ],
            resize_keyboard: true,
            one_time_keyboard: true,
          },
        },
      );
      return;
    }

    // No token provided: check if already linked
    const existingLink = await this.prisma.telegramAccountLink.findUnique({
      where: { telegramChatId: chatId },
      include: { user: true },
    });

    if (existingLink && existingLink.user) {
      await this.sendMessage(
        chatId,
        `👋 <b>Welcome back to RideLedger, ${existingLink.user.fullName}!</b>\n\n` +
          `Your Telegram account is linked to driver phone: <code>${existingLink.phoneNumber}</code>.\n\n` +
          `Available commands:\n` +
          `• /account – View driver & vehicle details\n` +
          `• /subscription – View subscription status\n` +
          `• /payment – Submit payment receipts\n` +
          `• /status – View order status`,
      );
    } else {
      await this.sendMessage(
        chatId,
        `👋 <b>Welcome to the Official RideLedger Telegram Bot!</b>\n\n` +
          `RideLedger is the financial reconciliation and trip ledger system for Ethiopian taxi and transport operators.\n\n` +
          `To link your driver account or verify your mobile number, open the <b>RideLedger Android App</b>, enter your phone number, and select <b>Verify with Telegram</b>.\n\n` +
          `Or type /verify to begin.`,
      );
    }
  }

  /**
   * /verify command
   */
  async handleVerifyCommand(chatId: string, fromUser: TelegramUser) {
    await this.sendMessage(
      chatId,
      `🔐 <b>Phone Verification</b>\n\n` +
        `Tap the button below to share your phone contact. We will match it with your pending RideLedger registration and send your 6-digit verification code.`,
      {
        replyMarkup: {
          keyboard: [
            [
              {
                text: '📱 Share Phone Contact with RideLedger',
                request_contact: true,
              },
            ],
          ],
          resize_keyboard: true,
          one_time_keyboard: true,
        },
      },
    );
  }

  /**
   * Contact Sharing Handler
   * CRITICAL SECURITY:
   * 1. Validate contact.user_id == fromUser.id to prevent third-party/forwarded contact spoofing
   * 2. Normalize Ethiopian phone number
   * 3. Match against pending TelegramLinkingToken
   * 4. Upsert TelegramAccountLink
   * 5. Generate secure OTP via OtpService and send directly to Telegram chat
   */
  async handleContactSharing(
    chatId: string,
    fromUser: TelegramUser,
    contact: {
      phone_number: string;
      first_name: string;
      user_id?: number;
    },
  ) {
    // 1. Mandatory Identity Check: contact MUST belong to sender
    if (!contact.user_id || contact.user_id !== fromUser.id) {
      await this.sendMessage(
        chatId,
        `❌ <b>Security Verification Failed</b>\n\n` +
          `You must share your own Telegram contact using the button provided.\n` +
          `Forwarded contacts or third-party phone cards are strictly rejected for driver account protection.`,
      );
      return;
    }

    const normalizedContactPhone = this.normalizeEthiopianPhone(contact.phone_number);

    // 2. Look for active linking token for this phone number
    const activeToken = await this.prisma.telegramLinkingToken.findFirst({
      where: {
        phoneNumber: normalizedContactPhone,
        isUsed: false,
        expiresAt: { gt: new Date() },
      },
      orderBy: { createdAt: 'desc' },
    });

    // 3. Find if there is an existing User with this phone number
    const existingUser = await this.prisma.user.findFirst({
      where: {
        OR: [
          { phoneNumber: normalizedContactPhone },
          { phoneNumberNormalized: normalizedContactPhone },
        ],
      },
    });

    const targetUserId = activeToken?.userId || existingUser?.id || null;

    // 4. Check if this Telegram account is already linked to another DIFFERENT phone number
    const existingLink = await this.prisma.telegramAccountLink.findUnique({
      where: { telegramChatId: chatId },
    });

    if (existingLink && existingLink.phoneNumber !== normalizedContactPhone) {
      // 1 Telegram account = 1 Driver phone policy
      await this.sendMessage(
        chatId,
        `⚠️ <b>Account Link Conflict</b>\n\n` +
          `This Telegram account is already linked to phone: <code>${existingLink.phoneNumber}</code>.\n` +
          `RideLedger policy permits one Telegram account per driver. Please unlink the previous number first or contact support.`,
      );
      return;
    }

    // 5. Upsert TelegramAccountLink
    await this.prisma.telegramAccountLink.upsert({
      where: { telegramChatId: chatId },
      create: {
        telegramChatId: chatId,
        telegramUserId: fromUser.id.toString(),
        telegramUsername: fromUser.username || null,
        firstName: fromUser.first_name || null,
        phoneNumber: normalizedContactPhone,
        userId: targetUserId,
        isVerified: true,
        linkedAt: new Date(),
      },
      update: {
        telegramUserId: fromUser.id.toString(),
        telegramUsername: fromUser.username || null,
        firstName: fromUser.first_name || null,
        phoneNumber: normalizedContactPhone,
        userId: targetUserId || existingLink?.userId || null,
        isVerified: true,
        linkedAt: new Date(),
      },
    });

    // Mark token used
    if (activeToken) {
      await this.prisma.telegramLinkingToken.update({
        where: { id: activeToken.id },
        data: { isUsed: true, usedAt: new Date() },
      });
    }

    // 6. Generate secure 6-digit OTP code using OtpService
    const otpResult = await this.otpService.sendOtpForDirectDelivery(
      normalizedContactPhone,
      'REGISTRATION',
      `telegram:${chatId}`,
    );

    const codeToDeliver = otpResult.deliveryCode;

    // 7. Deliver OTP in user's Telegram chat
    await this.sendMessage(
      chatId,
      `🔐 <b>RideLedger Security Verification</b>\n\n` +
        `Your 6-digit verification code is:\n\n` +
        `👉 <b><code>${codeToDeliver}</code></b> 👈\n\n` +
        `⏱ Valid for <b>5 minutes</b>.\n` +
        `Return to the RideLedger Android app and enter this code to complete your verification.\n\n` +
        `⚠️ <i>Never share this code with anyone. RideLedger administrators will never ask for your code.</i>`,
      {
        replyMarkup: { remove_keyboard: true },
      },
    );

    this.logger.log(
      `OTP delivered via Telegram to ${normalizedContactPhone} (chatId: ${chatId})`,
    );
  }

  /**
   * Helper to resolve linked User ID, self-healing if registered after initial contact sharing
   */
  private async resolveLinkedUserId(link: any): Promise<string | null> {
    if (!link) return null;
    if (link.userId) return link.userId;

    if (link.phoneNumber) {
      const u = await this.prisma.user.findFirst({
        where: {
          OR: [
            { phoneNumber: link.phoneNumber },
            { phoneNumberNormalized: link.phoneNumber },
          ],
        },
      });
      if (u) {
        await this.prisma.telegramAccountLink.update({
          where: { id: link.id },
          data: { userId: u.id },
        });
        return u.id;
      }
    }
    return null;
  }

  /**
   * /account command
   */
  async handleAccountCommand(chatId: string) {
    const link = await this.prisma.telegramAccountLink.findUnique({
      where: { telegramChatId: chatId },
    });

    const resolvedUserId = await this.resolveLinkedUserId(link);
    if (!resolvedUserId) {
      await this.sendMessage(
        chatId,
        `⚠️ <b>No Linked Driver Account</b>\n\n` +
          `Your Telegram account is not yet linked to an active RideLedger driver account.\n\n` +
          `Please register or log in using the RideLedger Android application.`,
      );
      return;
    }

    const u = await this.prisma.user.findUnique({
      where: { id: resolvedUserId },
      include: {
        vehicles: { where: { isActive: true }, take: 1 },
        subscriptions: { orderBy: { createdAt: 'desc' }, take: 1, include: { plan: true } },
      },
    });

    if (!u) return;
    const vehicle = u.vehicles && u.vehicles.length > 0 ? u.vehicles[0] : null;
    const sub = u.subscriptions && u.subscriptions.length > 0 ? u.subscriptions[0] : null;

    const vehicleText = vehicle
      ? `${vehicle.model} (${vehicle.registrationNumber})`
      : 'None registered';

    const subText = sub
      ? `${sub.plan.name} (${sub.status})`
      : 'No active plan';

    await this.sendMessage(
      chatId,
      `👤 <b>RideLedger Driver Profile</b>\n\n` +
        `• <b>Driver Name:</b> ${u.fullName}\n` +
        `• <b>Phone Number:</b> <code>${u.phoneNumber}</code>\n` +
        `• <b>Driver Type:</b> ${u.driverType || 'Taxi Driver'}\n` +
        `• <b>Assigned Vehicle:</b> ${vehicleText}\n` +
        `• <b>Subscription:</b> ${subText}\n` +
        `• <b>Account Status:</b> ${u.accountStatus}`,
    );
  }

  /**
   * /subscription command
   */
  async handleSubscriptionCommand(chatId: string) {
    const link = await this.prisma.telegramAccountLink.findUnique({
      where: { telegramChatId: chatId },
    });

    const resolvedUserId = await this.resolveLinkedUserId(link);
    if (!resolvedUserId) {
      await this.sendMessage(
        chatId,
        `⚠️ <b>Account Not Linked</b>\n\nPlease link your RideLedger account first.`,
      );
      return;
    }

    const user = await this.prisma.user.findUnique({
      where: { id: resolvedUserId },
      include: {
        subscriptions: {
          orderBy: { createdAt: 'desc' },
          take: 1,
          include: { plan: true },
        },
      },
    });

    const sub = user?.subscriptions && user.subscriptions.length > 0 ? user.subscriptions[0] : null;

    if (!sub) {
      await this.sendMessage(
        chatId,
        `💎 <b>RideLedger Subscription</b>\n\n` +
          `You currently do not have an active subscription.\n\n` +
          `Please open the RideLedger Android app to select a plan, or use /payment to check your orders.`,
      );
      return;
    }

    const now = new Date();
    const daysLeft = Math.max(
      0,
      Math.ceil((sub.expiryDate.getTime() - now.getTime()) / (1000 * 60 * 60 * 24)),
    );
    const expiryStr = sub.expiryDate.toLocaleDateString('en-GB', {
      timeZone: 'Africa/Addis_Ababa',
    });

    await this.sendMessage(
      chatId,
      `💎 <b>Subscription Details</b>\n\n` +
        `• <b>Plan:</b> ${sub.plan.name}\n` +
        `• <b>Status:</b> ${sub.status}\n` +
        `• <b>Days Remaining:</b> ${daysLeft} days\n` +
        `• <b>Valid Until:</b> ${expiryStr}\n` +
        `• <b>Price:</b> ETB ${(sub.plan.priceCents / 100).toFixed(2)}\n\n` +
        `To renew or upgrade your plan, open the RideLedger app or use /payment.`,
    );
  }

  /**
   * /payment command
   */
  async handlePaymentCommand(chatId: string) {
    const link = await this.prisma.telegramAccountLink.findUnique({
      where: { telegramChatId: chatId },
    });

    const resolvedUserId = await this.resolveLinkedUserId(link);
    if (!resolvedUserId) {
      await this.sendMessage(
        chatId,
        `⚠️ <b>Account Not Linked</b>\n\nPlease link your RideLedger account before checking payments.`,
      );
      return;
    }

    const pendingOrders = await this.prisma.paymentOrder.findMany({
      where: {
        userId: resolvedUserId,
        status: { in: ['CREATED', 'AWAITING_PAYMENT', 'PENDING_MANUAL_REVIEW'] },
      },
      include: { plan: true },
      orderBy: { createdAt: 'desc' },
      take: 5,
    });

    if (pendingOrders.length === 0) {
      await this.sendMessage(
        chatId,
        `💳 <b>Payment Orders</b>\n\n` +
          `You do not have any pending payment orders.\n\n` +
          `To subscribe to <b>Monthly Pro (ETB 300.00)</b> or <b>Annual VIP (ETB 3,000.00)</b>, open the RideLedger app, select <b>Subscription & Billing</b>, and choose your plan.`,
      );
      return;
    }

    let msg = `💳 <b>Your Active Payment Orders:</b>\n\n`;
    let orderToPrompt: any = null;

    for (const ord of pendingOrders) {
      const amountStr = (ord.amountCents / 100).toFixed(2);
      msg += `• <b>${ord.orderReference}</b>: ${ord.plan.name}\n`;
      msg += `  Amount: <b>ETB ${amountStr}</b> | Method: ${ord.paymentMethod}\n`;
      msg += `  Status: <b>${ord.status}</b>\n\n`;

      if (ord.status === 'CREATED' || ord.status === 'AWAITING_PAYMENT') {
        orderToPrompt = ord;
      }
    }

    if (orderToPrompt) {
      this.activeUploadOrderForChat.set(chatId, orderToPrompt.id);
      msg += `📸 <b>Submit Payment Receipt:</b>\n`;
      msg += `Please send a clear screenshot of your Telebirr or CBE bank transfer confirmation for order <b>${orderToPrompt.orderReference}</b> right now in this chat.`;
    } else {
      msg += `All your submitted receipts are currently under review by our administrator. Type /status to check updates.`;
    }

    await this.sendMessage(chatId, msg);
  }

  /**
   * Photo receipt upload handler
   */
  async handlePhotoSubmission(
    chatId: string,
    fromUser: TelegramUser,
    photos: Array<{ file_id: string; file_size?: number; width: number; height: number }>,
    caption?: string,
  ) {
    const link = await this.prisma.telegramAccountLink.findUnique({
      where: { telegramChatId: chatId },
    });

    const resolvedUserId = await this.resolveLinkedUserId(link);
    if (!resolvedUserId) {
      await this.sendMessage(
        chatId,
        `⚠️ <b>Account Not Linked</b>\n\n` +
          `Please link your RideLedger driver account before submitting payment receipts.\n` +
          `Type /verify or register in the app.`,
      );
      return;
    }

    // Determine target order
    let targetOrderId = this.activeUploadOrderForChat.get(chatId);
    let order: any = null;

    if (targetOrderId) {
      order = await this.prisma.paymentOrder.findUnique({
        where: { id: targetOrderId },
        include: { plan: true },
      });
    }

    if (!order || (order.status !== 'CREATED' && order.status !== 'AWAITING_PAYMENT')) {
      // Find latest pending order for user
      order = await this.prisma.paymentOrder.findFirst({
        where: {
          userId: resolvedUserId,
          status: { in: ['CREATED', 'AWAITING_PAYMENT'] },
        },
        include: { plan: true },
        orderBy: { createdAt: 'desc' },
      });
    }

    if (!order) {
      await this.sendMessage(
        chatId,
        `⚠️ <b>No Order Awaiting Payment</b>\n\n` +
          `We received your image, but you do not have any pending payment order awaiting receipt submission.\n\n` +
          `Please create a payment order in the RideLedger Android app first or type /payment.`,
      );
      return;
    }

    // Select the highest resolution photo
    const highestResPhoto = photos[photos.length - 1];

    // Download or save receipt
    const fileName = `${order.orderReference}_${Date.now()}.jpg`;
    const receiptsDir = path.join(process.cwd(), 'uploads', 'receipts');
    const localFilePath = path.join(receiptsDir, fileName);

    let savedPath = `uploads/receipts/${fileName}`;

    if (this.botToken) {
      try {
        const fileInfoRes = await fetch(
          `${this.apiUrl}/bot${this.botToken}/getFile?file_id=${highestResPhoto.file_id}`,
        );
        const fileInfo = await fileInfoRes.json();
        if (fileInfo.ok && fileInfo.result?.file_path) {
          const downloadUrl = `${this.apiUrl}/file/bot${this.botToken}/${fileInfo.result.file_path}`;
          const imageRes = await fetch(downloadUrl);
          const buffer = await imageRes.arrayBuffer();
          fs.writeFileSync(localFilePath, Buffer.from(buffer));
        }
      } catch (err: any) {
        this.logger.warn(`Could not download image from Telegram: ${err.message}`);
        // Create placeholder file for mock/offline testing
        fs.writeFileSync(localFilePath, Buffer.from('MOCK_RECEIPT_IMAGE_DATA'));
      }
    } else {
      fs.writeFileSync(localFilePath, Buffer.from('MOCK_RECEIPT_IMAGE_DATA'));
    }

    // Create PaymentEvidence record
    await this.prisma.paymentEvidence.create({
      data: {
        paymentOrderId: order.id,
        storagePath: savedPath,
        fileMimeType: 'image/jpeg',
        fileSizeBytes: highestResPhoto.file_size || 1024,
        telegramFileId: highestResPhoto.file_id,
        telegramChatId: chatId,
        originalFilename: fileName,
      },
    });

    // Update order status to PENDING_MANUAL_REVIEW
    await this.prisma.paymentOrder.update({
      where: { id: order.id },
      data: {
        status: 'PENDING_MANUAL_REVIEW',
        customerNotes: caption || null,
      },
    });

    // Clear active upload target
    this.activeUploadOrderForChat.delete(chatId);

    // Audit log
    await this.prisma.accountAuditLog.create({
      data: {
        userId: link.userId,
        action: 'PAYMENT_SUBMIT',
        details: `Payment screenshot submitted via Telegram for order ${order.orderReference}. Status: PENDING_MANUAL_REVIEW.`,
      },
    });

    await this.sendMessage(
      chatId,
      `✅ <b>Payment Receipt Received!</b>\n\n` +
        `• <b>Order Reference:</b> <code>${order.orderReference}</code>\n` +
        `• <b>Plan:</b> ${order.plan.name}\n` +
        `• <b>Amount Due:</b> ETB ${(order.amountCents / 100).toFixed(2)}\n` +
        `• <b>Status:</b> 🟡 <b>PENDING MANUAL REVIEW</b>\n\n` +
        `Our finance administration team will verify the payment against our official merchant account.\n` +
        `You will receive an instant notification right here once approved!`,
    );
  }

  /**
   * /status command
   */
  async handleStatusCommand(chatId: string) {
    const link = await this.prisma.telegramAccountLink.findUnique({
      where: { telegramChatId: chatId },
    });

    if (!link || !link.userId) {
      await this.sendMessage(chatId, `⚠️ Please link your account first.`);
      return;
    }

    const orders = await this.prisma.paymentOrder.findMany({
      where: { userId: link.userId },
      include: { plan: true },
      orderBy: { createdAt: 'desc' },
      take: 5,
    });

    if (orders.length === 0) {
      await this.sendMessage(chatId, `ℹ️ No payment order history found.`);
      return;
    }

    let msg = `📋 <b>Your Payment Status History:</b>\n\n`;
    for (const o of orders) {
      let icon = '🟡';
      if (o.status === 'VERIFIED') icon = '🟢';
      if (o.status === 'REJECTED') icon = '🔴';

      msg += `${icon} <b>${o.orderReference}</b> – ${o.plan.name}\n`;
      msg += `  Status: <b>${o.status}</b>\n`;
      if (o.rejectionReason) {
        msg += `  Reason: <i>${o.rejectionReason}</i>\n`;
      }
      msg += `  Date: ${o.createdAt.toLocaleDateString('en-GB')}\n\n`;
    }

    await this.sendMessage(chatId, msg);
  }

  /**
   * /help command
   */
  async handleHelpCommand(chatId: string) {
    await this.sendMessage(
      chatId,
      `📖 <b>RideLedger Official Bot Help</b>\n\n` +
        `<b>Available Commands:</b>\n` +
        `• /verify – Verify phone number and receive 6-digit OTP\n` +
        `• /account – View linked driver profile and vehicle details\n` +
        `• /subscription – Check active subscription status and expiry\n` +
        `• /payment – View outstanding payment orders and upload receipts\n` +
        `• /status – Check manual payment approval status\n` +
        `• /support – Contact customer assistance\n\n` +
        `<b>How to Subscribe:</b>\n` +
        `1. In RideLedger app, select Monthly Pro or Annual VIP\n` +
        `2. Transfer payment via Telebirr or CBE Bank\n` +
        `3. Take a screenshot of the confirmation\n` +
        `4. Send the screenshot to this bot\n` +
        `5. Admin approves and your subscription activates automatically!`,
    );
  }

  /**
   * /support command
   */
  async handleSupportCommand(chatId: string) {
    await this.sendMessage(
      chatId,
      `📞 <b>RideLedger Customer Support</b>\n\n` +
        `If you need assistance with payment verification, vehicle setup, or account issues:\n\n` +
        `• <b>Phone:</b> +251 911 000 000\n` +
        `• <b>Email:</b> support@rideledger.et\n` +
        `• <b>Telegram Support:</b> @RideLedgerSupport\n` +
        `• <b>Working Hours:</b> Mon - Sat, 8:00 AM - 8:00 PM (EAT)`,
    );
  }

  /**
   * Notify user on payment approval
   */
  async notifyPaymentApproved(
    userId: string,
    orderReference: string,
    planName: string,
    newExpiryDate: Date,
  ) {
    const link = await this.prisma.telegramAccountLink.findUnique({
      where: { userId },
    });

    if (link) {
      const expiryStr = newExpiryDate.toLocaleDateString('en-GB', {
        timeZone: 'Africa/Addis_Ababa',
      });
      await this.sendMessage(
        link.telegramChatId,
        `🎉 <b>Payment Approved & Subscription Active!</b>\n\n` +
          `Your payment for order <code>${orderReference}</code> (${planName}) has been verified by our administrator.\n\n` +
          `✅ <b>Subscription Status:</b> ACTIVE\n` +
          `📅 <b>Valid Until:</b> ${expiryStr}\n\n` +
          `Open RideLedger to enjoy unlimited trip reconciliation and cloud sync. Thank you for your business!`,
      );
    }
  }

  /**
   * Notify user on payment rejection
   */
  async notifyPaymentRejected(
    userId: string,
    orderReference: string,
    rejectionReason: string,
  ) {
    const link = await this.prisma.telegramAccountLink.findUnique({
      where: { userId },
    });

    if (link) {
      await this.sendMessage(
        link.telegramChatId,
        `❌ <b>Payment Verification Notice</b>\n\n` +
          `Your payment receipt for order <code>${orderReference}</code> was not approved.\n\n` +
          `<b>Reason:</b> ${rejectionReason}\n\n` +
          `Please double-check your payment reference or use /payment to upload the correct receipt screenshot.`,
      );
    }
  }
}
