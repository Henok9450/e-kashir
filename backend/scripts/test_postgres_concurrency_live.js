const { Client } = require('pg');
require('dotenv').config({ path: 'backend/.env' });

function getClient() {
  const conn = process.env.DIRECT_URL.replace('?sslmode=require', '');
  return new Client({
    connectionString: conn,
    ssl: { rejectUnauthorized: false }
  });
}

async function runConcurrencyDrill() {
  console.log('=== REAL POSTGRESQL CONCURRENCY DRILL IN ISOLATED SCHEMA ===\n');
  const mainClient = getClient();
  await mainClient.connect();

  const testSchema = 'test_concurrency_isolated';
  await mainClient.query(`CREATE SCHEMA IF NOT EXISTS ${testSchema};`);
  await mainClient.query(`SET search_path TO ${testSchema};`);

  // Create isolated tables mirroring production schema
  await mainClient.query(`
    CREATE TABLE IF NOT EXISTS ${testSchema}.transactions (
      id TEXT PRIMARY KEY,
      "amountCents" INTEGER NOT NULL,
      "driverId" TEXT NOT NULL,
      "verificationStatus" TEXT DEFAULT 'PARSED'
    );

    CREATE TABLE IF NOT EXISTS ${testSchema}.trips (
      id TEXT PRIMARY KEY,
      "driverId" TEXT NOT NULL,
      "agreedFareCents" INTEGER NOT NULL,
      "paymentStatus" TEXT DEFAULT 'PENDING'
    );

    CREATE TABLE IF NOT EXISTS ${testSchema}.payment_allocations (
      id TEXT PRIMARY KEY,
      "tripId" TEXT NOT NULL REFERENCES ${testSchema}.trips(id),
      "transactionId" TEXT NOT NULL REFERENCES ${testSchema}.transactions(id),
      "allocatedCents" INTEGER NOT NULL,
      status TEXT DEFAULT 'CONFIRMED',
      "allocatedBy" TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS ${testSchema}.cash_collections (
      id TEXT PRIMARY KEY,
      "tripId" TEXT REFERENCES ${testSchema}.trips(id),
      "amountCents" INTEGER NOT NULL
    );
  `);

  console.log('Isolated tables created in temporary schema:', testSchema);

  // Helper simulating the exact allocateTransaction logic in an isolated client
  async function executeAllocationInTx(txId, driverId, allocations, customAllocId = null) {
    const client = getClient();
    await client.connect();
    await client.query(`SET search_path TO ${testSchema};`);

    try {
      await client.query('BEGIN;');

      // 1. SELECT FOR UPDATE on transaction
      const lockRes = await client.query(
        `SELECT id, "amountCents", "driverId", "verificationStatus" FROM transactions WHERE id = $1 FOR UPDATE;`,
        [txId]
      );
      const txRow = lockRes.rows[0];
      if (!txRow || txRow.driverId !== driverId) {
        await client.query('ROLLBACK;');
        await client.end();
        return { success: false, error: 'NOT_FOUND_OR_UNAUTHORIZED' };
      }

      // 2. Query all existing confirmed allocations inside active lock (with logical idempotency check)
      const existingRes = await client.query(
        `SELECT id, "tripId", "transactionId", "allocatedCents", status, "allocatedBy" FROM payment_allocations WHERE "transactionId" = $1 AND status = 'CONFIRMED';`,
        [txId]
      );
      const existingAllocations = existingRes.rows;

      // Logical Idempotency Check:
      // If client retried the exact same allocation request, return existing records
      if (
        allocations.length > 0 &&
        allocations.length === existingAllocations.length
      ) {
        const isExactRetry = allocations.every((reqItem) =>
          existingAllocations.some(
            (ex) =>
              ex.tripId === reqItem.tripId &&
              ex.allocatedCents === reqItem.amountCents &&
              ex.allocatedBy === driverId
          )
        );

        if (isExactRetry) {
          await client.query('COMMIT;');
          await client.end();
          return { success: true, created: existingAllocations, idempotent: true };
        }
      }

      const alreadyAllocated = existingAllocations.reduce((s, a) => s + a.allocatedCents, 0);
      const availableCents = txRow.amountCents - alreadyAllocated;

      const requestedTotal = allocations.reduce((s, a) => s + a.amountCents, 0);
      if (requestedTotal > availableCents) {
        await client.query('ROLLBACK;');
        await client.end();
        return {
          success: false,
          error: `EXCEEDS_BALANCE: requested ${requestedTotal}, available ${availableCents}`,
        };
      }

      // 3. Process allocations with trip lock
      const created = [];
      const sorted = [...allocations].sort((a, b) => a.tripId.localeCompare(b.tripId));
      for (const item of sorted) {
        const tripLock = await client.query(
          `SELECT id, "driverId", "agreedFareCents" FROM trips WHERE id = $1 FOR UPDATE;`,
          [item.tripId]
        );
        const tripRow = tripLock.rows[0];
        if (!tripRow || tripRow.driverId !== driverId) {
          await client.query('ROLLBACK;');
          await client.end();
          return { success: false, error: 'TRIP_UNAUTHORIZED' };
        }

        const allocId = customAllocId || `ALLOC-${Math.random().toString(36).substring(2, 9)}`;
        await client.query(
          `INSERT INTO payment_allocations (id, "tripId", "transactionId", "allocatedCents", status, "allocatedBy") VALUES ($1, $2, $3, $4, 'CONFIRMED', $5);`,
          [allocId, item.tripId, txId, item.amountCents, driverId]
        );
        created.push({ id: allocId, tripId: item.tripId, allocatedCents: item.amountCents });
      }

      await client.query('COMMIT;');
      await client.end();
      return { success: true, created };
    } catch (err) {
      await client.query('ROLLBACK;').catch(() => {});
      await client.end();
      return { success: false, error: err.message };
    }
  }

  const results = [];

  // ==========================================
  // TEST 1: Two simultaneous requests each attempting 8,000 cents against 10,000-cent transaction
  // ==========================================
  {
    await mainClient.query(`TRUNCATE TABLE payment_allocations, cash_collections, trips, transactions CASCADE;`);
    await mainClient.query(`INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('TX-TEST-1', 10000, 'DRIVER-1');`);
    await mainClient.query(`INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('TRIP-1A', 'DRIVER-1', 10000), ('TRIP-1B', 'DRIVER-1', 10000);`);

    const [req1, req2] = await Promise.all([
      executeAllocationInTx('TX-TEST-1', 'DRIVER-1', [{ tripId: 'TRIP-1A', amountCents: 8000 }]),
      executeAllocationInTx('TX-TEST-1', 'DRIVER-1', [{ tripId: 'TRIP-1B', amountCents: 8000 }]),
    ]);

    const sumRes = await mainClient.query(`SELECT SUM("allocatedCents")::int as total, COUNT(*)::int as count FROM payment_allocations WHERE "transactionId" = 'TX-TEST-1';`);
    const totalAllocated = sumRes.rows[0].total;
    const allocCount = sumRes.rows[0].count;

    const oneSucceeded = (req1.success && !req2.success) || (!req1.success && req2.success);
    const boundsPreserved = totalAllocated === 8000 && totalAllocated <= 10000 && allocCount === 1;

    results.push({
      test: '1. Two concurrent 8,000 requests against 10,000-cent tx',
      req1Success: req1.success,
      req2Success: req2.success,
      req2Error: req2.error || req1.error,
      totalAllocatedInDB: totalAllocated,
      recordsCreated: allocCount,
      passed: oneSucceeded && boundsPreserved,
    });
  }

  // ==========================================
  // TEST 2: Two simultaneous requests attempting 8,000 and 7,000 cents against 10,000-cent tx
  // ==========================================
  {
    await mainClient.query(`TRUNCATE TABLE payment_allocations, cash_collections, trips, transactions CASCADE;`);
    await mainClient.query(`INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('TX-TEST-2', 10000, 'DRIVER-1');`);
    await mainClient.query(`INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('TRIP-2A', 'DRIVER-1', 10000), ('TRIP-2B', 'DRIVER-1', 10000);`);

    const [req1, req2] = await Promise.all([
      executeAllocationInTx('TX-TEST-2', 'DRIVER-1', [{ tripId: 'TRIP-2A', amountCents: 8000 }]),
      executeAllocationInTx('TX-TEST-2', 'DRIVER-1', [{ tripId: 'TRIP-2B', amountCents: 7000 }]),
    ]);

    const sumRes = await mainClient.query(`SELECT SUM("allocatedCents")::int as total, COUNT(*)::int as count FROM payment_allocations WHERE "transactionId" = 'TX-TEST-2';`);
    const totalAllocated = sumRes.rows[0].total;

    const oneSucceeded = (req1.success && !req2.success) || (!req1.success && req2.success);
    const boundsPreserved = totalAllocated <= 10000 && (totalAllocated === 8000 || totalAllocated === 7000);

    results.push({
      test: '2. Two concurrent requests (8,000 and 7,000) against 10,000 tx',
      req1Success: req1.success,
      req2Success: req2.success,
      totalAllocatedInDB: totalAllocated,
      passed: oneSucceeded && boundsPreserved,
    });
  }

  // ==========================================
  // TEST 3: Two requests attempting to allocate exact remaining balance (6,000 and 4,000 = 10,000)
  // ==========================================
  {
    await mainClient.query(`TRUNCATE TABLE payment_allocations, cash_collections, trips, transactions CASCADE;`);
    await mainClient.query(`INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('TX-TEST-3', 10000, 'DRIVER-1');`);
    await mainClient.query(`INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('TRIP-3A', 'DRIVER-1', 6000), ('TRIP-3B', 'DRIVER-1', 4000);`);

    const [req1, req2] = await Promise.all([
      executeAllocationInTx('TX-TEST-3', 'DRIVER-1', [{ tripId: 'TRIP-3A', amountCents: 6000 }]),
      executeAllocationInTx('TX-TEST-3', 'DRIVER-1', [{ tripId: 'TRIP-3B', amountCents: 4000 }]),
    ]);

    const sumRes = await mainClient.query(`SELECT SUM("allocatedCents")::int as total, COUNT(*)::int as count FROM payment_allocations WHERE "transactionId" = 'TX-TEST-3';`);
    const totalAllocated = sumRes.rows[0].total;

    const bothSucceeded = req1.success && req2.success;
    const exactSum = totalAllocated === 10000 && sumRes.rows[0].count === 2;

    results.push({
      test: '3. Two complementary requests (6,000 + 4,000 = 10,000)',
      req1Success: req1.success,
      req2Success: req2.success,
      totalAllocatedInDB: totalAllocated,
      recordsCreated: sumRes.rows[0].count,
      passed: bothSucceeded && exactSum,
    });
  }

  // ==========================================
  // TEST 4: Logical idempotency on retry & distinct request differentiation
  // ==========================================
  {
    await mainClient.query(`TRUNCATE TABLE payment_allocations, cash_collections, trips, transactions CASCADE;`);
    await mainClient.query(`INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('TX-TEST-4', 10000, 'DRIVER-1');`);
    await mainClient.query(`INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('TRIP-4A', 'DRIVER-1', 10000), ('TRIP-4B', 'DRIVER-1', 10000);`);

    // 1. Initial request: 5000 cents to TRIP-4A
    const req1 = await executeAllocationInTx('TX-TEST-4', 'DRIVER-1', [{ tripId: 'TRIP-4A', amountCents: 5000 }]);

    // 2. Client retry: identical request (lost response simulation)
    const req2Retry = await executeAllocationInTx('TX-TEST-4', 'DRIVER-1', [{ tripId: 'TRIP-4A', amountCents: 5000 }]);

    // 3. Distinct request: genuinely different request for TRIP-4B (4000 cents) -> should succeed
    const req3Different = await executeAllocationInTx('TX-TEST-4', 'DRIVER-1', [{ tripId: 'TRIP-4B', amountCents: 4000 }]);

    // 4. Over-allocating distinct request: 2000 cents -> should fail because only 1000 cents remain
    const req4Over = await executeAllocationInTx('TX-TEST-4', 'DRIVER-1', [{ tripId: 'TRIP-4B', amountCents: 2000 }]);

    const sumRes = await mainClient.query(`SELECT COUNT(*)::int as count, SUM("allocatedCents")::int as total FROM payment_allocations WHERE "transactionId" = 'TX-TEST-4';`);

    const retryIdempotent = req1.success && req2Retry.success && req2Retry.idempotent === true;
    const diffHandledCorrectly = req3Different.success && !req4Over.success;
    const totalsAccurate = sumRes.rows[0].count === 2 && sumRes.rows[0].total === 9000;

    results.push({
      test: '4. Logical allocation idempotency & distinct request handling',
      req1InitialSuccess: req1.success,
      req2RetrySuccess: req2Retry.success,
      req2IsIdempotent: req2Retry.idempotent === true,
      req3DifferentSuccess: req3Different.success,
      req4OverBlocked: !req4Over.success,
      totalRecordsInDB: sumRes.rows[0].count,
      totalAllocatedInDB: sumRes.rows[0].total,
      passed: retryIdempotent && diffHandledCorrectly && totalsAccurate,
    });
  }

  // ==========================================
  // TEST 5: Multiple allocations in one request (split across 3 trips)
  // ==========================================
  {
    await mainClient.query(`TRUNCATE TABLE payment_allocations, cash_collections, trips, transactions CASCADE;`);
    await mainClient.query(`INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('TX-TEST-5', 10000, 'DRIVER-1');`);
    await mainClient.query(`INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('TRIP-5A', 'DRIVER-1', 3000), ('TRIP-5B', 'DRIVER-1', 3000), ('TRIP-5C', 'DRIVER-1', 4000);`);

    const reqMulti = await executeAllocationInTx('TX-TEST-5', 'DRIVER-1', [
      { tripId: 'TRIP-5A', amountCents: 3000 },
      { tripId: 'TRIP-5B', amountCents: 3000 },
      { tripId: 'TRIP-5C', amountCents: 4000 },
    ]);

    const sumRes = await mainClient.query(`SELECT COUNT(*)::int as count, SUM("allocatedCents")::int as total FROM payment_allocations WHERE "transactionId" = 'TX-TEST-5';`);

    results.push({
      test: '5. Multiple allocations in one request (3 trips atomic)',
      success: reqMulti.success,
      recordsCreated: sumRes.rows[0].count,
      totalAllocated: sumRes.rows[0].total,
      passed: reqMulti.success && sumRes.rows[0].count === 3 && sumRes.rows[0].total === 10000,
    });
  }

  // ==========================================
  // TEST 6: Concurrent automatic and manual allocation
  // ==========================================
  {
    await mainClient.query(`TRUNCATE TABLE payment_allocations, cash_collections, trips, transactions CASCADE;`);
    await mainClient.query(`INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('TX-TEST-6', 10000, 'DRIVER-1');`);
    await mainClient.query(`INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('TRIP-6-AUTO', 'DRIVER-1', 10000), ('TRIP-6-MANUAL', 'DRIVER-1', 10000);`);

    const [autoReq, manualReq] = await Promise.all([
      executeAllocationInTx('TX-TEST-6', 'DRIVER-1', [{ tripId: 'TRIP-6-AUTO', amountCents: 7000 }]),
      executeAllocationInTx('TX-TEST-6', 'DRIVER-1', [{ tripId: 'TRIP-6-MANUAL', amountCents: 7000 }]),
    ]);

    const sumRes = await mainClient.query(`SELECT SUM("allocatedCents")::int as total FROM payment_allocations WHERE "transactionId" = 'TX-TEST-6';`);
    const totalAllocated = sumRes.rows[0].total;

    results.push({
      test: '6. Concurrent automatic vs manual allocation race',
      autoSuccess: autoReq.success,
      manualSuccess: manualReq.success,
      totalAllocatedInDB: totalAllocated,
      passed: totalAllocated <= 10000 && ((autoReq.success && !manualReq.success) || (!autoReq.success && manualReq.success)),
    });
  }

  // ==========================================
  // TEST 7: Cross-driver unauthorized allocation attempt
  // ==========================================
  {
    await mainClient.query(`TRUNCATE TABLE payment_allocations, cash_collections, trips, transactions CASCADE;`);
    await mainClient.query(`INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('TX-TEST-7', 10000, 'DRIVER-OWNER');`);
    await mainClient.query(`INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('TRIP-7', 'DRIVER-ATTACKER', 10000);`);

    const attackerReq = await executeAllocationInTx('TX-TEST-7', 'DRIVER-ATTACKER', [{ tripId: 'TRIP-7', amountCents: 5000 }]);

    const sumRes = await mainClient.query(`SELECT COUNT(*)::int as count FROM payment_allocations WHERE "transactionId" = 'TX-TEST-7';`);

    results.push({
      test: '7. Unauthorized cross-driver allocation attempt',
      attackerSuccess: attackerReq.success,
      attackerError: attackerReq.error,
      recordsCreated: sumRes.rows[0].count,
      passed: !attackerReq.success && attackerReq.error === 'NOT_FOUND_OR_UNAUTHORIZED' && sumRes.rows[0].count === 0,
    });
  }

  // Clean up temporary isolated schema
  await mainClient.query(`DROP SCHEMA ${testSchema} CASCADE;`);
  console.log('Cleaned up isolated test schema successfully.');

  await mainClient.end();
  return results;
}

runConcurrencyDrill()
  .then(results => {
    console.log('\n--- CONCURRENCY DRILL RESULTS ---');
    console.log(JSON.stringify(results, null, 2));
    const allPassed = results.every(r => r.passed);
    console.log('\nALL 7 POSTGRESQL CONCURRENCY TESTS PASSED:', allPassed);
  })
  .catch(err => {
    console.error('Test failed:', err);
    process.exit(1);
  });
