# RideLedger Executive Audit Report

**Engagement:** RideLedger Comprehensive Product Quality Audit  
**Stage:** Stage 6 — Final Consolidated Audit & Remediation  
**Document:** Executive Audit Report  
**Prepared For:** Engineering Leadership, Product Management, & FinTech Stakeholders  
**Auditor Lead:** Senior QA Architect & FinTech Quality Assurance Specialist  
**Date:** 2026-11-18  

---

## 1. Executive Summary

RideLedger is an Ethiopian shared-taxi/minibus financial tracking, Telebirr auto-reconciliation, and fleet management platform comprising:
1. An **Android mobile application** used by minibus drivers in Addis Ababa.
2. A **NestJS backend API** with PostgreSQL, Prisma ORM, and JWT authentication.
3. A **Next.js web portal** for fleet monitoring and administrative analytics.

Following a rigorous, six-stage independent quality audit conducted under strict non-destructive assessment rules, the audit team concludes that **RideLedger is NOT currently ready for commercial production deployment**.

While the application features an outstanding, modern, and highly intuitive user interface (rated **8.6/10**) with exemplary binary compactness (~58 KB APK) and low system resource overhead (~27 MB RAM), it possesses **critical architectural vulnerabilities in financial data persistence, reliability, and security**. Most notably, collected passenger fares and active trip ledgers exist solely in ephemeral smartphone memory; rotating the device or restarting the phone causes immediate, irrecoverable loss of real-time passenger revenue.

---

## 2. High-Level Metrics & Audit Dashboard

```mermaid
graph TD
    subgraph "Overall Quality Score"
        SCORE["5.30 / 10.00 (Failing Production Gate)"]
    end
    subgraph "Identified Defects (25 Total)"
        CRIT["6 Critical"]
        HIGH["10 High"]
        MED["8 Medium"]
        LOW["1 Low"]
    end
    subgraph "Release Recommendation"
        REC["CONDITIONAL RELEASE — MAJOR REMEDIATION REQUIRED"]
    end
```

| Key Evaluation Dimension | Rating / Metric | Assessment |
| :--- | :---: | :--- |
| **Overall Weighted Score** | **5.30 / 10.00** | Failing Commercial Gate (Minimum 8.00 required) |
| **Total Logged Defects** | **25 Defects** | 6 Critical, 10 High, 8 Medium, 1 Low |
| **UI/UX & Visual Design** | **8.6 / 10** | Excellent FinTech design, high contrast, clean typography |
| **App Performance & Footprint** | **9.2 / 10** | ~58 KB binary, ~27 MB RAM, <180 ms launch time |
| **Financial Integrity** | **3.8 / 10** | In-memory ledgers, hardcoded report multipliers, default fare fallbacks |
| **Data Persistence** | **3.0 / 10** | Zero local SQLite/Room database in running Java application |
| **Reliability & Crash-Safety** | **3.5 / 10** | Screen rotation wipes active trip session; background killer risk |
| **Security & Secrets** | **4.2 / 10** | Release keystore in git repository; un-rate-limited OTP endpoints |
| **Automated Test Coverage** | Mobile: **0%** / Backend: **62%** | Zero automated tests in Android module |

---

## 3. The Five Greatest Business & Operational Risks

### Risk 1: Irrecoverable Driver Revenue Loss on Device Rotation or Low Memory (`REL-001`, `REL-003`, `FIN-001`)
Minibus drivers mount their phones on dashboard cradles where orientation switches frequently occur during vibration or manual adjustment. In the active Java application, `MainActivity` has no `onSaveInstanceState` or `configChanges` protection. A single rotation completely destroys the Activity and re-initializes memory, wiping out in-flight trip fares, passenger counts, and reconciliation tallies. Similarly, if the Android OS kills the app in the background, daily earnings reset to a hardcoded ETB 1,800.00.

### Risk 2: Fictional Financial Reports & Misleading Accounting Statements (`FIN-004`, `UX-002`)
The "Reports" screen appears to the driver as an enterprise financial settlement tool with filter chips ("Yesterday", "Last 7 Days", "This Month"). In reality, the underlying code does not query historical data; it multiplies the current in-memory daily total by fixed heuristic scalars (`* 0.45` for corridor filter, `* 0.22` for expenses). This constitutes a grave financial integrity violation that could expose the business to driver disputes, regulatory scrutiny, and legal liability.

### Risk 3: Compromised Production Signing Keystore (`SEC-001`)
The production Android release signing keystore (`mobile/rideledger-release.keystore`) and its compilation password flags are committed directly into the git repository. Any unauthorized individual with repository access can extract the private key, forge malicious APK updates, and distribute them to drivers under the official application identity.

### Risk 4: Total Disconnection Between Mobile Client and Cloud Backend (`INT-001`, `TECH-001`)
The repository contains a fully featured NestJS backend with real PostgreSQL migrations, Prisma schema, and a Next.js web portal. However, the compiled mobile client (`MainActivity.java`) contains **zero HTTP/REST network calls**. It operates 100% offline with zero cloud synchronization. The web portal displays static/mock fleet statistics that reflect none of the real-world transactions happening on drivers' phones.

### Risk 5: Silent Telebirr SMS Loss & Misleading Feedback (`FUNC-001`, `ERR-001`)
When an incoming passenger Telebirr SMS arrives while the driver does not have an active trip running (e.g. while boarding passengers at a terminal), the app does not store the SMS in a queue. Instead, it displays a Toast stating `"Trip not active: Saved 1 SMS to queue"`, but immediately drops the message from memory. When the driver starts the journey, the queue is empty, and the passenger's fare is lost.

---

## 4. Strengths & Positive Architectural Highlights

1. **World-Class FinTech Visual Presentation**: The redesigned interface adheres to modern banking standards (Deep Navy `#10243A`, Emerald Green `#10B981`, clean card elevations, and robust typography).
2. **Exceptional Runtime Efficiency**: At ~58 KB for the compiled release APK and ~27 MB runtime heap usage, RideLedger is one of the lightest FinTech applications in the African transport tech ecosystem. It launches in under 180 ms on low-end hardware.
3. **Robust Backend Core**: The NestJS backend codebase is well-structured, utilizing modular architecture, Prisma ORM, and automated Jest integration tests (14/14 tests passing).
4. **Strong Privacy Baseline**: The app contains zero commercial third-party trackers, advertising SDKs, or foreign telemetry libraries.

---

## 5. Strategic Recommendations & Release Gate

The audit team establishes a **Four-Phase Remediation Roadmap**:
- **Phase A (Immediate Blocker Remediation — 2 to 3 weeks)**: Migrate mobile state to SQLite/Room local persistence, implement `onSaveInstanceState`, fix the silent SMS drop queue, remove `rideledger-release.keystore` from git and re-sign with an untracked key, remove `READ_SMS` permission, and disable heuristic multipliers in Reports.
- **Phase B (Client-Backend Synchronization — 3 to 4 weeks)**: Implement Retrofit/OkHttp synchronization layer to sync local trips and payments to the NestJS cloud backend.
- **Phase C (Security Hardening & Test Harness — 2 weeks)**: Implement Redis rate limiting on OTP endpoints, remove master OTP bypass in production builds, and build automated Robolectric/JUnit test suites for SMS parsing.
- **Phase D (Pilot Validation & Production Launch — 2 weeks)**: Controlled field trial with 20 Addis Ababa minibus drivers on the Bole–Megenagna corridor.

**Final Release Verdict:** **CONDITIONAL RELEASE — PILOT TESTING ONLY AFTER PHASE A REMEDIATION IS COMPLETED.**
Commercial launch must remain gated until local financial persistence and screen-rotation survivability are verified in runtime testing.
