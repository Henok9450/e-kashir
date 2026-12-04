# Stage 2: Financial Integrity Assessment

## 1. Executive Financial Verdict

**Can RideLedger's financial information currently be trusted for production taxi operations?**  
**Verdict: NO.**

While the backend architecture uses an integer minor-unit design (`amountCents: Int`) and enforced database constraints, the operational Android client contains **critical financial vulnerabilities** that can lead to inflated revenues, lost transactions, arbitrary default fare assumptions, and data resets.

---

## 2. Answers to the 10 Critical Financial Integrity Questions

### Q1: Can a transaction be counted twice?
- **Finding:** **YES (Confirmed in Mobile Client).**
- **Evidence:** In `MainActivity.java` (lines 521–526), duplicate reference checking is restricted solely to the current trip's in-memory list (`activeTripPayments`). Once a trip is closed, this list is cleared. If an identical SMS arrives again, is re-forwarded, or is shared from the SMS inbox during a subsequent trip, the application accepts and credits it a second time.
- **Backend Contrast:** In the NestJS backend, duplicate ingestion is prevented by a database unique constraint on `[driverId, providerTransactionRef]`.

### Q2: Can a payment be lost?
- **Finding:** **YES (Confirmed in Mobile Client).**
- **Evidence:**
  1. If an SMS receipt arrives when no trip is active (`hasActiveTrip == false`), line 473 displays a Toast notification claiming the payment is "Saved to daily ledger queue", but lines 474–475 immediately return without persisting or queuing the text.
  2. If the Android operating system kills `MainActivity` to reclaim memory during an active journey, the in-memory array `activeTripPayments` is wiped.

### Q3: Can a reversed payment remain counted as collected?
- **Finding:** **YES.**
- **Evidence:** In `MainActivity.java`, incoming reversal notices are not cross-referenced against historical transaction references to deduct or invalidate previously captured payments.

### Q4: Can an incoming payment be assigned to the wrong trip?
- **Finding:** **YES.**
- **Evidence:** The mobile client operates on an unverified "Zero-Confirm" auto-capture model that unconditionally links any incoming SMS to whichever trip is currently active, without checking the provider event timestamp against trip start/end times. If a passenger from an earlier trip pays 15 minutes late, their fare is assigned to the next group of passengers.

### Q5: Can transaction totals differ from dashboard totals?
- **Finding:** **YES.**
- **Evidence:** In `renderReportsScreen()` (lines 2601–2637), report totals are generated using hardcoded constants and arbitrary mathematical multipliers (`* 0.45` for route corridor filters, `* 0.22` for expenses), producing numbers that completely disconnect from actual ledger receipts.

### Q6: Can trip totals differ from transaction allocations?
- **Finding:** **POTENTIAL RISK.**
- **Evidence:** During trip closure (`showCloseTripPrompt()`), physical cash collected is typed into an unvalidated `EditText` without receipt verification or dual-entry reconciliation against passenger counts.

### Q7: Can amounts be incorrectly parsed?
- **Finding:** **YES (Critical Defect FIN-002).**
- **Evidence:** In `MainActivity.java` line 529:
  ```java
  long amountCents = activeDefaultFareCents > 0 ? activeDefaultFareCents : 15000;
  ```
  If an SMS contains unparseable characters or a novel formatting syntax that fails both regular expressions, the engine falls back to `activeDefaultFareCents` (e.g. ETB 150.00). A passenger paying 5 ETB could be recorded as 150 ETB if regex matching fails.

### Q8: Can financial records be altered without trace?
- **Finding:** **YES.**
- **Evidence:** Because `todayTotalTelebirrCents` and `todayTotalCashCents` are stored exclusively in RAM, closing or reinstalling the app silently resets the ledger to 1,800.00 ETB with no persistent audit trail.

### Q9: Can a transaction be allocated more than its available value?
- **Finding:** **NO in Backend; UNVERIFIED in Mobile.**
- **Evidence:** The backend `TripPaymentAllocation` service checks `sum(allocatedCents) <= transaction.amountCents`. In the mobile client, transactions are atomic and single-trip only.

### Q10: Can the app mislead drivers about collected funds?
- **Finding:** **YES (Confirmed).**
- **Evidence:** The historical filter options ("Yesterday", "Last 7 Days", "This Month") display simulated, hardcoded numbers rather than real driver collections. Drivers relying on the Reports screen for end-of-shift handover will present falsified data to fleet owners.

---

## 3. Financial Integrity Scoring

| Integrity Criterion | Score (0–100) | Evaluation Notes |
|---|---:|---|
| Mathematical Precision & Minor Units | 95/100 | Integer cents (`amountCents`) prevents floating-point inaccuracies |
| Duplicate Prevention | 40/100 | Mobile fails cross-trip duplicate checks; backend database succeeds |
| Reversal & Dispute Handling | 30/100 | Reversal detection exists in parser, but lacks mobile ledger voiding |
| Ledger Persistence & Immutability | 20/100 | Mobile revenue state is wiped on process death; no append-only journal |
| Report & Reconciliation Accuracy | 25/100 | Mobile reporting employs hardcoded constants and heuristic multipliers |
| **Overall Financial Integrity Score** | **42/100** | **CRITICAL FINANCIAL WEAKNESS** |
