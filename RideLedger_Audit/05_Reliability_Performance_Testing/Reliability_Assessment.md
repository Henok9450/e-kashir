# Stage 5: Reliability & Resilience Assessment

## 1. Reliability Architecture Review

RideLedger operates on a high-availability design requirement: taxi drivers cannot tolerate application crashes or data loss during fast-paced minibus operations.

---

## 2. Core Failure Modes & Resilience Analysis

### 2.1 Screen Orientation Change & Activity Recreation
- **Finding (Defect REL-001):** **CRITICAL RISK.**
- **Mechanism:** In `AndroidManifest.xml`, `.MainActivity` specifies neither `android:screenOrientation="portrait"` nor `android:configChanges="orientation|screenSize"`. Furthermore, `MainActivity.java` does not implement `onSaveInstanceState(Bundle outState)`.
- **Failure Consequence:** When a driver places the phone into a landscape car mount or rotates the device, Android destroys and re-creates `MainActivity`. Because `hasActiveTrip` and `activeTripPayments` are held in RAM variables:
  - The running active trip is immediately aborted.
  - All Telebirr receipts auto-captured during that trip are erased.
  - Daily revenue counters reset back to the hardcoded initial constants (1,800.00 ETB).

### 2.2 Low Memory Killer (LMK) & Process Eviction
- **Finding:** If the driver receives an incoming phone call, switches to Google Maps, or opens a camera app, the Android OS may kill the background `et.rideledger.app` process under memory pressure.
- **Observed Behavior:** Since active trip payments are not written to SQLite as they arrive, process termination results in permanent loss of in-flight collections.

### 2.3 Telecom SMS Delivery Storm / Rapid Successive Receipts
- **Finding:** Multiple passengers paying simultaneously (e.g. at the departure terminal).
- **Observed Behavior:** `SmsReceiver.java` receives individual broadcasts per incoming SMS, and dispatches them to `MainActivity.runOnUiThread()`.
- **Verdict:** **PASS.** The UI thread sequentializes incoming payments without race conditions or database deadlocks.

### 2.4 Offline Operation
- **Finding:** The mobile app functions with 100% autonomy without internet connection, because all operational calculations and SMS parsing are executed locally on the device.
- **Limitation:** Synchronization to the central fleet management portal does not occur.
