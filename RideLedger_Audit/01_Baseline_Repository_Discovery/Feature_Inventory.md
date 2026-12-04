# Stage 1: Feature Inventory

The following table documents every feature identified in the RideLedger ecosystem across Android, Backend, Database, and Web layers.

| Feature ID | Feature Name | Component / Screen | Expected Purpose | Dependencies | Implementation State | Audit Status |
|---|---|---|---|---|---|---|
| **FEAT-001** | User Session & Credentials | Mobile: `MainActivity.java` | Store driver name, phone, plate, model, license, language | `SharedPreferences` | Standalone local session | CODE VERIFIED |
| **FEAT-002** | Driver & Minibus Profile Dialog | Mobile: `showProfileDialog()` | Display operator badge, shift metrics, vehicle permit, SMS status | Android `Dialog`, `ScrollView` | Implemented (92% width enforced) | OBSERVED |
| **FEAT-003** | Edit Profile Modal | Mobile: `showEditProfileDialog()` | Modify operator credentials, license, and vehicle registration | `saveUserSession()` | Implemented | OBSERVED |
| **FEAT-004** | Trilingual Language Selector | Mobile: `showProfileDialog()` | 1-tap toggle between English (`EN`), Amharic (`AM`), and Afaan Oromoo (`OM`) | `t(String key)` | Implemented | OBSERVED |
| **FEAT-005** | Route Presets Catalog | Mobile: Tab 3 (`MY ROUTES`) | Display saved corridors, origins, destinations, intermediate stops, and fares | `savedRoutes` ArrayList | Implemented | OBSERVED |
| **FEAT-006** | Add Route Corridor | Mobile: `showAddRouteDialog()` | Create new commuter corridors with custom fare and stops | Android `Dialog`, `saveRoutesToPreferences()` | Implemented | OBSERVED |
| **FEAT-007** | Route Duplicate & Delete | Mobile: `createManageRouteCard()` | Fast-clone routes with unique IDs or permanently remove them | `savedRoutes` list manipulation | Implemented | OBSERVED |
| **FEAT-008** | Route Favorite Pinning | Mobile: Tab 3 / Tab 2 | Pin favorite corridors to top of selection list | `isFavorite` flag | Implemented | OBSERVED |
| **FEAT-009** | Start Trip Launcher | Mobile: Tab 2 (`START`) | Select route preset to activate a journey session | `activatePresetJourney()` | Implemented | OBSERVED |
| **FEAT-010** | Quick Repeat Last Route | Mobile: Tab 2 (`START`) | 1-tap activation of the most recently used route | `savedRoutes.get(0)` | Implemented | OBSERVED |
| **FEAT-011** | One-Active-Trip Enforcement | Mobile: Tab 2 (`START`) | Block starting a second trip while one is already active | `hasActiveTrip` boolean guard | Implemented | OBSERVED |
| **FEAT-012** | Active Trip Monitoring | Mobile: Tab 1 (`ACTIVE`) | Live pulse display, session ID, route name, elapsed time | `activeTripStartTimeMs` | Implemented | OBSERVED |
| **FEAT-013** | Telebirr SMS Auto-Capture | Mobile: `SmsReceiver.java` | Zero-confirmation capture of incoming Telebirr payments during active trips | `android.provider.Telephony.SMS_RECEIVED` | Implemented | OBSERVED |
| **FEAT-014** | Multi-Passenger Stream | Mobile: Tab 1 (`ACTIVE`) | Display incoming payments from multiple passengers on a single trip | `activeTripPayments` list | Implemented | OBSERVED |
| **FEAT-015** | On-Device Test Simulator | Mobile: Tab 1 (`ACTIVE`) | Simulate realistic Telebirr SMS receipts without real network SMS | In-app mock generator | Implemented | OBSERVED |
| **FEAT-016** | Trip Closure & Reconciliation | Mobile: `showCloseTripPrompt()` | Prompt for physical cash collected, roll up financials, generate summary | Modal dialog & summary | Implemented | OBSERVED |
| **FEAT-017** | FinTech Overview Dashboard | Mobile: Tab 0 (`OVERVIEW`) | Reconciled revenue, Telebirr vs Cash split, recent transaction activity | Local financial rollups | Implemented | OBSERVED |
| **FEAT-018** | Multi-Factor Financial Report | Mobile: Tab 4 (`REPORTS`) | Filter collections by Date Range, Payment Method, and Corridor | Interactive filter chips | Implemented | OBSERVED |
| **FEAT-019** | Handover Statement Sharing | Mobile: Tab 4 (`REPORTS`) | Export plain-text settlement statement via Android Share Intent | `Intent.ACTION_SEND` | Implemented | OBSERVED |
| **FEAT-020** | Backend JWT Authentication | Backend: `AuthModule` | Issue JWT bearer tokens, bcryptjs hash verification, role guards | Passport, NestJS JWT | Implemented | CODE VERIFIED |
| **FEAT-021** | Backend Multi-Provider SMS Parser | Backend: `SmsParserModule` | Parse Telebirr (EN/AM), CBE, BOA, Awash SMS receipts | Regex parser service | Implemented & 100% Tested | CONFIRMED |
| **FEAT-022** | 9-Factor Matching Engine | Backend: `MatchingModule` | Score transaction-to-trip candidates (Amount, Time, Phone, Method) | Multi-criteria algorithm | Implemented & 100% Tested | CONFIRMED |
| **FEAT-023** | Backend Trip Lifecycle API | Backend: `TripsModule` | REST API for creating, updating, and closing trips | Prisma ORM, PostgreSQL | Implemented & Tested | CONFIRMED |
| **FEAT-024** | Fleet Management Portal | Web: Next.js Port 3000 | Administrative dashboard for vehicle tracking, driver oversight, and CSV reports | Next.js 14, Tailwind | Implemented | OBSERVED |
