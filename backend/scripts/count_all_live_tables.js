const { Client } = require('pg');
const path = require('path');
require('dotenv').config({ path: path.join(__dirname, '..', '.env') });

async function countAllTables() {
  const client = new Client({
    connectionString: process.env.DIRECT_URL.replace('?sslmode=require', ''),
    ssl: { rejectUnauthorized: false }
  });
  await client.connect();

  const res = await client.query(`
    SELECT table_name 
    FROM information_schema.tables 
    WHERE table_schema = 'public' AND table_type = 'BASE TABLE'
    ORDER BY table_name;
  `);

  const results = [];
  for (const row of res.rows) {
    const t = row.table_name;
    const countRes = await client.query(`SELECT count(*)::int as cnt FROM public."${t}";`);
    results.push({ table: t, rowCount: countRes.rows[0].cnt });
  }

  console.table(results);
  await client.end();
}

countAllTables().catch(err => {
  console.error(err);
  process.exit(1);
});
