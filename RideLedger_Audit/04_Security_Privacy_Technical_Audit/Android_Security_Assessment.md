# Stage 4: Android Platform Security Assessment

## 1. Android Manifest Audit

```xml
<manifest package="et.rideledger.app">
    <uses-sdk android:minSdkVersion="24" android:targetSdkVersion="34" />
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <uses-permission android:name="android.permission.RECEIVE_SMS" />
    <uses-permission android:name="android.permission.READ_SMS" />
    <uses-permission android:name="android.permission.VIBRATE" />
...
```

### 1.1 Target SDK Version
- **Target SDK:** API 34 (Android 14).
- **Min SDK:** API 24 (Android 7.0 Nougat).
- **Compliance:** Satisfies modern Google Play API requirements (Target API >= 34).

### 1.2 Android Application Backup Configuration
- In `AndroidManifest.xml` line 16:
  ```xml
  android:allowBackup="true"
  ```
  - **Risk:** With `allowBackup="true"`, any user or physical attacker connecting the device via USB can execute `adb backup -f backup.ab et.rideledger.app` and extract `RideLedgerPrefs.xml` containing driver credentials, phone numbers, vehicle registration, and route configurations in plaintext.
  - **Remediation:** Set `android:allowBackup="false"` in the `<application>` tag for financial security.

### 1.3 Exported Component Boundaries
- **`.MainActivity`:**
  - `android:exported="true"`: Required for launcher activity and `android.intent.action.SEND` SMS share receipt.
  - `launchMode="singleTop"`: Prevents redundant activity instances when sharing texts from external messaging clients.
- **`.SmsReceiver`:**
  - `android:exported="true"`: Required by the Android OS telephony stack.
  - `android:permission="android.permission.BROADCAST_SMS"`: **Crucial Security Control.** Protects the receiver from unauthorized inter-process spoofing by third-party applications lacking system signature privileges.

---

## 2. APK Signature & Packaging Integrity

- Verified with Android SDK `apksigner.jar verify -v`:
  - **APK Signature Scheme v1 (JAR signing):** False
  - **APK Signature Scheme v2 (Full APK Signature):** **TRUE (Verified)**
  - **APK Signature Scheme v3 (Key Rotation Proof):** **TRUE (Verified)**
  - **ZipAlignment:** Verified (4-byte alignment).
- **Finding:** The generated release APK meets modern Android runtime signature integrity requirements and will install without verification failures on Android 11 through Android 14.
