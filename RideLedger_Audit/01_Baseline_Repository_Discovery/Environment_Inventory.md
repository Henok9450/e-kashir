# Stage 1: Environment Inventory

## 1. Environment Classification

| Environment | Purpose | Accessibility | Safety for Testing |
|---|---|---|---|
| **Local Development** | Source compilation, static analysis, unit test suites | FULLY ACCESSIBLE | SAFE |
| **Local Test Daemon (Backend)** | NestJS REST API Gateway on port 4000 | RUNNING | SAFE (Isolated Local DB) |
| **Local Web Daemon (Frontend)** | Next.js 14 Fleet Management Portal on port 3000 | RUNNING | SAFE (Mock / Local Data) |
| **Android Build Harness** | Android SDK 34 / AAPT2 / D8 / apksigner / JDK 17 | OPERATIONAL | SAFE |
| **Physical Android Device** | End-user hardware testing (driver phone) | CONNECTED VIA WI-FI | SAFE (User Sideload) |
| **Android Emulator** | Headless virtual device | UNAVAILABLE (No active AVD) | N/A |
| **Production Cloud Gateway** | Live Telebirr / CBE payment APIs | NOT CONFIGURED | N/A |

---

## 2. Infrastructure & Tooling Matrix

- **Operating System:** Windows Server / Windows 11 (AMD64)
- **Java Development Kit:** OpenJDK 17.0.12 (`C:\Users\Administrator\tools\jdk-17\jdk-17.0.12+7`)
- **Android SDK:** API Level 34 (`C:\Users\Administrator\tools\android-sdk`)
  - Build-Tools: Version 34.0.0 (`aapt2.exe`, `d8.bat`, `zipalign.exe`, `apksigner.jar`)
  - Target Platform: `android-34/android.jar`
  - Min SDK Version: 24 (Android 7.0 Nougat)
  - Target SDK Version: 34 (Android 14 Upside Down Cake)
- **Node.js Ecosystem:**
  - Node.js: v20.x
  - Package Manager: npm 10.x
  - Testing Framework: Jest 29.7.0 with `ts-jest`
- **Database Engine:**
  - Prisma Client: 5.22.0
  - Target: PostgreSQL 16
- **Network Interfaces:**
  - Loopback: `127.0.0.1`
  - Wi-Fi Host IP: `172.16.14.51`
  - Backend Port: `4000` (TCP Listen)
  - Web Portal Port: `3000` (TCP Listen on `::`)

---

## 3. Audit Testing Limitations

1. **No Headless Android Emulator:** An Android Virtual Device (AVD) is not configured in this CI/terminal environment. Android execution audits rely on static bytecode analysis, compilation checks, APK signature verification, and user-provided screenshots from physical test devices.
2. **Offline Local Mocking:** Live carrier SMS transmissions and live Ethio Telecom Telebirr USSD gateways are not accessible without commercial telecom aggregator agreements. Audits utilize real-world Telebirr SMS transcripts and the on-device test bench.
