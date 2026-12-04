const { execSync } = require('child_process');
const path = require('path');

const testSuites = [
  { name: '1. PIN & Master OTP Security Integrity', script: 'test_auth_integrity.js' },
  { name: '2. Scrypt OTP & Telegram Security Workflows', script: 'test_auth_telegram_security.js' },
  { name: '3. Production CORS Hardening & Origin Allowlist', script: 'test_cors_hardening.js' },
  { name: '4. Cash Accounting Deduplication Scenarios', script: 'test_cash_accounting_scenarios.js' },
  { name: '5. Telebirr Transaction Eligibility & Reversals', script: 'test_telebirr_eligibility.js' },
  { name: '6. End-to-End Financial Lifecycle & User Isolation', script: 'test_isolated_e2e_financial_lifecycle.js' },
  { name: '7. Live PostgreSQL Transaction Allocation Concurrency', script: 'test_postgres_concurrency_live.js' },
  { name: '8. AES-256-GCM Secure Backup Encryption & Restoration Drill', script: 'secure_backup_encryption.js' },
  { name: '9. Live NestJS Production CORS & Auth Enforcement Drill', script: 'test_live_nestjs_cors_and_auth.js' },
  { name: '10. Concurrent Manual Allocation vs Sync Engine Concurrency Drill', script: 'test_manual_vs_sync_concurrency.js' },
  { name: '11. Offline Sync Partial-Allocation & SMS Ingestion Integrity Drill', script: 'test_sync_and_sms_scenarios.js' },
  { name: '12. Complete 26-Table Backup Decryption & Disposable Restoration Drill', script: 'verify_complete_restoration.js' },
  { name: '13. Disputed Allocation Accounting & Financial Isolation Drill', script: 'test_disputed_allocation_accounting.js' },
  { name: '14. Disputed Allocation Resubmission & Duplicate Prevention Drill', script: 'test_disputed_resubmission_scenarios.js' },
];

console.log('================================================================');
console.log(' RIDELEDGER MASTER REGRESSION & FINANCIAL VERIFICATION RUNNER   ');
console.log('================================================================\n');

const suiteResults = [];

for (const suite of testSuites) {
  process.stdout.write(`Executing: ${suite.name}... `);
  const scriptPath = path.join(__dirname, suite.script);
  try {
    const output = execSync(`node "${scriptPath}"`, { encoding: 'utf8', stdio: 'pipe' });
    const passed = output.includes('PASSED: true');
    console.log(passed ? 'PASSED ✅' : 'FAILED ❌');
    suiteResults.push({
      suite: suite.name,
      script: suite.script,
      passed,
      error: passed ? null : output.slice(-500),
    });
  } catch (err) {
    console.log('ERROR ❌');
    suiteResults.push({
      suite: suite.name,
      script: suite.script,
      passed: false,
      error: err.stderr || err.message,
    });
  }
}

console.log('\n================================================================');
console.log(' MASTER REGRESSION SUMMARY REPORT                               ');
console.log('================================================================');
console.table(suiteResults);

const allPassed = suiteResults.every(r => r.passed);
console.log(`\nOVERALL SUITE VERDICT: ${allPassed ? 'ALL REGRESSION TESTS PASSED (100%)' : 'REGRESSION FAILURES DETECTED'}`);

if (!allPassed) {
  process.exit(1);
}
