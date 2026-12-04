const { Client } = require('pg');
const fs = require('fs');
const path = require('path');
require('dotenv').config({ path: 'backend/.env' });

async function postExecutionCheck() {
  console.log('--- POST-EXECUTION VERIFICATION ---');

  const cleanConn = process.env.DIRECT_URL.replace('?sslmode=require', '');
  const client = new Client({
    connectionString: cleanConn,
    ssl: { rejectUnauthorized: false }
  });
  await client.connect();

  // 1 & 2. Verify _prisma_migrations exists
  const tableCheck = await client.query(`
    SELECT EXISTS (
      SELECT FROM information_schema.tables 
      WHERE table_schema = 'public' 
      AND table_name = '_prisma_migrations'
    ) as exists;
  `);
  console.log(`1. _prisma_migrations table exists: ${tableCheck.rows[0].exists}`);
  if (!tableCheck.rows[0].exists) {
    throw new Error('_prisma_migrations table does not exist!');
  }

  // 3. Inspect records in _prisma_migrations
  const migRows = await client.query(`
    SELECT id, checksum, finished_at, migration_name, logs, rolled_back_at, started_at, applied_steps_count
    FROM _prisma_migrations;
  `);
  console.log(`2. Total migration records: ${migRows.rows.length}`);
  console.log('Migration row details:', migRows.rows);

  if (migRows.rows.length !== 1) {
    throw new Error(`Expected exactly 1 migration row, found ${migRows.rows.length}`);
  }

  const row = migRows.rows[0];
  const isApplied = row.migration_name === '0_init' && row.finished_at !== null && row.rolled_back_at === null;
  console.log(`3. Migration 0_init applied status: ${isApplied ? 'SUCCESSFULLY APPLIED' : 'FAILED'}`);
  console.log(`   applied_steps_count: ${row.applied_steps_count} (Prisma migrate resolve sets applied_steps_count to 0 or 1 without running DDL SQL)`);

  // 4. Recheck production record counts
  const usersRes = await client.query(`SELECT COUNT(*)::int as count FROM users;`);
  const tripsRes = await client.query(`SELECT COUNT(*)::int as count FROM trips;`);
  const txRes = await client.query(`SELECT COUNT(*)::int as count FROM transactions;`);
  const cashRes = await client.query(`SELECT COUNT(*)::int as count FROM cash_collections;`);
  const allocRes = await client.query(`SELECT COUNT(*)::int as count FROM payment_allocations;`);

  // 5. Recalculate financial totals
  const txSumRes = await client.query(`
    SELECT 
      SUM(CASE WHEN "isReversed" = false THEN "amountCents" ELSE 0 END)::bigint as "grossCents",
      SUM(CASE WHEN "isReversed" = true THEN "amountCents" ELSE 0 END)::bigint as "reversedCents",
      COUNT(CASE WHEN "isReversed" = false THEN 1 END)::int as "confirmedCount",
      COUNT(CASE WHEN "isReversed" = true THEN 1 END)::int as "reversedCount"
    FROM transactions;
  `);

  const cashSumRes = await client.query(`
    SELECT SUM("amountCents")::bigint as "totalCashCents", COUNT(*)::int as "cashCount" FROM cash_collections;
  `);

  const tripSumRes = await client.query(`
    SELECT 
      SUM("cashCents")::bigint as "tripCashCents",
      SUM("telebirrCollectionCents")::bigint as "tripTelebirrCents"
    FROM trips;
  `);

  const preBaselinePath = path.join(__dirname, 'pre_execution_baseline_snapshot.json');
  const preBaseline = JSON.parse(fs.readFileSync(preBaselinePath, 'utf8'));

  const postData = {
    timestamp: new Date().toISOString(),
    tableExists: tableCheck.rows[0].exists,
    migrationRow: row,
    counts: {
      users: usersRes.rows[0].count,
      trips: tripsRes.rows[0].count,
      transactions: txRes.rows[0].count,
      cashCollections: cashRes.rows[0].count,
      paymentAllocations: allocRes.rows[0].count,
    },
    financialTotals: {
      telebirrGrossCents: txSumRes.rows[0].grossCents || '0',
      telebirrReversedCents: txSumRes.rows[0].reversedCents || '0',
      telebirrConfirmedCount: txSumRes.rows[0].confirmedCount,
      telebirrReversedCount: txSumRes.rows[0].reversedCount,
      cashCollectionsTotalCents: cashSumRes.rows[0].totalCashCents || '0',
      tripCashCents: tripSumRes.rows[0].tripCashCents || '0',
      tripTelebirrCents: tripSumRes.rows[0].tripTelebirrCents || '0',
    }
  };

  // Parity comparison
  const countsMatch = (
    postData.counts.users === preBaseline.counts.users &&
    postData.counts.trips === preBaseline.counts.trips &&
    postData.counts.transactions === preBaseline.counts.transactions &&
    postData.counts.cashCollections === preBaseline.counts.cashCollections &&
    postData.counts.paymentAllocations === preBaseline.counts.paymentAllocations
  );

  const financialMatch = (
    postData.financialTotals.telebirrGrossCents === preBaseline.financialTotals.telebirrGrossCents &&
    postData.financialTotals.telebirrReversedCents === preBaseline.financialTotals.telebirrReversedCents &&
    postData.financialTotals.telebirrConfirmedCount === preBaseline.financialTotals.telebirrConfirmedCount &&
    postData.financialTotals.telebirrReversedCount === preBaseline.financialTotals.telebirrReversedCount &&
    postData.financialTotals.cashCollectionsTotalCents === preBaseline.financialTotals.cashCollectionsTotalCents &&
    postData.financialTotals.tripCashCents === preBaseline.financialTotals.tripCashCents &&
    postData.financialTotals.tripTelebirrCents === preBaseline.financialTotals.tripTelebirrCents
  );

  console.log('\n--- VERIFICATION VERDICT ---');
  console.log(`Counts identical to pre-execution baseline: ${countsMatch}`);
  console.log(`Financial totals identical to pre-execution baseline: ${financialMatch}`);

  fs.writeFileSync(
    path.join(__dirname, 'post_execution_verification_snapshot.json'),
    JSON.stringify(postData, null, 2)
  );

  await client.end();
}

postExecutionCheck().catch(err => {
  console.error('Post execution check failed:', err);
  process.exit(1);
});
