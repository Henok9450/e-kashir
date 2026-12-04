# Stage 5 Findings — Reliability, Performance & Testing

**Engagement:** RideLedger Comprehensive Quality Audit  
**Stage:** Stage 5 — Reliability, Performance, and Edge Case Testing  
**Document:** Stage 5 Findings Register  
**Audit Team:** SRE, Performance Engineer & Android QA Lead  
**Date:** 2026-11-18  

---

## 1. Summary of Stage 5 Findings

| Finding ID | Title | Severity | Impact Area | Status | Evidence Rating |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`REL-001`** | Activity Recreation Erases Active Trip State & In-Flight Revenue on Screen Rotation | **CRITICAL** | Mobile Client / Reliability | Confirmed | CONFIRMED |
| **`REL-002`** | Transsion OEM (Tecno/Infinix) Background Killer Suppresses SMS Broadcasts | **HIGH** | Mobile Client / OS Reliability | Verified | CODE VERIFIED |
| **`REL-003`** | Process Death Erases Unclosed Trip Session | **CRITICAL** | Mobile Client / State Persistence | Confirmed | CONFIRMED |
| **`PERF-001`** | Programmatic UI Construction Without View Recycling in Long Lists | **MEDIUM** | Mobile Client / UI Performance | Verified | CODE VERIFIED |
| **`TEST-001`** | Zero Automated Unit or Instrumentation Tests in Android Mobile Module | **HIGH** | Mobile Quality / CI/CD | Confirmed | CONFIRMED |

---

## 2. Detailed Finding Descriptions

### `REL-001`: Activity Recreation Erases Active Trip State & In-Flight Revenue on Screen Rotation
- **Classification**: CONFIRMED
- **Severity**: **CRITICAL**
- **Description**: In `AndroidManifest.xml`, `MainActivity` has no `android:configChanges="orientation|screenSize"` attribute, nor does it override `onSaveInstanceState(Bundle)` or `onRestoreInstanceState(Bundle)` in `MainActivity.java`. When a driver rotates the phone or places it in a dashboard phone mount, Android destroys and re-instantiates `MainActivity`.
- **Impact**: All in-memory variables (`activeTripRoute`, `activeTripPayments`, `activeTripPassengerCount`, `activeTripTotalCents`) are reset to default uninitialized states. The driver's active trip is instantly lost, and any Telebirr payments captured during that journey are deleted from screen memory.
- **Root Cause**: `MainActivity.java:70-120` relies entirely on ephemeral heap instance fields without ViewModel, SavedStateHandle, or Room/SharedPreferences state restoration.

---

### `REL-002`: Transsion OEM Background Killer Suppresses SMS Broadcasts
- **Classification**: CODE VERIFIED
- **Severity**: **HIGH**
- **Description**: Tecno (HiOS), Infinix (XOS), and Itel devices utilize aggressive battery-saving managers that force-stop apps swiped from the Recent Tasks list. In Android 8.0+, a force-stopped application cannot receive standard implicit or manifest-registered `SMS_RECEIVED` broadcasts.
- **Impact**: If a driver swipes RideLedger away while running an active trip, subsequent passenger Telebirr SMS messages will not trigger `SmsReceiver`, leading to missed passenger fare reconciliation.
- **Root Cause**: Reliance solely on an unprivileged static `BroadcastReceiver` without a foreground service (`startForeground()`) with an ongoing notification or battery optimization whitelist prompt.

---

### `REL-003`: Process Death Erases Unclosed Trip Session
- **Classification**: CONFIRMED
- **Severity**: **CRITICAL**
- **Description**: If the Android system terminates the app process due to low memory (common on 2GB RAM Android Go devices), or if the driver restarts the phone, any active journey and its associated payments are immediately wiped upon the next app launch.
- **Impact**: Irrecoverable loss of real-time passenger fare records.
- **Root Cause**: State is not committed to disk incrementally as transactions arrive.

---

### `PERF-001`: Programmatic UI Construction Without View Recycling
- **Classification**: CODE VERIFIED
- **Severity**: **MEDIUM**
- **Description**: In the My Routes and Reports tabs, list items are generated dynamically inside vertical `LinearLayout` containers rather than within a recycled `RecyclerView`.
- **Impact**: For route catalogs with 10–20 routes, memory and layout inflation costs remain low (~27 MB), but scaling to hundreds of historical records would lead to UI frame jank and potential layout inflation stutter.
- **Root Cause**: Absence of `RecyclerView.Adapter` with `ViewHolder` pattern in `MainActivity.java`.

---

### `TEST-001`: Zero Automated Unit or Instrumentation Tests in Android Mobile Module
- **Classification**: CONFIRMED
- **Severity**: **HIGH**
- **Description**: The entire `mobile/` module lacks automated tests. Neither unit tests (`test/`) nor UI instrumentation tests (`androidTest/`) exist.
- **Impact**: Critical financial logic (SMS parsing, duplicate checking, fare calculation) is vulnerable to regression errors with every new commit.
- **Root Cause**: Absence of JUnit/Robolectric test runners and lack of CI/CD build pipelines.
