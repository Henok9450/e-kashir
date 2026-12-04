# Stage 4: Privacy & Data Protection Assessment

## 1. Regulatory Context (Ethiopian Data Protection & Privacy)

The Federal Democratic Republic of Ethiopia has enacted data protection standards emphasizing lawful processing, data minimization, transparency, purpose limitation, and individual privacy. RideLedger's handling of passenger financial records and SMS communications was reviewed against these principles.

---

## 2. Privacy Audit Findings

### 2.1 SMS Content Inspection & Minimization
- **Processing Scope:** The application intercepts incoming broadcasts via `android.provider.Telephony.SMS_RECEIVED`.
- **Filtering Mechanism:**
  - `MainActivity.java` (lines 480–506) immediately filters out:
    - Outgoing personal transfers (`you have transferred`, `sent etb`, `debited`, `you paid`).
    - Balance inquiries (`balance is`, `current balance`).
    - One-time passwords (`otp`, `verification code`).
    - Marketing & non-financial messages (`welcome to`).
  - **Verdict:** **PASS.** Only incoming payment receipts from Telebirr / CBE Birr proceed to transaction ingestion. Private personal communications are discarded immediately from memory without persistence or network transmission.

### 2.2 Passenger PII Handling (Masked Numbers)
- In actual Telebirr transfer notifications, Ethio Telecom masks passenger phone numbers (e.g. `Belayneh Tena(2519****1233)`).
- The application stores the masked format directly, respecting the telecom carrier's built-in redaction.
- **Defect Identified (FUNC-002):** When sender information is missing, the mobile client generates a synthetic random phone number (`"09" + Math.random()`), which introduces fictitious PII into the passenger ledger.

### 2.3 Third-Party Tracking & Surveillance
- Static analysis of `MainActivity.java`, `AndroidManifest.xml`, and `build.gradle.kts` confirms:
  - **ZERO ad networks** (no Google AdMob, Unity, AppLovin).
  - **ZERO third-party trackers** (no Facebook SDK, AppsFlyer, Adjust, Branch).
  - **ZERO analytics harvesting** (no Firebase Analytics, Mixpanel, Segment).
- **Verdict:** **EXCELLENT.** RideLedger is free of commercial telemetry and data broker harvesting, which is rare in commercial FinTech apps.

### 2.4 Over-Permissioning Risk (Manifest Declaration)
- `AndroidManifest.xml` line 12 declares:
  ```xml
  <uses-permission android:name="android.permission.READ_SMS" />
  ```
  - **Issue:** The application never invokes `ContentResolver` to query the SMS inbox content provider. It relies entirely on `RECEIVE_SMS`.
  - **Remediation:** Remove `READ_SMS` from the manifest to adhere to data minimization principles and prevent Google Play policy violations.
