# Stage 3: UI/UX & Interaction Findings

The following UI/UX and interaction findings were documented during the audit:

---

### Finding UX-001: Absence of Audio / Haptic Feedback on Payment Auto-Capture
- **Category:** Driver Ergonomics & Usability
- **Component:** `MainActivity.java` (`processIncomingSmsDuringTrip`)
- **Classification:** CONFIRMED
- **Severity:** P2 (MEDIUM)
- **Impact:** While navigating heavy urban traffic (e.g. Merkato, Megenagna roundabout), a driver cannot safely stare at the phone screen to check whether a boarding passenger has completed their Telebirr transfer. Without an audio chime or vibration pulse, the driver either takes eyes off the road or remains uncertain about payment receipt.
- **Evidence:** `processIncomingSmsDuringTrip()` updates UI state and increments counters, but triggers neither `Vibrator` nor `ToneGenerator` / `MediaPlayer`.

---

### Finding UX-002: Hardcoded Demonstrative Data on Reports Screen
- **Category:** User Trust & Clarity
- **Component:** `MainActivity.java` (`renderReportsScreen`)
- **Classification:** CONFIRMED
- **Severity:** P1 (HIGH)
- **Impact:** Misleads the user into believing the report reflects their past historical performance. When a driver clicks "Yesterday", "Last 7 Days", or "This Month", the numbers switch to arbitrary fixed demonstration values.
- **Evidence:** Lines 2603, 2609, 2615 in `MainActivity.java`. Cross-referenced with financial defect `FIN-004`.

---

### Finding UX-003: Lack of Persistent Ongoing Status Notification During Trips
- **Category:** Android System Interaction
- **Component:** `MainActivity.java` / `SmsReceiver.java`
- **Classification:** CONFIRMED
- **Severity:** P2 (MEDIUM)
- **Impact:** When the driver switches to Google Maps, Waze, or takes a phone call, there is no persistent Android status notification showing that an active trip session is monitoring payments, nor can the driver return to RideLedger in 1 tap from the notification drawer.
- **Evidence:** No `NotificationManager` or Foreground Service is launched during active journeys.

---

### Finding UX-004: Lack of Search / Filter Bar on Saved Routes Catalog
- **Category:** Usability & Scalability
- **Component:** `MainActivity.java` (`renderMyRoutesScreen` & `renderStartTripScreen`)
- **Classification:** OBSERVED
- **Severity:** P3 (LOW)
- **Impact:** If an operator saves 15–20 routes across multiple Addis Ababa corridors, finding a specific route requires extensive scrolling.
- **Evidence:** Both Tab 2 and Tab 3 render linear vertical lists without a search filter box.

---

### Finding ERR-001: Deceptive Toast Notification on Idle SMS Ingestion
- **Category:** User Feedback & Accuracy
- **Component:** `MainActivity.java` (line 474)
- **Classification:** CONFIRMED
- **Severity:** P1 (HIGH)
- **Impact:** Informs the driver that an off-trip SMS payment was "Saved to daily ledger queue" when it was actually dropped.
- **Evidence:** Line 474 vs line 475 (`return;` without queue insertion).
