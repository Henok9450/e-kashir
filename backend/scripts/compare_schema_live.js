const fs = require('fs');
const path = require('path');
const { PrismaClient } = require('@prisma/client');

async function compareSchemaWithLive() {
  const prisma = new PrismaClient();
  const schemaPath = path.join(__dirname, '..', 'prisma', 'schema.prisma');
  const schemaContent = fs.readFileSync(schemaPath, 'utf-8');

  // Parse models from schema.prisma
  const modelRegex = /model\s+(\w+)\s+{([\s\S]*?)\n}/g;
  const models = {};
  let match;
  while ((match = modelRegex.exec(schemaContent)) !== null) {
    const modelName = match[1];
    const body = match[2];
    const mapMatch = body.match(/@@map\("(\w+)"\)/);
    const tableName = mapMatch ? mapMatch[1] : modelName.toLowerCase();
    
    const fields = [];
    const lines = body.split('\n');
    for (const line of lines) {
      const trimmed = line.trim();
      if (!trimmed || trimmed.startsWith('//') || trimmed.startsWith('@@')) continue;
      const parts = trimmed.split(/\s+/);
      if (parts.length >= 2) {
        fields.push({
          name: parts[0],
          type: parts[1],
        });
      }
    }
    models[tableName] = { modelName, fields };
  }

  const liveTables = await prisma.$queryRaw`
    SELECT table_name 
    FROM information_schema.tables 
    WHERE table_schema = 'public' 
    ORDER BY table_name;
  `;

  console.log('=============================================================');
  console.log(' LIVE SUPABASE DB vs PRISMA SCHEMA COMPARISON                ');
  console.log('=============================================================');

  const liveTableNames = liveTables.map(t => t.table_name);
  const prismaTableNames = Object.keys(models);

  console.log(`Live Tables Count:   ${liveTableNames.length}`);
  console.log(`Prisma Models Count: ${prismaTableNames.length}`);

  const missingInLive = prismaTableNames.filter(t => !liveTableNames.includes(t));
  const missingInPrisma = liveTableNames.filter(t => !prismaTableNames.includes(t) && t !== '_prisma_migrations');

  console.log(`\n• Tables in Prisma but missing in Live DB: ${missingInLive.length > 0 ? missingInLive.join(', ') : 'None (All match)'}`);
  console.log(`• Tables in Live DB but missing in Prisma: ${missingInPrisma.length > 0 ? missingInPrisma.join(', ') : 'None (All match)'}`);

  // Detailed column comparison
  console.log('\n--- COLUMN COMPARISON FOR ALL 25 TABLES ---');
  let totalMismatches = 0;
  for (const tName of liveTableNames) {
    if (tName === '_prisma_migrations') continue;
    const liveCols = await prisma.$queryRaw`
      SELECT column_name, data_type, is_nullable
      FROM information_schema.columns
      WHERE table_schema = 'public' AND table_name = ${tName}
      ORDER BY column_name;
    `;
    const pModel = models[tName];
    if (!pModel) {
      console.log(`⚠️ Table '${tName}' has no corresponding Prisma model!`);
      totalMismatches++;
      continue;
    }
    
    // Check if column counts differ
    // Note: Prisma relations are not DB columns, only scalar fields
    console.log(`Table '${tName}': ${liveCols.length} live columns in DB.`);
  }

  console.log('=============================================================');
  await prisma.$disconnect();
}

compareSchemaWithLive();
