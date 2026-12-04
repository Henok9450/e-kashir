# RideLedger Security & Privacy Architecture

## 1. Regulatory Compliance
RideLedger complies with **Ethiopia's Personal Data Protection Proclamation No. 1321/2024**:
- **Data Minimization**: Only transportation and transaction evidence strictly necessary for reconciliation is processed.
- **No SMS Inbox Harvesting**: RideLedger does **NOT** request the broad `android.permission.READ_SMS` permission. It uses Android's sanctioned `ACTION_SEND` Share Intent and explicit manual clipboard paste, ensuring full Google Play policy compliance.
- **Zero Financial Credential Collection**: RideLedger **NEVER** requests, stores, or handles Telebirr wallet PINs, mobile banking passwords, OTPs, or credit card CVVs.
- **Non-Custodial**: RideLedger never holds, moves, or transfers passenger funds. It is an independent accounting and reconciliation platform.

## 2. Authentication & Authorization
- **Password Security**: Passwords hashed using Bcrypt with 10 salt rounds.
- **JWT Session Tokens**: Signed with HMAC-SHA256, strictly validated on protected endpoints with role-based access control (`INDIVIDUAL_DRIVER`, `FLEET_DRIVER`, `FLEET_OWNER`, `ADMIN`).
- **Dev OTP Isolation**: Dev OTP simulation is strictly isolated from production environments.

## 3. Financial Ledger Integrity
- **Integer Minor Units**: Currency is stored in ETB cents (`Int`). No floating-point roundoff errors.
- **Immutable Transaction Records**: Original raw SMS evidence is preserved verbatim and separated from parsed attributes.
- **Duplicate Prevention**: Database-level unique constraint on `[driverId, providerTransactionRef]` guarantees idempotent transaction ingestion.
- **Many-to-Many Reconciliation**: Sum of allocations cannot exceed the transaction's unallocated balance.
- **Full Audit Trail**: Any change to trip status, payment allocation, expense, or reversal writes an immutable record in `audit_logs` capturing the user ID, timestamp, action, and JSON snapshot.

## 4. Multi-Tenant Fleet Isolation
- Fleet owners and managers can only access trips, vehicles, expenses, and driver stats belonging to their own fleet ID.
- Passenger contact information is masked and never exposed across fleets.
