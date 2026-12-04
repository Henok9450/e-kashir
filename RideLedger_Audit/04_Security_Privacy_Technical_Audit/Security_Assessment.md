# Stage 4: Security Posture Assessment

## 1. Threat Modeling & Scope

The security posture of RideLedger was evaluated against OWASP Mobile Application Security Verification Standard (MASVS) and OWASP API Security Top 10 standards:

- **MASVS-STORAGE:** Secure local storage on Android.
- **MASVS-CRYPTO:** Cryptography and key management.
- **MASVS-AUTH:** User authentication and session security.
- **MASVS-NETWORK:** Secure communications.
- **MASVS-PLATFORM:** Interaction with the Android operating system.
- **MASVS-CODE:** Code quality and build integrity.

---

## 2. Authentication & Authorization Security

### 2.1 Backend Identity Architecture
- **Password Storage:** Uses `bcryptjs` with salt round factor 10. Passwords are never stored in plaintext.
- **Token Mechanism:** Stateless JSON Web Tokens (JWT) signed with HS256 algorithm.
  - Access token lifetime: 7 days (`expiresIn: '7d'`) — *Audit Note:* 7-day access token is excessively long for a financial application; standard practice is 15–60 minutes paired with refresh token rotation.
  - Refresh token lifetime: 30 days.
- **Role-Based Access Control (RBAC):**
  - Roles defined: `INDIVIDUAL_DRIVER`, `FLEET_DRIVER`, `FLEET_OWNER`, `ADMIN`.
  - Enforced via `@Roles()` decorator and `RolesGuard`.
- **IDOR Protection:**
  - Controllers uniformly derive `driverId` from authenticated `@CurrentUser('id')` JWT claim rather than client-supplied query parameters, mitigating horizontal privilege escalation.

### 2.2 Development OTP Bypass Risk
- In `backend/src/modules/auth/auth.service.ts` line 121:
  ```typescript
  const isMasterCode = process.env.NODE_ENV !== 'production' && dto.otpCode === '123456';
  ```
  - **Risk:** If an administrator deploys the container without explicitly defining `NODE_ENV=production`, the static code `123456` permits unauthorized login to any Ethiopian driver's phone number.

---

## 3. Data Storage & Cryptography

### 3.1 Mobile Client Storage
- The mobile app stores user session details (`userFullName`, `userPhone`, `userVehiclePlate`, `userVehicleModel`, `userLicense`) in unencrypted Android `SharedPreferences` (`RideLedgerPrefs.xml`).
- **Evaluation:** For devices with root access or physical theft, plaintext XML storage exposes driver identity and vehicle registration. The Android Keystore / `EncryptedSharedPreferences` is not utilized.

### 3.2 Mobile Keystore in Version Control
- The Android release keystore `rideledger-release.keystore` is stored directly inside the repository with the known password `android`. Any developer or compromised account can sign fraudulent updates under the official application identity.

---

## 4. OWASP MASVS Evaluation Summary

| MASVS Domain | Level | Status | Notes |
|---|---|---|---|
| MASVS-STORAGE | L1 | **PARTIAL** | SharedPreferences is unencrypted; Keystore unused |
| MASVS-CRYPTO | L1 | **PASS (Backend) / FAIL (Mobile Key)** | Release signing keystore committed to VCS |
| MASVS-AUTH | L1 | **PASS** | Strong bcrypt + JWT scoping; dev OTP bypass present |
| MASVS-NETWORK | L1 | **PASS** | API configured for TLS; cleartext traffic disabled |
| MASVS-PLATFORM | L1 | **PASS** | `BROADCAST_SMS` permission protection on receiver |
| MASVS-CODE | L1 | **PASS** | Clean compilation; zero external tracker SDKs |
