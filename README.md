# e-ካሸር (e-Cashier) — Automated Payment Verification, Voice-Alert & Daily Ledger for Ethiopian SMEs

> **"Every sale. Every payment. Every birr accounted for."**

**e-ካሸር (e-Cashier / e-Cashier)** is an automated payment verification, instant voice-confirmation, and always-on daily ledger platform engineered specifically for Ethiopian SMEs — retail shops, mini-markets, barbershops, salons, cafes, pharmacies, and service businesses — that accept payments across any Ethiopian bank or mobile money platform.

---

## 🌟 Core Capabilities

### 1. Always-On Daily Register (24/7 Auto-Capture)
- Automatically tracks incoming sales and outgoing expenses from `00:00` to `23:59` EAT (`Africa/Addis_Ababa`), with optional **Cashier Shift Open/Close** tracking.
- Quick **+ Cash Sale**, **+ Expense / Supplier Payout**, and **Paste SMS** actions right from the Overview and Quick tabs.

### 2. Dynamic, Provider-Agnostic SMS Parsing Engine
- **JSON Rule Registry** ([sms_rules_default.json](file:///c:/Users/Administrator/e-Kashir/mobile/app/src/main/assets/sms_rules_default.json)) cached in SQLite and updatable from the backend (`/api/v1/sync/sms-rules`) without rebuilding the APK.
- **Generic Financial Fallback**: Dynamically extracts `provider` from the SMS Sender ID or message signature for any bank, MFI, or mobile wallet (Telebirr, CBE, CBE Birr, Bank of Abyssinia, Awash Bank, Dashen Bank, M-Pesa, etc.).
- **Custom Rule Builder**: Merchants can add and test custom SMS rules directly in the app's Settings tab.
- Strict integer minor-unit arithmetic (ETB cents) and `reference_id` deduplication.

### 3. Instant Multilingual Voice Confirmation
- Announces incoming payments aloud in **Amharic (አማርኛ)**, **Afaan Oromo**, and **English** via `VoiceAnnouncementManager` so cashiers and shopkeepers can verify payments hands-free without stopping customer service.

### 4. Merchant Dashboard, Activity Ledger & Reports
- **Overview Tab**: Today's Net Revenue, Gross Sales, Expenses Out, Cash in Drawer vs Digital (auto-grouped by discovered `provider`), and live recent transactions.
- **Activity Tab**: Filter by Today / Yesterday / 7 Days / Month, by discovered `provider`, and by `CREDIT` vs `DEBIT`, with live search by customer or reference ID.
- **Reports Tab**: Daily, 7-Day, and Monthly P&L summaries, per-provider closing settlement totals, and shareable daily closing statements.
- **Owner & Cashier Mode**: Business Profile (Shop Name, Category, Role: `OWNER` vs `CASHIER`) backed by an isolated `ekashir` PostgreSQL/Supabase schema.

---

## 🏗️ Architecture & Technologies

| Layer | Technologies |
| :--- | :--- |
| **Mobile App (`et.ekashir.app`)** | Android (Java/Kotlin), SQLite v6, `DynamicSmsParserEngine`, `FinancialLedgerEngine`, `VoiceAnnouncementManager`, built via `mobile\build_apk.ps1` |
| **Backend API** | Node.js, TypeScript, NestJS, Prisma ORM, JWT, Swagger/OpenAPI |
| **Database** | PostgreSQL / Supabase (`ekashir` isolated merchant schema with RLS) |
| **Web Portal** | Next.js, React, Tailwind CSS, Lucide Icons |
| **Infrastructure** | Docker, Docker Compose, Render (`render.yaml`) |

---

## 🚀 Quick Start

### 1. Build Signed Android APK
```powershell
powershell -ExecutionPolicy Bypass -File "mobile\build_apk.ps1"
```
Output: [ekashir-release-signed.apk](file:///c:/Users/Administrator/e-Kashir/mobile/ekashir-release-signed.apk)

### 2. Backend REST API & Swagger Docs
- **API Base URL**: `http://localhost:4000/api/v1`
- **Swagger Docs**: `http://localhost:4000/api/docs`

### 3. Web Merchant & Admin Portal
- **Web URL**: `http://localhost:3000`

---

## 📂 Documentation Directory
- [ARCHITECTURE.md](file:///c:/Users/Administrator/e-Kashir/ARCHITECTURE.md)
- [DATABASE_DESIGN.md](file:///c:/Users/Administrator/e-Kashir/DATABASE_DESIGN.md)
- [API_DOCUMENTATION.md](file:///c:/Users/Administrator/e-Kashir/API_DOCUMENTATION.md)
- [SECURITY.md](file:///c:/Users/Administrator/e-Kashir/SECURITY.md)
- [QA_TEST_REPORT.md](file:///c:/Users/Administrator/e-Kashir/QA_TEST_REPORT.md)
- [DEPLOYMENT_GUIDE.md](file:///c:/Users/Administrator/e-Kashir/DEPLOYMENT_GUIDE.md)
- [PROJECT_STATUS.md](file:///c:/Users/Administrator/e-Kashir/PROJECT_STATUS.md)
- [CHANGELOG.md](file:///c:/Users/Administrator/e-Kashir/CHANGELOG.md)
