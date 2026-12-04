# RideLedger System Architecture

## 1. System Overview
RideLedger is designed with a multi-tier, offline-first fintech architecture:

```
[Android Mobile App (Kotlin + Compose + Room)]
         │ (Offline-First Sync / REST API)
         ▼
[NestJS REST API Gateway (Port 4000)]
   ├── Auth & JWT Security (RBAC)
   ├── Trips Module & Ledger
   ├── Transactions & SMS Parser Engine
   ├── Smart Reconciliation Engine (9-factor scoring)
   ├── Expenses Module
   ├── Fleet Tenant Isolation
   └── Reports & Handover Export
         │
         ▼
[PostgreSQL Database 16 (Port 5432)]

[Next.js Fleet Management Portal (Port 3000)]
         │ (REST API Consumption)
         ▼
[NestJS REST API Gateway]
```

## 2. Component Design

### 2.1 Mobile Application (Android)
- **Framework**: Jetpack Compose & Material 3.
- **Offline-First Storage**: Android Room Database (`AppDatabase`) stores pending trips, transactions, allocations, and expenses locally.
- **SMS Ingestion**: Google Play compliant Android Share Intent (`android.intent.action.SEND`) + manual paste input. No broad intrusive `READ_SMS` permissions required.
- **Localization**: Supports English (`values/strings.xml`) and Amharic (`values-am/strings.xml`).

### 2.2 Backend Platform (NestJS + TypeScript)
- **Controller-Service-Repository Pattern**: Clean Separation of Concerns.
- **Prisma ORM**: Type-safe database queries against PostgreSQL 16.
- **Financial Minor Units**: All monetary amounts are handled strictly as integer minor units (`amountCents: Int` in ETB cents, e.g. ETB 400.00 = 40,000 cents). Zero floating-point arithmetic.
- **Idempotency**: Strict unique constraint on `[driverId, providerTransactionRef]` guarantees that imported SMS transactions cannot be duplicate-ingested.

### 2.3 Smart Reconciliation & Matching Engine
Evaluates transactions against trips using 9 transparent factors:
1. **Amount Match** (+45 for exact match of outstanding balance, +35 for total fare, +20 for partial payment).
2. **Timestamp Proximity** (+35 within 15 min of completion, +25 within 1 hr, +15 within 3 hrs).
3. **Passenger Phone Match** (+20 for normalized phone match).
4. **Expected Payment Method** (+10 for Telebirr / digital match).
5. **Score Bands**:
   - `95 - 100`: Strong Candidate (Instant match recommended)
   - `70 - 94`: Review Recommended
   - `Below 70`: Manual Matching Required

### 2.4 Web Dashboard (Next.js 14 + Tailwind CSS)
- Standalone responsive web portal for fleet managers and owners.
- Real-time fleet performance metrics, driver monitoring, vehicle assignments, and CSV reconciliation handover download.
- Tenant isolation prevents cross-fleet access.
