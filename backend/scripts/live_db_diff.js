const { execSync } = require('child_process');
const path = require('path');
const dotenv = require('dotenv');

dotenv.config({ path: path.join(__dirname, '..', '.env') });

const dbUrl = process.env.DATABASE_URL;
if (!dbUrl) {
  console.error('DATABASE_URL not found in backend/.env');
  process.exit(1);
}

// Remove connection_limit & pgbouncer flags for migrate diff command if needed
const cleanUrl = dbUrl.replace('&connection_limit=5', '');

console.log('--- EXECUTING GENUINE LIVE DATABASE DIFF ---');
console.log('Source 1: Live Supabase Database (via DATABASE_URL)');
console.log('Source 2: backend/prisma/schema.prisma');

try {
  const cmd = `node ./node_modules/prisma/build/index.js migrate diff --from-url "${cleanUrl}" --to-schema-datamodel prisma/schema.prisma --script`;
  const output = execSync(cmd, { cwd: path.join(__dirname, '..'), encoding: 'utf-8', stdio: ['pipe', 'pipe', 'pipe'] });
  console.log('\n--- DIFF SCRIPT OUTPUT ---');
  if (!output.trim()) {
    console.log('GENUINE LIVE RESULT: ZERO SCHEMA DRIFT DETECTED between live Supabase DB and schema.prisma!');
  } else {
    console.log('DIFFERENCES DETECTED:');
    console.log(output);
  }
} catch (err) {
  console.error('Diff Execution Error:');
  if (err.stdout) console.log('STDOUT:\n', err.stdout);
  if (err.stderr) console.error('STDERR:\n', err.stderr);
}
