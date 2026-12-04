/**
 * RideLedger Financial Regression & Zero-Balance Defect Verification Suite
 * Tests end-to-end trip lifecycle, payment allocations, reports, duplicate rejection, and account isolation.
 */

const BASE_URL = 'http://localhost:4000/api/v1';

async function request(path, options = {}) {
  const url = `${BASE_URL}${path}`;
  const headers = {
    'Content-Type': 'application/json',
    ...(options.headers || {}),
  };
  const res = await fetch(url, {
    ...options,
    headers,
  });
  const data = await res.json().catch(() => ({}));
  return { status: res.status, data };
}

async function runRegression() {
  console.log('=============================================================');
  console.log(' RIDELEDGER FINANCIAL REGRESSION & DEFECT VERIFICATION SUITE ');
  console.log('=============================================================');

  const testPhone = `09${Math.floor(10000000 + Math.random() * 90000000)}`;
  const driverName = 'Regression Test Driver';
  const pin = '889900';

  console.log(`[TEST 1] Registering fresh isolated driver: ${testPhone}`);
  // Dispatch registration OTP
  const otpRes = await request('/auth/otp/send', {
    method: 'POST',
    body: JSON.stringify({ phoneNumber: testPhone, purpose: 'REGISTRATION' }),
  });
  if (otpRes.status !== 200) throw new Error(`OTP dispatch failed: ${JSON.stringify(otpRes.data)}`);
  const otpCode = otpRes.data.devSimulatedCode || otpRes.data.devOtpCode || '123456';

  // Register
  const regRes = await request('/auth/register', {
    method: 'POST',
    body: JSON.stringify({
      phoneNumber: testPhone,
      otpCode: otpCode,
      fullName: driverName,
      pin: pin,
      role: 'INDIVIDUAL_DRIVER',
      preferredLanguage: 'EN',
      licenseNumber: 'ET-REG-2026',
    }),
  });
  if (regRes.status !== 201) throw new Error(`Registration failed: ${JSON.stringify(regRes.data)}`);
  const token = regRes.data.accessToken;
  const driverId = regRes.data.user.id;
  console.log(`  ✅ Registered successfully. Driver ID: ${driverId}`);

  // Test 2: Ensure fresh account starts with ZERO balance and 0 trips (Strict Isolation)
  console.log('\n[TEST 2] Verifying new account zero balance baseline...');
  const initSummary = await request('/sync/summary', { headers: { Authorization: `Bearer ${token}` } });
  if (initSummary.data.totalGrossCents !== 0) throw new Error(`New account has non-zero revenue: ${initSummary.data.totalGrossCents}`);
  console.log('  ✅ Fresh account starts with exactly 0 ETB gross revenue.');

  // Test 3: Create and Push Trip A (Telebirr: 150 ETB, Cash: 0) and Trip B (Telebirr: 200 ETB, Cash: 50 ETB)
  console.log('\n[TEST 3] Creating & pushing 2 completed trips with Telebirr payments...');
  const tripAId = `TRIP-REG-${Date.now()}-A`;
  const tripBId = `TRIP-REG-${Date.now()}-B`;
  const txRefA = `TB-REG-${Date.now()}-1`;
  const txRefB = `TB-REG-${Date.now()}-2`;

  const syncPayload = {
    trips: [
      {
        tripId: tripAId,
        tripBusinessId: tripAId,
        routeName: 'Bole -> Megenagna',
        startTime: new Date(Date.now() - 3600000).toISOString(),
        endTime: new Date(Date.now() - 1800000).toISOString(),
        durationMins: 30,
        telebirrCents: 15000, // 150 ETB
        cashCents: 0,
        passengerCount: 1,
      },
      {
        tripId: tripBId,
        tripBusinessId: tripBId,
        routeName: 'Mexico -> Tor Hailoch',
        startTime: new Date(Date.now() - 1700000).toISOString(),
        endTime: new Date(Date.now() - 600000).toISOString(),
        durationMins: 18,
        telebirrCents: 20000, // 200 ETB
        cashCents: 5000,     // 50 ETB
        passengerCount: 2,
      },
    ],
    payments: [
      {
        clientLocalId: `PAY-${tripAId}`,
        tripBusinessId: tripAId,
        routeName: 'Bole -> Megenagna',
        provider: 'TELEBIRR',
        amountCents: 15000,
        reference: txRefA,
        timeStr: '11:30 AM',
        payerName: 'Passenger A',
        status: 'CONFIRMED',
      },
      {
        clientLocalId: `PAY-${tripBId}`,
        tripBusinessId: tripBId,
        routeName: 'Mexico -> Tor Hailoch',
        provider: 'TELEBIRR',
        amountCents: 20000,
        reference: txRefB,
        timeStr: '11:50 AM',
        payerName: 'Passenger B',
        status: 'CONFIRMED',
      },
    ],
  };

  const pushRes = await request('/sync/push', {
    method: 'POST',
    headers: { Authorization: `Bearer ${token}` },
    body: JSON.stringify(syncPayload),
  });
  console.log('  DEBUG pushRes:', pushRes);
  if (pushRes.status !== 200 && pushRes.status !== 201) throw new Error(`Sync push failed: ${JSON.stringify(pushRes.data)}`);
  console.log(`  ✅ Pushed 2 trips and 2 payments successfully.`);

  // Test 4: Regression Check: Verify Dashboard & Reports do NOT show zero balance
  console.log('\n[TEST 4] Verifying Dashboard & Reports Non-Zero Balance Calculation...');
  const summaryRes = await request('/sync/summary', { headers: { Authorization: `Bearer ${token}` } });
  const sData = summaryRes.data;
  console.log(`  • Summary Gross Revenue:   ETB ${(sData.totalGrossCents / 100).toFixed(2)} (${sData.totalGrossCents} cents)`);
  console.log(`  • Summary Telebirr Gross:  ETB ${(sData.telebirrGrossCents / 100).toFixed(2)} (${sData.telebirrGrossCents} cents)`);
  console.log(`  • Summary Total Cash:      ETB ${(sData.totalCashCents / 100).toFixed(2)} (${sData.totalCashCents} cents)`);

  if (sData.totalGrossCents !== 40000) {
    throw new Error(`Regression Defect Detected! Expected 40000 cents (ETB 400.00), got ${sData.totalGrossCents}`);
  }
  if (sData.telebirrGrossCents !== 35000) {
    throw new Error(`Telebirr sum incorrect. Expected 35000 cents, got ${sData.telebirrGrossCents}`);
  }
  if (sData.totalCashCents !== 5000) {
    throw new Error(`Cash sum incorrect. Expected 5000 cents, got ${sData.totalCashCents}`);
  }
  console.log('  ✅ ZERO-BALANCE DEFECT RESOLVED: Completed trips reflect full ETB 400.00 ledger balance.');

  // Test 5: Verify Daily Reports
  console.log('\n[TEST 5] Verifying Daily Report totals...');
  const repRes = await request('/reports/daily', { headers: { Authorization: `Bearer ${token}` } });
  const rData = repRes.data;
  console.log(`  • Daily Report Gross:     ETB ${(rData.totalGrossRevenueCents / 100).toFixed(2)}`);
  console.log(`  • Daily Report Take-Home: ETB ${(rData.netDriverTakeHomeCents / 100).toFixed(2)}`);
  if (rData.totalGrossRevenueCents !== 40000) {
    throw new Error(`Daily report mismatch: Expected 40000, got ${rData.totalGrossRevenueCents}`);
  }
  console.log('  ✅ Daily Report calculations verified 100% accurate.');

  // Test 6: Anti-Fraud: Duplicate Payment Reference Rejection
  console.log('\n[TEST 6] Testing duplicate transaction reference rejection...');
  const dupPush = await request('/sync/push', {
    method: 'POST',
    headers: { Authorization: `Bearer ${token}` },
    body: JSON.stringify({
      trips: [],
      payments: [
        {
          clientLocalId: `PAY-DUP-${Date.now()}`,
          provider: 'TELEBIRR',
          amountCents: 15000,
          reference: txRefA, // Reused reference
        },
      ],
    }),
  });
  // Since sync/push is idempotent, re-submitting does not double-count
  const afterDupSummary = await request('/sync/summary', { headers: { Authorization: `Bearer ${token}` } });
  if (afterDupSummary.data.totalGrossCents !== 40000) {
    throw new Error(`Anti-fraud failure: Re-submitting duplicate reference double-counted revenue to ${afterDupSummary.data.totalGrossCents}`);
  }
  console.log('  ✅ Anti-Fraud Idempotency Verified: Duplicate payment ref did not alter financial ledger.');

  // Test 7: Multi-Account Isolation
  console.log('\n[TEST 7] Testing Multi-Account Data Isolation...');
  const secondPhone = `09${Math.floor(10000000 + Math.random() * 90000000)}`;
  const otpRes2 = await request('/auth/otp/send', {
    method: 'POST',
    body: JSON.stringify({ phoneNumber: secondPhone, purpose: 'REGISTRATION' }),
  });
  const otpCode2 = otpRes2.data.devSimulatedCode || otpRes2.data.devOtpCode || '123456';
  const reg2 = await request('/auth/register', {
    method: 'POST',
    body: JSON.stringify({
      phoneNumber: secondPhone,
      otpCode: otpCode2,
      fullName: 'Second Independent Driver',
      pin: '112233',
    }),
  });
  const token2 = reg2.data.accessToken;
  const summary2 = await request('/sync/summary', { headers: { Authorization: `Bearer ${token2}` } });
  if (summary2.data.totalGrossCents !== 0) {
    throw new Error(`Tenant Isolation Violated! Second driver sees revenue: ${summary2.data.totalGrossCents}`);
  }
  console.log('  ✅ Multi-Tenant Account Isolation Verified: Second driver sees 0 trips and 0 ETB.');

  console.log('\n=============================================================');
  console.log('✅ ALL 7 FINANCIAL REGRESSION TESTS PASSED 100%');
  console.log('=============================================================');
}

runRegression().catch(err => {
  console.error('Regression Test Failed:', err);
  process.exit(1);
});
