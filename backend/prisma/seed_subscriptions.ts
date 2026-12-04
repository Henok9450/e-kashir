import { PrismaClient } from '@prisma/client';

const prisma = new PrismaClient();

async function main() {
  console.log('🌱 Upserting Subscription Plans and normalizing users in Supabase...');

  // 1. Subscription Plans
  const plans = [
    {
      id: 'free-trial',
      name: 'Free 7-Day Trial',
      description: 'Full access to RideLedger reconciliation, automated Telebirr detection, and cloud sync.',
      durationDays: 7,
      priceCents: 0,
      currency: 'ETB',
      features: JSON.stringify([
        'Full Offline Financial Ledger',
        'Automatic SMS Telebirr Detection',
        'Real-time Trip Reconciliation',
        'Daily & Weekly Financial Reports',
        'Supabase Cloud Backup & Sync',
      ]),
      isActive: true,
      isTrial: true,
    },
    {
      id: 'monthly-pro',
      name: 'Driver Monthly Pro',
      description: 'Standard plan for individual taxi and minibus drivers. Billed monthly.',
      durationDays: 30,
      priceCents: 29900, // 299.00 ETB
      currency: 'ETB',
      features: JSON.stringify([
        'Unlimited Trips & Telebirr Transactions',
        'Automatic Telebirr & CBE Birr Ingestion',
        'Cloud Database Persistence & Sync',
        'Reversal Protection & Anti-Fraud',
        'Daily, Weekly & Monthly PDF/CSV Reports',
        'Multi-Device Account Recovery',
      ]),
      isActive: true,
      isTrial: false,
    },
    {
      id: 'annual-vip',
      name: 'Driver Annual VIP',
      description: 'Best value! 12 months of unlimited RideLedger access with 2 months free.',
      durationDays: 365,
      priceCents: 299900, // 2,999.00 ETB
      currency: 'ETB',
      features: JSON.stringify([
        'Everything in Monthly Pro',
        'Save over 15% annually (2 months free)',
        'Priority SMS Reconciliation Support',
        'Fleet & Multi-Vehicle Sharing Mode',
        'Advanced Tax & Expense Categorization',
        'VIP Driver Badge on Reports',
      ]),
      isActive: true,
      isTrial: false,
    },
  ];

  for (const plan of plans) {
    await prisma.subscriptionPlan.upsert({
      where: { id: plan.id },
      update: {
        name: plan.name,
        description: plan.description,
        durationDays: plan.durationDays,
        priceCents: plan.priceCents,
        currency: plan.currency,
        features: plan.features,
        isActive: plan.isActive,
        isTrial: plan.isTrial,
      },
      create: plan,
    });
    console.log(` Plan upserted: ${plan.name} (${plan.id})`);
  }

  // 2. Normalize existing users
  const users = await prisma.user.findMany();
  for (const user of users) {
    let normalized = user.phoneNumber.trim().replace(/[\s\-\(\)]/g, '');
    if (normalized.startsWith('09') || normalized.startsWith('07')) {
      normalized = '+251' + normalized.substring(1);
    } else if (normalized.startsWith('251')) {
      normalized = '+' + normalized;
    } else if (!normalized.startsWith('+251')) {
      normalized = '+251' + normalized;
    }

    await prisma.user.update({
      where: { id: user.id },
      data: {
        phoneNumberNormalized: normalized,
        phoneVerified: true,
        phoneVerifiedAt: new Date(),
        accountStatus: 'ACTIVE',
      },
    });

    // Check if user has an active subscription; if not, assign trial or pro
    const existingSub = await prisma.userSubscription.findFirst({
      where: { userId: user.id },
    });

    if (!existingSub) {
      const now = new Date();
      const expiry = new Date(now.getTime() + 30 * 24 * 60 * 60 * 1000); // 30 days
      await prisma.userSubscription.create({
        data: {
          userId: user.id,
          planId: 'monthly-pro',
          status: 'ACTIVE',
          startDate: now,
          expiryDate: expiry,
          autoRenew: false,
        },
      });
      console.log(` Active subscription assigned to user: ${user.fullName} (${normalized})`);
    }
  }

  console.log('✅ Subscription plans and user normalization completed!');
}

main()
  .catch((e) => {
    console.error(e);
    process.exit(1);
  })
  .finally(async () => {
    await prisma.$disconnect();
  });
