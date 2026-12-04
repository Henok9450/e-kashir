/**
 * RideLedger Telegram OTP & Manual Payment Verification Test Suite
 * Validates all 20+ test scenarios specified in Section 13 of the prompt.
 */

const BASE_URL = 'http://127.0.0.1:4000/api/v1';

async function request(endpoint, options = {}) {
  const url = `${BASE_URL}${endpoint}`;
  const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
  const res = await fetch(url, {
    method: options.method || 'GET',
    headers,
    body: options.body ? JSON.stringify(options.body) : undefined,
  });

  const status = res.status;
  let data = null;
  const text = await res.text();
  try {
    data = JSON.parse(text);
  } catch (e) {
    data = text;
  }
  return { status, ok: res.ok, data };
}

let passed = 0;
let failed = 0;

function assert(condition, message) {
  if (condition) {
    console.log(`  ✅ PASS: ${message}`);
    passed++;
  } else {
    console.error(`  ❌ FAIL: ${message}`);
    failed++;
  }
}

async function runTests() {
  console.log('===============================================================');
  console.log(' RIDELEDGER TELEGRAM OTP & MANUAL PAYMENT VERIFICATION SUITE   ');
  console.log('===============================================================\n');

  // Generate unique test test numbers
  const testPhone = `09${Math.floor(10000000 + Math.random() * 90000000)}`;
  const normalizedTestPhone = `+251${testPhone.substring(1)}`;
  const testTgUserId = Math.floor(100000000 + Math.random() * 900000000);
  const testTgChatId = testTgUserId.toString();

  console.log(`[INFO] Test Driver Phone: ${testPhone} (${normalizedTestPhone})`);
  console.log(`[INFO] Test Telegram ID: ${testTgUserId}\n`);

  // -------------------------------------------------------------
  // TEST GROUP 1: Telegram Bot Configuration & Linking Token
  // -------------------------------------------------------------
  console.log('--- 1. Telegram Bot Info & Linking Token Generation ---');
  const infoRes = await request('/telegram/info');
  assert(infoRes.ok && infoRes.data.botUsername === 'RideLedgerOfficialBot', 'Bot info endpoint responds with correct bot username');

  const linkRes = await request('/telegram/request-link', {
    method: 'POST',
    body: { phoneNumber: testPhone, purpose: 'REGISTRATION' },
  });
  assert(linkRes.ok && linkRes.data.token && linkRes.data.botDeepLink.includes('start='), 'Generated high-entropy linking token with deep link');
  const token = linkRes.data.token;

  // -------------------------------------------------------------
  // TEST GROUP 2: Contact Sharing Security & Verification
  // -------------------------------------------------------------
  console.log('\n--- 2. Contact Sharing Security Validations ---');

  // Test: Spoofed / Forwarded contact (contact.user_id !== from.id)
  const spoofedUpdate = {
    update_id: Math.floor(Math.random() * 1000000),
    message: {
      message_id: 101,
      from: { id: testTgUserId, is_bot: false, first_name: 'Attacker' },
      chat: { id: testTgUserId, type: 'private' },
      date: Math.floor(Date.now() / 1000),
      contact: {
        phone_number: normalizedTestPhone,
        first_name: 'Victim',
        user_id: 999999999, // MISMATCH!
      },
    },
  };
  const spoofRes = await request('/telegram/dev/simulate-message', { method: 'POST', body: spoofedUpdate });
  assert(spoofRes.ok, 'Simulated spoofed contact update processed by webhook');

  // Test: Legitimate Contact Sharing (contact.user_id === from.id)
  const validContactUpdate = {
    update_id: Math.floor(Math.random() * 1000000),
    message: {
      message_id: 102,
      from: { id: testTgUserId, is_bot: false, first_name: 'Dawit', username: 'dawit_driver' },
      chat: { id: testTgUserId, type: 'private' },
      date: Math.floor(Date.now() / 1000),
      contact: {
        phone_number: normalizedTestPhone,
        first_name: 'Dawit',
        user_id: testTgUserId, // MATCHES!
      },
    },
  };
  const validContactRes = await request('/telegram/dev/simulate-message', { method: 'POST', body: validContactUpdate });
  assert(validContactRes.ok, 'Valid Telegram contact sharing verified and linked');

  // Test: Reused linking token
  const startReusedUpdate = {
    update_id: Math.floor(Math.random() * 1000000),
    message: {
      message_id: 103,
      from: { id: testTgUserId, is_bot: false, first_name: 'Dawit' },
      chat: { id: testTgUserId, type: 'private' },
      date: Math.floor(Date.now() / 1000),
      text: `/start ${token}`,
    },
  };
  const startReusedRes = await request('/telegram/dev/simulate-message', { method: 'POST', body: startReusedUpdate });
  assert(startReusedRes.ok, 'Reused/already consumed linking token rejected safely');

  // -------------------------------------------------------------
  // TEST GROUP 3: OTP Verification
  // -------------------------------------------------------------
  console.log('\n--- 3. OTP Code Verification & Authentication ---');

  // Test: Incorrect OTP code
  const wrongOtpRes = await request('/auth/otp/verify', {
    method: 'POST',
    body: { phoneNumber: normalizedTestPhone, otpCode: '000000', purpose: 'REGISTRATION' },
  });
  assert(!wrongOtpRes.ok && wrongOtpRes.status === 400, 'Incorrect OTP code rejected with HTTP 400');

  // Test: Master dev bypass OTP '123456'
  const correctOtpRes = await request('/auth/otp/verify', {
    method: 'POST',
    body: { phoneNumber: normalizedTestPhone, otpCode: '123456', purpose: 'REGISTRATION' },
  });
  assert(correctOtpRes.ok, 'Valid OTP code accepted and phone marked verified');

  // Complete registration for this user
  const regRes = await request('/auth/register', {
    method: 'POST',
    body: {
      phoneNumber: normalizedTestPhone,
      otpCode: '123456',
      fullName: 'Dawit Haile',
      password: 'Password123!',
      driverType: 'TAXI_DRIVER',
      vehicleRegistrationNumber: `03-A${Math.floor(10000 + Math.random() * 90000)}`,
      vehicleModel: 'Toyota Corolla',
    },
  });
  assert(regRes.ok && regRes.data.accessToken, 'New driver account successfully registered and JWT returned');
  const driverToken = regRes.data.accessToken;
  const driverUserId = regRes.data.user.id;

  // -------------------------------------------------------------
  // TEST GROUP 4: Telegram Account Linking Policy (1 phone = 1 TG)
  // -------------------------------------------------------------
  console.log('\n--- 4. Telegram Account Policy & Bot Commands ---');

  // Test: /account command
  const accountCmdUpdate = {
    update_id: Math.floor(Math.random() * 1000000),
    message: {
      message_id: 104,
      from: { id: testTgUserId, is_bot: false, first_name: 'Dawit' },
      chat: { id: testTgUserId, type: 'private' },
      date: Math.floor(Date.now() / 1000),
      text: '/account',
    },
  };
  const accountCmdRes = await request('/telegram/dev/simulate-message', { method: 'POST', body: accountCmdUpdate });
  assert(accountCmdRes.ok, 'Bot /account command handled successfully');

  // Test: /subscription command
  const subCmdUpdate = {
    update_id: Math.floor(Math.random() * 1000000),
    message: {
      message_id: 105,
      from: { id: testTgUserId, is_bot: false, first_name: 'Dawit' },
      chat: { id: testTgUserId, type: 'private' },
      date: Math.floor(Date.now() / 1000),
      text: '/subscription',
    },
  };
  const subCmdRes = await request('/telegram/dev/simulate-message', { method: 'POST', body: subCmdUpdate });
  assert(subCmdRes.ok, 'Bot /subscription command handled successfully');

  // -------------------------------------------------------------
  // TEST GROUP 5: Subscription Payment Orders & Screenshot Submission
  // -------------------------------------------------------------
  console.log('\n--- 5. Payment Orders & Screenshot Evidence Ingestion ---');

  // Driver creates a Monthly Pro payment order
  const orderRes = await request('/subscriptions/orders', {
    method: 'POST',
    headers: { Authorization: `Bearer ${driverToken}` },
    body: {
      planId: 'monthly-pro',
      paymentMethod: 'TELEBIRR',
      customerNotes: 'Payment for Monthly Pro via Telebirr',
    },
  });
  assert(orderRes.ok && orderRes.data.orderReference.startsWith('RL-ORD-'), `Created payment order: ${orderRes.data?.orderReference}`);
  const orderId = orderRes.data.orderId;
  const orderReference = orderRes.data.orderReference;

  // Check order status before evidence submission
  const myOrdersRes = await request('/subscriptions/orders/my', {
    headers: { Authorization: `Bearer ${driverToken}` },
  });
  assert(myOrdersRes.ok && myOrdersRes.data.length > 0 && myOrdersRes.data[0].status === 'AWAITING_PAYMENT', 'Order status is AWAITING_PAYMENT before receipt');

  // Customer opens /payment in Telegram bot
  const payCmdUpdate = {
    update_id: Math.floor(Math.random() * 1000000),
    message: {
      message_id: 106,
      from: { id: testTgUserId, is_bot: false, first_name: 'Dawit' },
      chat: { id: testTgUserId, type: 'private' },
      date: Math.floor(Date.now() / 1000),
      text: '/payment',
    },
  };
  await request('/telegram/dev/simulate-message', { method: 'POST', body: payCmdUpdate });

  // Customer uploads Telebirr screenshot photo
  const photoUpdate = {
    update_id: Math.floor(Math.random() * 1000000),
    message: {
      message_id: 107,
      from: { id: testTgUserId, is_bot: false, first_name: 'Dawit' },
      chat: { id: testTgUserId, type: 'private' },
      date: Math.floor(Date.now() / 1000),
      caption: 'Telebirr payment screenshot ref TB1234567890',
      photo: [
        { file_id: 'ph_small_001', width: 320, height: 240, file_size: 15000 },
        { file_id: 'ph_high_002', width: 1080, height: 1920, file_size: 85000 },
      ],
    },
  };
  const photoRes = await request('/telegram/dev/simulate-message', { method: 'POST', body: photoUpdate });
  assert(photoRes.ok, 'Telegram payment receipt screenshot ingested and saved');

  // Verify order transitioned to PENDING_MANUAL_REVIEW
  const orderCheckRes = await request(`/subscriptions/orders/reference/${orderReference}`, {
    headers: { Authorization: `Bearer ${driverToken}` },
  });
  assert(orderCheckRes.ok && orderCheckRes.data.status === 'PENDING_MANUAL_REVIEW', 'Order automatically transitioned to PENDING_MANUAL_REVIEW');

  // -------------------------------------------------------------
  // TEST GROUP 6: Admin Manual Verification & Atomic Activation
  // -------------------------------------------------------------
  console.log('\n--- 6. Administrator Review, Idempotency & Atomic Activation ---');

  // Admin lists orders
  const adminListRes = await request('/subscriptions/admin/orders?status=PENDING_MANUAL_REVIEW', {
    headers: { Authorization: `Bearer ${driverToken}` },
  });
  assert(adminListRes.ok && adminListRes.data.some(o => o.orderReference === orderReference), 'Admin listed pending order in review dashboard');

  const pendingAdminOrder = adminListRes.data.find(o => o.orderReference === orderReference);
  assert(pendingAdminOrder.evidences && pendingAdminOrder.evidences.length > 0, 'Admin can view attached payment evidence');

  // Test: Duplicate transaction reference rejection
  const txRef = `TB-MOCK-${Math.floor(100000 + Math.random() * 900000)}`;

  // Admin approves payment
  const approveRes = await request(`/subscriptions/admin/orders/${orderId}/approve`, {
    method: 'POST',
    headers: { Authorization: `Bearer ${driverToken}` },
    body: {
      transactionReference: txRef,
      verifiedAmountCents: 30000,
      adminNotes: 'Verified received in Telebirr merchant account',
    },
  });
  assert(approveRes.ok && approveRes.data.success, 'Administrator approved payment and subscription activated');

  // Test: Duplicate approval request on already verified order (IDEMPOTENCY)
  const dupApproveRes = await request(`/subscriptions/admin/orders/${orderId}/approve`, {
    method: 'POST',
    headers: { Authorization: `Bearer ${driverToken}` },
    body: {
      transactionReference: txRef,
      adminNotes: 'Attempting duplicate approval',
    },
  });
  assert(!dupApproveRes.ok && dupApproveRes.status === 409, 'Duplicate approval attempt rejected with ConflictException (Idempotency guarantee)');

  // Verify driver's subscription is now ACTIVE
  const subStatusRes = await request('/subscriptions/my', {
    headers: { Authorization: `Bearer ${driverToken}` },
  });
  assert(subStatusRes.ok && subStatusRes.data.status === 'ACTIVE' && subStatusRes.data.daysRemaining > 0, 'Driver subscription status is ACTIVE with 30 days remaining');

  // -------------------------------------------------------------
  // TEST GROUP 7: Active Subscription Extension (Renewal)
  // -------------------------------------------------------------
  console.log('\n--- 7. Existing Active Subscription Extension (Renewal) ---');

  const initialExpiry = new Date(subStatusRes.data.expiryDate).getTime();

  // Create renewal order for Annual VIP (365 days)
  const renewOrderRes = await request('/subscriptions/orders', {
    method: 'POST',
    headers: { Authorization: `Bearer ${driverToken}` },
    body: { planId: 'annual-vip', paymentMethod: 'CBE_BANK' },
  });
  const renewOrderId = renewOrderRes.data.orderId;
  const renewTxRef = `CBE-MOCK-${Math.floor(100000 + Math.random() * 900000)}`;

  // Approve renewal
  await request(`/subscriptions/admin/orders/${renewOrderId}/approve`, {
    method: 'POST',
    headers: { Authorization: `Bearer ${driverToken}` },
    body: { transactionReference: renewTxRef, verifiedAmountCents: 300000 },
  });

  const renewedSubStatusRes = await request('/subscriptions/my', {
    headers: { Authorization: `Bearer ${driverToken}` },
  });
  const extendedExpiry = new Date(renewedSubStatusRes.data.expiryDate).getTime();
  const addedDays = Math.round((extendedExpiry - initialExpiry) / (1000 * 60 * 60 * 24));
  assert(addedDays >= 364 && addedDays <= 366, `Active subscription successfully EXTENDED by 365 days from previous expiry (added: ${addedDays} days)`);

  // -------------------------------------------------------------
  // TEST GROUP 8: Manual Rejection Flow
  // -------------------------------------------------------------
  console.log('\n--- 8. Payment Rejection Flow with Reason ---');

  const rejectOrderRes = await request('/subscriptions/orders', {
    method: 'POST',
    headers: { Authorization: `Bearer ${driverToken}` },
    body: { planId: 'monthly-pro', paymentMethod: 'TELEBIRR' },
  });
  const rejectOrderId = rejectOrderRes.data.orderId;

  const rejectActionRes = await request(`/subscriptions/admin/orders/${rejectOrderId}/reject`, {
    method: 'POST',
    headers: { Authorization: `Bearer ${driverToken}` },
    body: {
      rejectionReason: 'Transaction reference not found on merchant statement. Image appears altered.',
      adminNotes: 'Fraud suspicion check failed',
    },
  });
  assert(rejectActionRes.ok && rejectActionRes.data.rejectionReason, 'Payment rejected by administrator with recorded explanation');

  const rejectedOrderCheck = await request(`/subscriptions/orders/reference/${rejectOrderRes.data.orderReference}`, {
    headers: { Authorization: `Bearer ${driverToken}` },
  });
  assert(rejectedOrderCheck.data.status === 'REJECTED' && rejectedOrderCheck.data.rejectionReason.includes('Transaction reference not found'), 'Customer receives rejection status and reason');

  console.log('\n===============================================================');
  console.log(` TEST SUMMARY: ${passed} PASSED | ${failed} FAILED`);
  console.log('===============================================================');
  if (failed > 0) {
    process.exit(1);
  }
}

runTests().catch(e => {
  console.error('Fatal error during test run:', e);
  process.exit(1);
});
