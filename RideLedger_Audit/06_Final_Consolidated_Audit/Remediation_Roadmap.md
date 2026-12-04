# RideLedger Remediation Roadmap

**Engagement:** RideLedger Comprehensive Product Quality Audit  
**Stage:** Stage 6 — Final Consolidated Audit & Remediation  
**Document:** Remediation & Engineering Implementation Roadmap  
**Auditor Lead:** Senior QA Architect & Lead Systems Engineer  
**Date:** 2026-11-18  

---

## 1. Roadmap Architecture & Phases

Remediation is partitioned into four sequential phases based on risk severity, operational impact, and engineering dependencies.

```mermaid
graph TD
    PhaseA["PHASE A: Blockers & Financial Integrity (Weeks 1-3)"] --> PhaseB["PHASE B: Persistence & Client-Backend Sync (Weeks 4-7)"]
    PhaseB --> PhaseC["PHASE C: Security Hardening & Automated Tests (Weeks 8-9)"]
    PhaseC --> PhaseD["PHASE D: Staged Pilot Validation (Weeks 10-11)"]
```

---

## 2. Phase A: Release Blockers & Financial Integrity (Priority 1 — Weeks 1 to 3)

**Objective:** Eliminate critical data-loss vulnerabilities, restore financial accuracy, remove compromised signing keys, and make the local Android app reliable under standard device handling.

| Task ID | Defect Addressed | Action Item | Complexity | Target Component | Acceptance Criteria |
| :--- | :--- | :--- | :---: | :--- | :--- |
| **`A-1`** | `REL-001` | Add `android:configChanges="orientation|screenSize|screenLayout"` to `AndroidManifest.xml` and implement Activity state preservation (`onSaveInstanceState` / `onRestoreInstanceState`). | **M** | Mobile Client | Rotating phone during an active journey preserves all in-flight passenger payments and trip status without restart. |
| **`A-2`** | `FIN-001`, `REL-003` | Implement immediate SQLite / Room persistence for daily earnings, active trip sessions, and collected payments. Replace in-memory static variables. | **L** | Mobile Client | Force-killing app process and relaunching restores exact in-progress trip and precise day ledger balance. |
| **`A-3`** | `FIN-004`, `UX-002` | Replace heuristic multipliers (`* 0.45`, `* 0.22`) in `Reports` tab with actual SQL database aggregation of completed trips and payments. | **M** | Mobile Client | Reports screen reflects 100% verified historical database queries; zero mathematical estimation. |
| **`A-4`** | `FUNC-001`, `ERR-001` | Implement a real persistent SQLite `UnassignedSmsQueue`. When an SMS arrives without an active trip, store it; on next trip activation, present driver an option to link unassigned payments. | **M** | Mobile Client | Incoming SMS during boarding is never discarded; driver can confirm and associate it with the new trip. |
| **`A-5`** | `FIN-002` | Remove default fare fallback on failed amount regex in `parseTelebirrReceipt`. Flag unparseable Telebirr SMS for manual driver confirmation. | **S** | Mobile Client | Non-standard SMS never credits phantom default fares; marked as "Needs Review". |
| **`A-6`** | `FIN-003` | Store processed transaction reference codes in a persistent unique-indexed SQLite table. Reject any incoming SMS matching an existing reference. | **S** | Mobile Client | Resending identical Telebirr SMS is immediately rejected as duplicate, across all historical trips. |
| **`A-7`** | `SEC-001` | Remove `mobile/rideledger-release.keystore` from git tracking. Generate a fresh 4096-bit RSA release keystore, store outside git, and inject via CI/CD secrets. | **S** | DevOps / Build | Keystore completely scrubbed from git history; release builds signed with untracked secure key. |
| **`A-8`** | `PRIV-001` | Remove unused `android.permission.READ_SMS` from `AndroidManifest.xml`. Keep only `RECEIVE_SMS`. | **XS** | Mobile Client | App manifest complies with Google Play policy without requiring default SMS handler declaration. |

---

## 3. Phase B: Architectural Consolidation & Backend Sync (Priority 2 — Weeks 4 to 7)

**Objective:** Resolve the dual-language architecture and establish bidirectional synchronization between the mobile app and NestJS cloud backend.

| Task ID | Defect Addressed | Action Item | Complexity | Target Component | Acceptance Criteria |
| :--- | :--- | :--- | :---: | :--- | :--- |
| **`B-1`** | `TECH-001` | Architectural Decision: Formally deprecate and remove dormant Kotlin Jetpack Compose code OR complete migration from monolithic `MainActivity.java` into Kotlin. (Recommendation: Retain Java codebase for immediate stability, or complete Jetpack Compose rewrite in a separate branch). | **L** | Mobile Client | Single unified language and build pipeline; no dead source trees. |
| **`B-2`** | `INT-001` | Implement an offline-first synchronization engine using Retrofit + WorkManager. Sync completed trips and Telebirr payments to backend `/api/v1/trips` and `/api/v1/payments`. | **XL** | Mobile + Backend | Completed trips automatically upload to backend when network connectivity is available; queued offline when disconnected. |
| **`B-3`** | `UX-003` | Implement a Foreground Service with an ongoing status bar notification displaying route name, live passenger count, and collected ETB while a trip is active. | **M** | Mobile Client | Minibus driver can see active trip status in status bar while using navigation or other apps; prevents OEM process killing (`REL-002`). |
| **`B-4`** | `UX-001` | Integrate Android `MediaPlayer` / `ToneGenerator` to play an audible cash-register chime or voice notification ("ETB [Amount] Received") upon valid Telebirr capture. | **S** | Mobile Client | Driver receives clear acoustic confirmation while driving without needing to glance at screen. |

---

## 4. Phase C: Security Hardening & Automated Testing (Priority 3 — Weeks 8 to 9)

**Objective:** Hardening backend endpoints, securing mobile data at rest, and deploying automated test pipelines.

| Task ID | Defect Addressed | Action Item | Complexity | Target Component | Acceptance Criteria |
| :--- | :--- | :--- | :---: | :--- | :--- |
| **`C-1`** | `SEC-002` | Implement Redis-backed sliding-window rate limiting on `/api/v1/auth/login` (max 5 OTP requests per hour per phone). | **M** | Backend API | Brute-force and SMS toll fraud attacks return HTTP 429 Too Many Requests. |
| **`C-2`** | `SEC-003` | Enforce strict environment gating on master OTP (`123456`). Ensure it is strictly stripped or rejected if `NODE_ENV === 'production'`. | **S** | Backend API | Production authentication requires real SMS gateway OTP verification. |
| **`C-3`** | `SEC-004`, `PRIV-002` | Set `android:allowBackup="false"` in manifest; migrate driver profile storage to Android Jetpack `EncryptedSharedPreferences`. | **S** | Mobile Client | ADB backup cannot extract driver phone or license data; local PII encrypted using Android Keystore. |
| **`C-4`** | `TEST-001` | Implement Robolectric + JUnit 5 unit test suite for Android `parseTelebirrReceipt`, trip ledger, and duplicate detection. Aim for >80% code coverage. | **L** | Mobile Client | Automated tests execute on every build; regressions blocked. |

---

## 5. Phase D: Pilot Validation & Commercial Deployment (Priority 4 — Weeks 10 to 11)

**Objective:** Real-world field testing in Addis Ababa minibus corridors before general availability.

| Task ID | Action Item | Scope | Success Criteria |
| :--- | :--- | :--- | :--- |
| **`D-1`** | Closed Field Pilot | 20 Minibus drivers on Bole Airport ↔ Megenagna and Piassa ↔ Kazanchis corridors for 14 consecutive days. | Zero unhandled crashes; 100% agreement between driver physical cash/Telebirr statements and RideLedger ledger. |
| **`D-2`** | Telebirr Live Reconciliation Audit | Compare 500 live SMS messages against recorded digital ledger entries. | >99.5% auto-capture accuracy; zero phantom credits; zero dropped receipts. |
| **`D-3`** | Final Production Sign-off | Formal executive sign-off and Google Play Store publication under commercial developer account. | Release gate cleared. |

---

## 6. Summary of Complexity & Resource Estimates

- **Total Sprints**: 5 Sprints (10–11 weeks).
- **Core Engineering Effort**:
  - 1 Senior Android Engineer (Phases A, B, C, D)
  - 1 Senior Backend / Cloud Engineer (Phases B, C)
  - 1 QA / SDET Specialist (Phases A, C, D)
- **High-Leverage Quick Wins (Days 1–3)**: Tasks `A-1` (orientation config), `A-7` (scrub keystore), `A-8` (remove `READ_SMS`), and `A-5` (remove default fare fallback) can be executed in under 72 hours to resolve 4 major vulnerabilities immediately.
