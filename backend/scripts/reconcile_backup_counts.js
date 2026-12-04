const fs = require('fs');
const path = require('path');
const { PrismaClient } = require('@prisma/client');

async function reconcile() {
  const prisma = new PrismaClient();
  const backupFile = path.join(__dirname, '..', 'backups', 'rideledger_prod_backup_2026-11-24T08-51-53-847Z.json');
  const backupData = JSON.parse(fs.readFileSync(backupFile, 'utf8'));

  console.log('=== PRODUCTION DATABASE VS 08:51 BACKUP RECONCILIATION ===\n');
  console.log(`Backup File: ${path.basename(backupFile)}`);
  console.log(`Backup Exported Timestamp: ${backupData.exportedAt || '2026-11-24T08:51:53.847Z'}\n`);

  // 1. Query live database counts for all models in backup
  const liveUsers = await prisma.user.findMany();
  const liveTrips = await prisma.trip.findMany();
  const liveTransactions = await prisma.transaction.findMany();
  const liveAllocations = await prisma.paymentAllocation.findMany();
  const liveCash = await prisma.cashCollection.findMany();
  const liveExpenses = await prisma.expense.findMany();
  const liveDriverProfiles = await prisma.driverProfile.findMany();
  const liveFleets = await prisma.fleet.findMany();
  const liveFleetMembers = await prisma.fleetMember.findMany();
  const liveVehicles = await prisma.vehicle.findMany();
  const liveSubs = await prisma.userSubscription.findMany();
  const liveSubPayments = await prisma.subscriptionPayment.findMany();
  const liveOrders = await prisma.paymentOrder.findMany();
  const liveEvidences = await prisma.paymentEvidence.findMany();
  const livePlans = await prisma.subscriptionPlan.findMany();

  const reconciliationTable = [
    { table: 'users', live: liveUsers.length, backup: backupData.data.users.length },
    { table: 'driver_profiles', live: liveDriverProfiles.length, backup: backupData.data.driverProfiles.length },
    { table: 'fleets', live: liveFleets.length, backup: backupData.data.fleets.length },
    { table: 'fleet_members', live: liveFleetMembers.length, backup: backupData.data.fleetMembers.length },
    { table: 'vehicles', live: liveVehicles.length, backup: backupData.data.vehicles.length },
    { table: 'trips', live: liveTrips.length, backup: backupData.data.trips.length },
    { table: 'transactions', live: liveTransactions.length, backup: backupData.data.transactions.length },
    { table: 'payment_allocations', live: liveAllocations.length, backup: backupData.data.paymentAllocations.length },
    { table: 'cash_collections', live: liveCash.length, backup: (backupData.data.cashCollections || []).length },
    { table: 'expenses', live: liveExpenses.length, backup: backupData.data.expenses.length },
    { table: 'subscription_plans', live: livePlans.length, backup: backupData.data.subscriptionPlans.length },
    { table: 'user_subscriptions', live: liveSubs.length, backup: backupData.data.userSubscriptions.length },
    { table: 'subscription_payments', live: liveSubPayments.length, backup: backupData.data.subscriptionPayments.length },
    { table: 'payment_orders', live: liveOrders.length, backup: backupData.data.paymentOrders.length },
    { table: 'payment_evidences', live: liveEvidences.length, backup: backupData.data.paymentEvidences.length },
  ];

  reconciliationTable.forEach(row => {
    row.diff = row.live - row.backup;
  });

  console.table(reconciliationTable);

  // Analyze the missing users in the backup
  const backupUserIds = new Set(backupData.data.users.map(u => u.id));
  const missingUsers = liveUsers.filter(u => !backupUserIds.has(u.id));

  console.log(`\n--- USERS IN LIVE DB BUT NOT IN 08:51 BACKUP (${missingUsers.length} total) ---`);
  missingUsers.forEach(u => {
    console.log(`- ID: ${u.id} | Name: ${u.fullName} | Phone: ${u.phoneNumber} | CreatedAt: ${u.createdAt.toISOString()}`);
  });

  // Analyze the missing transactions in the backup
  const backupTxIds = new Set(backupData.data.transactions.map(t => t.id));
  const missingTxs = liveTransactions.filter(t => !backupTxIds.has(t.id));

  console.log(`\n--- TRANSACTIONS IN LIVE DB BUT NOT IN 08:51 BACKUP (${missingTxs.length} total) ---`);
  missingTxs.forEach(t => {
    console.log(`- ID: ${t.id} | Amount: ${t.amountCents}c | Driver: ${t.driverId} | CreatedAt: ${t.createdAt ? t.createdAt.toISOString() : 'N/A'}`);
  });

  // Analyze missing trips in the backup
  const backupTripIds = new Set(backupData.data.trips.map(t => t.id));
  const missingTrips = liveTrips.filter(t => !backupTripIds.has(t.id));
  console.log(`\n--- TRIPS IN LIVE DB BUT NOT IN 08:51 BACKUP (${missingTrips.length} total) ---`);
  missingTrips.forEach(t => {
    console.log(`- ID: ${t.id} | Route: ${t.routeName} | Driver: ${t.driverId} | CreatedAt: ${t.createdAt ? t.createdAt.toISOString() : 'N/A'}`);
  });

  // Check cash_collections in backup script
  console.log('\n--- CASH COLLECTIONS TABLE CHECK ---');
  console.log(`Live Cash Collections: ${liveCash.length}`);
  console.log(`Backup Cash Collections included: ${backupData.data.cashCollections ? backupData.data.cashCollections.length : 'KEY MISSING IN BACKUP SCRIPT'}`);

  await prisma.$disconnect();
}

reconcile().catch(err => {
  console.error(err);
  process.exit(1);
});
