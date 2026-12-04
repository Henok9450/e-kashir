# RideLedger — Ethiopian Taxi & Ride Driver Financial Reconciliation Platform

> **"Every trip. Every payment. Every birr accounted for."**

RideLedger is an independent financial management, automated transaction ingestion, and trip reconciliation platform engineered specifically for Ethiopian taxi drivers (Lada, Code-3, Minibuses), ride-hailing drivers (RIDE, Feres, ET-Ride), independent transport operators, and taxi fleet owners.

---

## 🌟 The Core Problem & Solution

### The Problem in Ethiopia
Drivers frequently receive earnings across fragmented payment methods:
1. **Telebirr**
2. **Commercial Bank of Ethiopia (CBE) & other digital bank transfers**
3. **Physical Cash**
4. **Split payments** (e.g., passenger pays 100 ETB cash and 300 ETB via Telebirr)

Drivers receive SMS confirmations from payment systems without trip context, leading to forgotten balances, uncollected fares, unmatched payments, and manual bookkeeping friction when handing over cash to vehicle fleet owners.

### The Solution: RideLedger
- **Smart SMS Ingestion**: Telebirr & CBE SMS messages can be shared directly into the app using Android's native share sheet or pasted manually.
- **Smart Trip-to-Payment Matching**: Matches payments to trips based on 9 weighted factors with transparent score bands:
  - **95–100**: Strong Candidate (Instant match)
  - **70–94**: Review Recommended
  - **Below 70**: Manual matching required
- **Immutable Financial Ledger**: Real many-to-many relationship between trips and payment transactions. No double-counting, exact integer minor units (ETB cents), and immutable audit logs.
- **Fleet Management Portal**: Web dashboard for fleet owners with driver monitoring, vehicle assignments, tenant isolation, and daily handover CSV exports.
- **Offline-First Android App**: Room database acts as local source of truth so drivers can log trips without network connectivity.

---

## 🏗️ Architecture & Technologies

| Layer | Technologies |
| :--- | :--- |
| **Mobile App** | Kotlin, Jetpack Compose, Material 3, Room Database, Retrofit, Coroutines |
| **Backend API** | Node.js (v22), TypeScript, NestJS, Prisma ORM, JWT, Swagger/OpenAPI |
| **Database** | PostgreSQL 16 (Live at `localhost:5432/rideledger`) |
| **Web Portal** | Next.js 14, React 18, Tailwind CSS, Lucide Icons |
| **Infrastructure** | Docker, Docker Compose, Gradle, Android SDK Build Tools 34.0.0 |

---

## 🚀 Quick Start & Live Endpoints

### 1. Backend REST API & Swagger Documentation
- **API URL**: `http://localhost:4000/api/v1`
- **Interactive Swagger Docs**: `http://localhost:4000/api/docs`

### 2. Fleet Administration Web Portal
- **Web URL**: `http://localhost:3000`
- **Credentials for Demo**:
  - Fleet Owner: Phone `0922334455` / Password `Password123!`
  - Driver: Phone `0911223344` / Password `Password123!`

### 3. Android Release Artifact
- **Signed Release APK**: `c:\Users\Administrator\TaxiLedger\mobile\rideledger-release-signed.apk`
- Signature: v1, v2, v3 verified with RSA 2048-bit key.

---

## 🧪 Testing

Run backend unit and accounting control test suites:
```bash
cd backend
npm test
```
**Test Results**: 10/10 test cases passed across all test suites (SMS Parser, Matching Engine, Trips Ledger).

---

## 📂 Documentation Directory
- [ARCHITECTURE.md](file:///c:/Users/Administrator/TaxiLedger/ARCHITECTURE.md)
- [DATABASE_DESIGN.md](file:///c:/Users/Administrator/TaxiLedger/DATABASE_DESIGN.md)
- [API_DOCUMENTATION.md](file:///c:/Users/Administrator/TaxiLedger/API_DOCUMENTATION.md)
- [SECURITY.md](file:///c:/Users/Administrator/TaxiLedger/SECURITY.md)
- [QA_TEST_REPORT.md](file:///c:/Users/Administrator/TaxiLedger/QA_TEST_REPORT.md)
- [DEPLOYMENT_GUIDE.md](file:///c:/Users/Administrator/TaxiLedger/DEPLOYMENT_GUIDE.md)
- [PROJECT_STATUS.md](file:///c:/Users/Administrator/TaxiLedger/PROJECT_STATUS.md)
- [CHANGELOG.md](file:///c:/Users/Administrator/TaxiLedger/CHANGELOG.md)
