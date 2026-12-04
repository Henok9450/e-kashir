const { PrismaClient } = require('./node_modules/@prisma/client');
const crypto = require('crypto');

const BASE_URL = 'http://localhost:4000/api/v1';
const prisma = new PrismaClient();
const OTP_SALT = 'rideledger-otp-salt-et-2026';

function hashOtp(code) {
    return crypto.createHash('sha256').update(code + OTP_SALT).digest('hex');
}

async function runTests() {
    console.log('🚀 Starting Comprehensive RideLedger Authentication & PIN Test Suite...\n');

    let passed = 0;
    let failed = 0;

    function assert(condition, message) {
        if (condition) {
            console.log(`  ✅ [PASS] ${message}`);
            passed++;
        } else {
            console.error(`  ❌ [FAIL] ${message}`);
            failed++;
        }
    }

    try {
        // Test 1: Phone check for existing phone
        console.log('--- Test 1: Phone Check (Existing Registered Phone) ---');
        const checkExistingResp = await fetch(`${BASE_URL}/auth/check-phone`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ phoneNumber: '0933738330' }),
        });
        const checkExisting = await checkExistingResp.json();
        assert(checkExisting.isRegistered === true, 'Returns isRegistered = true for existing user');
        assert(checkExisting.canLogin === true, 'Returns canLogin = true');
        assert(checkExisting.phoneNumberNormalized === '+251933738330', 'Normalizes phone correctly');

        // Test 2: Phone check for new phone
        console.log('\n--- Test 2: Phone Check (New Unregistered Phone) ---');
        const testPhone = '0977554433';
        const normTestPhone = '+251977554433';

        // Ensure test phone is not in DB
        await prisma.user.deleteMany({
            where: { OR: [{ phoneNumber: normTestPhone }, { phoneNumberNormalized: normTestPhone }] }
        });

        const checkNewResp = await fetch(`${BASE_URL}/auth/check-phone`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ phoneNumber: testPhone }),
        });
        const checkNew = await checkNewResp.json();
        assert(checkNew.isRegistered === false, 'Returns isRegistered = false for new user');
        assert(checkNew.canRegister === true, 'Returns canRegister = true');
        assert(checkNew.botUsername === 'RideLedgerOfficialBot', 'Returns correct bot username');
        assert(checkNew.botDeepLink.includes('RideLedgerOfficialBot'), 'Returns bot deep link');

        // Test 3: Registration with 6-Digit PIN
        console.log('\n--- Test 3: Driver Registration with 6-Digit PIN ---');
        const testOtp = '882211';
        const hashedOtp = hashOtp(testOtp);

        await prisma.otpVerification.create({
            data: {
                phoneNumber: normTestPhone,
                otpHash: hashedOtp,
                purpose: 'REGISTRATION',
                expiresAt: new Date(Date.now() + 10 * 60 * 1000),
                resendAfter: new Date(Date.now() + 60 * 1000),
                isVerified: false,
                attempts: 0,
            }
        });

        const initialPin = '654321';
        const regResp = await fetch(`${BASE_URL}/auth/register`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                phoneNumber: normTestPhone,
                otpCode: testOtp,
                fullName: 'Haile Gebrselassie',
                driverType: 'TAXI_DRIVER',
                preferredLanguage: 'EN',
                pin: initialPin,
            }),
        });
        const regData = await regResp.json();
        assert(regResp.status === 201, `Registration HTTP 201 (got ${regResp.status})`);
        assert(regData.accessToken && regData.accessToken.length > 20, 'Returns valid JWT accessToken');
        assert(regData.user && regData.user.fullName === 'Haile Gebrselassie', 'Profile returned correctly');

        // Verify Argon2id hash in DB
        const createdUser = await prisma.user.findFirst({
            where: { phoneNumberNormalized: normTestPhone },
        });
        assert(createdUser.pinHash && createdUser.pinHash.startsWith('$argon2id$'), 'PIN is securely hashed using Argon2id');

        // Verify new user has 0 trips and 0 payments in Supabase
        const userTrips = await prisma.trip.findMany({ where: { driverId: createdUser.id } });
        const userTxns = await prisma.transaction.findMany({ where: { driverId: createdUser.id } });
        assert(userTrips.length === 0, 'New account starts with 0 trips (Strict Data Isolation)');
        assert(userTxns.length === 0, 'New account starts with 0 payments (Strict Data Isolation)');

        // Test 4: Routine Login with 6-Digit PIN (No OTP)
        console.log('\n--- Test 4: Routine Driver Login with 6-Digit PIN ---');
        const loginResp = await fetch(`${BASE_URL}/auth/login/pin`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                phoneNumber: testPhone,
                pin: initialPin,
            }),
        });
        const loginData = await loginResp.json();
        assert(loginResp.status === 200, `Login HTTP 200 (got ${loginResp.status})`);
        assert(loginData.accessToken != null, 'Returns JWT access token on PIN login');
        assert(loginData.user.id === createdUser.id, 'Authenticated user matches registered driver');

        // Test 5: Incorrect PIN and Progressive Lockout
        console.log('\n--- Test 5: Incorrect PIN Attempts and 15-Minute Lockout ---');
        const wrongPinResp = await fetch(`${BASE_URL}/auth/login/pin`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                phoneNumber: testPhone,
                pin: '000000',
            }),
        });
        assert(wrongPinResp.status === 401, `Wrong PIN returns HTTP 401 (got ${wrongPinResp.status})`);

        // Perform 4 more failed attempts to reach 5 failed attempts
        for (let i = 0; i < 4; i++) {
            await fetch(`${BASE_URL}/auth/login/pin`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ phoneNumber: testPhone, pin: '000000' }),
            });
        }

        const lockedResp = await fetch(`${BASE_URL}/auth/login/pin`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                phoneNumber: testPhone,
                pin: initialPin, // Even correct PIN is blocked during lockout
            }),
        });
        const lockedData = await lockedResp.json();
        assert(lockedResp.status === 403, `5 failed attempts triggers HTTP 403 Lockout (got ${lockedResp.status})`);
        assert(lockedData.message.includes('locked'), 'Lockout error message returned');

        // Test 6: Forgot PIN Flow
        console.log('\n--- Test 6: Forgot PIN Request & Verification ---');
        // Clear rate-limiting records, clear lockout, and link Telegram for reset flow test
        await prisma.otpVerification.deleteMany({ where: { phoneNumber: normTestPhone } });
        await prisma.telegramAccountLink.create({ data: { userId: createdUser.id, phoneNumber: normTestPhone, telegramChatId: "987654321", telegramUserId: "987654321", isVerified: true } });
        await prisma.user.update({
            where: { id: createdUser.id },
            data: { failedPinAttempts: 0, pinLockoutUntil: null }
        });

        const forgotResp = await fetch(`${BASE_URL}/auth/pin/forgot`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ phoneNumber: testPhone }),
        });
        assert(forgotResp.status === 200, 'Forgot PIN request returns HTTP 200');

        // Create PIN_RESET OTP in DB
        const resetOtp = '445566';
        const hashedResetOtp = hashOtp(resetOtp);
        await prisma.otpVerification.create({
            data: {
                phoneNumber: normTestPhone,
                otpHash: hashedResetOtp,
                purpose: 'PIN_RESET',
                expiresAt: new Date(Date.now() + 10 * 60 * 1000),
                resendAfter: new Date(Date.now() + 60 * 1000),
                isVerified: false,
                attempts: 0,
            }
        });

        const verifyResetResp = await fetch(`${BASE_URL}/auth/pin/verify-reset-otp`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                phoneNumber: testPhone,
                otpCode: resetOtp,
            }),
        });
        const verifyResetData = await verifyResetResp.json();
        assert(verifyResetResp.status === 200, 'Verify reset OTP returns HTTP 200');
        assert(verifyResetData.pinResetToken != null, 'Returns temporary pinResetToken');

        // Test 7: Set New PIN
        console.log('\n--- Test 7: Reset PIN with Token ---');
        const newPin = '123987';
        const resetPinResp = await fetch(`${BASE_URL}/auth/pin/reset`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                phoneNumber: testPhone,
                pinResetToken: verifyResetData.pinResetToken,
                newPin: newPin,
            }),
        });
        assert(resetPinResp.status === 200, `Reset PIN returns HTTP 200 (got ${resetPinResp.status})`);

        // Test 8: Login with New PIN Succeeds
        console.log('\n--- Test 8: Login with Newly Reset PIN ---');
        const loginNewPinResp = await fetch(`${BASE_URL}/auth/login/pin`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                phoneNumber: testPhone,
                pin: newPin,
            }),
        });
        assert(loginNewPinResp.status === 200, 'Login with newly reset PIN succeeds (HTTP 200)');

        // Test 9: Old PIN is Rejected
        console.log('\n--- Test 9: Verify Old PIN is Rejected ---');
        const loginOldPinResp = await fetch(`${BASE_URL}/auth/login/pin`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                phoneNumber: testPhone,
                pin: initialPin,
            }),
        });
        assert(loginOldPinResp.status === 401, 'Old PIN is completely invalid (HTTP 401)');

        // Test 10: Reused Reset Token is Rejected
        console.log('\n--- Test 10: Reused Reset Token is Rejected ---');
        const reuseResp = await fetch(`${BASE_URL}/auth/pin/reset`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                phoneNumber: testPhone,
                pinResetToken: verifyResetData.pinResetToken,
                newPin: '999888',
            }),
        });
        assert(reuseResp.status === 400 || reuseResp.status === 401, 'Reused pinResetToken is rejected');

        console.log(`\n========================================`);
        console.log(`Test Results: ${passed} PASSED, ${failed} FAILED`);
        console.log(`========================================\n`);

    } catch (err) {
        console.error('Fatal test error:', err);
    } finally {
        await prisma.$disconnect();
    }
}

runTests();
