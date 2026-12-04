const { Client } = require('pg');
require('dotenv').config({ path: 'backend/.env' });

const TEST_DRIVER_IDS = [
  'c715d1e5-acdf-408a-8815-6e124bbd9c50',
  '52e1202d-9862-40c1-a1f4-8653b6c2a65d',
  'f3722a0e-d0a5-4d05-978a-59e02f12aeb9',
  '60a3c907-33b4-4db6-8085-7af39352c2a4',
  '1f6b88f2-84c9-4b96-bd23-4a0b6b7fe8aa',
  'e407a3f5-b95e-4a8b-9f78-80a4a0b6e94f',
  'bac8fcc3-10c3-4d47-888f-caa32ba1a9e7',
  'b968c696-6753-4790-9b2f-f75ebf6ef2a9',
  '63c32b6b-cbb7-4950-8589-e3fbca2effa4'
];

async function main() {
  const client = new Client({
    connectionString: process.env.DIRECT_URL.replace('?sslmode=require', ''),
    ssl: { rejectUnauthorized: false }
  });
  await client.connect();

  console.log('=== COMPREHENSIVE INVENTORY OF DEPENDENT TEST RECORDS ===');

  const idList = TEST_DRIVER_IDS.map(id => `'${id}'`).join(',');

  // 1. Users
  const users = await client.query(`SELECT id, "phoneNumber", "fullName", "createdAt" FROM users WHERE id IN (${idList});`);
  console.log(`Users: ${users.rows.length}`);

  // 2. Driver Profiles
  const profiles = await client.query(`SELECT id, "userId" FROM driver_profiles WHERE "userId" IN (${idList});`);
  console.log(`Driver Profiles: ${profiles.rows.length}`);

  // 3. Trips
  const trips = await client.query(`SELECT id, "driverId", "routeName", "cashCents", "telebirrCollectionCents" FROM trips WHERE "driverId" IN (${idList});`);
  console.log(`Trips: ${trips.rows.length}`);
  const tripIds = trips.rows.map(t => `'${t.id}'`);

  // 4. Transactions
  const txs = await client.query(`SELECT id, "driverId", "providerTransactionRef", "amountCents" FROM transactions WHERE "driverId" IN (${idList});`);
  console.log(`Transactions: ${txs.rows.length}`);
  const txIds = txs.rows.map(tx => `'${tx.id}'`);

  // 5. Cash Collections
  const cash = await client.query(`SELECT id, "driverId", "tripId", "amountCents" FROM cash_collections WHERE "driverId" IN (${idList});`);
  console.log(`Cash Collections: ${cash.rows.length}`);

  // 6. Payment Allocations
  let allocs = { rows: [] };
  if (tripIds.length > 0 || txIds.length > 0) {
    const conditions = [];
    if (tripIds.length > 0) conditions.push(`"tripId" IN (${tripIds.join(',')})`);
    if (txIds.length > 0) conditions.push(`"transactionId" IN (${txIds.join(',')})`);
    allocs = await client.query(`SELECT id, "tripId", "transactionId", "allocatedCents" FROM payment_allocations WHERE ${conditions.join(' OR ')};`);
  }
  console.log(`Payment Allocations: ${allocs.rows.length}`);

  // 7. Subscriptions
  const subs = await client.query(`SELECT id, "userId", status FROM user_subscriptions WHERE "userId" IN (${idList});`);
  console.log(`User Subscriptions: ${subs.rows.length}`);

  // 8. Subscription Payments
  const subPayments = await client.query(`SELECT id, "userId", "amountCents" FROM subscription_payments WHERE "userId" IN (${idList});`);
  console.log(`Subscription Payments: ${subPayments.rows.length}`);

  // 9. Payment Orders
  const orders = await client.query(`SELECT id, "userId", "amountCents" FROM payment_orders WHERE "userId" IN (${idList});`);
  console.log(`Payment Orders: ${orders.rows.length}`);

  // 10. OTP Verifications
  const otps = await client.query(`SELECT id, "phoneNumber", "isVerified" FROM otp_verifications WHERE "phoneNumber" IN (SELECT "phoneNumber" FROM users WHERE id IN (${idList}));`);
  console.log(`OTP Verifications: ${otps.rows.length}`);

  // 11. Telegram Linking Tokens
  const tgTokens = await client.query(`SELECT id, "userId", token FROM telegram_linking_tokens WHERE "userId" IN (${idList});`);
  console.log(`Telegram Linking Tokens: ${tgTokens.rows.length}`);

  // 12. Telegram Account Links
  const tgLinks = await client.query(`SELECT id, "userId", "telegramUserId" FROM telegram_account_links WHERE "userId" IN (${idList});`);
  console.log(`Telegram Account Links: ${tgLinks.rows.length}`);

  // 13. Audit Logs
  const auditLogs = await client.query(`SELECT id, "entityName", "entityId", "action" FROM audit_logs WHERE "performedById" IN (${idList});`);
  console.log(`Audit Logs: ${auditLogs.rows.length}`);

  // 14. Account Audit Logs
  const accAudit = await client.query(`SELECT id, "userId", "action" FROM account_audit_logs WHERE "userId" IN (${idList});`);
  console.log(`Account Audit Logs: ${accAudit.rows.length}`);

  // 15. Expenses
  const exp = await client.query(`SELECT id, "driverId", "amountCents" FROM expenses WHERE "driverId" IN (${idList});`);
  console.log(`Expenses: ${exp.rows.length}`);

  // 16. Device Sessions
  const sessions = await client.query(`SELECT id, "userId" FROM device_sessions WHERE "userId" IN (${idList});`);
  console.log(`Device Sessions: ${sessions.rows.length}`);

  // 17. PIN Reset Tokens
  const pinTokens = await client.query(`SELECT id, "userId" FROM pin_reset_tokens WHERE "userId" IN (${idList});`);
  console.log(`PIN Reset Tokens: ${pinTokens.rows.length}`);

  // 18. Route Presets
  const routes = await client.query(`SELECT id, "driverId", name FROM route_presets WHERE "driverId" IN (${idList});`);
  console.log(`Route Presets: ${routes.rows.length}`);

  // 19. Vehicles
  const vehicles = await client.query(`SELECT id, "ownerId", "registrationNumber" FROM vehicles WHERE "ownerId" IN (${idList});`);
  console.log(`Vehicles: ${vehicles.rows.length}`);

  console.log('\n--- DETAIL DUMP ---');
  console.log('Trips:', trips.rows);
  console.log('Transactions:', txs.rows);
  console.log('Cash:', cash.rows);
  console.log('Allocations:', allocs.rows);

  await client.end();
}

main().catch(err => {
  console.error(err);
  process.exit(1);
});
