const { PrismaClient } = require('@prisma/client');

async function inspectLiveDatabase() {
  const prisma = new PrismaClient();
  console.log('--- DIRECT LIVE POSTGRESQL SCHEMA INSPECTION ---');

  try {
    // 1. List all public tables
    const tables = await prisma.$queryRaw`
      SELECT table_name 
      FROM information_schema.tables 
      WHERE table_schema = 'public' 
      ORDER BY table_name;
    `;
    console.log(`\nFound ${tables.length} tables in public schema:`);
    for (const t of tables) {
      console.log(`  • ${t.table_name}`);
    }

    // 2. Check for _prisma_migrations table
    const migrationTable = tables.find(t => t.table_name === '_prisma_migrations');
    if (migrationTable) {
      console.log('\n[INFO] _prisma_migrations table EXISTS in live database:');
      const migrations = await prisma.$queryRaw`
        SELECT id, migration_name, finished_at, rolled_back_at 
        FROM _prisma_migrations 
        ORDER BY started_at;
      `;
      console.log(migrations);
    } else {
      console.log('\n[CRITICAL FINDING] _prisma_migrations table DOES NOT EXIST in the live Supabase database!');
      console.log('This confirms the live database was NEVER managed by Prisma Migrate (it was created via db push or direct SQL).');
    }

    // 3. Inspect columns for key tables
    const sampleTables = ['users', 'trips', 'transactions', 'payment_orders', 'user_subscriptions'];
    for (const st of sampleTables) {
      const cols = await prisma.$queryRaw`
        SELECT column_name, data_type, is_nullable, column_default
        FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = ${st}
        ORDER BY ordinal_position;
      `;
      console.log(`\nTable '${st}' has ${cols.length} columns in live database:`);
      for (const c of cols) {
        console.log(`    - ${c.column_name} (${c.data_type}, nullable: ${c.is_nullable})`);
      }
    }

    // 4. Inspect Foreign Keys
    const fks = await prisma.$queryRaw`
      SELECT
        tc.table_name, 
        kcu.column_name, 
        ccu.table_name AS foreign_table_name,
        ccu.column_name AS foreign_column_name 
      FROM information_schema.table_constraints AS tc 
      JOIN information_schema.key_column_usage AS kcu
        ON tc.constraint_name = kcu.constraint_name
        AND tc.table_schema = kcu.table_schema
      JOIN information_schema.constraint_column_usage AS ccu
        ON ccu.constraint_name = tc.constraint_name
        AND ccu.table_schema = tc.table_schema
      WHERE tc.constraint_type = 'FOREIGN KEY' AND tc.table_schema='public'
      ORDER BY tc.table_name;
    `;
    console.log(`\nFound ${fks.length} Foreign Key Constraints in live database.`);

  } catch (err) {
    console.error('Database Inspection Failed:', err);
  } finally {
    await prisma.$disconnect();
  }
}

inspectLiveDatabase();
