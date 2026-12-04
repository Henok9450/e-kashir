# Stage 3: Error Message & User Feedback Audit

The following table reviews all user-facing notifications, error prompts, and validation messages identified in the application:

| Context | User-Facing Message | Type | Clarity | Recovery Guidance | Audit Verdict | Severity |
|---|---|---|---|---|---|---|
| Route Creation | "Please enter Origin and Destination" | Toast | Clear | Explains missing fields | **PASS** | — |
| Profile Edit | "Please enter Name, Phone, and Plate number" | Toast | Clear | Lists required mandatory fields | **PASS** | — |
| Active Trip Conflict | "You already have an active journey (TR-XXXX). Please close the current trip before starting another journey." | Banner | Very Clear | Provides one-tap shortcut: "Open Current Active Trip →" | **PASS** | — |
| Duplicate SMS | "ℹ Duplicate payment reference TXN123 ignored." | Toast | Clear | Informs driver receipt was already recorded | **PASS** | — |
| Outgoing SMS | "ℹ Outgoing transfer detected & filtered out (not passenger revenue)" | Toast | Very Clear | Reassures driver that personal transfers do not count | **PASS** | — |
| Balance Notification | "ℹ Balance notification filtered out (not a payment receipt)" | Toast | Very Clear | Distinguishes balance inquiry from payment | **PASS** | — |
| Idle SMS Ingestion | "SMS received while no trip is active. Saved to daily ledger queue." | Toast | Misleading | Falsely claims payment is queued when it is dropped | **FAIL (Defect ERR-001)** | **P1** |
| SMS Permission Denied | "SMS permission is required for zero-confirmation passenger payment logging." | Warning Card | Clear | Provides "Grant SMS Permission" CTA | **PASS** | — |
| Route Deletion | "Route deleted" | Toast | Clear | Confirms deletion | **PASS** | — |
| Route Duplication | "Route duplicated" | Toast | Clear | Confirms clone creation | **PASS** | — |
| Language Switched | "AM": "ቋንቋ ወደ አማርኛ ተቀይሯል" / "OM": "Afaan gara Afaan Oromootti jijjiirameera" / "EN": "Language set to English" | Toast | Excellent | Confirms language change in target language | **PASS** | — |

---

## Detailed Message Defect Analysis

### Finding ERR-001: Deceptive Idle SMS Queue Toast Notification
- **Location:** `MainActivity.java:474`
- **Text:** `"SMS received while no trip is active. Saved to daily ledger queue."`
- **Issue:** The message gives the driver false confidence that an off-trip payment was safely queued for reconciliation. In reality, the code executes an early `return` without saving the SMS text to `SharedPreferences`, Room, or SQLite.
- **Recommended Remediation:** Either implement a persistent pending unallocated transactions queue, or update the message to accurately inform the driver that no active trip was selected.
