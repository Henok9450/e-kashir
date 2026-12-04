const { Client } = require('pg');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
require('dotenv').config({ path: 'backend/.env' });

async function verifyPrismaReadiness() {
  console.log('=== GATE 2: PRISMA MIGRATION READINESS AUDIT ===\n');

  // 1. Confirm 0_init is the only migration present
  const migrationsDir = path.join(__dirname, '..', 'prisma', 'migrations');
  const dirs = fs.readdirSync(migrationsDir).filter(f => {
    return fs.statSync(path.join(migrationsDir, f)).isDirectory();
  });
  console.log('1. Migrations found in prisma/migrations:', dirs);
  const onlyZeroInit = dirs.length === 1 && dirs[0] === '0_init';
  console.log(`   Is 0_init the only migration folder? ${onlyZeroInit}`);

  // 2. Verify migration checksum against production _prisma_migrations
  const migrationSqlPath = path.join(migrationsDir, '0_init', 'migration.sql');
  const fileBuffer = fs.readFileSync(migrationSqlPath);
  const localChecksum = crypto.createHash('sha256').update(fileBuffer).digest('hex');
  console.log('   Local migration.sql sha256 checksum:', localChecksum);

  const cleanConn = process.env.DIRECT_URL.replace('?sslmode=require', '');
  const client = new Client({
    connectionString: cleanConn,
    ssl: { rejectUnauthorized: false }
  });
  await client.connect();

  const migQuery = await client.query(`
    SELECT id, checksum, migration_name, finished_at, rolled_back_at, applied_steps_count
    FROM _prisma_migrations;
  `);

  console.log('2. Live database _prisma_migrations record:');
  console.log(migQuery.rows);

  const dbChecksum = migQuery.rows[0]?.checksum;
  const checksumMatch = localChecksum === dbChecksum;
  console.log(`   Local Checksum: ${localChecksum}`);
  console.log(`   DB Checksum:    ${dbChecksum}`);
  console.log(`   Checksum match: ${checksumMatch}`);

  // 3. Schema Datasource directUrl check in backend/prisma/schema.prisma
  const schemaContent = fs.readFileSync(path.join(__dirname, '..', 'prisma', 'schema.prisma'), 'utf8');
  const hasDirectUrl = schemaContent.includes('directUrl = env("DIRECT_URL")');
  const hasDbUrl = schemaContent.includes('url      = env("DATABASE_URL")');
  console.log('\n3. Datasource configuration in schema.prisma:');
  console.log(`   Has url = env("DATABASE_URL"):      ${hasDbUrl}`);
  console.log(`   Has directUrl = env("DIRECT_URL"):  ${hasDirectUrl}`);

  // 4. Connection URLs in backend/.env
  const dbUrl = process.env.DATABASE_URL;
  const dirUrl = process.env.DIRECT_URL;
  const parsedDb = new URL(dbUrl);
  const parsedDir = new URL(dirUrl);
  console.log('\n4. Active connection URLs:');
  console.log(`   DATABASE_URL host: ${parsedDb.hostname}, port: ${parsedDb.port}, path: ${parsedDb.pathname}`);
  console.log(`   DIRECT_URL   host: ${parsedDir.hostname}, port: ${parsedDir.port}, path: ${parsedDir.pathname}`);

  await client.end();
}

verifyPrismaReadiness().catch(err => {
  console.error('Audit failed:', err);
  process.exit(1);
});
