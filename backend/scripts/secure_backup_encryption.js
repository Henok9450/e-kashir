const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { Client } = require('pg');
require('dotenv').config({ path: 'backend/.env' });

async function secureBackupAndTestRestoration() {
  console.log('=== RIDELEDGER SECURE BACKUP ENCRYPTION & RESTORATION DRILL ===\n');

  const backupsDir = path.join(__dirname, '..', 'backups');
  const secretsDir = path.join(process.env.USERPROFILE || 'C:\\Users\\Administrator', '.gemini', 'antigravity', 'secrets');
  if (!fs.existsSync(secretsDir)) {
    fs.mkdirSync(secretsDir, { recursive: true });
  }
  const sourceBackup = path.join(backupsDir, 'rideledger_prod_backup_2026-11-24T08-51-53-847Z.json');
  const encryptedBackup = path.join(backupsDir, 'rideledger_prod_backup_2026-11-24T08-51-53-847Z.json.enc');
  const keyFile = path.join(secretsDir, 'rideledger_backup_aes256.key');

  if (!fs.existsSync(sourceBackup)) {
    throw new Error(`Source backup not found at ${sourceBackup}`);
  }

  // 1. Generate or load 256-bit AES encryption key in dedicated secrets directory (strictly separated from backups)
  let encryptionKey;
  if (fs.existsSync(keyFile)) {
    encryptionKey = Buffer.from(fs.readFileSync(keyFile, 'utf8').trim(), 'hex');
    console.log(`1. Loaded existing 256-bit AES key from dedicated secure directory (${keyFile})`);
  } else {
    encryptionKey = crypto.randomBytes(32); // 256-bit key
    fs.writeFileSync(keyFile, encryptionKey.toString('hex'), { mode: 0o600 });
    console.log(`1. Generated secure 256-bit AES key in dedicated secure directory (${keyFile})`);
  }

  // 2. Encrypt using AES-256-GCM
  const plaintext = fs.readFileSync(sourceBackup);
  const iv = crypto.randomBytes(12); // 96-bit IV for GCM
  const cipher = crypto.createCipheriv('aes-256-gcm', encryptionKey, iv);

  const ciphertext = Buffer.concat([cipher.update(plaintext), cipher.final()]);
  const authTag = cipher.getAuthTag(); // 128-bit authentication tag

  // Package encrypted payload: IV (12 bytes) + AuthTag (16 bytes) + Ciphertext
  const encryptedPayload = Buffer.concat([iv, authTag, ciphertext]);
  fs.writeFileSync(encryptedBackup, encryptedPayload, { mode: 0o600 });
  console.log(`2. Successfully encrypted backup with AES-256-GCM (size: ${encryptedPayload.length} bytes)`);

  // 3. Decrypt in-memory to verify authenticity and integrity
  const readPayload = fs.readFileSync(encryptedBackup);
  const readIv = readPayload.subarray(0, 12);
  const readAuthTag = readPayload.subarray(12, 28);
  const readCiphertext = readPayload.subarray(28);

  const decipher = crypto.createDecipheriv('aes-256-gcm', encryptionKey, readIv);
  decipher.setAuthTag(readAuthTag);

  const decryptedPlaintext = Buffer.concat([decipher.update(readCiphertext), decipher.final()]);
  const decryptedObj = JSON.parse(decryptedPlaintext.toString('utf8'));
  console.log('3. In-memory decryption & authentication tag verification: SUCCESSFUL');
  console.log(`   Exported source: ${decryptedObj.source}, Table count: ${Object.keys(decryptedObj.data || {}).length}`);

  // 4. Test Restoration into disposable PostgreSQL schema
  const conn = process.env.DIRECT_URL.replace('?sslmode=require', '');
  const client = new Client({
    connectionString: conn,
    ssl: { rejectUnauthorized: false }
  });
  await client.connect();

  const tempSchema = 'restoration_encrypted_drill_temp';
  await client.query(`CREATE SCHEMA IF NOT EXISTS ${tempSchema};`);
  await client.query(`SET search_path TO ${tempSchema};`);

  // Create isolated users table in temp schema
  await client.query(`
    CREATE TABLE IF NOT EXISTS ${tempSchema}.users (
      id TEXT PRIMARY KEY,
      "phoneNumber" TEXT NOT NULL,
      "fullName" TEXT NOT NULL,
      role TEXT NOT NULL
    );
    CREATE TABLE IF NOT EXISTS ${tempSchema}.trips (
      id TEXT PRIMARY KEY,
      "driverId" TEXT NOT NULL,
      "agreedFareCents" INTEGER NOT NULL
    );
    CREATE TABLE IF NOT EXISTS ${tempSchema}.transactions (
      id TEXT PRIMARY KEY,
      "driverId" TEXT NOT NULL,
      "amountCents" INTEGER NOT NULL
    );
  `);

  // Insert decrypted records into temp tables
  for (const u of decryptedObj.data.users) {
    await client.query(
      `INSERT INTO ${tempSchema}.users (id, "phoneNumber", "fullName", role) VALUES ($1, $2, $3, $4);`,
      [u.id, u.phoneNumber, u.fullName, u.role]
    );
  }

  for (const t of decryptedObj.data.trips) {
    await client.query(
      `INSERT INTO ${tempSchema}.trips (id, "driverId", "agreedFareCents") VALUES ($1, $2, $3);`,
      [t.id, t.driverId, t.agreedFareCents || 0]
    );
  }

  for (const tx of decryptedObj.data.transactions) {
    await client.query(
      `INSERT INTO ${tempSchema}.transactions (id, "driverId", "amountCents") VALUES ($1, $2, $3);`,
      [tx.id, tx.driverId, tx.amountCents]
    );
  }

  const userCount = await client.query(`SELECT COUNT(*)::int as count FROM ${tempSchema}.users;`);
  const tripCount = await client.query(`SELECT COUNT(*)::int as count FROM ${tempSchema}.trips;`);
  const txCount = await client.query(`SELECT COUNT(*)::int as count FROM ${tempSchema}.transactions;`);

  console.log('4. Restored counts in disposable PostgreSQL schema:');
  console.log(`   Users: ${userCount.rows[0].count} (Expected: ${decryptedObj.data.users.length})`);
  console.log(`   Trips: ${tripCount.rows[0].count} (Expected: ${decryptedObj.data.trips.length})`);
  console.log(`   Transactions: ${txCount.rows[0].count} (Expected: ${decryptedObj.data.transactions.length})`);

  // Clean up disposable schema
  await client.query(`DROP SCHEMA ${tempSchema} CASCADE;`);
  console.log('5. Disposable schema cleanly dropped. Zero production impact.');

  await client.end();

  const success = (
    userCount.rows[0].count === decryptedObj.data.users.length &&
    tripCount.rows[0].count === decryptedObj.data.trips.length &&
    txCount.rows[0].count === decryptedObj.data.transactions.length
  );

  return {
    encryptedFile: encryptedBackup,
    keyFile: keyFile,
    fileSize: encryptedPayload.length,
    algorithm: 'AES-256-GCM (12-byte IV, 16-byte tag)',
    restorationVerified: success,
  };
}

secureBackupAndTestRestoration()
  .then(res => {
    console.log('\n--- BACKUP ENCRYPTION & RESTORATION RESULTS ---');
    console.log(JSON.stringify(res, null, 2));
    console.log('\nBACKUP ENCRYPTION & RESTORATION PASSED:', res.restorationVerified);
  })
  .catch(err => {
    console.error('Backup drill failed:', err);
    process.exit(1);
  });
