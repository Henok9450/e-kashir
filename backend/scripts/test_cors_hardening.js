/**
 * Test Suite: Production CORS Hardening
 * Tests all 7 required scenarios:
 * 1. Missing CORS_ORIGIN in production -> Fail securely
 * 2. Empty CORS_ORIGIN in production -> Fail securely
 * 3. Wildcard '*' CORS_ORIGIN in production -> Fail securely
 * 4. One valid production origin -> Pass & allow matching origin
 * 5. Multiple valid production origins -> Pass & allow each configured origin
 * 6. Unauthorized browser origin -> Block with Error
 * 7. Native Android request (no Origin header) -> Always allowed
 */

function validateCorsConfig(isProd, corsEnv) {
  if (isProd) {
    if (!corsEnv || corsEnv.trim() === '') {
      throw new Error('❌ Security Violation: CORS_ORIGIN must be explicitly configured in production mode.');
    }
    const origins = corsEnv.split(',').map((o) => o.trim());
    if (origins.some((o) => o === '*' || o === '')) {
      throw new Error('❌ Security Violation: Wildcard "*" or empty origin is strictly forbidden in production CORS_ORIGIN.');
    }
    for (const origin of origins) {
      try {
        const parsed = new URL(origin);
        if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') {
          throw new Error(`Invalid protocol: ${origin}`);
        }
      } catch (err) {
        throw new Error(`❌ Security Violation: Invalid production CORS origin "${origin}": ${err.message}`);
      }
    }
  }
}

function evaluateCorsRequest(isProd, corsEnv, requestOrigin) {
  validateCorsConfig(isProd, corsEnv);
  const allowedOrigins = corsEnv
    ? corsEnv.split(',').map((o) => o.trim()).filter((o) => o.length > 0)
    : [];

  let allowed = false;
  let blockedError = null;

  const callback = (err, isAllowed) => {
    if (err) blockedError = err.message;
    allowed = !!isAllowed;
  };

  // 1. Native mobile Android clients (no Origin header)
  if (!requestOrigin) {
    callback(null, true);
    return { allowed, blockedError };
  }

  // 2. Dev wildcard
  if (!isProd && (!corsEnv || corsEnv === '*')) {
    callback(null, true);
    return { allowed, blockedError };
  }

  // 3. Strict allowlist match
  if (allowedOrigins.includes(requestOrigin)) {
    callback(null, true);
  } else {
    callback(new Error(`CORS request blocked for origin: ${requestOrigin}`));
  }

  return { allowed, blockedError };
}

function runCorsTests() {
  console.log('=== RUNNING PRODUCTION CORS HARDENING TEST SUITE ===\n');
  const results = [];

  // Scenario 1: Missing CORS_ORIGIN in production
  {
    let caught = false;
    try {
      validateCorsConfig(true, undefined);
    } catch (e) {
      caught = true;
    }
    results.push({
      test: '1. Missing CORS_ORIGIN in production mode',
      expected: 'Throws fatal configuration error on startup',
      actual: caught ? 'BLOCKED_AT_BOOT' : 'ALLOWED',
      passed: caught,
    });
  }

  // Scenario 2: Empty CORS_ORIGIN in production
  {
    let caught = false;
    try {
      validateCorsConfig(true, '   ');
    } catch (e) {
      caught = true;
    }
    results.push({
      test: '2. Empty/Whitespace CORS_ORIGIN in production mode',
      expected: 'Throws fatal configuration error on startup',
      actual: caught ? 'BLOCKED_AT_BOOT' : 'ALLOWED',
      passed: caught,
    });
  }

  // Scenario 3: Wildcard '*' CORS_ORIGIN in production
  {
    let caught = false;
    try {
      validateCorsConfig(true, '*');
    } catch (e) {
      caught = true;
    }
    results.push({
      test: '3. Wildcard "*" CORS_ORIGIN in production mode',
      expected: 'Throws fatal configuration error on startup',
      actual: caught ? 'BLOCKED_AT_BOOT' : 'ALLOWED',
      passed: caught,
    });
  }

  // Scenario 4: One valid production origin
  {
    const validConfig = 'https://rideledger.et';
    const evalMatch = evaluateCorsRequest(true, validConfig, 'https://rideledger.et');
    results.push({
      test: '4. Single valid production origin (matching request)',
      config: validConfig,
      requestOrigin: 'https://rideledger.et',
      allowed: evalMatch.allowed,
      passed: evalMatch.allowed && !evalMatch.blockedError,
    });
  }

  // Scenario 5: Multiple valid production origins
  {
    const multiConfig = 'https://rideledger-download.onrender.com,https://rideledger.et';
    const evalMatch1 = evaluateCorsRequest(true, multiConfig, 'https://rideledger-download.onrender.com');
    const evalMatch2 = evaluateCorsRequest(true, multiConfig, 'https://rideledger.et');
    results.push({
      test: '5. Multiple valid production origins (both allowed)',
      config: multiConfig,
      origin1Allowed: evalMatch1.allowed,
      origin2Allowed: evalMatch2.allowed,
      passed: evalMatch1.allowed && evalMatch2.allowed,
    });
  }

  // Scenario 6: Unauthorized browser origin
  {
    const validConfig = 'https://rideledger-download.onrender.com,https://rideledger.et';
    const evalAttack = evaluateCorsRequest(true, validConfig, 'https://malicious-attacker.com');
    results.push({
      test: '6. Unauthorized browser origin blocked',
      config: validConfig,
      attackerOrigin: 'https://malicious-attacker.com',
      allowed: evalAttack.allowed,
      error: evalAttack.blockedError,
      passed: !evalAttack.allowed && evalAttack.blockedError.includes('blocked for origin'),
    });
  }

  // Scenario 7: Native Android request without Origin header
  {
    const validConfig = 'https://rideledger-download.onrender.com,https://rideledger.et';
    const evalAndroid = evaluateCorsRequest(true, validConfig, undefined); // undefined = no Origin header
    results.push({
      test: '7. Native Android request (no Origin header) preserved',
      config: validConfig,
      requestOrigin: 'null/undefined (Android native HTTP client)',
      allowed: evalAndroid.allowed,
      passed: evalAndroid.allowed && !evalAndroid.blockedError,
    });
  }

  console.log(JSON.stringify(results, null, 2));
  const allPassed = results.every(r => r.passed);
  console.log('\nALL 7 CORS HARDENING TESTS PASSED:', allPassed);
  return { allPassed, results };
}

runCorsTests();
