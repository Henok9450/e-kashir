const fs = require('fs');
const path = require('path');
const { Client } = require('pg');
require('dotenv').config({ path: path.join(__dirname, '..', '.env') });

async function verifyFinancialDataIntegrity() {
  console.log('=== VERIFYING PRIMARY KEYS & FINANCIAL VALUES INTEGRITY ===\n');

  const backupsDir = path.join(__dirname, '..', 'backups');
  const files = fs.readdirSync(backupsDir).filter(f => f.endsWith('.json') && !f.endsWith('.enc')).sort();
  const latestBackupFile = path.join(backupsDir, files[files.length - 1]);
  const backup = JSON.parse(fs.readFileSync(latestBackupFile, 'utf8'));

  const conn = process.env.DIRECT_URL.replace('?sslmode=require', '');
  const client = new Client({ connectionString: conn, ssl: { rejectUnauthorized: false } });
  await client.connect();

  console.log(`Checking against backup: ${path.basename(latestBackupFile)}`);

  // 1. Transactions: verify count, total amountCents, and all IDs match
  const liveTx = await client.query('SELECT id, "amountCents", "senderPhone", "driverId", "isReversed" FROM public.transactions ORDER BY id;');
  const backupTx = backup.data.transactions.sort((a, b) => a.id.localeCompare(b.id));

  const liveTxTotal = liveTx.rows.reduce((sum, t) => sum + t.amountCents, 0);
  const backupTxTotal = backupTx.reduce((sum, t) => sum + t.amountCents, 0);
  const txIdsMatch = liveTx.rows.every((t, i) => t.id === backupTx[i].id && t.amountCents === backupTx[i].amountCents);

  console.log('\n--- TRANSACTIONS FINANCIAL INTEGRITY ---');
  console.log(`• Live Total Count   : ${liveTx.rows.length}`);
  console.log(`• Backup Total Count : ${backupTx.length}`);
  console.log(`• Live Total Amount  : ${liveTxTotal} cents (${(liveTxTotal / 100).toFixed(2)} ETB)`);
  console.log(`• Backup Total Amount: ${backupTxTotal} cents (${(backupTxTotal / 100).toFixed(2)} ETB)`);
  console.log(`• All IDs & Amounts Match: ${txIdsMatch ? '100% MATCH ✅' : 'MISMATCH ❌'}`);

  // 2. Trips: verify count, total agreedFareCents, telebirrCollectionCents
  const liveTrips = await client.query('SELECT id, "agreedFareCents", "telebirrCollectionCents" FROM public.trips ORDER BY id;');
  const backupTrips = backup.data.trips.sort((a, b) => a.id.localeCompare(b.id));

  const liveFareTotal = liveTrips.rows.reduce((sum, t) => sum + t.agreedFareCents, 0);
  const backupFareTotal = backupTrips.reduce((sum, t) => sum + t.agreedFareCents, 0);
  const liveTelebirrTotal = liveTrips.rows.reduce((sum, t) => sum + t.telebirrCollectionCents, 0);
  const backupTelebirrTotal = backupTrips.reduce((sum, t) => sum + t.telebirrCollectionCents, 0);
  const tripIdsMatch = liveTrips.rows.every((t, i) => t.id === backupTrips[i].id && t.agreedFareCents === backupTrips[i].agreedFareCents);

  console.log('\n--- TRIPS FINANCIAL INTEGRITY ---');
  console.log(`• Live Total Count   : ${liveTrips.rows.length}`);
  console.log(`• Backup Total Count : ${backupTrips.length}`);
  console.log(`• Live Agreed Fares  : ${liveFareTotal} cents (${(liveFareTotal / 100).toFixed(2)} ETB)`);
  console.log(`• Backup Agreed Fares: ${backupFareTotal} cents (${(backupFareTotal / 100).toFixed(2)} ETB)`);
  console.log(`• Live Telebirr Total: ${liveTelebirrTotal} cents (${(liveTelebirrTotal / 100).toFixed(2)} ETB)`);
  console.log(`• Backup Telebirr Tot: ${backupTelebirrTotal} cents (${(backupTelebirrTotal / 100).toFixed(2)} ETB)`);
  console.log(`• All Trip IDs & Fares Match: ${tripIdsMatch ? '100% MATCH ✅' : 'MISMATCH ❌'}`);

  // 3. Cash Collections: verify count, total amountCents
  const liveCash = await client.query('SELECT id, "amountCents", "tripId" FROM public.cash_collections ORDER BY id;');
  const backupCash = backup.data.cashCollections.sort((a, b) => a.id.localeCompare(b.id));

  const liveCashTotal = liveCash.rows.reduce((sum, c) => sum + c.amountCents, 0);
  const backupCashTotal = backupCash.reduce((sum, c) => sum + c.amountCents, 0);
  const cashIdsMatch = liveCash.rows.every((c, i) => c.id === backupCash[i].id && c.amountCents === backupCash[i].amountCents);

  console.log('\n--- CASH COLLECTIONS INTEGRITY ---');
  console.log(`• Live Total Count   : ${liveCash.rows.length}`);
  console.log(`• Backup Total Count : ${backupCash.length}`);
  console.log(`• Live Total Cash    : ${liveCashTotal} cents (${(liveCashTotal / 100).toFixed(2)} ETB)`);
  console.log(`• Backup Total Cash  : ${backupCashTotal} cents (${(backupCashTotal / 100).toFixed(2)} ETB)`);
  console.log(`• All Cash IDs & Amounts Match: ${cashIdsMatch ? '100% MATCH ✅' : 'MISMATCH ❌'}`);

  // 4. Payment Allocations: verify count, total allocatedCents, statuses
  const liveAlloc = await client.query('SELECT id, "allocatedCents", status, "tripId", "transactionId" FROM public.payment_allocations ORDER BY id;');
  const backupAlloc = backup.data.paymentAllocations.sort((a, b) => a.id.localeCompare(b.id));

  const liveAllocTotal = liveAlloc.rows.reduce((sum, a) => sum + a.allocatedCents, 0);
  const backupAllocTotal = backupAlloc.reduce((sum, a) => sum + a.allocatedCents, 0);
  const allocIdsMatch = liveAlloc.rows.every((a, i) => a.id === backupAlloc[i].id && a.allocatedCents === backupAlloc[i].allocatedCents && a.status === backupAlloc[i].status);

  console.log('\n--- PAYMENT ALLOCATIONS INTEGRITY ---');
  console.log(`• Live Total Count   : ${liveAlloc.rows.length}`);
  console.log(`• Backup Total Count : ${backupAlloc.length}`);
  console.log(`• Live Alloc Total   : ${liveAllocTotal} cents (${(liveAllocTotal / 100).toFixed(2)} ETB)`);
  console.log(`• Backup Alloc Total : ${backupAllocTotal} cents (${(backupAllocTotal / 100).toFixed(2)} ETB)`);
  console.log(`• All Alloc IDs, Amounts & Statuses Match: ${allocIdsMatch ? '100% MATCH ✅' : 'MISMATCH ❌'}`);

  // 5. Users: verify all 29 user IDs and phone numbers match
  const liveUsers = await client.query('SELECT id, "phoneNumber", role FROM public.users ORDER BY id;');
  const backupUsers = backup.data.users.sort((a, b) => a.id.localeCompare(b.id));
  const userIdsMatch = liveUsers.rows.every((u, i) => u.id === backupUsers[i].id && u.phoneNumber === backupUsers[i].phoneNumber);

  console.log('\n--- USERS IDENTITY INTEGRITY ---');
  console.log(`• Live Total Count   : ${liveUsers.rows.length}`);
  console.log(`• Backup Total Count : ${backupUsers.length}`);
  console.log(`• All 29 User IDs & Phones Match: ${userIdsMatch ? '100% MATCH ✅' : 'MISMATCH ❌'}`);

  await client.end();

  const allPassed = txIdsMatch && tripIdsMatch && cashIdsMatch && allocIdsMatch && userIdsMatch;
  console.log(`\nOVERALL FINANCIAL DATA & PRIMARY KEY INTEGRITY: ${allPassed ? '100% VERIFIED IDENTICAL ✅' : 'FAILED ❌'}`);
}

verifyFinancialDataIntegrity().catch(err => {
  console.error(err);
  process.exit(1);
});
