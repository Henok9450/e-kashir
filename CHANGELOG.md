# RideLedger Changelog

All notable changes to this project are documented here.

## [1.2.0] - 2026-11-16
### Shared Taxi Route Presets, Active Journey Sessions & Zero-Confirmation Telebirr Collection
- **Core Architecture & Ethiopian Shared Taxi Model**:
  - Implemented business model support for shared minibus taxis (Toyota HiAce / Code-3) carrying multiple passengers per journey.
  - Eliminated the driver manual confirmation requirement: incoming Telebirr payments received during active trips are **automatically captured and registered to the active journey ledger**.
  - Enforced strict **One-Active-Trip rule** on backend and mobile UI to prevent accidental concurrent journey overlap.
- **Backend API & Database**:
  - Added `RoutePreset` model to Prisma schema and PostgreSQL database with route names, start location, destination, intermediate stops, default fare in cents, favorite flag, and usage counters.
  - Updated `Trip` model with route snapshot fields (`routePresetId`, `routeName`, `routeStart`, `routeDestination`, `routeStops`, `telebirrCollectionCents`, `telebirrTransactionCount`, `lastPaymentCents`, `lastPaymentAt`, `durationSeconds`).
  - Added `SHARED_MINIBUS` to `TripSource` enum and `AUTOMATICALLY_REGISTERED` to `AllocationType` and `CandidateStatus` enums.
  - Added `RoutesModule` (`/api/v1/routes`) providing CRUD operations, favorite toggles, route duplication, and quick-repeat suggestions.
  - Added `POST /api/v1/trips/activate-route/:routeId` for 1-tap route journey activation with snapshot capture and concurrency guards.
  - Added `GET /api/v1/trips/active` returning current active journey state, live elapsed seconds, and Telebirr collection totals.
  - Added `POST /api/v1/trips/:id/active-sms` for instant zero-confirmation payment ingestion, duplicate transaction rejection, and late-arriving SMS grace window allocation.
  - Added `POST /api/v1/trips/:id/close` for journey closing, physical cash settlement, duration calculation, and completed trip summary generation.
  - Upgraded transaction reference regex in `SmsParserService` to `[-_A-Za-z0-9]+` to support alphanumeric tokens with underscores and hyphens without truncation.
- **Android Mobile Application (`rideledger-release-signed.apk`)**:
  - Updated `MainActivity.java` with complete Ethiopian shared taxi navigation:
    - **MY ROUTES**: Predefined route list with journey counters, favorite pins, route duplication, deletion, and new route creation dialog.
    - **START A TRIP**: Route preset cards with 1-tap activation, Quick Repeat last route card, and One-Active-Trip rule enforcement banners.
    - **ACTIVE TRIP**: Live duration counter (`Duration: 00:18:35`), `● SMS Monitoring Active` status badge, large high-visibility Telebirr collection card (Transactions received, Total collected, Last payment), real-time auto-registered payment stream, on-device test simulation tools, and prominent `CLOSE TRIP` button.
    - **CLOSE TRIP**: Cash collection dialog and Completed Journey Summary modal with 1-tap transition to `Start Next Journey →`.
  - Recompiled, aligned to 4-byte boundary with zipalign, signed with APK Signature Scheme v2 & v3, and synced to public web distribution.
- **Web Portal (`web/`)**:
  - Updated `Trips & Collections` page (`/trips`) with 3 specialized views:
    - **Active Journey**: Real-time elapsed timer, live zero-confirmation payment stream, test SMS simulation, and journey close settlement.
    - **Route Presets**: Grid view of configured shared minibus lines with favorite pins, intermediate stops, and 1-click activation.
    - **Completed Journeys**: Historical ledgers of shared minibus runs with route snapshots, transaction counts, and collection breakdowns.
  - Successfully built production bundle with Next.js 14 and verified HTTP 200 response.

## [1.1.0] - 2026-11-16
### Real-Time SMS Monitoring During Active Trips & Driver Identity Upgrade
- **Backend API & Database**:
  - Added `SmsMonitoringSession` and `TripTransactionCandidate` models to PostgreSQL database.
  - Added `TransactionDirection` enum (`INCOMING`, `OUTGOING`, `BALANCE_INQUIRY`, `NON_FINANCIAL`, `UNKNOWN`) and `CandidateStatus` enum (`DETECTED`, `CONFIRMED`, `REJECTED`, `LEAVE_FOR_LATER`).
  - Upgraded `SmsParserService` to distinguish transaction directions, filter out non-incoming payment messages, and extract exact provider event timestamps.
  - Added Active Trip lifecycle endpoints (`activate`, `monitoring/sms`, `monitoring`, `candidates/confirm`, `candidates/reject`, `candidates/leave-for-later`, `complete`).
- **Android Mobile App (`rideledger-release-signed.apk`)**:
  - Implemented `SmsReceiver` BroadcastReceiver for `android.provider.Telephony.SMS_RECEIVED` with runtime permission checks and graceful Share Intent / manual paste fallback.
  - Built the live **PAYMENTS DETECTED DURING THIS TRIP** panel.
  - Built on-device test simulator bench for incoming, outgoing, and balance SMS.
  - Added driver role selection and profile management.
- **Web Portal**:
  - Added live active trip monitoring session panel on `/trips`.

## [1.0.0] - 2026-11-16
### Initial Production Release
- **Backend**:
  - Implemented NestJS + Prisma REST API on port 4000.
  - Added Swagger/OpenAPI interactive documentation at `/api/docs`.
  - Configured PostgreSQL 16 database with 12 normalized tables.
  - Implemented Telebirr (English & Amharic) and CBE SMS parsers.
  - Built 9-factor smart reconciliation engine with confidence score bands (95-100, 70-94, <70).
  - Implemented many-to-many transaction allocation with strict balance cap checks.
  - Added daily, weekly, monthly reports and driver-owner handover CSV export.
  - Implemented immutable audit logging for all financial operations.
- **Web Portal**:
  - Built Next.js 14 fleet management dashboard with Tailwind CSS on port 3000.
  - Created interactive SMS test bench for real-time regex parsing inspection.
  - Added fleet trip monitoring, driver roster, vehicle assignment, and report handover views.
  - Implemented English / Amharic language toggle.
- **Android Mobile Application**:
  - Designed pure native Android app (`targetSdk 34`).
  - Configured Google Play policy-compliant SMS Share Intent receiver.
  - Signed release APK (`rideledger-release-signed.apk`).
