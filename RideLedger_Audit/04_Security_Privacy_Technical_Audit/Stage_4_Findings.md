# Stage 4: Security & Privacy Findings

The following security, privacy, and technical findings were documented during the audit:

---

### Finding SEC-002: Missing Rate Limiting on Authentication & OTP Endpoints
- **Category:** API Security / OWASP API4
- **Component:** `backend/src/modules/auth/auth.controller.ts`
- **Classification:** CONFIRMED
- **Severity:** P1 (HIGH)
- **Impact:** Attackers can execute automated brute-force attacks against driver phone numbers or spam the OTP generation endpoint, incurring SMS costs and risking denial of service.
- **Evidence:** `@nestjs/throttler` is not installed or configured in `AppModule`, and `@Throttle()` decorators are missing on `/auth/login` and `/auth/send-otp`.

---

### Finding SEC-003: Hardcoded Development Master OTP Bypass in Authentication Service
- **Category:** Authentication Security
- **Component:** `backend/src/modules/auth/auth.service.ts` (lines 121–123)
- **Classification:** CODE VERIFIED
- **Severity:** P1 (HIGH)
- **Impact:** If the backend environment is launched with `NODE_ENV` undefined or set to anything other than `"production"` (e.g. `staging`, `test`, or default), any user can log in to any driver account using static code `123456`.
- **Evidence:** Line 121:
  ```typescript
  const isMasterCode = process.env.NODE_ENV !== 'production' && dto.otpCode === '123456';
  ```

---

### Finding SEC-004: Android Application Backup Enabled in Manifest
- **Category:** Android Security
- **Component:** `mobile/app/src/main/AndroidManifest.xml` (line 16)
- **Classification:** CONFIRMED
- **Severity:** P2 (MEDIUM)
- **Impact:** Anyone with physical access to the device can enable USB debugging and extract the driver's unencrypted `SharedPreferences` file (`RideLedgerPrefs.xml`) containing phone numbers, permit licenses, and route histories via `adb backup`.
- **Evidence:** `android:allowBackup="true"` is enabled without backup content restriction rules.

---

### Finding PRIV-001: Unused High-Risk `READ_SMS` Permission Declared in Manifest
- **Category:** Privacy & Policy Compliance
- **Component:** `mobile/app/src/main/AndroidManifest.xml` (line 12)
- **Classification:** CONFIRMED
- **Severity:** P2 (MEDIUM)
- **Impact:** Declaring `READ_SMS` without using it increases the application's permission footprint, triggers user hesitation upon install, and causes automatic rejection under Google Play's SMS and Call Log Permissions Policy.
- **Evidence:** `MainActivity.java` and `SmsReceiver.java` only utilize `RECEIVE_SMS`; `READ_SMS` is never queried via `ContentResolver`.

---

### Finding PRIV-002: Unencrypted Local Storage of Driver & Vehicle Credentials
- **Category:** Data Protection & Cryptography
- **Component:** `MainActivity.java` (`loadUserSession` / `saveUserSession`)
- **Classification:** CONFIRMED
- **Severity:** P2 (MEDIUM)
- **Impact:** Driver full name, phone number, vehicle plate, and permit license are saved in plaintext XML in the application sandbox.
- **Evidence:** Line 432 utilizes standard `getSharedPreferences("RideLedgerPrefs", Context.MODE_PRIVATE)` rather than Android Jetpack's `EncryptedSharedPreferences`.
