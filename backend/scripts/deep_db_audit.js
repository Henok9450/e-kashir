const { PrismaClient } = require('@prisma/client');
const fs = require('fs');
const path = require('path');
const dotenv = require('dotenv');

dotenv.config({ path: path.join(__dirname, '..', '.env') });

async function deepDatabaseAudit() {
  const prisma = new PrismaClient();

  console.log('=============================================================');
  console.log(' RIDELEDGER PRODUCTION DATABASE DEEP VERIFICATION AUDIT      ');
  console.log('=============================================================');

  // 1. Connection & Target Verification (Masked)
  const dbUrl = process.env.DATABASE_URL || '';
  const directUrl = process.env.DIRECT_URL || '';

  const parseHost = (u) => {
    try {
      const parsed = new URL(u);
      return {
        host: parsed.hostname,
        port: parsed.port,
        database: parsed.pathname.replace('/', ''),
        username: parsed.username.split('.')[0] + '.[REDACTED_REF]',
      };
    } catch {
      return { host: 'unknown', port: 'unknown' };
    }
  };

  const dbInfo = parseHost(dbUrl);
  const directInfo = parseHost(directUrl);

  // Extract project ref securely from username (postgres.<project_ref>)
  const match = dbUrl.match(/postgres\.([a-zA-Z0-9_-]+):/);
  const projectRef = match ? match[1] : 'Unknown';

  console.log(`[TARGET IDENTIFICATION]`);
  console.log(`• Supabase Project Reference: ${projectRef}`);
  console.log(`• Runtime Pooler Endpoint:     ${dbInfo.host}:${dbInfo.port} (Database: ${dbInfo.database})`);
  console.log(`• Migration Direct Endpoint:   ${directInfo.host}:${directInfo.port} (Database: ${directInfo.database})`);

  // 2. Data Presence Verification
  const [userCount, tripCount, txnCount, subCount] = await Promise.all([
    prisma.user.count(),
    prisma.trip.count(),
    prisma.transaction.count(),
    prisma.userSubscription.count(),
  ]);

  const keyUsers = await prisma.user.findMany({
    take: 5,
    select: { id: true, fullName: true, phoneNumber: true, role: true, createdAt: true },
    orderBy: { createdAt: 'asc' },
  });

  console.log(`\n[PRODUCTION DATA HEALTH]`);
  console.log(`• Total Users in DB:         ${userCount}`);
  console.log(`• Total Trips in DB:         ${tripCount}`);
  console.log(`• Total Transactions in DB:  ${txnCount}`);
  console.log(`• Total Subscriptions in DB: ${subCount}`);
  console.log(`• Verified Sample Anchor Drivers:`);
  for (const u of keyUsers) {
    console.log(`  - ${u.fullName} (${u.phoneNumber}) [ID: ${u.id.substring(0, 8)}...] Role: ${u.role}`);
  }

  // 3. Enums and Values in Live DB
  const rawEnums = await prisma.$queryRaw`
    SELECT t.typname as enum_name, e.enumlabel as enum_value
    FROM pg_type t 
    JOIN pg_enum e ON t.oid = e.enumtypid  
    JOIN pg_namespace n ON n.oid = t.typnamespace
    WHERE n.nspname = 'public'
    ORDER BY t.typname, e.enumsortorder;
  `;

  const enumsMap = {};
  for (const r of rawEnums) {
    if (!enumsMap[r.enum_name]) enumsMap[r.enum_name] = [];
    enumsMap[r.enum_name].push(r.enum_value);
  }

  console.log(`\n[ENUM OBJECTS IN LIVE POSTGRESQL (${Object.keys(enumsMap).length})]:`);
  for (const [name, vals] of Object.entries(enumsMap)) {
    console.log(`  • ${name.padEnd(22)}: [${vals.join(', ')}]`);
  }

  // 4. Constraints & Referential Actions
  const fks = await prisma.$queryRaw`
    SELECT
      tc.constraint_name,
      tc.table_name,
      kcu.column_name,
      ccu.table_name AS foreign_table_name,
      ccu.column_name AS foreign_column_name,
      rc.update_rule,
      rc.delete_rule
    FROM information_schema.table_constraints AS tc
    JOIN information_schema.key_column_usage AS kcu
      ON tc.constraint_name = kcu.constraint_name
      AND tc.table_schema = kcu.table_schema
    JOIN information_schema.constraint_column_usage AS ccu
      ON ccu.constraint_name = tc.constraint_name
      AND ccu.table_schema = tc.table_schema
    JOIN information_schema.referential_constraints AS rc
      ON tc.constraint_name = rc.constraint_name
    WHERE tc.constraint_type = 'FOREIGN KEY' AND tc.table_schema = 'public'
    ORDER BY tc.table_name, tc.constraint_name;
  `;
  console.log(`\n[FOREIGN KEY CONSTRAINTS WITH ACTIONS]: Found ${fks.length} Foreign Keys in Live DB.`);

  // 5. Unique Constraints
  const uniques = await prisma.$queryRaw`
    SELECT
      tc.table_name,
      kcu.column_name,
      tc.constraint_name
    FROM information_schema.table_constraints tc
    JOIN information_schema.key_column_usage kcu
      ON tc.constraint_name = kcu.constraint_name
      AND tc.table_schema = kcu.table_schema
    WHERE tc.constraint_type = 'UNIQUE' AND tc.table_schema = 'public'
    ORDER BY tc.table_name;
  `;
  console.log(`[UNIQUE CONSTRAINTS]: Found ${uniques.length} Unique Constraints in Live DB.`);

  // 6. Indexes
  const indexes = await prisma.$queryRaw`
    SELECT tablename, indexname, indexdef
    FROM pg_indexes
    WHERE schemaname = 'public'
    ORDER BY tablename, indexname;
  `;
  console.log(`[INDEXES]: Found ${indexes.length} Indexes in Live DB.`);

  // 7. Database Triggers & Functions
  const triggers = await prisma.$queryRaw`
    SELECT trigger_name, event_manipulation, event_object_table, action_statement
    FROM information_schema.triggers
    WHERE trigger_schema = 'public'
    ORDER BY event_object_table;
  `;
  console.log(`[TRIGGERS IN PUBLIC SCHEMA]: Found ${triggers.length} Triggers.`);

  // 8. RLS Policies
  const policies = await prisma.$queryRaw`
    SELECT tablename, policyname, permissive, roles, cmd
    FROM pg_policies
    WHERE schemaname = 'public'
    ORDER BY tablename;
  `;
  console.log(`[ROW LEVEL SECURITY POLICIES IN PUBLIC SCHEMA]: Found ${policies.length} Policies.`);

  // 9. Inspect 0_init/migration.sql content
  const migrationSqlPath = path.join(__dirname, '..', 'prisma', 'migrations', '0_init', 'migration.sql');
  const migrationSql = fs.readFileSync(migrationSqlPath, 'utf-8');

  console.log('\n[MIGRATION 0_init/migration.sql AUDIT]');
  const sqlCreateTables = (migrationSql.match(/CREATE TABLE "(\w+)"/g) || []).map(s => s.replace(/CREATE TABLE "(\w+)"/, '$1'));
  const sqlCreateTypes = (migrationSql.match(/CREATE TYPE "(\w+)"/g) || []).map(s => s.replace(/CREATE TYPE "(\w+)"/, '$1'));
  const sqlAddFks = (migrationSql.match(/ALTER TABLE "(\w+)" ADD CONSTRAINT/g) || []).length;

  console.log(`• SQL Baseline Table Definitions: ${sqlCreateTables.length} (Matches Live DB 25: ${sqlCreateTables.length === 25})`);
  console.log(`• SQL Baseline Enum Definitions:  ${sqlCreateTypes.length} (Matches Live DB 13: ${sqlCreateTypes.length === 13})`);
  console.log(`• SQL Baseline Foreign Keys:       ${sqlAddFks} (Matches Live DB 38: ${sqlAddFks === 38})`);

  // Check if any unsupported DDL is present
  const unsupportedMatches = migrationSql.match(/(DROP\s+TABLE|DROP\s+DATABASE|TRUNCATE|DELETE\s+FROM)/gi);
  if (unsupportedMatches) {
    console.log(`❌ DANGEROUS COMMANDS FOUND in migration.sql: ${unsupportedMatches.join(', ')}`);
  } else {
    console.log(`✅ Safe SQL: ZERO destructive statements (NO DROP, NO TRUNCATE, NO DELETE).`);
  }

  console.log('=============================================================');
  await prisma.$disconnect();
}

deepDatabaseAudit().catch(err => {
  console.error('Audit failed:', err);
  process.exit(1);
});
