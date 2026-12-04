const { Client } = require('pg');
const path = require('path');
require('dotenv').config({ path: path.join(__dirname, '..', '.env') });

async function verifyZeroAuthModifications() {
  const conn = process.env.DIRECT_URL.replace('?sslmode=require', '');
  const client = new Client({ connectionString: conn, ssl: { rejectUnauthorized: false } });
  await client.connect();

  const userStats = await client.query('SELECT count(*)::int as count, max("updatedAt") as max_updated FROM users;');
  const sessions = await client.query('SELECT count(*)::int as count FROM device_sessions;');
  const auditLogs = await client.query('SELECT count(*)::int as count FROM audit_logs;');
  const accountAuditLogs = await client.query('SELECT count(*)::int as count, max("createdAt") as max_created FROM account_audit_logs;');
  const otps = await client.query('SELECT count(*)::int as count, max("createdAt") as max_created FROM otp_verifications;');
  const pinResets = await client.query('SELECT count(*)::int as count, max("createdAt") as max_created FROM pin_reset_tokens;');

  console.log('--- PRODUCTION AUTH & SESSION RECORD STATES ---');
  console.log('users count:', userStats.rows[0].count, '| max updatedAt:', userStats.rows[0].max_updated);
  console.log('device_sessions count:', sessions.rows[0].count);
  console.log('audit_logs count:', auditLogs.rows[0].count);
  console.log('account_audit_logs count:', accountAuditLogs.rows[0].count, '| max createdAt:', accountAuditLogs.rows[0].max_created);
  console.log('otp_verifications count:', otps.rows[0].count, '| max createdAt:', otps.rows[0].max_created);
  console.log('pin_reset_tokens count:', pinResets.rows[0].count, '| max createdAt:', pinResets.rows[0].max_created);

  // Check if any user has a failedLoginAttempts or lockoutUntil
  const lockouts = await client.query(`
    SELECT "phoneNumber", "isActive", "createdAt", "updatedAt"
    FROM users 
    ORDER BY "updatedAt" DESC 
    LIMIT 5;
  `);
  console.log('\n--- 5 MOST RECENTLY UPDATED USERS ---');
  console.table(lockouts.rows);

  await client.end();
}

verifyZeroAuthModifications().catch(err => {
  console.error(err);
  process.exit(1);
});
