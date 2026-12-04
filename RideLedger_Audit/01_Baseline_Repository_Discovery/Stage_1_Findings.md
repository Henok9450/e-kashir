# Stage 1: Baseline Findings & Initial Observations

The following initial quality and architectural observations were identified during repository discovery and baseline compilation:

---

### Finding TECH-001: Architectural Dualism in Mobile Repository (Java vs Kotlin)
- **Category:** Architecture & Maintainability
- **Component:** `mobile/app/src/main/java/et/rideledger/app`
- **Classification:** CONFIRMED
- **Severity:** P2 (MEDIUM)
- **Impact:** High maintenance overhead and risk of feature drift. Two distinct implementations exist in parallel:
  1. A programmatic Java implementation (`MainActivity.java` + `SmsReceiver.java`, 3,425 lines) which is actively compiled by `build_apk.ps1`.
  2. A modern Kotlin/Jetpack Compose implementation (`AppDatabase.kt`, `Screens.kt`, `ReconciliationEngine.kt`, etc.) that is not currently hooked into the autonomous build pipeline.
- **Evidence:** `build_apk.ps1` executes `javac.exe` targeting `*.java` files only. The Kotlin files are ignored during bytecode generation.

---

### Finding TEST-001: Absence of Automated Test Suites in Android Layer
- **Category:** Test Coverage & QA
- **Component:** `mobile/app/src`
- **Classification:** CONFIRMED
- **Severity:** P1 (HIGH)
- **Impact:** Regressions cannot be caught before deployment without manual sideload testing on a physical phone.
- **Evidence:** Directory inspection of `mobile/app/src` confirms the presence of `main/` only. There are no `test/` (JVM unit tests) or `androidTest/` (instrumented UI tests) directories. In contrast, the backend has Jest unit tests (`sms-parser.service.spec.ts`, `matching.service.spec.ts`, `trips.service.spec.ts`).

---

### Finding DATA-001: In-Memory Active Trip State Susceptible to Process Termination
- **Category:** Reliability & Data Integrity
- **Component:** `MainActivity.java` (`activeTripPayments`)
- **Classification:** CODE VERIFIED
- **Severity:** P1 (HIGH)
- **Impact:** If the Android system kills `MainActivity` due to low memory (e.g. while the driver switches to navigation or phone calls), transactions collected during an unclosed active trip are lost from memory because they are not flushed to SQLite/SharedPreferences until `showCloseTripPrompt()` is confirmed.
- **Evidence:** In `MainActivity.java`, line 150:
  ```java
  private final List<RegisteredPassengerPayment> activeTripPayments = new ArrayList<>();
  ```
  Payments added during active monitoring are appended to this list in RAM. Permanent ledger storage occurs only at trip closure.

---

### Finding SEC-001: Embedded Release Keystore in Version Control
- **Category:** Security & Key Management
- **Component:** `mobile/rideledger-release.keystore`
- **Classification:** CONFIRMED
- **Severity:** P2 (MEDIUM)
- **Impact:** Any entity with repository read access can sign arbitrary APKs under the official RideLedger identity, violating secure supply-chain principles.
- **Evidence:** `mobile/rideledger-release.keystore` and password `android` are committed directly into git and hardcoded in `mobile/build_apk.ps1`.
