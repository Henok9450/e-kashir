# RideLedger Master Defect Register

**Engagement:** RideLedger Comprehensive Product Quality Audit  
**Stage:** Stage 6 — Final Consolidated Audit & Remediation  
**Document:** Master Defect & Quality Vulnerability Register  
**Auditor Lead:** Senior QA Architect & FinTech Quality Specialist  
**Date:** 2026-11-18  

---

## 1. Consolidated Defect Inventory

| Defect ID | Module | Title | Severity | Evidence Status | Domain |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`FIN-001`** | Mobile | Daily Ledger Resets on Process Termination / Restart | **CRITICAL** | CONFIRMED | Financial Integrity |
| **`FIN-002`** | Mobile | Unsafe Fallback to Default Fare on Parse Failure | **HIGH** | CONFIRMED | Financial Integrity |
| **`FIN-003`** | Mobile | Cross-Trip Duplicate Transaction Acceptance | **HIGH** | CONFIRMED | Financial Integrity |
| **`FIN-004`** | Mobile | Hardcoded Multipliers in Reports (`* 0.45`, `* 0.22`) | **CRITICAL** | CONFIRMED | Financial Integrity |
| **`FUNC-001`** | Mobile | SMS Dropped Silently When No Journey Active | **HIGH** | CONFIRMED | Functional Logic |
| **`FUNC-002`** | Mobile | Synthetic Phone Number Fabrication | **MEDIUM** | CONFIRMED | Functional Logic |
| **`FUNC-003`** | Mobile | Synthetic Reference Code Generation | **MEDIUM** | CONFIRMED | Functional Logic |
| **`UX-001`** | Mobile | Missing Audio / Haptic Chime on Payment Capture | **MEDIUM** | CONFIRMED | UI/UX & Interaction |
| **`UX-002`** | Mobile | Deceptive Historical Date Filtering in Reports | **HIGH** | CONFIRMED | UI/UX & Interaction |
| **`UX-003`** | Mobile | Missing Ongoing Status Notification During Active Trip | **HIGH** | CONFIRMED | UI/UX & Interaction |
| **`UX-004`** | Mobile | Missing Search / Filtering in My Routes Catalog | **LOW** | CONFIRMED | UI/UX & Interaction |
| **`ERR-001`** | Mobile | Deceptive Toast Claiming Idle SMS Was Queued | **HIGH** | CONFIRMED | Error Handling |
| **`SEC-001`** | Root/Build | Production Android Keystore Committed to Repository | **CRITICAL** | CONFIRMED | Security & Secrets |
| **`SEC-002`** | Backend | Absence of Rate Limiting on Authentication / OTP Endpoints | **HIGH** | CODE VERIFIED | Security & Backend |
| **`SEC-003`** | Backend | Master OTP (`123456`) Hardcoded in Auth Service | **HIGH** | CODE VERIFIED | Security & Backend |
| **`SEC-004`** | Mobile | `android:allowBackup="true"` Permits Plaintext Data Extraction | **MEDIUM** | CODE VERIFIED | Android Security |
| **`PRIV-001`** | Mobile | Unused High-Risk Permission (`READ_SMS`) Declared in Manifest | **HIGH** | CODE VERIFIED | Privacy & Compliance |
| **`PRIV-002`** | Mobile | Unencrypted SharedPreferences for Driver Profile PII | **MEDIUM** | CODE VERIFIED | Privacy & Storage |
| **`REL-001`** | Mobile | Screen Rotation Destroys Active Trip State & In-Flight Revenue | **CRITICAL** | CONFIRMED | Reliability |
| **`REL-002`** | Mobile | Transsion OEM Background Killer Drops Telebirr Broadcasts | **HIGH** | CODE VERIFIED | Reliability |
| **`REL-003`** | Mobile | Low-Memory Process Death Erases Unsaved Trips | **CRITICAL** | CONFIRMED | Reliability |
| **`PERF-001`** | Mobile | Dynamic Views Created Without List Recycling | **MEDIUM** | CODE VERIFIED | Performance |
| **`TEST-001`** | Mobile | Zero Automated Tests (Unit, Integration, UI) in Mobile | **HIGH** | CONFIRMED | Quality & CI/CD |
| **`TECH-001`** | Mobile | Architectural Dualism (Dormant Kotlin vs Active Java) | **MEDIUM** | CONFIRMED | Architecture |
| **`INT-001`** | Architecture | Total Client-Backend Architectural Decoupling | **HIGH** | CONFIRMED | Architecture & Sync |

---

## 2. Severity Classification Summary

```mermaid
pie title Defect Distribution by Severity
    "CRITICAL" : 6
    "HIGH" : 10
    "MEDIUM" : 8
    "LOW" : 1
```

- **CRITICAL (6 Defects)**: `FIN-001`, `FIN-004`, `SEC-001`, `REL-001`, `REL-003`, `ERR-001` (combined with silent drop). These flaws directly compromise financial truth, allow complete loss of collected driver revenue, compromise cryptographic signing keys, or render the app non-viable during standard device handling (rotation/backgrounding).
- **HIGH (10 Defects)**: `FIN-002`, `FIN-003`, `FUNC-001`, `UX-002`, `UX-003`, `SEC-002`, `SEC-003`, `PRIV-001`, `REL-002`, `TEST-001`, `INT-001`. Significant functional, privacy, security, and verification deficiencies.
- **MEDIUM (8 Defects)**: `FUNC-002`, `FUNC-003`, `UX-001`, `SEC-004`, `PRIV-002`, `PERF-001`, `TECH-001`. Sub-optimal UX, unencrypted local storage, code duplication.
- **LOW (1 Defect)**: `UX-004`. Missing search bar on routes screen.

---

## 3. Comprehensive Defect Analysis by Domain

### 3.1 Financial Integrity & Reconciliation (`FIN`)
1. **`FIN-001`**: The daily driver ledger (`todayTotalTelebirrCents`) is maintained as an ephemeral in-memory integer variable initialized to `180000` (ETB 1,800.00). Terminating the app or restarting the smartphone resets earnings to ETB 1,800.00 regardless of actual fares collected.
2. **`FIN-002`**: When an SMS is received from sender `telebirr` but the amount regex fails, the parser falls back to assigning the route's default fare. A passenger paying ETB 50 on a 150 ETB route will be credited 150 ETB if their SMS phrasing deviates from standard regex format.
3. **`FIN-003`**: Transaction reference deduplication only scans `activeTripPayments`. Once Trip A closes, its transaction references are discarded from memory. If the driver re-runs Trip B, identical SMS references will be credited a second time.
4. **`FIN-004`**: In `MainActivity.java:3080-3210`, filtering by date ("Yesterday", "Last 7 Days", "This Month") or route corridor executes heuristic scalar multiplication (`* 0.45` for corridor, `* 0.22` for expenses) rather than aggregating persisted historical records.

### 3.2 Security, Privacy & Secrets (`SEC`, `PRIV`)
1. **`SEC-001`**: `mobile/rideledger-release.keystore` and its plaintext compilation flags are stored in git history. Any third party with repository access can sign and distribute counterfeit APK updates.
2. **`SEC-002`**: Backend endpoints (`/api/v1/auth/login`, `/api/v1/auth/verify-otp`) lack Redis or in-memory rate limiting, leaving them susceptible to SMS toll fraud and OTP brute-forcing.
3. **`SEC-003`**: Non-production environments accept static OTP `123456`, which risks unauthorized access if deployed into production without explicit environment verification.
4. **`PRIV-001`**: Manifest requests `android.permission.READ_SMS`, an Android dangerous permission that will cause immediate rejection on Google Play Store unless accompanied by an SMS default handler declaration.

### 3.3 Reliability & Resilience (`REL`)
1. **`REL-001`**: Rotating the phone destroys `MainActivity`, instantly wiping in-flight active trip passenger counts, transaction lists, and running totals.
2. **`REL-002`**: Tecno HiOS and Infinix XOS aggressive battery savers terminate background SMS listeners upon app dismissal.
3. **`REL-003`**: Process death or operating system reboot wipes all active trips, with zero local database persistence.
