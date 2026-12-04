const fs = require('fs');
const path = require('path');
const { Client } = require('pg');
require('dotenv').config({ path: path.join(__dirname, '..', '.env') });

async function mapAndReconcile() {
  const schemaPath = path.join(__dirname, '..', 'prisma', 'schema.prisma');
  const content = fs.readFileSync(schemaPath, 'utf8');

  // Parse models
  const modelRegex = /model\s+(\w+)\s+\{([\s\S]*?)\n\}/g;
  const mapRegex = /@@map\("([^"]+)"\)/;

  const prismaModels = [];
  let match;
  while ((match = modelRegex.exec(content)) !== null) {
    const modelName = match[1];
    const body = match[2];
    const mapMatch = mapRegex.exec(body);
    const tableName = mapMatch ? mapMatch[1] : modelName;
    prismaModels.push({ modelName, tableName });
  }

  console.log(`[PRISMA] Total models parsed: ${prismaModels.length}`);

  // Query live DB
  const conn = (process.env.DIRECT_URL || process.env.DATABASE_URL).replace('?sslmode=require', '');
  const client = new Client({ connectionString: conn, ssl: { rejectUnauthorized: false } });
  await client.connect();

  const dbTablesRes = await client.query(`
    SELECT table_name 
    FROM information_schema.tables 
    WHERE table_schema = 'public'
    ORDER BY table_name;
  `);
  const dbTables = dbTablesRes.rows.map(r => r.table_name);
  console.log(`[POSTGRES] Total tables in public schema: ${dbTables.length}`);

  // Check mappings
  const mappingResults = [];
  for (const pm of prismaModels) {
    const existsInDb = dbTables.includes(pm.tableName);
    let rowCount = null;
    if (existsInDb) {
      const cntRes = await client.query(`SELECT COUNT(*)::int as c FROM public."${pm.tableName}";`);
      rowCount = cntRes.rows[0].c;
    }
    mappingResults.push({
      modelName: pm.modelName,
      tableName: pm.tableName,
      mappedToDb: existsInDb,
      liveRowCount: rowCount,
    });
  }

  console.log('\n--- PRISMA MODEL TO DATABASE TABLE MAPPINGS ---');
  console.table(mappingResults);

  // Check unmapped DB tables
  const mappedTableNames = prismaModels.map(pm => pm.tableName);
  const unmappedDbTables = dbTables.filter(t => !mappedTableNames.includes(t));
  console.log('\n--- DATABASE TABLES NOT MAPPED TO PRISMA MODELS ---');
  console.log(unmappedDbTables);

  // Check unmapped Prisma models
  const unmappedPrismaModels = prismaModels.filter(pm => !dbTables.includes(pm.tableName));
  console.log('\n--- PRISMA MODELS NOT FOUND IN DATABASE ---');
  console.log(unmappedPrismaModels);

  await client.end();
}

mapAndReconcile().catch(err => {
  console.error(err);
  process.exit(1);
});
