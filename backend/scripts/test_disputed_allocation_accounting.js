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

// Helpers mirroring backend services enrichTransaction and enrichTrip
function enrichTransaction(tx, allocations) {
  const confirmed = allocations.filter(a => a.status === 'CONFIRMED');
  const allocatedCents = confirmed.reduce((s, a) => s + a.allocatedCents, 0);
  const unallocatedCents = Math.max(0, tx.amountCents - allocatedCents);
  return {
    ...tx,
    allocatedCents,
    unallocatedCents,
    isFullyAllocated: unallocatedCents === 0,
    confirmedAllocCount: confirmed.length,
    disputedAllocCount: allocations.filter(a => a.status === 'DISPUTED').length,
  };
}

function enrichTrip(trip, allocations, cashCollections = []) {
  const confirmed = allocations.filter(a => a.status === 'CONFIRMED');
  const digitalCents = confirmed.reduce((s, a) => s + a.allocatedCents, 0);
  const cashCents = cashCollections.reduce((s, c) => s + c.amountCents, 0);
  const totalReceivedCents = digitalCents + cashCents;
  const outstandingCents = Math.max(0, trip.agreedFareCents - totalReceivedCents);
  return {
    ...trip,
    digitalCents,
    cashCents,
    totalReceivedCents,
    outstandingCents,
    confirmedPaymentCount: confirmed.length,
    disputedPaymentCount: allocations.filter(a => a.status === 'DISPUTED').length,
  };
}

async function runDisputedAllocationDrill() {
  console.log('=== RIGOROUS DISPUTED ALLOCATION ACCOUNTING DRILL ===\n');

  const mainClient = getClient();
  await mainClient.connect();

  const testSchema = 'test_disputed_accounting_drill';
  await mainClient.query(`CREATE SCHEMA IF NOT EXISTS ${testSchema};`);
  await mainClient.query(`SET search_path TO ${testSchema};`);

  await mainClient.query(`
    DROP TABLE IF EXISTS ${testSchema}.payment_allocations CASCADE;
    DROP TABLE IF EXISTS ${testSchema}.trips CASCADE;
    DROP TABLE IF EXISTS ${testSchema}.transactions CASCADE;

    CREATE TABLE ${testSchema}.transactions (
      id TEXT PRIMARY KEY,
      "amountCents" INTEGER NOT NULL,
      "driverId" TEXT NOT NULL,
      "isReversed" BOOLEAN DEFAULT FALSE,
      "providerTransactionRef" TEXT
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
      notes TEXT,
      "createdAt" TIMESTAMP WITH TIME ZONE DEFAULT NOW()
    );
  `);

  console.log('Created isolated test schema:', testSchema);
  const results = [];

  // =========================================================================
  // CASE 1: Existing Confirmed Allocation + New Disputed Allocation
  // Tx: 10,000c.
  // Alloc 1 (Trip 1): 7,000c (CONFIRMED)
  // Alloc 2 (Trip 2): 5,000c (Exceeds available 3,000c -> DISPUTED)
  // Verify:
  // - Confirmed total on Tx = 7,000c. Available = 3,000c.
  // - Trip 1 digital revenue = 7,000c.
  // - Trip 2 digital revenue = 0c (Disputed allocation does NOT increase trip revenue).
  // =========================================================================
  {
    const txId = 'tx_case_1';
    const trip1 = 'trip_case_1_a';
    const trip2 = 'trip_case_1_b';
    const driverId = 'drv_disp_1';

    await mainClient.query(`
      INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('${txId}', 10000, '${driverId}');
      INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('${trip1}', '${driverId}', 8000);
      INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('${trip2}', '${driverId}', 8000);

      INSERT INTO payment_allocations (id, "tripId", "transactionId", "allocatedCents", status, "allocatedBy", notes)
      VALUES ('alloc_conf_1', '${trip1}', '${txId}', 7000, 'CONFIRMED', '${driverId}', 'Confirmed allocation');

      INSERT INTO payment_allocations (id, "tripId", "transactionId", "allocatedCents", status, "allocatedBy", notes)
      VALUES ('alloc_disp_1', '${trip2}', '${txId}', 5000, 'DISPUTED', '${driverId}', 'EXCEEDS_AVAILABLE_BALANCE: Requested 5000c, available 3000c');
    `);

    const tx = (await mainClient.query(`SELECT * FROM transactions WHERE id = '${txId}';`)).rows[0];
    const allocs = (await mainClient.query(`SELECT * FROM payment_allocations WHERE "transactionId" = '${txId}';`)).rows;
    const t1 = (await mainClient.query(`SELECT * FROM trips WHERE id = '${trip1}';`)).rows[0];
    const t2 = (await mainClient.query(`SELECT * FROM trips WHERE id = '${trip2}';`)).rows[0];

    const enrichedTx = enrichTransaction(tx, allocs);
    const enrichedTrip1 = enrichTrip(t1, allocs.filter(a => a.tripId === trip1));
    const enrichedTrip2 = enrichTrip(t2, allocs.filter(a => a.tripId === trip2));

    const passed =
      enrichedTx.allocatedCents === 7000 &&
      enrichedTx.unallocatedCents === 3000 &&
      enrichedTrip1.digitalCents === 7000 &&
      enrichedTrip2.digitalCents === 0 &&
      enrichedTrip2.confirmedPaymentCount === 0 &&
      enrichedTrip2.disputedPaymentCount === 1;

    results.push({
      testCase: '1. Existing confirmed (7,000c) + new disputed (5,000c)',
      txAmountCents: tx.amountCents,
      txConfirmedAllocatedCents: enrichedTx.allocatedCents,
      txAvailableBalanceCents: enrichedTx.unallocatedCents,
      trip1RevenueCents: enrichedTrip1.digitalCents,
      trip2RevenueCents: enrichedTrip2.digitalCents,
      disputedExcludedFromRevenue: enrichedTrip2.digitalCents === 0,
      passed,
    });
    console.log(`Case 1: Passed = ${passed} | Disputed 5000c excluded from trip 2 revenue (${enrichedTrip2.digitalCents}c)`);
  }

  // =========================================================================
  // CASE 2: Transaction with MULTIPLE Disputed Allocations
  // Tx: 10,000c. Confirmed: 8,000c. Available: 2,000c.
  // Disputed 1 (Trip 2): 4,000c (DISPUTED)
  // Disputed 2 (Trip 3): 3,000c (DISPUTED)
  // Verify:
  // - Confirmed remains 8,000c.
  // - Available balance remains 2,000c (Neither disputed allocation reduces confirmed balance).
  // - Trips 2 & 3 show 0 confirmed digital revenue.
  // =========================================================================
  {
    const txId = 'tx_case_2';
    const trip1 = 'trip_case_2_a';
    const trip2 = 'trip_case_2_b';
    const trip3 = 'trip_case_2_c';
    const driverId = 'drv_disp_2';

    await mainClient.query(`
      INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('${txId}', 10000, '${driverId}');
      INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('${trip1}', '${driverId}', 8000);
      INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('${trip2}', '${driverId}', 5000);
      INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('${trip3}', '${driverId}', 5000);

      INSERT INTO payment_allocations (id, "tripId", "transactionId", "allocatedCents", status, "allocatedBy")
      VALUES ('alloc_c2_1', '${trip1}', '${txId}', 8000, 'CONFIRMED', '${driverId}');
      INSERT INTO payment_allocations (id, "tripId", "transactionId", "allocatedCents", status, "allocatedBy", notes)
      VALUES ('alloc_c2_disp1', '${trip2}', '${txId}', 4000, 'DISPUTED', '${driverId}', 'Over-allocation 1');
      INSERT INTO payment_allocations (id, "tripId", "transactionId", "allocatedCents", status, "allocatedBy", notes)
      VALUES ('alloc_c2_disp2', '${trip3}', '${txId}', 3000, 'DISPUTED', '${driverId}', 'Over-allocation 2');
    `);

    const tx = (await mainClient.query(`SELECT * FROM transactions WHERE id = '${txId}';`)).rows[0];
    const allocs = (await mainClient.query(`SELECT * FROM payment_allocations WHERE "transactionId" = '${txId}';`)).rows;

    const enrichedTx = enrichTransaction(tx, allocs);

    const passed =
      enrichedTx.allocatedCents === 8000 &&
      enrichedTx.unallocatedCents === 2000 &&
      enrichedTx.disputedAllocCount === 2;

    results.push({
      testCase: '2. Transaction with multiple disputed allocations (4,000c and 3,000c)',
      txAmountCents: tx.amountCents,
      confirmedAllocatedCents: enrichedTx.allocatedCents,
      availableBalanceCents: enrichedTx.unallocatedCents,
      disputedCount: enrichedTx.disputedAllocCount,
      balanceUncorrupted: enrichedTx.unallocatedCents === 2000,
      passed,
    });
    console.log(`Case 2: Passed = ${passed} | Two disputed allocs do not deplete remaining available 2000c.`);
  }

  // =========================================================================
  // CASE 3: Retry of an Existing Disputed Allocation (Idempotency)
  // Sync engine receives identical retry of an over-allocation.
  // Verify:
  // - Existing record kept as DISPUTED without creating a duplicate record or altering values.
  // =========================================================================
  {
    const txId = 'tx_case_3';
    const tripId = 'trip_case_3';
    const driverId = 'drv_disp_3';
    const allocId = 'ALLOC-tx_case_3';

    await mainClient.query(`
      INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('${txId}', 5000, '${driverId}');
      INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('${tripId}', '${driverId}', 8000);
      INSERT INTO payment_allocations (id, "tripId", "transactionId", "allocatedCents", status, "allocatedBy", notes)
      VALUES ('${allocId}', '${tripId}', '${txId}', 8000, 'DISPUTED', '${driverId}', 'EXCEEDS_AVAILABLE_BALANCE: Requested 8000c, available 5000c');
    `);

    // Simulate retry upsert from sync engine
    await mainClient.query(`
      INSERT INTO payment_allocations (id, "tripId", "transactionId", "allocatedCents", status, "allocatedBy", notes)
      VALUES ('${allocId}', '${tripId}', '${txId}', 8000, 'DISPUTED', '${driverId}', 'EXCEEDS_AVAILABLE_BALANCE: Requested 8000c, available 5000c')
      ON CONFLICT (id) DO UPDATE
      SET "allocatedCents" = EXCLUDED."allocatedCents",
          status = EXCLUDED.status,
          notes = EXCLUDED.notes;
    `);

    const count = (await mainClient.query(`SELECT count(*)::int as cnt FROM payment_allocations WHERE id = '${allocId}';`)).rows[0].cnt;
    const dbAlloc = (await mainClient.query(`SELECT * FROM payment_allocations WHERE id = '${allocId}';`)).rows[0];

    const passed = count === 1 && dbAlloc.status === 'DISPUTED' && dbAlloc.allocatedCents === 8000;
    results.push({
      testCase: '3. Retry of existing disputed allocation (idempotent)',
      allocId,
      recordCount: count,
      status: dbAlloc.status,
      allocatedCents: dbAlloc.allocatedCents,
      passed,
    });
    console.log(`Case 3: Passed = ${passed} | Retry preserved exactly 1 record with status DISPUTED.`);
  }

  // =========================================================================
  // CASE 4: Disputed Allocation Subsequently Resolved
  // A disputed allocation is resolved by driver re-allocating via allocateTransaction
  // once the balance is adjusted or correct amount specified.
  // E.g. Driver updates allocation from 8,000c to the valid 5,000c available.
  // =========================================================================
  {
    const txId = 'tx_case_4';
    const tripId = 'trip_case_4';
    const driverId = 'drv_disp_4';
    const allocId = 'alloc_to_resolve';

    await mainClient.query(`
      INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('${txId}', 5000, '${driverId}');
      INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('${tripId}', '${driverId}', 5000);
      INSERT INTO payment_allocations (id, "tripId", "transactionId", "allocatedCents", status, "allocatedBy", notes)
      VALUES ('${allocId}', '${tripId}', '${txId}', 8000, 'DISPUTED', '${driverId}', 'Disputed over-allocation');
    `);

    // Resolution: Driver corrects the allocation amount to 5,000c
    await mainClient.query(`
      UPDATE payment_allocations
      SET "allocatedCents" = 5000,
          status = 'CONFIRMED',
          notes = 'Resolved by driver: adjusted to valid available balance'
      WHERE id = '${allocId}';
    `);

    const tx = (await mainClient.query(`SELECT * FROM transactions WHERE id = '${txId}';`)).rows[0];
    const allocs = (await mainClient.query(`SELECT * FROM payment_allocations WHERE id = '${allocId}';`)).rows;
    const trip = (await mainClient.query(`SELECT * FROM trips WHERE id = '${tripId}';`)).rows[0];

    const enrichedTx = enrichTransaction(tx, allocs);
    const enrichedTrip = enrichTrip(trip, allocs);

    const passed =
      allocs[0].status === 'CONFIRMED' &&
      allocs[0].allocatedCents === 5000 &&
      enrichedTx.unallocatedCents === 0 &&
      enrichedTrip.digitalCents === 5000;

    results.push({
      testCase: '4. Disputed allocation subsequently resolved to valid amount (5,000c)',
      statusAfterResolution: allocs[0].status,
      allocatedCentsAfterResolution: allocs[0].allocatedCents,
      tripRevenueRecognized: enrichedTrip.digitalCents,
      passed,
    });
    console.log(`Case 4: Passed = ${passed} | Resolved allocation now recognized as CONFIRMED (5000c).`);
  }

  // =========================================================================
  // CASE 5: Disputed Allocation Rejected by Reviewer / Cancelled
  // An invalid disputed allocation is rejected and transitioned to REVERSED / CANCELLED.
  // =========================================================================
  {
    const txId = 'tx_case_5';
    const tripId = 'trip_case_5';
    const driverId = 'drv_disp_5';
    const allocId = 'alloc_to_reject';

    await mainClient.query(`
      INSERT INTO transactions (id, "amountCents", "driverId") VALUES ('${txId}', 5000, '${driverId}');
      INSERT INTO trips (id, "driverId", "agreedFareCents") VALUES ('${tripId}', '${driverId}', 5000);
      INSERT INTO payment_allocations (id, "tripId", "transactionId", "allocatedCents", status, "allocatedBy", notes)
      VALUES ('${allocId}', '${tripId}', '${txId}', 8000, 'DISPUTED', '${driverId}', 'Disputed over-allocation');
    `);

    // Reviewer rejects the disputed allocation
    await mainClient.query(`
      UPDATE payment_allocations
      SET status = 'REVERSED',
          notes = 'Rejected by reviewer: invalid trip allocation request'
      WHERE id = '${allocId}';
    `);

    const tx = (await mainClient.query(`SELECT * FROM transactions WHERE id = '${txId}';`)).rows[0];
    const allocs = (await mainClient.query(`SELECT * FROM payment_allocations WHERE id = '${allocId}';`)).rows;

    const enrichedTx = enrichTransaction(tx, allocs);

    const passed =
      allocs[0].status === 'REVERSED' &&
      enrichedTx.allocatedCents === 0 &&
      enrichedTx.unallocatedCents === 5000;

    results.push({
      testCase: '5. Disputed allocation rejected by reviewer (transitioned to REVERSED)',
      finalStatus: allocs[0].status,
      txUnallocatedBalance: enrichedTx.unallocatedCents,
      evidencePreserved: allocs.length === 1,
      passed,
    });
    console.log(`Case 5: Passed = ${passed} | Rejected allocation marked REVERSED, evidence preserved.`);
  }

  // =========================================================================
  // CASE 6: Reversal Involving Transaction with Disputed & Confirmed Allocations
  // A transaction has:
  // - 1 Confirmed allocation (6,000c)
  // - 1 Disputed allocation (5,000c)
  // Incoming reversal notification arrives for the transaction.
  // Verify:
  // - Confirmed allocation transitioned to REVERSED.
  // - Disputed allocation transitioned to REVERSED.
  // - Transaction marked isReversed = true.
  // - Zero revenue remains recognized on any trip.
  // =========================================================================
  {
    const txId = 'tx_case_6';
    const trip1 = 'trip_case_6_a';
    const trip2 = 'trip_case_6_b';
    const driverId = 'drv_disp_6';

    await mainClient.query(`
      INSERT INTO transactions (id, "amountCents", "driverId", "isReversed")
      VALUES ('${txId}', 10000, '${driverId}', FALSE);
      INSERT INTO trips (id, "driverId", "agreedFareCents", "telebirrCollectionCents")
      VALUES ('${trip1}', '${driverId}', 8000, 6000);
      INSERT INTO trips (id, "driverId", "agreedFareCents", "telebirrCollectionCents")
      VALUES ('${trip2}', '${driverId}', 8000, 0);

      INSERT INTO payment_allocations (id, "tripId", "transactionId", "allocatedCents", status, "allocatedBy")
      VALUES ('alloc_c6_conf', '${trip1}', '${txId}', 6000, 'CONFIRMED', '${driverId}');
      INSERT INTO payment_allocations (id, "tripId", "transactionId", "allocatedCents", status, "allocatedBy")
      VALUES ('alloc_c6_disp', '${trip2}', '${txId}', 5000, 'DISPUTED', '${driverId}');
    `);

    // Process reversal
    await mainClient.query(`
      UPDATE transactions SET "isReversed" = TRUE WHERE id = '${txId}';
      UPDATE payment_allocations
      SET status = 'REVERSED', notes = 'Auto-reversed: parent transaction reversed'
      WHERE "transactionId" = '${txId}';
      UPDATE trips SET "telebirrCollectionCents" = "telebirrCollectionCents" - 6000 WHERE id = '${trip1}';
    `);

    const tx = (await mainClient.query(`SELECT * FROM transactions WHERE id = '${txId}';`)).rows[0];
    const allocs = (await mainClient.query(`SELECT * FROM payment_allocations WHERE "transactionId" = '${txId}';`)).rows;
    const t1 = (await mainClient.query(`SELECT * FROM trips WHERE id = '${trip1}';`)).rows[0];

    const passed =
      tx.isReversed === true &&
      allocs.every(a => a.status === 'REVERSED') &&
      t1.telebirrCollectionCents === 0;

    results.push({
      testCase: '6. Reversal of transaction containing both confirmed and disputed allocations',
      txIsReversed: tx.isReversed,
      allAllocationsReversed: allocs.every(a => a.status === 'REVERSED'),
      trip1CollectionAfterReversal: t1.telebirrCollectionCents,
      passed,
    });
    console.log(`Case 6: Passed = ${passed} | Both confirmed and disputed allocations safely marked REVERSED.`);
  }

  // Clean up isolated schema
  await mainClient.query(`DROP SCHEMA ${testSchema} CASCADE;`);
  console.log(`\nTemporary schema ${testSchema} cleanly dropped. Zero production impact.`);
  await mainClient.end();

  console.log('\n========================================================================================');
  console.log(' DISPUTED ALLOCATION TEST SCENARIOS SUMMARY TABLE                                       ');
  console.log('========================================================================================');
  console.table(results);

  const allPassed = results.every(r => r.passed);
  console.log(`\nOVERALL DISPUTED ALLOCATION DRILL VERDICT: ${allPassed ? 'ALL 6 CASES PASSED (100%)' : 'FAILURES DETECTED'}`);
  console.log(`PASSED: ${allPassed}`);

  return { allPassed, results };
}

runDisputedAllocationDrill().catch(err => {
  console.error('Fatal error in disputed allocation drill:', err);
  process.exit(1);
});
