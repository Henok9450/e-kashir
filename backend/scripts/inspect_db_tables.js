const { Client } = require('pg');
const path = require('path');
require('dotenv').config({ path: path.join(__dirname, '..', '.env') });

async function check() {
  const conn = (process.env.DIRECT_URL || process.env.DATABASE_URL).replace('?sslmode=require', '');
  const client = new Client({ connectionString: conn, ssl: { rejectUnauthorized: false } });
  await client.connect();

  const schemas = await client.query(`
    SELECT schema_name FROM information_schema.schemata 
    WHERE schema_name NOT IN ('information_schema', 'pg_catalog', 'pg_toast')
    ORDER BY schema_name;
  `);
  console.log('--- SCHEMAS ---');
  console.table(schemas.rows);

  const tables = await client.query(`
    SELECT table_schema, table_name 
    FROM information_schema.tables 
    WHERE table_schema NOT IN ('information_schema', 'pg_catalog')
    ORDER BY table_schema, table_name;
  `);
  console.log('--- ALL TABLES ---');
  console.table(tables.rows);

  // For public schema, get exact row count for each table
  const publicTables = tables.rows.filter(r => r.table_schema === 'public').map(r => r.table_name);
  const rowCounts = [];
  for (const t of publicTables) {
    try {
      const res = await client.query(`SELECT COUNT(*)::int as count FROM public."${t}";`);
      rowCounts.push({ table: t, count: res.rows[0].count });
    } catch (e) {
      rowCounts.push({ table: t, error: e.message });
    }
  }
  console.log('--- PUBLIC SCHEMA TABLE ROW COUNTS ---');
  console.table(rowCounts);

  // Check current db, user, version
  const dbInfo = await client.query(`
    SELECT current_database() as database, 
           current_schema() as schema, 
           current_user as user, 
           inet_server_addr() as host, 
           inet_server_port() as port, 
           version() as version;
  `);
  console.log('--- CONNECTION DETAILS ---');
  console.table(dbInfo.rows);

  await client.end();
}

check().catch(err => {
  console.error('Error:', err);
  process.exit(1);
});
