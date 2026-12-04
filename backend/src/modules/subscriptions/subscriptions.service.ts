import {
  BadRequestException,
  ConflictException,
  Injectable,
  Logger,
  NotFoundException,
} from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';
import { TelegramService } from '../telegram/telegram.service';
import {
  AdminApprovePaymentOrderDto,
  AdminRejectPaymentOrderDto,
  CreatePaymentOrderDto,
  SelectPlanDto,
  SubmitSubscriptionPaymentDto,
  VerifySubscriptionPaymentDto,
} from './dto/subscriptions.dto';
import * as path from 'path';
import * as fs from 'fs';

@Injectable()
export class SubscriptionsService {
  private readonly logger = new Logger(SubscriptionsService.name);

  constructor(
    private readonly prisma: PrismaService,
    private readonly telegramService: TelegramService,
  ) {}

  /**
   * List all active subscription plans
   */
  async getPlans() {
    const plans = await this.prisma.subscriptionPlan.findMany({
      where: { isActive: true },
      orderBy: { priceCents: 'asc' },
    });

    return plans.map((p) => ({
      ...p,
      priceFormatted: `ETB ${(p.priceCents / 100).toFixed(2)}`,
      featuresList: p.features ? JSON.parse(p.features) : [],
    }));
  }

  /**
   * Retrieve current driver's subscription status and entitlement
   */
  async getMySubscription(userId: string) {
    const sub = await this.prisma.userSubscription.findFirst({
      where: { userId },
      orderBy: { createdAt: 'desc' },
      include: {
        plan: true,
        payments: {
          orderBy: { createdAt: 'desc' },
          take: 5,
        },
      },
    });

    if (!sub) {
      return {
        status: 'NOT_SUBSCRIBED',
        isEntitled: false,
        daysRemaining: 0,
        plan: null,
        message: 'No active subscription found. Please select a plan.',
      };
    }

    const now = new Date();
    let currentStatus = sub.status;

    // Check expiration transitions
    if (sub.expiryDate < now) {
      const gracePeriodEnd = sub.gracePeriodEndDate || new Date(sub.expiryDate.getTime() + 3 * 24 * 60 * 60 * 1000);
      if (now < gracePeriodEnd && currentStatus === 'ACTIVE') {
        currentStatus = 'GRACE_PERIOD';
      } else if (currentStatus !== 'CANCELLED' && currentStatus !== 'SUSPENDED') {
        currentStatus = 'EXPIRED';
      }

      // Update in database if status changed
      if (currentStatus !== sub.status) {
        await this.prisma.userSubscription.update({
          where: { id: sub.id },
          data: { status: currentStatus },
        });
      }
    }

    const isEntitled =
      (currentStatus === 'ACTIVE' ||
        currentStatus === 'TRIAL' ||
        currentStatus === 'GRACE_PERIOD') &&
      (sub.expiryDate > now || currentStatus === 'GRACE_PERIOD');

    const daysRemaining = Math.max(
      0,
      Math.ceil((sub.expiryDate.getTime() - now.getTime()) / (1000 * 60 * 60 * 24)),
    );

    return {
      id: sub.id,
      status: currentStatus,
      isEntitled: !!isEntitled,
      startDate: sub.startDate,
      expiryDate: sub.expiryDate,
      daysRemaining,
      plan: {
        id: sub.plan.id,
        name: sub.plan.name,
        description: sub.plan.description,
        durationDays: sub.plan.durationDays,
        priceCents: sub.plan.priceCents,
        priceFormatted: `ETB ${(sub.plan.priceCents / 100).toFixed(2)}`,
        isTrial: sub.plan.isTrial,
        featuresList: sub.plan.features ? JSON.parse(sub.plan.features) : [],
      },
      recentPayments: sub.payments,
    };
  }

  /**
   * Driver selects a subscription plan
   */
  async selectPlan(userId: string, dto: SelectPlanDto, ipAddress?: string) {
    const plan = await this.prisma.subscriptionPlan.findUnique({
      where: { id: dto.planId },
    });

    if (!plan || !plan.isActive) {
      throw new NotFoundException('Subscription plan not found or inactive');
    }

    const now = new Date();

    if (plan.isTrial) {
      // Check if user already had a trial
      const existingTrial = await this.prisma.userSubscription.findFirst({
        where: {
          userId,
          plan: { isTrial: true },
        },
      });

      if (existingTrial) {
        throw new BadRequestException(
          'You have already utilized your free trial period. Please select a monthly or annual plan.',
        );
      }

      const expiry = new Date(now.getTime() + plan.durationDays * 24 * 60 * 60 * 1000);
      const sub = await this.prisma.userSubscription.create({
        data: {
          userId,
          planId: plan.id,
          status: 'TRIAL',
          startDate: now,
          expiryDate: expiry,
          trialStartDate: now,
          trialEndDate: expiry,
        },
        include: { plan: true },
      });

      await this.prisma.accountAuditLog.create({
        data: {
          userId,
          action: 'PLAN_SELECT',
          details: `Activated Free 7-Day Trial until ${expiry.toISOString()}`,
          ipAddress: ipAddress || '127.0.0.1',
        },
      });

      return {
        message: 'Trial successfully activated.',
        subscription: sub,
      };
    }

    // For paid plans, create pending subscription record awaiting payment
    const expiry = new Date(now.getTime() + plan.durationDays * 24 * 60 * 60 * 1000);
    const sub = await this.prisma.userSubscription.create({
      data: {
        userId,
        planId: plan.id,
        status: 'PAST_DUE', // Awaiting payment
        startDate: now,
        expiryDate: now, // Not active until payment verified
      },
      include: { plan: true },
    });

    await this.prisma.accountAuditLog.create({
      data: {
        userId,
        action: 'PLAN_SELECT',
        details: `Selected ${plan.name} (${plan.id}). Awaiting payment verification.`,
        ipAddress: ipAddress || '127.0.0.1',
      },
    });

    return {
      message: `Plan selected: ${plan.name}. Please submit payment to activate.`,
      subscription: sub,
      paymentInstructions: {
        provider: 'TELEBIRR',
        shortcodeOrPhone: '0911000000 / RideLedger Pay',
        amountDueCents: plan.priceCents,
        amountDueFormatted: `ETB ${(plan.priceCents / 100).toFixed(2)}`,
        referenceFormat: 'Use your transaction reference after paying with Telebirr',
      },
    };
  }

  /**
   * Driver submits Telebirr/CBE payment reference for verification
   */
  async submitPayment(
    userId: string,
    dto: SubmitSubscriptionPaymentDto,
    ipAddress?: string,
  ) {
    const plan = await this.prisma.subscriptionPlan.findUnique({
      where: { id: dto.planId },
    });

    if (!plan) throw new NotFoundException('Plan not found');

    const cleanRef = dto.providerReference.trim().toUpperCase();

    // Check anti-fraud / duplicate payment constraint
    const existingPayment = await this.prisma.subscriptionPayment.findUnique({
      where: {
        provider_providerReference: {
          provider: dto.provider.toUpperCase(),
          providerReference: cleanRef,
        },
      },
    });

    if (existingPayment) {
      throw new ConflictException(
        `This payment reference (${cleanRef}) has already been submitted or processed. Duplicate payments cannot be reused.`,
      );
    }

    // Find or create pending subscription
    let sub = await this.prisma.userSubscription.findFirst({
      where: {
        userId,
        planId: plan.id,
      },
      orderBy: { createdAt: 'desc' },
    });

    const now = new Date();
    if (!sub) {
      sub = await this.prisma.userSubscription.create({
        data: {
          userId,
          planId: plan.id,
          status: 'PAST_DUE',
          startDate: now,
          expiryDate: now,
        },
      });
    }

    // In dev mode or automated testing, auto-verify if amount matches;
    // In production, marks PENDING for telecom webhook / admin approval.
    const isDev = process.env.NODE_ENV !== 'production';
    const isApproved = isDev && dto.amountCents >= plan.priceCents;

    const payment = await this.prisma.$transaction(async (tx) => {
      const p = await tx.subscriptionPayment.create({
        data: {
          userId,
          subscriptionId: sub.id,
          amountCents: dto.amountCents,
          currency: 'ETB',
          provider: dto.provider.toUpperCase(),
          providerReference: cleanRef,
          paymentStatus: isApproved ? 'VERIFIED' : 'PENDING',
          paidAt: now,
          verifiedAt: isApproved ? now : null,
          verifiedBy: isApproved ? 'SYSTEM_DEV_AUTO' : null,
          notes: dto.notes,
        },
      });

      if (isApproved) {
        // Activate subscription
        const newExpiry = new Date(now.getTime() + plan.durationDays * 24 * 60 * 60 * 1000);
        await tx.userSubscription.update({
          where: { id: sub.id },
          data: {
            status: 'ACTIVE',
            startDate: now,
            expiryDate: newExpiry,
          },
        });
      }

      await tx.accountAuditLog.create({
        data: {
          userId,
          action: 'PAYMENT_SUBMIT',
          details: `Submitted payment ref ${cleanRef} for ${dto.amountCents / 100} ETB. Status: ${p.paymentStatus}.`,
          ipAddress: ipAddress || '127.0.0.1',
        },
      });

      return p;
    });

    return {
      success: true,
      paymentId: payment.id,
      status: payment.paymentStatus,
      isActivated: isApproved,
      message: isApproved
        ? 'Payment verified! Subscription is now ACTIVE.'
        : 'Payment reference submitted successfully. Our verification team will confirm your payment shortly.',
    };
  }

  /**
   * Admin or webhook payment verification workflow
   */
  async verifyPayment(
    adminUserId: string,
    dto: VerifySubscriptionPaymentDto,
    ipAddress?: string,
  ) {
    const payment = await this.prisma.subscriptionPayment.findUnique({
      where: { id: dto.paymentId },
      include: { subscription: { include: { plan: true } } },
    });

    if (!payment) throw new NotFoundException('Payment record not found');

    const now = new Date();

    if (dto.approve) {
      const plan = payment.subscription.plan;
      const newExpiry = new Date(now.getTime() + plan.durationDays * 24 * 60 * 60 * 1000);

      await this.prisma.$transaction(async (tx) => {
        await tx.subscriptionPayment.update({
          where: { id: payment.id },
          data: {
            paymentStatus: 'VERIFIED',
            verifiedAt: now,
            verifiedBy: adminUserId,
            notes: dto.verificationNotes || payment.notes,
          },
        });

        await tx.userSubscription.update({
          where: { id: payment.subscriptionId },
          data: {
            status: 'ACTIVE',
            startDate: now,
            expiryDate: newExpiry,
          },
        });

        await tx.accountAuditLog.create({
          data: {
            userId: payment.userId,
            action: 'SUBSCRIPTION_ACTIVATE',
            details: `Payment ${payment.providerReference} verified by ${adminUserId}. Active until ${newExpiry.toISOString()}.`,
            ipAddress: ipAddress || '127.0.0.1',
          },
        });
      });

      return {
        success: true,
        message: 'Payment approved and subscription activated successfully.',
      };
    } else {
      await this.prisma.subscriptionPayment.update({
        where: { id: payment.id },
        data: {
          paymentStatus: 'REJECTED',
          verifiedAt: now,
          verifiedBy: adminUserId,
          notes: dto.verificationNotes || 'Payment verification rejected.',
        },
      });

      return {
        success: false,
        message: 'Payment rejected.',
      };
    }
  }

  /**
   * Generates a unique human-readable order reference: RL-ORD-YYMM-XXXX
   */
  private generateOrderReference(): string {
    const d = new Date();
    const yy = d.getFullYear().toString().slice(-2);
    const mm = (d.getMonth() + 1).toString().padStart(2, '0');
    const randomHex = Math.floor(1000 + Math.random() * 9000).toString();
    return `RL-ORD-${yy}${mm}-${randomHex}`;
  }

  /**
   * Creates a formal PaymentOrder for Telebirr / CBE payment receipt submission
   */
  async createPaymentOrder(
    userId: string,
    dto: CreatePaymentOrderDto,
    ipAddress?: string,
  ) {
    const plan = await this.prisma.subscriptionPlan.findUnique({
      where: { id: dto.planId },
    });

    if (!plan || !plan.isActive) {
      throw new NotFoundException('Subscription plan not found or inactive');
    }

    if (plan.isTrial) {
      throw new BadRequestException(
        'Payment orders are not required for free trial. Use selectPlan to activate trial.',
      );
    }

    const orderReference = this.generateOrderReference();
    const expiresAt = new Date(Date.now() + 48 * 60 * 60 * 1000); // 48 hours validity

    const order = await this.prisma.paymentOrder.create({
      data: {
        orderReference,
        userId,
        planId: plan.id,
        amountCents: plan.priceCents,
        currency: plan.currency,
        paymentMethod: dto.paymentMethod || 'TELEBIRR',
        status: 'AWAITING_PAYMENT',
        customerNotes: dto.customerNotes || null,
        expiresAt,
      },
      include: { plan: true },
    });

    await this.prisma.accountAuditLog.create({
      data: {
        userId,
        action: 'PAYMENT_ORDER_CREATED',
        details: `Payment order ${orderReference} created for ${plan.name} (${plan.priceCents / 100} ETB). Method: ${order.paymentMethod}.`,
        ipAddress: ipAddress || '127.0.0.1',
      },
    });

    const botUsername = this.telegramService.getBotUsername();

    return {
      success: true,
      orderId: order.id,
      orderReference: order.orderReference,
      planName: plan.name,
      durationDays: plan.durationDays,
      amountCents: order.amountCents,
      amountFormatted: `ETB ${(order.amountCents / 100).toFixed(2)}`,
      paymentMethod: order.paymentMethod,
      status: order.status,
      expiresAt: order.expiresAt,
      officialPaymentInstructions: {
        telebirrMerchantNumber: '0911000000 / RideLedger Pay',
        cbeAccountNumber: '1000012345678 (RideLedger Financial Systems)',
        referenceNote: `Include ${order.orderReference} in remark`,
        telegramBotLink: `https://t.me/${botUsername}`,
        telegramSubmissionInstructions: `Open @${botUsername} on Telegram and send your payment confirmation screenshot.`,
      },
    };
  }

  /**
   * Retrieves active payment orders for authenticated driver
   */
  async getMyPaymentOrders(userId: string) {
    const orders = await this.prisma.paymentOrder.findMany({
      where: { userId },
      include: {
        plan: true,
        evidences: {
          orderBy: { createdAt: 'desc' },
          take: 1,
        },
      },
      orderBy: { createdAt: 'desc' },
      take: 10,
    });

    return orders.map((o) => ({
      id: o.id,
      orderReference: o.orderReference,
      planId: o.planId,
      planName: o.plan.name,
      amountCents: o.amountCents,
      amountFormatted: `ETB ${(o.amountCents / 100).toFixed(2)}`,
      paymentMethod: o.paymentMethod,
      status: o.status,
      customerNotes: o.customerNotes,
      adminNotes: o.adminNotes,
      rejectionReason: o.rejectionReason,
      hasEvidence: o.evidences.length > 0,
      createdAt: o.createdAt,
      expiresAt: o.expiresAt,
    }));
  }

  /**
   * Get single order by reference (for status polling in Android app)
   */
  async getPaymentOrderByReference(userId: string, orderReference: string) {
    const order = await this.prisma.paymentOrder.findFirst({
      where: {
        userId,
        orderReference: orderReference.trim().toUpperCase(),
      },
      include: { plan: true, evidences: true },
    });

    if (!order) {
      throw new NotFoundException(`Order ${orderReference} not found`);
    }

    return {
      id: order.id,
      orderReference: order.orderReference,
      planName: order.plan.name,
      amountCents: order.amountCents,
      amountFormatted: `ETB ${(order.amountCents / 100).toFixed(2)}`,
      paymentMethod: order.paymentMethod,
      status: order.status,
      rejectionReason: order.rejectionReason,
      reviewedAt: order.reviewedAt,
      hasEvidence: order.evidences.length > 0,
      createdAt: order.createdAt,
    };
  }

  /**
   * Admin lists payment orders (with optional status filter)
   */
  async adminListOrders(status?: string) {
    const where: any = {};
    if (status) {
      where.status = status;
    }

    const orders = await this.prisma.paymentOrder.findMany({
      where,
      include: {
        user: { select: { id: true, fullName: true, phoneNumber: true } },
        plan: true,
        evidences: { orderBy: { createdAt: 'desc' } },
      },
      orderBy: { createdAt: 'desc' },
    });

    return orders.map((o) => ({
      id: o.id,
      orderReference: o.orderReference,
      customer: {
        userId: o.user.id,
        fullName: o.user.fullName,
        phoneNumber: o.user.phoneNumber,
      },
      plan: {
        id: o.plan.id,
        name: o.plan.name,
        durationDays: o.plan.durationDays,
      },
      amountCents: o.amountCents,
      amountFormatted: `ETB ${(o.amountCents / 100).toFixed(2)}`,
      paymentMethod: o.paymentMethod,
      status: o.status,
      customerNotes: o.customerNotes,
      adminNotes: o.adminNotes,
      rejectionReason: o.rejectionReason,
      providerReference: o.providerReference,
      reviewedBy: o.reviewedBy,
      reviewedAt: o.reviewedAt,
      evidences: o.evidences.map((e) => ({
        id: e.id,
        fileSizeBytes: e.fileSizeBytes,
        fileMimeType: e.fileMimeType,
        uploadedAt: e.uploadedAt,
      })),
      createdAt: o.createdAt,
    }));
  }

  /**
   * Admin approves payment order with atomic subscription extension & idempotency
   */
  async adminApproveOrder(
    adminUserId: string,
    orderId: string,
    dto: AdminApprovePaymentOrderDto,
    ipAddress?: string,
  ) {
    const order = await this.prisma.paymentOrder.findUnique({
      where: { id: orderId },
      include: { plan: true, user: true },
    });

    if (!order) {
      throw new NotFoundException('Payment order not found');
    }

    // Idempotency check: if already verified, reject duplicate approval
    if (order.status === 'VERIFIED') {
      throw new ConflictException(
        `Order ${order.orderReference} has already been verified and processed.`,
      );
    }

    if (order.status === 'CANCELLED' || order.status === 'EXPIRED') {
      throw new BadRequestException(
        `Cannot approve order in status ${order.status}.`,
      );
    }

    const cleanRef = dto.transactionReference.trim().toUpperCase();

    // Check anti-fraud duplicate transaction reference across entire system
    const existingRef = await this.prisma.subscriptionPayment.findFirst({
      where: { providerReference: cleanRef },
    });

    if (existingRef) {
      throw new ConflictException(
        `Transaction reference ${cleanRef} was already used on another verified payment. Duplicates are not permitted.`,
      );
    }

    const now = new Date();
    const plan = order.plan;

    // Execute atomic transaction
    const result = await this.prisma.$transaction(async (tx) => {
      // 1. Mark order verified
      const updatedOrder = await tx.paymentOrder.update({
        where: { id: order.id },
        data: {
          status: 'VERIFIED',
          providerReference: cleanRef,
          reviewedBy: adminUserId,
          reviewedAt: now,
          adminNotes: dto.adminNotes || 'Approved by finance administrator',
        },
      });

      // 2. Find user's current subscription
      const currentSub = await tx.userSubscription.findFirst({
        where: { userId: order.userId },
        orderBy: { createdAt: 'desc' },
      });

      let subId: string;
      let newExpiryDate: Date;

      if (currentSub && currentSub.expiryDate > now && currentSub.status === 'ACTIVE') {
        // EXTEND remaining duration
        newExpiryDate = new Date(
          currentSub.expiryDate.getTime() + plan.durationDays * 24 * 60 * 60 * 1000,
        );
        const extendedSub = await tx.userSubscription.update({
          where: { id: currentSub.id },
          data: {
            planId: plan.id,
            status: 'ACTIVE',
            expiryDate: newExpiryDate,
          },
        });
        subId = extendedSub.id;
      } else {
        // Fresh or renewed subscription starting now
        newExpiryDate = new Date(now.getTime() + plan.durationDays * 24 * 60 * 60 * 1000);
        if (currentSub) {
          const updatedSub = await tx.userSubscription.update({
            where: { id: currentSub.id },
            data: {
              planId: plan.id,
              status: 'ACTIVE',
              startDate: now,
              expiryDate: newExpiryDate,
            },
          });
          subId = updatedSub.id;
        } else {
          const newSub = await tx.userSubscription.create({
            data: {
              userId: order.userId,
              planId: plan.id,
              status: 'ACTIVE',
              startDate: now,
              expiryDate: newExpiryDate,
            },
          });
          subId = newSub.id;
        }
      }

      // 3. Create verified SubscriptionPayment record
      await tx.subscriptionPayment.create({
        data: {
          userId: order.userId,
          subscriptionId: subId,
          amountCents: dto.verifiedAmountCents || order.amountCents,
          currency: order.currency,
          provider: order.paymentMethod,
          providerReference: cleanRef,
          paymentStatus: 'VERIFIED',
          paidAt: now,
          verifiedAt: now,
          verifiedBy: adminUserId,
          notes: dto.adminNotes || `Verified order ${order.orderReference}`,
        },
      });

      // 4. Audit Log
      await tx.accountAuditLog.create({
        data: {
          userId: order.userId,
          action: 'SUBSCRIPTION_ACTIVATE',
          details: `Order ${order.orderReference} approved by admin ${adminUserId}. Ref: ${cleanRef}. Active until ${newExpiryDate.toISOString()}.`,
          ipAddress: ipAddress || '127.0.0.1',
        },
      });

      return { updatedOrder, newExpiryDate };
    });

    // Notify user on Telegram
    await this.telegramService.notifyPaymentApproved(
      order.userId,
      order.orderReference,
      plan.name,
      result.newExpiryDate,
    );

    return {
      success: true,
      message: `Payment order ${order.orderReference} approved. Subscription is ACTIVE until ${result.newExpiryDate.toISOString()}.`,
      orderReference: order.orderReference,
      expiryDate: result.newExpiryDate,
    };
  }

  /**
   * Admin rejects payment order with clear explanation
   */
  async adminRejectOrder(
    adminUserId: string,
    orderId: string,
    dto: AdminRejectPaymentOrderDto,
    ipAddress?: string,
  ) {
    const order = await this.prisma.paymentOrder.findUnique({
      where: { id: orderId },
      include: { user: true },
    });

    if (!order) {
      throw new NotFoundException('Payment order not found');
    }

    if (order.status === 'VERIFIED') {
      throw new ConflictException('Cannot reject an already verified order.');
    }

    const now = new Date();

    await this.prisma.paymentOrder.update({
      where: { id: order.id },
      data: {
        status: 'REJECTED',
        rejectionReason: dto.rejectionReason,
        adminNotes: dto.adminNotes || null,
        reviewedBy: adminUserId,
        reviewedAt: now,
      },
    });

    await this.prisma.accountAuditLog.create({
      data: {
        userId: order.userId,
        action: 'PAYMENT_REJECTED',
        details: `Order ${order.orderReference} rejected by ${adminUserId}. Reason: ${dto.rejectionReason}`,
        ipAddress: ipAddress || '127.0.0.1',
      },
    });

    // Notify user on Telegram
    await this.telegramService.notifyPaymentRejected(
      order.userId,
      order.orderReference,
      dto.rejectionReason,
    );

    return {
      success: true,
      message: `Payment order ${order.orderReference} rejected.`,
      orderReference: order.orderReference,
      rejectionReason: dto.rejectionReason,
    };
  }

  /**
   * Retrieves file path for stored evidence screenshot
   */
  async getEvidenceFilePath(orderId: string, evidenceId: string): Promise<string> {
    const evidence = await this.prisma.paymentEvidence.findFirst({
      where: { id: evidenceId, paymentOrderId: orderId },
    });

    if (!evidence) {
      throw new NotFoundException('Evidence not found');
    }

    const fullPath = path.isAbsolute(evidence.storagePath)
      ? evidence.storagePath
      : path.join(process.cwd(), evidence.storagePath);

    if (!fs.existsSync(fullPath)) {
      throw new NotFoundException('Evidence file does not exist on disk');
    }

    return fullPath;
  }

  /**
   * Platform Owner Overview: SaaS subscriptions, SaaS revenue, and Android app adoption metrics
   */
  async adminGetOverview() {
    const now = new Date();
    const fiveDaysFromNow = new Date(now.getTime() + 5 * 24 * 60 * 60 * 1000);

    const allDrivers = await this.prisma.user.findMany({
      where: { role: { not: 'ADMIN' } },
      orderBy: { createdAt: 'desc' },
      include: {
        telegramLink: { select: { telegramUsername: true, firstName: true, isVerified: true } },
        subscriptions: {
          orderBy: { createdAt: 'desc' },
          take: 1,
          include: { plan: { select: { name: true, isTrial: true } } },
        },
      },
    });

    const totalDrivers = allDrivers.length;
    const telegramLinkedCount = allDrivers.filter((d) => d.telegramLink?.isVerified).length;

    const pendingOrdersCount = await this.prisma.paymentOrder.count({
      where: { status: 'PENDING_EVIDENCE' },
    });
    const underReviewOrdersCount = await this.prisma.paymentOrder.count({
      where: { status: 'UNDER_REVIEW' },
    });
    const verifiedPaymentsAgg = await this.prisma.subscriptionPayment.aggregate({
      where: { paymentStatus: 'VERIFIED' },
      _sum: { amountCents: true },
      _count: { id: true },
    });
    const totalTrips = await this.prisma.trip.count();
    const totalRoutes = await this.prisma.routePreset.count();
    const totalTransactions = await this.prisma.transaction.count();
    const totalCashCollections = await this.prisma.cashCollection.count();

    let trialCount = 0;
    let activeCount = 0;
    let graceCount = 0;
    let expiredCount = 0;
    const expiringSoon: any[] = [];

    for (const d of allDrivers) {
      const sub = d.subscriptions?.[0];
      if (!sub) {
        expiredCount++;
        continue;
      }

      const isExpired = sub.expiryDate <= now;
      let effectiveStatus = sub.status;
      if (isExpired) {
        const graceEnd = new Date(sub.expiryDate.getTime() + 3 * 24 * 60 * 60 * 1000);
        effectiveStatus = sub.status === 'ACTIVE' && now < graceEnd ? 'GRACE_PERIOD' : 'EXPIRED';
      }

      if (effectiveStatus === 'TRIAL') trialCount++;
      else if (effectiveStatus === 'ACTIVE') activeCount++;
      else if (effectiveStatus === 'GRACE_PERIOD') graceCount++;
      else expiredCount++;

      if (sub.expiryDate > now && sub.expiryDate <= fiveDaysFromNow) {
        const daysRemaining = Math.max(
          0,
          Math.ceil((sub.expiryDate.getTime() - now.getTime()) / (1000 * 60 * 60 * 24)),
        );
        expiringSoon.push({
          id: d.id,
          fullName: d.fullName,
          phoneNumber: d.phoneNumber,
          planName: sub.plan?.name || 'Plan',
          status: effectiveStatus,
          expiryDate: sub.expiryDate,
          daysRemaining,
        });
      }
    }

    const totalRevenueCents = verifiedPaymentsAgg._sum.amountCents || 0;

    return {
      drivers: {
        total: totalDrivers,
        telegramLinked: telegramLinkedCount,
      },
      subscriptions: {
        trial: trialCount,
        active: activeCount,
        gracePeriod: graceCount,
        expired: expiredCount,
        pendingUploadOrders: pendingOrdersCount,
        underReviewOrders: underReviewOrdersCount,
        verifiedPaymentsCount: verifiedPaymentsAgg._count.id || 0,
        totalRevenueCents,
        totalRevenueFormatted: `ETB ${(totalRevenueCents / 100).toFixed(2)}`,
      },
      appUsage: {
        totalTrips,
        totalRoutes,
        totalTransactions,
        totalCashCollections,
      },
      expiringSoon: expiringSoon.slice(0, 10),
      recentDrivers: allDrivers.slice(0, 8).map((d) => {
        const sub = d.subscriptions?.[0];
        return {
          id: d.id,
          fullName: d.fullName,
          phoneNumber: d.phoneNumber,
          driverType: d.driverType,
          telegramLinked: !!d.telegramLink?.isVerified,
        telegramUsername: d.telegramLink?.isVerified ? d.telegramLink.telegramUsername : null,
        telegramDisplay: d.telegramLink?.isVerified
          ? d.telegramLink.telegramUsername
            ? `@${d.telegramLink.telegramUsername}`
            : d.telegramLink.firstName || 'Linked'
          : null,
          planName: sub?.plan?.name || 'None',
          subscriptionStatus: sub?.status || 'NONE',
          createdAt: d.createdAt,
        };
      }),
    };
  }

  /**
   * Platform Owner: List all registered drivers with Telegram link, subscription status, and Android usage counts
   */
  async adminListDrivers() {
    const now = new Date();
    const drivers = await this.prisma.user.findMany({
      where: { role: { not: 'ADMIN' } },
      orderBy: { createdAt: 'desc' },
      include: {
        vehicles: {
          take: 1,
          select: {
            make: true,
            model: true,
            registrationNumber: true,
          },
        },
        telegramLink: {
          select: {
            telegramUsername: true,
            firstName: true,
            isVerified: true,
          },
        },
        subscriptions: {
          orderBy: { createdAt: 'desc' },
          take: 1,
          include: {
            plan: { select: { id: true, name: true, isTrial: true } },
          },
        },
        _count: {
          select: {
            trips: true,
            routePresets: true,
            transactions: true,
          },
        },
      },
    });

    return drivers.map((d) => {
      const sub = d.subscriptions?.[0];
      let effectiveStatus = sub ? sub.status : 'NOT_SUBSCRIBED';
      let daysRemaining = 0;
      if (sub) {
        daysRemaining = Math.max(
          0,
          Math.ceil((sub.expiryDate.getTime() - now.getTime()) / (1000 * 60 * 60 * 24)),
        );
        if (sub.expiryDate <= now) {
          const graceEnd = new Date(sub.expiryDate.getTime() + 3 * 24 * 60 * 60 * 1000);
          effectiveStatus =
            sub.status === 'ACTIVE' && now < graceEnd ? 'GRACE_PERIOD' : 'EXPIRED';
        }
      }

      const v = d.vehicles?.[0];
      return {
        id: d.id,
        fullName: d.fullName,
        phoneNumber: d.phoneNumber,
        driverType: d.driverType,
        accountStatus: d.accountStatus,
        phoneVerified: d.phoneVerified,
        vehicleModel: v ? `${v.make} ${v.model}`.trim() : null,
        plateNumber: v?.registrationNumber || null,
        telegramLinked: !!d.telegramLink?.isVerified,
        telegramUsername: d.telegramLink?.isVerified ? d.telegramLink.telegramUsername : null,
        telegramDisplay: d.telegramLink?.isVerified
          ? d.telegramLink.telegramUsername
            ? `@${d.telegramLink.telegramUsername}`
            : d.telegramLink.firstName || 'Linked'
          : null,
        subscription: sub
          ? {
              planName: sub.plan?.name || sub.planId,
              status: effectiveStatus,
              expiryDate: sub.expiryDate,
              daysRemaining,
            }
          : null,
        usage: {
          tripsCount: d._count.trips,
          routesCount: d._count.routePresets,
          telebirrSmsCount: d._count.transactions,
        },
        createdAt: d.createdAt,
      };
    });
  }
}
