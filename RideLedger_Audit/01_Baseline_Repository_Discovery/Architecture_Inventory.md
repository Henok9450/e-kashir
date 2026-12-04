# Stage 1: Architecture Inventory & System Mapping

## 1. System Overview & Technology Stack

RideLedger is designed as a hybrid fintech ecosystem for Ethiopian shared-taxi/minibus operators and fleet administrators.

```mermaid
graph TD
    subgraph Mobile Client [Android Native Application]
        MR[SmsReceiver.java - BroadcastReceiver] -->|Telephony.SMS_RECEIVED| MA[MainActivity.java]
        SI[Share Intent - action.SEND] -->|text/plain| MA
        MA --> UI[Programmatic Views: Overview / Active / Start / Routes / Reports]
        MA --> SP[SharedPreferences: RideLedgerPrefs / Routes]
        MA --> LPE[Local Telebirr Regex Ingestion Engine]
    end

    subgraph Backend API [NestJS 10.4.15 Gateway - Port 4000]
        AC[Auth Module - JWT / bcryptjs]
        TM[Trips Module & Session Manager]
        TXM[Transactions & SMS Import Module]
        ME[Matching Engine - 9-factor scoring]
        RM[Reports & Reconciliation Module]
        FM[Fleets & Expenses Module]
        PR[Prisma ORM 5.22.0]
    end

    subgraph Data Tier [PostgreSQL 16 - Port 5432]
        DB[(PostgreSQL Database - 22 Models)]
    end

    subgraph Web Portal [Next.js 14.2.20 - Port 3000]
        WP[Fleet Dashboard / Driver Management / CSV Handover Export]
    end

    MA -.->|Independent / Offline Operation| SP
    WP -->|REST API HTTP/JSON| Backend API
    Backend API --> PR --> DB
```

---

## 2. Component Inventory

### 2.1 Android Mobile Layer (`/mobile`)
- **Primary Operational Codebase**:
  - `MainActivity.java` (3,425 lines): Contains the complete operational user interface, route manager, active trip session tracker, programmatic view builder, trilingual localization dictionary (`EN`, `AM`, `OM`), local financial calculators, and dialog managers.
  - `SmsReceiver.java`: Registered in `AndroidManifest.xml` with priority 999 to intercept incoming Telebirr transaction receipts and relay them directly to `MainActivity`.
- **Secondary Codebase (Jetpack Compose / Room)**:
  - `AppDatabase.kt`, `Daos.kt`, `Entities.kt`, `TelebirrSmsParser.kt`, `ReconciliationEngine.kt`, `Screens.kt`, `Theme.kt`, `MainActivity.kt`.
  - *Audit Note*: The automated build script (`mobile/build_apk.ps1`) compiles Java sources (`MainActivity.java`, `SmsReceiver.java`) directly into bytecode and DEX via `javac` and `d8`. The Kotlin Compose sources are maintained in parallel in the repository.
- **Build & Signing Harness**:
  - `mobile/build_apk.ps1`: Uses Android SDK 34 Build-Tools (`aapt2`, `javac`, `d8`, `zipalign`, `apksigner`) with JDK 17.
  - Keystore: `mobile/rideledger-release.keystore` (RSA 2048, self-signed release key).
  - Signature Schemes: Verified for APK Signature Schemes v2 and v3.

### 2.2 Backend Platform (`/backend`)
- **Runtime**: Node.js v20+ / TypeScript 5.7 / NestJS 10.4.
- **Data Access**: Prisma ORM 5.22 interacting with PostgreSQL 16.
- **Modules**:
  - `AuthModule`: Implements JWT bearer tokens, `bcryptjs` password hashing, role-based guards (`INDIVIDUAL_DRIVER`, `FLEET_DRIVER`, `FLEET_OWNER`, `ADMIN`).
  - `TripsModule`: Manages trip lifecycle states (`DRAFT`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`).
  - `SmsParserModule`: Parser service supporting Telebirr (English & Amharic), Commercial Bank of Ethiopia (CBE), Bank of Abyssinia (BOA), and Awash Bank.
  - `MatchingModule`: 9-factor multi-criteria heuristic scoring engine evaluating amount match, timestamp proximity, passenger phone match, and payment method.
  - `TransactionsModule`: Handles payment ingestion, duplicate detection, reversals, and candidate allocation.
  - `ReportsModule`: Generates handover reconciliation summaries and export feeds.
  - `FleetsModule` & `ExpensesModule`: Multi-tenant vehicle fleet allocation and operational fuel/maintenance expense tracking.

### 2.3 Web Dashboard (`/web`)
- **Runtime**: Next.js 14.2 (App Router) + React 18 + Tailwind CSS.
- **Endpoints**:
  - `/`: Executive KPI overview and fleet revenue tracking.
  - `/trips`: Active and historic trip registers.
  - `/reconciliation`: Financial transaction review, smart matching scores, and Telebirr candidate association.
  - `/drivers`: Driver profiles, assigned minibus permits, and shift logs.
  - `/reports`: Date-filtered daily handover statement generator with CSV export.

### 2.4 Database Architecture (`/backend/prisma/schema.prisma`)
- **Engine**: PostgreSQL 16.
- **Financial Architecture**:
  - All financial values stored as 64-bit integer minor units (`amountCents: Int` in ETB cents, where 1 ETB = 100 cents).
  - Floating-point arithmetic is strictly prohibited at the schema level.
- **Idempotency Constraints**:
  - `@@unique([driverId, providerTransactionRef])` on `Transaction` prevents duplicate recording of identical provider transaction IDs per driver.
  - `@@unique([tripId, transactionId])` on `TripPaymentAllocation` guarantees single-association integrity.

---

## 3. Communication & Data Flow

1. **SMS Ingestion Path**:
   - `SmsReceiver` catches `SMS_RECEIVED` broadcast -> Checks sender for `telebirr` -> Extracts raw SMS text -> Passes via intent/callback to `MainActivity.processIncomingSmsDuringTrip()`.
2. **Offline Local Settlement**:
   - When active trip is running, passenger payments are parsed in real time, associated with `activeTripId`, and added to `activeTripPayments`.
   - On destination arrival, trip is closed with physical cash input, and roll-up metrics update `todayTotalTelebirrCents` and `todayTotalCashCents` stored in `SharedPreferences`.
3. **Backend API Synchronization**:
   - Mobile and Web clients send REST payloads over HTTPS/TLS to NestJS port 4000.
   - JWT tokens authenticate requests; tenant ID isolates fleet accounts.
