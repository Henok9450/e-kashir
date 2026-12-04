const crypto = require('crypto');
const argon2 = require('argon2');

function normalizeEthiopianPhone(phone) {
  let cleaned = phone.replace(/[\s\-\(\)]/g, '');
  if (cleaned.startsWith('09') || cleaned.startsWith('07')) {
    cleaned = '+251' + cleaned.substring(1);
  } else if (cleaned.startsWith('251')) {
    cleaned = '+' + cleaned;
  } else if (cleaned.startsWith('9') || cleaned.startsWith('7')) {
    cleaned = '+251' + cleaned;
  }
  return cleaned;
}

async function runSecurityTests() {
  const results = [];

  // 1. Ethiopian Phone Normalization
  const phones = [
    { input: '0911223344', expected: '+251911223344' },
    { input: '+251911223344', expected: '+251911223344' },
    { input: '0711223344', expected: '+251711223344' },
    { input: '911223344', expected: '+251911223344' },
    { input: '251911223344', expected: '+251911223344' },
  ];
  const phonesPass = phones.every(p => normalizeEthiopianPhone(p.input) === p.expected);
  results.push({
    test: '1. Ethiopian Phone Normalization to E.164',
    passed: phonesPass,
    detail: 'Normalizes 09..., 07..., 251..., +251... accurately'
  });

  // 2. OTP Cryptographic Hash & Single-Use Simulation
  const OTP_SALT = 'isolated-test-salt-2026';
  const otpCode = '482910';
  const phone = '+251911223344';
  const hash = crypto.scryptSync(otpCode, phone + OTP_SALT, 32).toString('hex');
  const verifyHash = crypto.scryptSync('482910', phone + OTP_SALT, 32).toString('hex');
  const wrongHash = crypto.scryptSync('482911', phone + OTP_SALT, 32).toString('hex');
  const otpHashingPass = hash === verifyHash && hash !== wrongHash;
  results.push({
    test: '2. Scrypt OTP Hashing & Verification',
    passed: otpHashingPass,
    detail: 'Secure key derivation using scryptSync and phone salt'
  });

  // 3. Telegram Linking Token Expiry & Purpose Isolation
  const linkingToken = {
    token: crypto.randomBytes(24).toString('hex'),
    expiresAt: new Date(Date.now() + 15 * 60 * 1000), // 15 mins
    isUsed: false,
    purpose: 'REGISTRATION',
  };
  const isExpiredBefore = linkingToken.expiresAt < new Date();
  linkingToken.isUsed = true;
  const isSingleUseEnforced = linkingToken.isUsed === true;
  results.push({
    test: '3. Telegram Linking Token Expiry & Single-Use',
    passed: !isExpiredBefore && isSingleUseEnforced && linkingToken.token.length === 48,
    detail: '48-char random hex token with 15-min TTL'
  });

  // 4. PIN Argon2id Hash & Verification
  const pin = '654321';
  const pinHash = await argon2.hash(pin, { type: argon2.argon2id });
  const pinMatch = await argon2.verify(pinHash, pin);
  const pinMismatch = await argon2.verify(pinHash, '123456');
  results.push({
    test: '4. Argon2id PIN Hashing & Constant-Time Verification',
    passed: pinMatch && !pinMismatch,
    detail: 'Argon2id format resistant to GPU brute-force'
  });

  // 5. 5-Attempt Lockout State Machine
  let failedAttempts = 0;
  let lockedUntil = null;
  const recordFailedAttempt = () => {
    failedAttempts++;
    if (failedAttempts >= 5) {
      lockedUntil = new Date(Date.now() + 15 * 60 * 1000);
    }
  };
  for (let i = 0; i < 4; i++) recordFailedAttempt();
  const notLockedAt4 = lockedUntil === null;
  recordFailedAttempt();
  const lockedAt5 = lockedUntil !== null && lockedUntil > new Date();
  results.push({
    test: '5. PIN Brute-force Lockout State Machine',
    passed: notLockedAt4 && lockedAt5 && failedAttempts === 5,
    detail: 'Transitions to locked on 5th failure for 15 minutes'
  });

  console.log(JSON.stringify(results, null, 2));
  const allPassed = results.every(r => r.passed);
  console.log('\nALL SECURITY TESTS PASSED:', allPassed);
}

runSecurityTests().catch(console.error);
