# Stage 5: Edge Case Test Matrix

| Edge Case Scenario | Domain | Expected Behavior | Actual Behavior in RideLedger | Risk Level |
|---|---|---|---|---|
| **Device Orientation Change** | Reliability | Preserve active trip and payments | **FAILS:** Activity is destroyed and recreated; session and payments wiped | **P0 CRITICAL** |
| **Phone Reboot During Active Trip** | Reliability | Restore active trip from storage | **FAILS:** Resets to default screen; active trip state lost | **P0 CRITICAL** |
| **Simultaneous Multi-Passenger SMS** | Concurrency | Capture all payments without dropping | **PASS:** Sequentialized via `runOnUiThread()` | Low |
| **Zero-Amount Payment SMS** | Financial | Reject zero-amount receipts | **PASS:** Categorized as non-financial | Low |
| **Late SMS for Completed Trip** | Financial | Attribute to previous completed trip | **FAILS in Mobile** (assigned to current trip or dropped); **PASS in Backend** (15-min heuristic) | **P1 HIGH** |
| **Network Loss / No Cell Coverage** | Offline | Capture payments locally | **PASS:** Local SMS receiver operates without internet | Low |
| **Phone Clock Out of Sync** | Timestamps | Use provider timestamp from SMS | **FAILS in Mobile:** Uses local `System.currentTimeMillis()` | **P2 MEDIUM** |
| **Very Long Passenger Name (Ge'ez)** | UI / Layout | Ellipsize or wrap without clipping | **PASS:** Text wraps within passenger stream card | Low |
| **Reversed Transaction SMS Arrival** | Financial | Deduct payment from trip total | **FAILS:** Filtered from adding, but does not void original record | **P1 HIGH** |
| **Duplicate SMS Ingestion in Same Trip** | Financial | Ignore duplicate reference | **PASS:** Successfully detected and rejected | Low |
| **Duplicate SMS Ingestion in Next Trip** | Financial | Ignore duplicate reference across trips | **FAILS:** Accepted and counted again | **P0 CRITICAL** |
| **Unparseable Amount in Valid SMS** | Financial | Flag for manual driver review | **FAILS:** Assumes default route fare (e.g. 150 ETB) | **P0 CRITICAL** |
| **SMS Received When App in Background** | Android OS | Capture payment in background | **PASS:** BroadcastReceiver wakes up app | Low |
