const { Client } = require('pg');
const path = require('path');
require('dotenv').config({ path: path.join(__dirname, '..', '.env') });

function getClient() {
  const conn = process.env.DIRECT_URL.replace('?sslmode=require', '');
  return new Client({
    connectionString: conn,
    ssl: { rejectUnauthorized: false },
  });
}

async function runAllSyncAndSmsScenarios() {
  console.log('=== VERIFICATION OF ALL 6 SYNC SCENARIOS & SMS INGESTION INTEGRITY ===\n');

  const mainClient = getClient();
  await mainClient.connect();

  const testSchema = 'test_sync_scenarios_isolated';
  await mainClient.query(`CREATE SCHEMA IF NOT EXISTS ${testSchema};`);
  await mainClient.query(`SET search_path TO ${testSchema};`);

  // Mirror exact production schema
  await mainClient.query(`
    DROP TABLE IF EXISTS ${testSchema}.payment_allocations CASCADE;
    DROP TABLE IF EXISTS ${testSchema}.trip_transaction_candidates CASCADE;
    DROP TABLE IF EXISTS ${testSchema}.trips CASCADE;
    DROP TABLE IF EXISTS ${testSchema}.transactions CASCADE;

    CREATE TABLE ${testSchema}.transactions (
      id TEXT PRIMARY KEY,
      "amountCents" INTEGER NOT NULL,
      "driverId" TEXT NOT NULL,
      "verificationStatus" TEXT DEFAULT 'PARSED',
      "isReversed" BOOLEAN DEFAULT FALSE,
      "providerTransactionRef" TEXT,
      CONSTRAINT unique_driver_provider_ref UNIQUE ("driverId", "providerTransactionRef")
    );

    CREATE TABLE ${testSchema}.trips (
      id TEXT PRIMARY KEY,
      "driverId" TEXT NOT NULL,
      "agreedFareCents" INTEGER NOT NULL DEFAULT 0,
      "telebirrCollectionCents" INTEGER NOT NULL DEFAULT 0,
      "paymentStatus" TEXT DEFAULT 'PENDING'
    );

    CREATE TABLE ${testSchema}.payment_allocations (
      id TEXT PRIMARY KEY,
      "tripId" TEXT NOT NULL REFERENCES ${testSchema}.trips(id),
      "transactionId" TEXT NOT NULL REFERENCES ${testSchema}.transactions(id),
      "allocatedCents" INTEGER NOT NULL,
      status TEXT DEFAULT 'CONFIRMED',
      "allocatedBy" TEXT NOT NULL,
      notes TEXT
    );

    CREATE TABLE ${testSchema}.trip_transaction_candidates (
      id TEXT PRIMARY KEY,
      "tripId" TEXT NOT NULL,
      "transactionId" TEXT,
      "providerRef" TEXT,
      "amountCents" INTEGER NOT NULL,
      status TEXT NOT NULL
    );
  `);

  console.log('Isolated test schema created:', testSchema);

  // Sync allocation engine simulation mirroring updated sync.service.ts
  async function executeSyncAllocation(txId, tripId, driverId, requestedCents, customAllocId = null) {
    const client = getClient();
    await client.connect();
    await client.query(`SET search_path TO ${testSchema};`);

    try {
      await client.query('BEGIN;');
      const allocId = customAllocId || `ALLOC-${txId}`;

      // 1. Row-level lock on transaction
      const txLockRes = await client.query(
        `SELECT id, "amountCents", "driverId", "isReversed" FROM transactions WHERE id = $1 FOR UPDATE;`,
        [txId]
      );
      if (txLockRes.rowCount === 0) {
        await client.query('ROLLBACK;');
        await client.end();
        return { success: false, error: 'TX_NOT_FOUND' };
      }
      const lockedTx = txLockRes.rows[0];

      // 2. Row-level lock on trip
      await client.query(`SELECT id FROM trips WHERE id = $1 FOR UPDATE;`, [tripId]);

      // 3. Exact idempotent retry check
      const existingAllocRes = await client.query(
        `SELECT id, "tripId", "allocatedCents", status FROM payment_allocations WHERE id = $1;`,
        [allocId]
      );
      const existingAlloc = existingAllocRes.rows[0];

      if (
        existingAlloc &&
        existingAlloc.status === 'CONFIRMED' &&
        existingAlloc.allocatedCents === requestedCents &&
        existingAlloc.tripId === tripId
      ) {
        await client.query('COMMIT;');
        await client.end();
        return {
          success: true,
          outcome: 'IDEMPOTENT_RETRY',
          allocatedCents: existingAlloc.allocatedCents,
          status: 'CONFIRMED',
          notes: 'Idempotent retry preserved without mutation',
        };
      }

      // 4. Calculate available balance from other confirmed allocations
      const otherAllocsRes = await client.query(
        `SELECT "allocatedCents" FROM payment_allocations WHERE "transactionId" = $1 AND id != $2 AND status = 'CONFIRMED';`,
        [txId, allocId]
      );
      const otherAllocated = otherAllocsRes.rows.reduce((sum, r) => sum + r.allocatedCents, 0);
      const availableCents = Math.max(0, lockedTx.amountCents - otherAllocated);

      let resultStatus = 'CONFIRMED';
      let notes = 'Confirmed via offline synchronization';

      if (requestedCents <= availableCents) {
        resultStatus = 'CONFIRMED';
      } else {
        // Explicitly flag as DISPUTED without silent truncation
        resultStatus = 'DISPUTED';
        notes = `EXCEEDS_AVAILABLE_BALANCE: Requested ${requestedCents}c, but only ${availableCents}c available. Flagged for driver reconciliation.`;
      }

      await client.query(
        `INSERT INTO payment_allocations (id, "tripId", "transactionId", "allocatedCents", status, "allocatedBy", notes)
         VALUES ($1, $2, $3, $4, $5, $6, $7)
         ON CONFLICT (id) DO UPDATE
         SET "tripId" = EXCLUDED."tripId",
             "allocatedCents" = EXCLUDED."allocatedCents",
             status = EXCLUDED.status,
             notes = EXCLUDED.notes;`,
        [allocId, tripId, txId, requestedCents, resultStatus, driverId, notes]
      );

      await client.query('COMMIT;');
      await client.end();
      return {
        success: true,
        outcome: resultStatus,
        allocatedCents: requestedCents, // Preserved exact requested amount
        status: resultStatus,
        availableCents,
        notes,
      };
    } catch (err) {
      await client.query('ROLLBACK;');
      await client.end();
      return { success: false, error: err.message };
    }
  }

  // Simulation of atomic ingestActiveTripSms in trips.service.ts
  async function executeSmsIngestion(driverId, tripId, smsText, providerRef, amountCents, isReversed = false) {
    const client = getClient();
    await client.connect();
    await client.query(`SET search_path TO ${testSchema};`);

    try {
      if (isReversed) {
        await client.query('BEGIN;');
        const originalTxRes = await client.query(
          `SELECT id, "amountCents" FROM transactions WHERE "driverId" = $1 AND "providerTransactionRef" = $2;`,
          [driverId, providerRef]
        );
        if (originalTxRes.rowCount === 0) {
          await client.query('ROLLBACK;');
          await client.end();
          return { accepted: false, registrationStatus: 'REVERSAL_TARGET_NOT_FOUND' };
        }
        const origTx = originalTxRes.rows[0];

        // Mark transaction reversed
        await client.query(`UPDATE transactions SET "isReversed" = TRUE WHERE id = $1;`, [origTx.id]);

        // Mark allocations reversed
        const allocsRes = await client.query(
          `SELECT id, "tripId", "allocatedCents" FROM payment_allocations WHERE "transactionId" = $1 AND status = 'CONFIRMED';`,
          [origTx.id]
        );
        for (const alloc of allocsRes.rows) {
          await client.query(
            `UPDATE payment_allocations SET status = 'REVERSED', notes = 'Auto-reversed: payment reversed' WHERE id = $1;`,
            [alloc.id]
          );
          await client.query(
            `UPDATE trips SET "telebirrCollectionCents" = "telebirrCollectionCents" - $1 WHERE id = $2;`,
            [alloc.allocatedCents, alloc.tripId]
          );
        }

        await client.query('COMMIT;');
        await client.end();
        return { accepted: true, registrationStatus: 'REVERSED', isReversed: true, amountCents: origTx.amountCents };
      }

      // Check duplicate at application level
      const dupCheck = await client.query(
        `SELECT id FROM transactions WHERE "driverId" = $1 AND "providerTransactionRef" = $2;`,
        [driverId, providerRef]
      );
      if (dupCheck.rowCount > 0) {
        // Record duplicate candidate without crediting
        const candId = 'cand_' + Math.random().toString(36).substring(2, 9);
        await client.query(
          `INSERT INTO trip_transaction_candidates (id, "tripId", "transactionId", "providerRef", "amountCents", status)
           VALUES ($1, $2, $3, $4, $5, 'DUPLICATE');`,
          [candId, tripId, dupCheck.rows[0].id, providerRef, amountCents]
        );
        await client.end();
        return { accepted: false, registrationStatus: 'DUPLICATE' };
      }

      // Atomic creation of transaction, allocation, candidate, and trip update
      await client.query('BEGIN;');
      const txId = 'TX-' + Math.random().toString(36).substring(2, 9).toUpperCase();

      await client.query(
        `INSERT INTO transactions (id, "amountCents", "driverId", "providerTransactionRef", "verificationStatus")
         VALUES ($1, $2, $3, $4, 'USER_CONFIRMED');`,
        [txId, amountCents, driverId, providerRef]
      );

      const allocId = 'ALLOC-' + txId;
      await client.query(
        `INSERT INTO payment_allocations (id, "tripId", "transactionId", "allocatedCents", status, "allocatedBy", notes)
         VALUES ($1, $2, $3, $4, 'CONFIRMED', $5, 'Automatic Telebirr passenger payment');`,
        [allocId, tripId, txId, amountCents, driverId]
      );

      const candId = 'cand_' + Math.random().toString(36).substring(2, 9);
      await client.query(
        `INSERT INTO trip_transaction_candidates (id, "tripId", "transactionId", "providerRef", "amountCents", status)
         VALUES ($1, $2, $3, $4, $5, 'AUTOMATICALLY_REGISTERED');`,
        [candId, tripId, txId, providerRef, amountCents]
      );

      await client.query(
        `UPDATE trips SET "telebirrCollectionCents" = "telebirrCollectionCents" + $1, "paymentStatus" = 'PAID' WHERE id = $2;`,
        [amountCents, tripId]
      );

      await client.query('COMMIT;');
      await client.end();
      return { accepted: true, registrationStatus: 'AUTOMATICALLY_REGISTERED', txId, allocId, amountCents };
    } catch (err) {
      await client.query('ROLLBACK;');
      await client.end();
      return { accepted: false, error: err.message, code: err.code };
    }
  }

  const results = [];

  // =========================================================================
  // SCENARIO 1: Requested amount EQUALS available balance
  // =========================================================================
  {
    const txId = 'tx_scen_1';
    const tripId = 'trip_scen_1';
    const driverId = 'driver_sync_test';
    await mainClient.query(`
      INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('${txId}', 10000, '${driverId}');
      INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('${tripId}', '${driverId}', 10000);
    `);

    const res = await executeSyncAllocation(txId, tripId, driverId, 10000);
    const dbAlloc = (await mainClient.query(`SELECT * FROM payment_allocations WHERE id = 'ALLOC-${txId}';`)).rows[0];

    const passed = res.status === 'CONFIRMED' && dbAlloc.allocatedCents === 10000 && dbAlloc.status === 'CONFIRMED';
    results.push({
      scenario: '1. Requested amount EQUALS available balance (10,000c == 10,000c)',
      requestedCents: 10000,
      allocatedCents: dbAlloc.allocatedCents,
      status: dbAlloc.status,
      passed,
    });
    console.log(`Scenario 1: Passed = ${passed} | Status = ${dbAlloc.status} | Allocated = ${dbAlloc.allocatedCents}c`);
  }

  // =========================================================================
  // SCENARIO 2: Requested amount EXCEEDS available balance (Explicit DISPUTED outcome)
  // =========================================================================
  {
    const txId = 'tx_scen_2';
    const trip1 = 'trip_scen_2_a';
    const trip2 = 'trip_scen_2_b';
    const driverId = 'driver_sync_test';
    await mainClient.query(`
      INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('${txId}', 10000, '${driverId}');
      INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('${trip1}', '${driverId}', 10000);
      INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('${trip2}', '${driverId}', 10000);
      INSERT INTO payment_allocations (id, "tripId", "transactionId", "allocatedCents", status, "allocatedBy")
      VALUES ('ALLOC-PRIOR', '${trip1}', '${txId}', 7000, 'CONFIRMED', '${driverId}');
    `);

    // Available is 10,000 - 7,000 = 3,000c. Requesting 5,000c.
    // Must NOT silently truncate to 3,000c! Must preserve 5,000c and mark DISPUTED.
    const res = await executeSyncAllocation(txId, trip2, driverId, 5000, 'ALLOC-SCEN-2');
    const dbAlloc = (await mainClient.query(`SELECT * FROM payment_allocations WHERE id = 'ALLOC-SCEN-2';`)).rows[0];

    const notSilentlyDiscarded = dbAlloc.allocatedCents === 5000; // Original requested amount preserved!
    const isDisputed = dbAlloc.status === 'DISPUTED';
    const passed = notSilentlyDiscarded && isDisputed && dbAlloc.notes.includes('EXCEEDS_AVAILABLE_BALANCE');

    results.push({
      scenario: '2. Requested amount EXCEEDS available balance (5,000c requested, 3,000c available)',
      requestedCents: 5000,
      recordedAllocatedCents: dbAlloc.allocatedCents,
      status: dbAlloc.status,
      notes: dbAlloc.notes,
      zeroSilentTruncation: notSilentlyDiscarded,
      passed,
    });
    console.log(`Scenario 2: Passed = ${passed} | Status = ${dbAlloc.status} | Preserved = ${dbAlloc.allocatedCents}c (No silent truncation)`);
  }

  // =========================================================================
  // SCENARIO 3: Requested amount is LESS THAN available balance
  // =========================================================================
  {
    const txId = 'tx_scen_3';
    const tripId = 'trip_scen_3';
    const driverId = 'driver_sync_test';
    await mainClient.query(`
      INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('${txId}', 10000, '${driverId}');
      INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('${tripId}', '${driverId}', 10000);
    `);

    const res = await executeSyncAllocation(txId, tripId, driverId, 4000);
    const dbAlloc = (await mainClient.query(`SELECT * FROM payment_allocations WHERE id = 'ALLOC-${txId}';`)).rows[0];

    const passed = res.status === 'CONFIRMED' && dbAlloc.allocatedCents === 4000 && dbAlloc.status === 'CONFIRMED';
    results.push({
      scenario: '3. Requested amount LESS THAN available balance (4,000c < 10,000c)',
      requestedCents: 4000,
      allocatedCents: dbAlloc.allocatedCents,
      status: dbAlloc.status,
      passed,
    });
    console.log(`Scenario 3: Passed = ${passed} | Status = ${dbAlloc.status} | Allocated = ${dbAlloc.allocatedCents}c`);
  }

  // =========================================================================
  // SCENARIO 4: Exact retry
  // =========================================================================
  {
    const txId = 'tx_scen_4';
    const tripId = 'trip_scen_4';
    const driverId = 'driver_sync_test';
    await mainClient.query(`
      INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('${txId}', 10000, '${driverId}');
      INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('${tripId}', '${driverId}', 10000);
    `);

    // First request
    await executeSyncAllocation(txId, tripId, driverId, 6000);
    const countBefore = (await mainClient.query(`SELECT count(*)::int as cnt FROM payment_allocations WHERE "transactionId" = '${txId}';`)).rows[0].cnt;

    // Retry exact same request
    const retryRes = await executeSyncAllocation(txId, tripId, driverId, 6000);
    const countAfter = (await mainClient.query(`SELECT count(*)::int as cnt FROM payment_allocations WHERE "transactionId" = '${txId}';`)).rows[0].cnt;
    const dbAlloc = (await mainClient.query(`SELECT * FROM payment_allocations WHERE id = 'ALLOC-${txId}';`)).rows[0];

    const passed = retryRes.outcome === 'IDEMPOTENT_RETRY' && countBefore === countAfter && countAfter === 1 && dbAlloc.allocatedCents === 6000;
    results.push({
      scenario: '4. Exact retry of previously confirmed sync allocation',
      countBefore,
      countAfter,
      outcome: retryRes.outcome,
      status: dbAlloc.status,
      passed,
    });
    console.log(`Scenario 4: Passed = ${passed} | Outcome = ${retryRes.outcome} | No duplicate created`);
  }

  // =========================================================================
  // SCENARIO 5: Concurrent manual and synchronization allocation
  // =========================================================================
  {
    const txId = 'tx_scen_5';
    const trip1 = 'trip_scen_5_a';
    const trip2 = 'trip_scen_5_b';
    const driverId = 'driver_sync_test';
    await mainClient.query(`
      INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('${txId}', 10000, '${driverId}');
      INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('${trip1}', '${driverId}', 10000);
      INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('${trip2}', '${driverId}', 10000);
    `);

    // Concurrent execution
    const [resA, resB] = await Promise.all([
      executeSyncAllocation(txId, trip1, driverId, 7000, 'ALLOC-RACE-A'),
      executeSyncAllocation(txId, trip2, driverId, 6000, 'ALLOC-RACE-B'),
    ]);

    const allAllocs = (await mainClient.query(`SELECT * FROM payment_allocations WHERE "transactionId" = '${txId}';`)).rows;
    const confirmedTotal = allAllocs.filter(a => a.status === 'CONFIRMED').reduce((s, a) => s + a.allocatedCents, 0);

    const invariantPreserved = confirmedTotal <= 10000;
    const hasDisputedOrSecondCapped = allAllocs.some(a => a.status === 'DISPUTED') || confirmedTotal <= 10000;
    const passed = invariantPreserved && hasDisputedOrSecondCapped;

    results.push({
      scenario: '5. Concurrent manual vs sync allocation (7,000c + 6,000c against 10,000c tx)',
      resAStatus: resA.status,
      resBStatus: resB.status,
      confirmedTotalCents: confirmedTotal,
      passed,
    });
    console.log(`Scenario 5: Passed = ${passed} | Confirmed Total = ${confirmedTotal}c <= 10000c`);
  }

  // =========================================================================
  // SCENARIO 6: Offline synchronization retry after a lost response
  // =========================================================================
  {
    const txId = 'tx_scen_6';
    const tripId = 'trip_scen_6';
    const driverId = 'driver_sync_test';
    await mainClient.query(`
      INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('${txId}', 8000, '${driverId}');
      INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('${tripId}', '${driverId}', 8000);
    `);

    // First push succeeds on backend, but client disconnects before receiving response
    const firstAttempt = await executeSyncAllocation(txId, tripId, driverId, 8000);

    // Client reconnects after 30 seconds and retries identical batch
    const lostResponseRetry = await executeSyncAllocation(txId, tripId, driverId, 8000);

    const allocs = (await mainClient.query(`SELECT * FROM payment_allocations WHERE "transactionId" = '${txId}';`)).rows;
    const passed = allocs.length === 1 && allocs[0].status === 'CONFIRMED' && allocs[0].allocatedCents === 8000 && lostResponseRetry.status === 'CONFIRMED';

    results.push({
      scenario: '6. Offline sync retry after lost response (client disconnect recovery)',
      firstAttemptStatus: firstAttempt.status,
      retryStatus: lostResponseRetry.status,
      allocationsInDb: allocs.length,
      passed,
    });
    console.log(`Scenario 6: Passed = ${passed} | Allocations in DB = ${allocs.length} | Status = ${allocs[0].status}`);
  }

  // =========================================================================
  // SCENARIO 7: SMS Ingestion Duplicate Reference Protection
  // =========================================================================
  {
    const tripId = 'trip_sms_dup';
    const driverId = 'driver_sms_test';
    await mainClient.query(`
      INSERT INTO trips (id, "driverId", "agreedFareCents", "telebirrCollectionCents") VALUES ('${tripId}', '${driverId}', 15000, 0);
    `);

    const ref = 'TB-DUP-99182';
    const firstSms = await executeSmsIngestion(driverId, tripId, 'Telebirr 150 ETB received', ref, 15000, false);
    const dupSms = await executeSmsIngestion(driverId, tripId, 'Telebirr 150 ETB received', ref, 15000, false);

    const txCount = (await mainClient.query(`SELECT count(*)::int as cnt FROM transactions WHERE "providerTransactionRef" = '${ref}';`)).rows[0].cnt;
    const allocCount = (await mainClient.query(`SELECT count(*)::int as cnt FROM payment_allocations WHERE "tripId" = '${tripId}';`)).rows[0].cnt;
    const candCount = (await mainClient.query(`SELECT count(*)::int as cnt FROM trip_transaction_candidates WHERE "providerRef" = '${ref}';`)).rows[0].cnt;
    const tripRow = (await mainClient.query(`SELECT "telebirrCollectionCents" FROM trips WHERE id = '${tripId}';`)).rows[0];

    const passed = firstSms.accepted && !dupSms.accepted && dupSms.registrationStatus === 'DUPLICATE' &&
                   txCount === 1 && allocCount === 1 && candCount === 2 && tripRow.telebirrCollectionCents === 15000;

    results.push({
      scenario: '7. SMS Ingestion Duplicate Reference Protection',
      firstSmsStatus: firstSms.registrationStatus,
      secondSmsStatus: dupSms.registrationStatus,
      transactionsCreated: txCount,
      allocationsCreated: allocCount,
      candidatesLogged: candCount,
      tripCollectionCents: tripRow.telebirrCollectionCents,
      passed,
    });
    console.log(`Scenario 7: Passed = ${passed} | Dup rejected, trip revenue credited exactly once.`);
  }

  // =========================================================================
  // SCENARIO 8: SMS Ingestion Reversal Handling
  // =========================================================================
  {
    const tripId = 'trip_sms_rev';
    const driverId = 'driver_sms_test';
    await mainClient.query(`
      INSERT INTO trips (id, "driverId", "agreedFareCents", "telebirrCollectionCents") VALUES ('${tripId}', '${driverId}', 20000, 0);
    `);

    const ref = 'TB-REV-77281';
    // 1. Initial valid payment
    const payment = await executeSmsIngestion(driverId, tripId, 'Telebirr 200 ETB received', ref, 20000, false);
    const tripAfterPayment = (await mainClient.query(`SELECT "telebirrCollectionCents" FROM trips WHERE id = '${tripId}';`)).rows[0];

    // 2. Incoming reversal SMS
    const reversal = await executeSmsIngestion(driverId, tripId, 'Payment reversed by Telebirr', ref, 20000, true);
    const tripAfterReversal = (await mainClient.query(`SELECT "telebirrCollectionCents" FROM trips WHERE id = '${tripId}';`)).rows[0];
    const txAfterReversal = (await mainClient.query(`SELECT "isReversed" FROM transactions WHERE "providerTransactionRef" = '${ref}';`)).rows[0];
    const allocAfterReversal = (await mainClient.query(`SELECT status FROM payment_allocations WHERE "transactionId" = '${payment.txId}';`)).rows[0];

    const passed = payment.accepted && reversal.accepted && reversal.registrationStatus === 'REVERSED' &&
                   txAfterReversal.isReversed === true && allocAfterReversal.status === 'REVERSED' &&
                   tripAfterPayment.telebirrCollectionCents === 20000 && tripAfterReversal.telebirrCollectionCents === 0;

    results.push({
      scenario: '8. SMS Ingestion Reversal Handling & Automatic Balance Adjustment',
      paymentAccepted: payment.accepted,
      reversalAccepted: reversal.accepted,
      reversalStatus: reversal.registrationStatus,
      transactionIsReversed: txAfterReversal.isReversed,
      allocationStatus: allocAfterReversal.status,
      tripCollectionBeforeReversal: tripAfterPayment.telebirrCollectionCents,
      tripCollectionAfterReversal: tripAfterReversal.telebirrCollectionCents,
      passed,
    });
    console.log(`Scenario 8: Passed = ${passed} | Trip balance reduced from 20000c to ${tripAfterReversal.telebirrCollectionCents}c on reversal.`);
  }

  // Clean up isolated test schema
  await mainClient.query(`DROP SCHEMA ${testSchema} CASCADE;`);
  console.log(`\nIsolated schema ${testSchema} cleanly dropped. Zero production records modified.`);
  await mainClient.end();

  console.log('\n=============================================================');
  console.log(' ALL 8 SCENARIOS SUMMARY TABLE                              ');
  console.log('=============================================================');
  console.table(results);

  const allPassed = results.every(r => r.passed);
  console.log(`\nOVERALL SYNC & SMS TEST VERDICT: ${allPassed ? 'ALL SCENARIOS PASSED (100%)' : 'FAILURES DETECTED'}`);
  console.log(`PASSED: ${allPassed}`);

  return { allPassed, results };
}

runAllSyncAndSmsScenarios().catch(err => {
  console.error('Fatal test error:', err);
  process.exit(1);
});
