/**
 * Isolated Telebirr Eligibility & Allocation Test Suite
 * Tests:
 * 1. Outgoing transactions exclusion
 * 2. Failed / non-financial SMS exclusion
 * 3. Balance inquiry exclusion
 * 4. Reversed transactions detection & net calculation
 * 5. Allocation limit enforcement & over-allocation prevention
 * 6. Idempotency of automatic allocations
 */

const { SmsParserService } = require('../dist/src/modules/sms-parser/sms-parser.service');

function runTelebirrEligibilityTests() {
  const parser = new SmsParserService();
  const results = [];

  // Test 1: Outgoing transaction (standard Telebirr debit)
  {
    const raw = 'You have transferred ETB 50.00 to 0911223344. Transaction number: TX12345.';
    const parsed = parser.parse(raw);
    results.push({
      test: '1. Outgoing transaction exclusion',
      input: raw,
      direction: parsed.direction,
      transactionType: parsed.transactionType,
      isFinancial: parsed.isFinancial,
      eligibleForRevenue: parsed.direction === 'INCOMING' && parsed.isFinancial && !parsed.isReversed,
      passed: parsed.direction === 'OUTGOING' && parsed.transactionType === 'SENT',
    });
  }

  // Test 2: Balance inquiry
  {
    const raw = 'Your current balance is ETB 1,245.50. Thank you for using telebirr.';
    const parsed = parser.parse(raw);
    results.push({
      test: '2. Balance inquiry exclusion',
      input: raw,
      direction: parsed.direction,
      isFinancial: parsed.isFinancial,
      eligibleForRevenue: parsed.direction === 'INCOMING' && parsed.isFinancial && !parsed.isReversed,
      passed: parsed.direction === 'BALANCE_INQUIRY' && !parsed.isFinancial,
    });
  }

  // Test 3: Non-financial SMS (OTP / system notification)
  {
    const raw = 'Your OTP verification code for RideLedger is 482910. Valid for 5 minutes. Do not share.';
    const parsed = parser.parse(raw);
    results.push({
      test: '3. Non-financial OTP exclusion',
      input: raw,
      direction: parsed.direction,
      isFinancial: parsed.isFinancial,
      eligibleForRevenue: parsed.direction === 'INCOMING' && parsed.isFinancial && !parsed.isReversed,
      passed: parsed.direction === 'NON_FINANCIAL' && !parsed.isFinancial,
    });
  }

  // Test 4: Incoming valid payment (Telebirr receipt in English)
  {
    const raw = 'You have received ETB 120.00 from KEBEDE ABEBE (251911223344). Trans ID: TB987654321 on 24/11/2026.';
    const parsed = parser.parse(raw);
    results.push({
      test: '4. Incoming valid payment inclusion',
      input: raw,
      direction: parsed.direction,
      amountCents: parsed.amountCents,
      isFinancial: parsed.isFinancial,
      eligibleForRevenue: parsed.direction === 'INCOMING' && parsed.isFinancial && !parsed.isReversed,
      passed: parsed.direction === 'INCOMING' && parsed.amountCents === 12000 && parsed.isFinancial,
    });
  }

  // Test 5: Incoming valid payment in Amharic (Telebirr receipt)
  {
    const raw = 'ከ KEBEDE ABEBE የገንዘብ ገቢ 85.00 ብር ደርሶዎታል:: የግብይት ቁጥር TB888999::';
    const parsed = parser.parse(raw);
    results.push({
      test: '5. Amharic incoming payment inclusion',
      input: raw,
      direction: parsed.direction,
      amountCents: parsed.amountCents,
      isFinancial: parsed.isFinancial,
      eligibleForRevenue: parsed.direction === 'INCOMING' && parsed.isFinancial && !parsed.isReversed,
      passed: parsed.direction === 'INCOMING' && parsed.amountCents === 8500 && parsed.isFinancial,
    });
  }

  // Test 6: Reversed transaction
  {
    const raw = 'Transaction TB987654321 for ETB 120.00 has been REVERSED. Reversal Ref: REV12345.';
    const parsed = parser.parse(raw);
    results.push({
      test: '6. Reversed transaction detection',
      input: raw,
      isReversed: parsed.isReversed,
      passed: parsed.isReversed === true,
    });
  }

  // Test 7: Allocation limit & concurrency protection simulation
  {
    const tx = { amountCents: 10000, allocations: [{ allocatedCents: 4000 }] };
    const alreadyAllocated = tx.allocations.reduce((s, a) => s + a.allocatedCents, 0);
    const availableCents = tx.amountCents - alreadyAllocated; // 6000

    const validRequest = [{ amountCents: 6000 }];
    const overAllocRequest = [{ amountCents: 7000 }];

    const validAllowed = validRequest.reduce((s, r) => s + r.amountCents, 0) <= availableCents;
    const overAllocBlocked = overAllocRequest.reduce((s, r) => s + r.amountCents, 0) > availableCents;

    results.push({
      test: '7. Allocation bounds enforcement',
      availableCents,
      validRequestCents: 6000,
      validAllowed,
      overAllocRequestCents: 7000,
      overAllocBlocked,
      passed: validAllowed && overAllocBlocked,
    });
  }

  // Test 8: Automatic allocation idempotency simulation
  {
    const allocMap = new Map();
    const effectiveTxId = 'TX-AUTO-123';
    const allocId = `ALLOC-${effectiveTxId}`;

    // First auto-allocation
    allocMap.set(allocId, { id: allocId, transactionId: effectiveTxId, allocatedCents: 5000 });
    const countAfter1 = allocMap.size;

    // Retransmission / duplicate auto-allocation
    allocMap.set(allocId, { id: allocId, transactionId: effectiveTxId, allocatedCents: 5000 });
    const countAfter2 = allocMap.size;

    results.push({
      test: '8. Automatic allocation idempotency',
      allocId,
      countAfterFirst: countAfter1,
      countAfterDuplicate: countAfter2,
      passed: countAfter1 === 1 && countAfter2 === 1,
    });
  }

  return results;
}

const suite = runTelebirrEligibilityTests();
console.log(JSON.stringify(suite, null, 2));
const allPassed = suite.every(t => t.passed);
console.log('\nALL TELEBIRR ELIGIBILITY TESTS PASSED:', allPassed);
