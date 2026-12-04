const { Client } = require('pg');
require('dotenv').config({ path: 'backend/.env' });

async function auditTestRecords() {
  const parsedUrl = new URL(process.env.DIRECT_URL);
  parsedUrl.searchParams.delete('sslmode');
  const client = new Client({
    connectionString: parsedUrl.toString(),
    ssl: { rejectUnauthorized: false },
  });
  await client.connect();

  console.log('=== LIVE SUPABASE DATA INVENTORY & TEST DATA TRACE ===\n');

  // Total Users
  const allUsers = await client.query(`
    SELECT id, "phoneNumber", "fullName", role, "createdAt"
    FROM users
    ORDER BY "createdAt" ASC;
  `);
  console.log(`1. USERS (${allUsers.rows.length} total users in DB):`);
  const anchorUsers = [];
  const testUsers = [];
  for (const u of allUsers.rows) {
    const isTest = /test|regression|debug|sample/i.test(u.fullName) || /test/i.test(u.phoneNumber);
    if (isTest) {
      testUsers.push(u);
    } else {
      anchorUsers.push(u);
    }
  }

  console.log(`   • Original Production Anchor Drivers: ${anchorUsers.length}`);
  for (const u of anchorUsers) {
    const redacted = u.phoneNumber.substring(0, 4) + '****' + u.phoneNumber.substring(u.phoneNumber.length - 2);
    console.log(`     - [${u.id}] ${u.fullName} (${redacted}) - ${u.role}`);
  }

  console.log(`\n   • Test Drivers Created During Verification: ${testUsers.length}`);
  for (const u of testUsers) {
    console.log(`     - [${u.id}] ${u.fullName} (${u.phoneNumber}) created at ${u.createdAt.toISOString()}`);
  }

  // Trips
  const allTrips = await client.query(`
    SELECT id, "driverId", "routeName", "telebirrCollectionCents", "cashCents", "createdAt"
    FROM trips
    ORDER BY "createdAt" ASC;
  `);
  console.log(`\n2. TRIPS (${allTrips.rows.length} total trips in DB):`);
  const anchorTrips = [];
  const testTrips = [];
  for (const t of allTrips.rows) {
    const isTest = t.id.startsWith('TRIP-REG') || t.id.startsWith('TRIP-A') || t.id.startsWith('TRIP-B') || t.id.startsWith('T-');
    if (isTest) {
      testTrips.push(t);
    } else {
      anchorTrips.push(t);
    }
  }
  console.log(`   • Original Production Trips: ${anchorTrips.length}`);
  console.log(`   • Test Trips Created:        ${testTrips.length}`);
  for (const t of testTrips) {
    console.log(`     - [${t.id}] ${t.routeName} | driver: ${t.driverId}`);
  }

  // Transactions
  const allTx = await client.query(`
    SELECT id, "providerTransactionRef", "amountCents", "driverId", "createdAt"
    FROM transactions
    ORDER BY "createdAt" ASC;
  `);
  console.log(`\n3. TRANSACTIONS (${allTx.rows.length} total transactions in DB):`);
  const anchorTx = [];
  const testTx = [];
  for (const tx of allTx.rows) {
    const isTest =
      (tx.id && (tx.id.startsWith('PAY-TRIP') || tx.id.startsWith('PAY-T') || tx.id.startsWith('PAY-DUP') || tx.id.startsWith('P-1'))) ||
      (tx.providerTransactionRef && (tx.providerTransactionRef.startsWith('TB-REG') || tx.providerTransactionRef.startsWith('REF-1')));
    if (isTest) {
      testTx.push(tx);
    } else {
      anchorTx.push(tx);
    }
  }
  console.log(`   • Original Production Transactions: ${anchorTx.length}`);
  console.log(`   • Test Transactions Created:        ${testTx.length}`);
  for (const tx of testTx) {
    console.log(`     - [${tx.id}] Ref: ${tx.providerTransactionRef} | ${tx.amountCents} cents | driver: ${tx.driverId}`);
  }

  // Cash collections
  const allCash = await client.query(`SELECT id, "tripId", "amountCents", "driverId" FROM cash_collections;`);
  console.log(`\n4. CASH COLLECTIONS (${allCash.rows.length} total in DB):`);
  for (const c of allCash.rows) {
    console.log(`   • [${c.id}] trip: ${c.tripId} | ${c.amountCents} cents | driver: ${c.driverId}`);
  }

  // Payment allocations
  const allAlloc = await client.query(`SELECT id, "tripId", "transactionId", "allocatedCents" FROM payment_allocations;`);
  console.log(`\n5. PAYMENT ALLOCATIONS (${allAlloc.rows.length} total in DB):`);
  for (const a of allAlloc.rows) {
    console.log(`   • [${a.id}] trip: ${a.tripId} | tx: ${a.transactionId} | ${a.allocatedCents} cents`);
  }

  await client.end();
}

auditTestRecords().catch(err => {
  console.error('Audit failed:', err);
  process.exit(1);
});
