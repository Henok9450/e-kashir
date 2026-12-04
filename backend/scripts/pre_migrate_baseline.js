const { Client } = require('pg');
const fs = require('fs');
const path = require('path');
require('dotenv').config({ path: 'backend/.env' });

async function preExecutionCheck() {
  console.log('--- PRE-EXECUTION CHECKS ---');

  // 1 & 2: Project ref & DIRECT_URL check
  const directUrl = process.env.DIRECT_URL;
  if (!directUrl) throw new Error('DIRECT_URL is missing in backend/.env');
  const parsedDirect = new URL(directUrl);
  const user = parsedDirect.username;
  const projectRef = user.split('.')[1] || 'unknown';
  const host = parsedDirect.hostname;
  const port = parsedDirect.port;
  console.log('Project Ref extracted:', projectRef);
  console.log('Direct Host:', host);
  console.log('Direct Port:', port);

  if (projectRef !== 'ssfshhbvujdyifkigwdv') {
    throw new Error(`Project ref mismatch: expected ssfshhbvujdyifkigwdv, got ${projectRef}`);
  }
  if (port !== '5432') {
    throw new Error(`Direct port mismatch: expected 5432, got ${port}`);
  }

  // 3: Migration directory check
  const migrationDir = path.join(__dirname, '..', 'prisma', 'migrations', '0_init');
  const migrationSql = path.join(migrationDir, 'migration.sql');
  if (!fs.existsSync(migrationSql)) {
    throw new Error(`Migration SQL not found at ${migrationSql}`);
  }
  const stat = fs.statSync(migrationSql);
  console.log(`Migration 0_init confirmed at ${migrationDir} (size: ${stat.size} bytes)`);

  // 4: Connect to DB and check baseline record counts & financial totals
  const cleanConn = directUrl.replace('?sslmode=require', '');
  const client = new Client({
    connectionString: cleanConn,
    ssl: { rejectUnauthorized: false }
  });
  await client.connect();

  // Active queries check (confirming no concurrent DDL/DML running)
  const activeQueries = await client.query(`
    SELECT pid, usename, client_addr, state, query
    FROM pg_stat_activity
    WHERE datname = current_database()
      AND pid != pg_backend_pid()
      AND state = 'active';
  `);
  console.log(`Active concurrent queries on database: ${activeQueries.rows.length}`);

  // Existing _prisma_migrations check
  const tableCheck = await client.query(`
    SELECT EXISTS (
      SELECT FROM information_schema.tables 
      WHERE table_schema = 'public' 
      AND table_name = '_prisma_migrations'
    ) as exists;
  `);
  console.log(`_prisma_migrations already exists: ${tableCheck.rows[0].exists}`);

  // Baseline row counts
  const usersRes = await client.query(`SELECT COUNT(*)::int as count FROM users;`);
  const tripsRes = await client.query(`SELECT COUNT(*)::int as count FROM trips;`);
  const txRes = await client.query(`SELECT COUNT(*)::int as count FROM transactions;`);
  const cashRes = await client.query(`SELECT COUNT(*)::int as count FROM cash_collections;`);
  const allocRes = await client.query(`SELECT COUNT(*)::int as count FROM payment_allocations;`);

  // Baseline financial totals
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

  const baselineData = {
    timestamp: new Date().toISOString(),
    projectRef,
    directHost: host,
    directPort: port,
    migrationPath: migrationSql,
    prismaMigrationsTablePreExists: tableCheck.rows[0].exists,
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

  fs.writeFileSync(
    path.join(__dirname, 'pre_execution_baseline_snapshot.json'),
    JSON.stringify(baselineData, null, 2)
  );

  console.log('\n--- PRE-EXECUTION SNAPSHOT RECORDED ---');
  console.log(JSON.stringify(baselineData, null, 2));

  await client.end();
}

preExecutionCheck().catch(err => {
  console.error('Pre-execution check failed:', err);
  process.exit(1);
});
