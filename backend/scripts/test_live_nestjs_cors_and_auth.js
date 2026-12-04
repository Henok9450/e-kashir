const { spawn, execSync } = require('child_process');
const path = require('path');
const http = require('http');

require(path.join(__dirname, '../node_modules/dotenv')).config({
  path: path.join(__dirname, '../.env'),
});

async function testLiveNestJsCors() {
  console.log('=== LIVE NESTJS CORS & AUTH INTEGRATION DRILL ===\n');
  const results = [];

  const mainPath = path.join(__dirname, '..', 'dist', 'src', 'main.js');
  const env = {
    ...process.env,
    NODE_ENV: 'production',
    ALLOW_DEV_MASTER_OTP: 'false',
    PORT: '4005',
  };

  // 1. Startup Test: NODE_ENV=production with CORS_ORIGIN="*" -> Must fail on boot
  {
    let failedOnBoot = false;
    let bootError = '';
    try {
      execSync(`node "${mainPath}"`, {
        env: { ...env, CORS_ORIGIN: '*' },
        timeout: 5000,
        encoding: 'utf8',
        stdio: 'pipe',
      });
    } catch (err) {
      failedOnBoot = true;
      bootError = err.stderr || err.message;
    }
    results.push({
      test: '1. Production boot with CORS_ORIGIN="*" fails securely',
      bootBlocked: failedOnBoot,
      errorSnippet: bootError.slice(0, 150),
      passed: failedOnBoot && bootError.includes('Wildcard "*" or empty origin is strictly forbidden'),
    });
  }

  // 2. Startup Test: NODE_ENV=production with missing/empty CORS_ORIGIN -> Must fail on boot
  {
    let failedOnBoot = false;
    let bootError = '';
    try {
      execSync(`node "${mainPath}"`, {
        env: { ...env, CORS_ORIGIN: '' },
        timeout: 5000,
        encoding: 'utf8',
        stdio: 'pipe',
      });
    } catch (err) {
      failedOnBoot = true;
      bootError = err.stderr || err.message;
    }
    results.push({
      test: '2. Production boot with missing/empty CORS_ORIGIN fails securely',
      bootBlocked: failedOnBoot,
      errorSnippet: bootError.slice(0, 150),
      passed: failedOnBoot && bootError.includes('CORS_ORIGIN must be explicitly configured'),
    });
  }

  // 3. Start live server with valid production CORS allowlist:
  const validOrigins = 'https://rideledger-download.onrender.com,https://rideledger.et';
  const serverProc = spawn('node', ['dist/src/main.js'], {
    cwd: path.join(__dirname, '..'),
    env: { ...env, CORS_ORIGIN: validOrigins },
    stdio: 'pipe',
  });

  // Wait for server to output ready message
  await new Promise((resolve, reject) => {
    let resolved = false;
    serverProc.stdout.on('data', (d) => {
      const msg = d.toString();
      if (msg.includes('RideLedger Backend running') && !resolved) {
        resolved = true;
        resolve();
      }
    });
    serverProc.stderr.on('data', (d) => {
      // console.error('Server err:', d.toString());
    });
    setTimeout(() => {
      if (!resolved) {
        resolved = true;
        resolve();
      }
    }, 8000);
  });

  // Helper to make HTTP requests
  function makeRequest(path, originHeader = null, authHeader = null) {
    return new Promise((resolve) => {
      const headers = {};
      if (originHeader) headers['Origin'] = originHeader;
      if (authHeader) headers['Authorization'] = authHeader;

      const req = http.request(
        {
          hostname: '127.0.0.1',
          port: 4005,
          path,
          method: 'GET',
          headers,
        },
        (res) => {
          let body = '';
          res.on('data', (c) => (body += c));
          res.on('end', () => {
            resolve({
              statusCode: res.statusCode,
              headers: res.headers,
              body,
            });
          });
        }
      );
      req.on('error', (err) => {
        resolve({ error: err.message });
      });
      req.end();
    });
  }

  // Test 3: Request from authorized web origin
  const resValid = await makeRequest('/health', 'https://rideledger.et');
  const allowOriginHeader = resValid.headers?.['access-control-allow-origin'];
  results.push({
    test: '3. Live HTTP request with valid Origin header',
    requestOrigin: 'https://rideledger.et',
    statusCode: resValid.statusCode,
    accessControlAllowOrigin: allowOriginHeader,
    passed: resValid.statusCode === 200 && allowOriginHeader === 'https://rideledger.et',
  });

  // Test 4: Request from unauthorized browser origin
  const resInvalid = await makeRequest('/health', 'https://attacker-domain.com');
  const invalidAllowOrigin = resInvalid.headers?.['access-control-allow-origin'];
  results.push({
    test: '4. Live HTTP request with unauthorized Origin header (no 500 error, no allow-origin header)',
    requestOrigin: 'https://attacker-domain.com',
    statusCode: resInvalid.statusCode,
    accessControlAllowOrigin: invalidAllowOrigin || 'NONE',
    passed: !invalidAllowOrigin && resInvalid.statusCode === 200,
  });

  // Test 5: Native Android request without Origin header
  const resAndroid = await makeRequest('/health', null);
  results.push({
    test: '5. Native Android request (no Origin header)',
    statusCode: resAndroid.statusCode,
    serviceRunning: resAndroid.body?.includes('RideLedger Cloud Backend'),
    passed: resAndroid.statusCode === 200 && resAndroid.body?.includes('RideLedger Cloud Backend'),
  });

  // Test 6: Auth & Authorization Independence from CORS
  // Unauthenticated request to protected endpoint /api/v1/trips/active with valid CORS origin
  const resAuthCheck = await makeRequest('/api/v1/trips/active', 'https://rideledger.et');
  results.push({
    test: '6. Auth independent of CORS (HTTP 401 on protected endpoint without Bearer token)',
    endpoint: '/api/v1/trips/active',
    statusCode: resAuthCheck.statusCode,
    passed: resAuthCheck.statusCode === 401,
  });

  // Terminate test server
  serverProc.kill();

  console.log(JSON.stringify(results, null, 2));
  const allPassed = results.every((r) => r.passed);
  console.log('\nALL 6 LIVE CORS & AUTH TESTS PASSED:', allPassed);
  return { allPassed, results };
}

testLiveNestJsCors().catch((err) => {
  console.error('Test failed:', err);
  process.exit(1);
});
