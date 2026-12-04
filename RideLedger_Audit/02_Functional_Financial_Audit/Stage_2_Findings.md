# Stage 2: Functional & Financial Findings

The following findings were confirmed during the functional and financial audit of RideLedger:

---

### Finding FIN-001: Mobile Daily Ledger Cleared on Process Restart
- **Category:** Financial Integrity / Data Loss
- **Component:** `MainActivity.java` (`todayTotalTelebirrCents`, `todayTotalCashCents`)
- **Classification:** CONFIRMED
- **Severity:** P0 (CRITICAL)
- **Impact:** Catastrophic loss of financial collections. If the phone runs low on memory or reboots during a driver's shift, all recorded earnings and completed trip counters are wiped and reset to static default values (1,400 ETB Telebirr / 400 ETB Cash).
- **Evidence:** `todayTotalTelebirrCents` and `todayTotalCashCents` are stored only as private primitive variables in `MainActivity`. Unlike user profile credentials and route presets, shift earnings are never written to `SharedPreferences` or local SQLite.

---

### Finding FIN-002: Default Fare Assumption on Unparseable Receipts
- **Category:** Financial Integrity
- **Component:** `MainActivity.java` (line 529)
- **Classification:** CONFIRMED
- **Severity:** P0 (CRITICAL)
- **Impact:** Serious revenue inaccuracy. If an incoming SMS has a non-standard amount format or corrupted text, the system silently assigns `activeDefaultFareCents` (e.g. 150.00 ETB).
- **Evidence:** Line 529:
  ```java
  long amountCents = activeDefaultFareCents > 0 ? activeDefaultFareCents : 15000;
  ```
  If neither `amtPattern` nor `fallbackAmt` matches, `amountCents` is not rejected; it proceeds with the default fare.

---

### Finding FIN-003: Cross-Trip Duplicate SMS Acceptance
- **Category:** Financial Integrity / Duplicate Prevention
- **Component:** `MainActivity.java` (lines 521–526)
- **Classification:** CONFIRMED
- **Severity:** P0 (CRITICAL)
- **Impact:** Inflated revenue. A driver can repeatedly ingest the same payment reference across different trips, leading to fraudulent or accidental double-counting.
- **Evidence:** The duplicate check iterates strictly over `activeTripPayments`, which only contains receipts for the current active trip and is cleared at every trip activation.

---

### Finding FIN-004: Fictional Aggregates and Fabricated Expenses in Mobile Reports
- **Category:** Financial Integrity / Compliance
- **Component:** `MainActivity.java` (lines 2601–2637)
- **Classification:** CONFIRMED
- **Severity:** P0 (CRITICAL)
- **Impact:** Misleading financial statements. A driver sharing a handover report for "Yesterday" or "Last 7 Days" is transmitting hardcoded demo numbers and heuristic percentage estimates (`displayTotal * 0.22` for expenses, `* 0.45` for route filters) rather than verifiable ledger records.
- **Evidence:** Lines 2603, 2609, 2615, 2629, 2636 in `MainActivity.java`.

---

### Finding FUNC-001: Discard of SMS Received During Idle States
- **Category:** Functional / Data Loss
- **Component:** `MainActivity.java` (lines 473–476)
- **Classification:** CONFIRMED
- **Severity:** P1 (HIGH)
- **Impact:** Legitimate passenger payments sent before the driver taps "Activate" or after the driver closes the trip are permanently lost from the system.
- **Evidence:** Line 473 displays a Toast notification stating the receipt is queued, but line 475 immediately calls `return;` without saving the SMS text.

---

### Finding FUNC-002: Random Phone Number Generation on Missing Sender
- **Category:** Data Integrity
- **Component:** `MainActivity.java` (line 550)
- **Classification:** CONFIRMED
- **Severity:** P2 (MEDIUM)
- **Impact:** Corrupted passenger audit trail.
- **Evidence:** Line 550:
  ```java
  String payerPhone = "09" + (int)(Math.random() * 90000000 + 10000000);
  ```
  Fabricates an artificial phone number when the SMS does not contain a recognizable phone regex match.

---

### Finding FUNC-003: Synthetic Transaction Reference Generation on Regex Failure
- **Category:** Data Integrity & Reconciliation
- **Component:** `MainActivity.java` (line 513)
- **Classification:** CONFIRMED
- **Severity:** P1 (HIGH)
- **Impact:** If regex reference extraction fails, the app invents a synthetic reference (`"TB" + timestamp`), preventing reconciliation against actual bank or Telebirr statements.
- **Evidence:** Line 513:
  ```java
  String ref = "TB" + (System.currentTimeMillis() % 1000000);
  ```
