const { Client } = require('pg');
require('dotenv').config({ path: 'backend/.env' });

const client = new Client({
  connectionString: process.env.DIRECT_URL.replace('?sslmode=require', ''),
  ssl: { rejectUnauthorized: false }
});

async function main() {
  await client.connect();

  // Constraints in public schema
  const res = await client.query(`
    SELECT conname, contype, conrelid::regclass as relname, pg_get_constraintdef(c.oid) as def
    FROM pg_constraint c
    JOIN pg_namespace n ON n.oid = c.connamespace
    WHERE n.nspname = 'public';
  `);
  console.log('Total constraints in public:', res.rows.length);
  const byType = {};
  res.rows.forEach(r => {
    byType[r.contype] = (byType[r.contype] || 0) + 1;
    if (r.contype === 'c') console.log('Check constraint:', r.relname, r.conname, r.def);
  });
  console.log('Constraints by type (p=PK, f=FK, u=Unique, c=Check):', byType);

  // Check indexes on transactions and payment_allocations
  const idxRes = await client.query(`
    SELECT tablename, indexname, indexdef
    FROM pg_indexes
    WHERE schemaname = 'public' AND tablename IN ('transactions', 'payment_allocations');
  `);
  console.log('Indexes on transactions and payment_allocations:');
  console.table(idxRes.rows);
  const genCols = await client.query(`
    SELECT table_name, column_name, generation_expression, is_generated
    FROM information_schema.columns
    WHERE table_schema = 'public' AND is_generated != 'NEVER';
  `);
  console.log('Generated columns in public:', genCols.rows);

  await client.end();
}

main().catch(err => {
  console.error(err);
  process.exit(1);
});
