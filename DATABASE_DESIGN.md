# RideLedger Database Design

## 1. Relational Entity-Relationship Diagram

```mermaid
erDiagram
    users ||--o{ driver_profiles : has
    users ||--o{ vehicles : owns
    users ||--o{ fleets : owns
    users ||--o{ fleet_members : participates
    users ||--o{ route_presets : configures
    users ||--o{ trips : drives
    users ||--o{ transactions : receives
    users ||--o{ expenses : incurs
    users ||--o{ audit_logs : performs
    
    fleets ||--o{ fleet_members : includes
    fleets ||--o{ vehicles : assigns
    fleets ||--o{ trips : tracks
    
    route_presets ||--o{ trips : generates
    trips ||--o{ cash_collections : has
    trips ||--o{ payment_allocations : receives
    trips ||--o{ sms_monitoring_sessions : tracks
    trips ||--o{ trip_transaction_candidates : captures
    
    transactions ||--o{ payment_allocations : allocates
```

## 2. Table Schemas & Key Constraints

### 2.1 `users`
- `id`: UUID (Primary Key)
- `phoneNumber`: VARCHAR (Unique, Ethiopian phone format e.g. `0911223344`)
- `fullName`: VARCHAR
- `email`: VARCHAR (Unique, Optional)
- `passwordHash`: VARCHAR (Bcrypt salt rounds = 10)
- `role`: Enum (`INDIVIDUAL_DRIVER`, `FLEET_DRIVER`, `FLEET_OWNER`, `ADMIN`)
- `preferredLanguage`: Enum (`EN`, `AM`)
- `isActive`: BOOLEAN (Default true)

### 2.2 `route_presets` (New in v1.2)
- `id`: VARCHAR (Primary Key, e.g. `RT-BOLE-MEGENAGNA`)
- `driverId`: UUID (Foreign Key -> `users.id`)
- `name`: VARCHAR (e.g. `Bole Airport → Megenagna`)
- `startLocation`: VARCHAR (e.g. `Bole Airport Terminal 2`)
- `destination`: VARCHAR (e.g. `Megenagna Square`)
- `intermediateStops`: TEXT[] (Array of stop names, e.g. `["Atlas", "22 Mazoria"]`)
- `defaultFareCents`: INTEGER (Optional, minor units in ETB cents)
- `isActive`: BOOLEAN (Default true)
- `isFavorite`: BOOLEAN (Default false, for pinned top routes)
- `sortOrder`: INTEGER (Default 0)
- `tripsCount`: INTEGER (Total journeys logged on this route)
- `lastUsedAt`: TIMESTAMP (For Quick Repeat suggestions)
- **Constraint**: Indexed on `[driverId, isFavorite]`, `[driverId, lastUsedAt]`

### 2.3 `trips`
- `id`: VARCHAR (Primary Key, e.g. `TR-202611-0001`)
- `driverId`: UUID (Foreign Key -> `users.id`)
- `vehicleId`: UUID (Foreign Key -> `vehicles.id`, Optional)
- `fleetId`: UUID (Foreign Key -> `fleets.id`, Optional)
- `routePresetId`: VARCHAR (Foreign Key -> `route_presets.id`, Optional)
- `routeName`: VARCHAR (Snapshot of route at activation time)
- `routeStart`: VARCHAR (Snapshot of starting location)
- `routeDestination`: VARCHAR (Snapshot of destination)
- `routeStops`: TEXT[] (Snapshot of intermediate stops)
- `pickupLocation`: VARCHAR
- `destinationLocation`: VARCHAR
- `agreedFareCents`: INTEGER (ETB minor units, e.g. 40000 = ETB 400.00)
- `telebirrCollectionCents`: INTEGER (Total digital Telebirr collected)
- `telebirrTransactionCount`: INTEGER (Number of auto-registered payments)
- `lastPaymentCents`: INTEGER (Amount of most recent Telebirr transaction)
- `lastPaymentAt`: TIMESTAMP (Timestamp of most recent Telebirr payment)
- `durationSeconds`: INTEGER (Calculated elapsed duration upon close)
- `status`: Enum (`DRAFT`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`)
- `paymentStatus`: Enum (`UNPAID`, `PARTIALLY_PAID`, `PAID`, `OVERPAID`)
- `expectedMethod`: Enum (`CASH`, `TELEBIRR`, `BANK_TRANSFER`, `OTHER_WALLET`, `SPLIT`)
- `tripSource`: Enum (`INDEPENDENT`, `RIDE`, `ET_RIDE`, `FERES`, `FLEET`, `SHARED_MINIBUS`, `OTHER`)
- `passengerName`: VARCHAR (Optional)
- `passengerPhone`: VARCHAR (Optional)
- `startTime`: TIMESTAMP
- `completionTime`: TIMESTAMP
- `offlineLocalId`: VARCHAR (Unique, Optional)

### 2.4 `transactions`
- `id`: VARCHAR (Primary Key, e.g. `TX-5A9B8C7D2026`)
- `providerTransactionRef`: VARCHAR (e.g. `5A9B8C7D`, Unique per driver)
- `providerName`: VARCHAR (`TELEBIRR`, `CBE`, `BOA`, `AWASH`)
- `amountCents`: INTEGER (ETB minor units)
- `currency`: VARCHAR (Default `ETB`)
- `source`: Enum (`SMS_SHARE`, `SMS_MANUAL_PASTE`, `ACTIVE_TRIP_SMS`, `MANUAL_ENTRY`, `BANK_STATEMENT`)
- `verificationStatus`: Enum (`UNVERIFIED`, `PARSED`, `USER_CONFIRMED`, `SYSTEM_VERIFIED`, `DISPUTED`, `REVERSED`)
- `transactionTimestamp`: TIMESTAMP
- `rawMessageText`: TEXT (Original immutable evidence verbatim)
- `senderName`: VARCHAR
- `senderPhone`: VARCHAR
- `driverId`: UUID (Foreign Key -> `users.id`)
- **Unique Constraint**: `@@unique([driverId, providerTransactionRef])` (Guarantees zero duplicate imports)

### 2.5 `payment_allocations`
- `id`: UUID (Primary Key)
- `tripId`: VARCHAR (Foreign Key -> `trips.id`)
- `transactionId`: VARCHAR (Foreign Key -> `transactions.id`)
- `allocatedAmountCents`: INTEGER
- `allocationType`: Enum (`AUTOMATICALLY_REGISTERED`, `MANUAL`, `RULE_MATCHED`, `AUTO_CONFIRMED`, `DISPUTED`)
- `isAutoRegistered`: BOOLEAN (Default false, true for zero-confirmation shared taxi payments)
- `allocatedByUserId`: UUID
- `createdAt`: TIMESTAMP

### 2.6 `sms_monitoring_sessions`
- `id`: UUID (Primary Key)
- `tripId`: VARCHAR (Unique, Foreign Key -> `trips.id`)
- `driverId`: UUID
- `deviceId`: VARCHAR
- `status`: Enum (`ACTIVE`, `COMPLETED`, `CANCELLED`)
- `startedAt`: TIMESTAMP
- `endedAt`: TIMESTAMP
- `totalSmsReceived`: INTEGER (Default 0)
- `financialSmsCount`: INTEGER (Default 0)
- `unrelatedSmsCount`: INTEGER (Default 0)

### 2.7 `trip_transaction_candidates`
- `id`: UUID (Primary Key)
- `tripId`: VARCHAR (Foreign Key -> `trips.id`)
- `monitoringSessionId`: UUID (Foreign Key -> `sms_monitoring_sessions.id`)
- `providerName`: VARCHAR
- `transactionRef`: VARCHAR
- `amountCents`: INTEGER
- `transactionTime`: TIMESTAMP
- `smsReceivedTime`: TIMESTAMP
- `direction`: Enum (`INCOMING`, `OUTGOING`, `BALANCE_INQUIRY`, `NON_FINANCIAL`, `UNKNOWN`)
- `status`: Enum (`DETECTED`, `CONFIRMED`, `REJECTED`, `LEAVE_FOR_LATER`, `AUTOMATICALLY_REGISTERED`, `NEEDS_REVIEW`, `TIME_UNVERIFIED`, `DUPLICATE`, `REVERSED`, `UNSUPPORTED`)
- `isAutoRegistered`: BOOLEAN (Default false)
- `rawSms`: TEXT (Full SMS body)

---

## 3. Financial Integrity & Invariants

1. **Integer Representation**: All currency amounts are strictly stored as integer cents (`amountCents`). No floating point numbers exist anywhere in calculation paths.
2. **One-Active-Trip Invariant**: A driver can only have at most one trip with `status = IN_PROGRESS` at any given time.
3. **Transaction Ref Uniqueness**: `@@unique([driverId, providerTransactionRef])` prevents duplicate credits.
4. **Zero-Confirmation Stream**: For shared minibus operations, incoming verified Telebirr payments during active trips create an immutable `transactions` entry and `payment_allocations` entry simultaneously with `allocationType = AUTOMATICALLY_REGISTERED`.
