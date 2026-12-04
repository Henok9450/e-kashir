# RideLedger REST API Documentation

Base URL: `http://localhost:4000/api/v1`
Interactive Swagger Documentation: `http://localhost:4000/api/docs`

---

## 1. Authentication Endpoints (`/auth`)

### `POST /auth/register`
Register an Individual Driver, Fleet Driver, or Fleet Owner.
```json
{
  "phoneNumber": "0911223344",
  "fullName": "Abebe Bikila",
  "password": "Password123!",
  "role": "INDIVIDUAL_DRIVER",
  "preferredLanguage": "EN",
  "vehicleRegistrationNumber": "03-A12345"
}
```

### `POST /auth/login`
Authenticate with phone number and password. Returns JWT Access and Refresh Tokens.
```json
{
  "phoneNumber": "0911223344",
  "password": "Password123!"
}
```

### `POST /auth/otp/send`
Request an OTP for passwordless driver login (Dev simulator enabled in non-production).

### `POST /auth/otp/verify`
Verify 6-digit code or test code `123456`.

---

## 2. Shared Taxi Route Presets (`/routes`)

### `GET /routes`
List all route presets defined by the driver, sorted by pinned favorite status and sort order. Includes usage statistics.
- Response: `{ "presets": [ { "id": "RT-BOLE-MEGENAGNA", "name": "Bole Airport → Megenagna", "startLocation": "Bole Airport", "destination": "Megenagna", "intermediateStops": ["Bole Medhanealem", "Atlas", "22 Mazoria"], "defaultFareCents": 15000, "isFavorite": true, "tripsCount": 14, ... } ] }`

### `POST /routes`
Create a new route preset.
```json
{
  "name": "Merkato → Bole",
  "startLocation": "Autobus Tera",
  "destination": "Olympia / Bole",
  "intermediateStops": ["Mexico", "Meskel Square"],
  "defaultFareCents": 20000,
  "isFavorite": false
}
```

### `GET /routes/quick-repeat`
Get the most recently used route preset for 1-tap repeat activation.

### `POST /routes/:id/duplicate`
Duplicate an existing route preset (useful for creating the reverse direction).

### `PATCH /routes/:id/favorite`
Toggle the favorite/pinned status of a route preset.

### `DELETE /routes/:id`
Deactivate or delete a route preset.

---

## 3. Journey Sessions & Active Trip Operations (`/trips`)

### `POST /trips/activate-route/:routeId`
Activate a new journey from a predefined route preset.
- **Enforces One-Active-Trip Rule**: Rejects with `400 Bad Request` if another trip is currently active for this driver.
- Captures an immutable snapshot of route name, stops, and default fare.
- Automatically initializes SMS monitoring session.
```json
{
  "vehicleRegistration": "03-A44556"
}
```

### `GET /trips/active`
Get current active journey session for the driver.
- Response:
```json
{
  "active": true,
  "trip": {
    "id": "TR-20261116-4B55",
    "status": "IN_PROGRESS",
    "tripSource": "SHARED_MINIBUS",
    "routeName": "Bole Airport → Megenagna",
    "telebirrCollectionCents": 75000,
    "telebirrTransactionCount": 5,
    "lastPaymentCents": 15000,
    "lastPaymentAt": "2026-11-16T14:15:30Z"
  },
  "elapsedSeconds": 782
}
```

### `POST /trips/:id/active-sms`
**Zero-Confirmation Automatic Payment Ingestion** for active trips.
- Validates provider event timestamp within active journey window.
- Distinguishes incoming credits from outgoing/balance inquiries.
- Enforces duplicate prevention via `@@unique([driverId, providerTransactionRef])`.
- Automatically allocates payment to this trip with `allocationType: AUTOMATICALLY_REGISTERED`.
- Late-arriving SMS grace window: If an SMS arrives after trip close, provider timestamp is compared against the closed trip window; if matching, it is automatically credited to the completed trip.
```json
{
  "rawSms": "You have received ETB 150.00 from PASSENGER on 16/11/2026 14:15:30. Transaction number is TB123456.",
  "smsReceivedAt": "2026-11-16T14:15:35Z"
}
```

### `POST /trips/:id/close`
Finalize and close an active journey.
- Computes total duration in seconds.
- Records physical cash collected from cash passengers.
- Terminates active SMS monitoring session.
- Returns comprehensive journey completion summary.
```json
{
  "cashReceivedCents": 10000
}
```
- Response:
```json
{
  "message": "Trip closed successfully",
  "tripId": "TR-20261116-4B55",
  "durationSeconds": 1240,
  "durationFormatted": "20 mins 40 secs",
  "summary": {
    "routeName": "Bole Airport → Megenagna",
    "telebirrCollectedETB": "750.00",
    "cashCollectedETB": "100.00",
    "totalRevenueETB": "850.00",
    "transactionCount": 5,
    "averageTransactionETB": "150.00"
  }
}
```

---

## 4. SMS Ingestion & Reconciliation (`/reconciliation`)

### `POST /reconciliation/sms`
Ingest raw SMS text (Telebirr or CBE).
- Performs idempotent parsing and deduplication.
- Runs 9-factor smart matching engine.

### `GET /reconciliation/pending`
Retrieve unmatched transactions and trips awaiting financial review.

### `POST /reconciliation/allocate`
Explicit manual or semi-automated allocation of a transaction to a trip.

---

## 5. Reports & Handover (`/reports`)

### `GET /reports/daily?date=YYYY-MM-DD`
Daily driver/fleet financial reconciliation statement.

### `GET /reports/daily/csv?date=YYYY-MM-DD`
Download official daily handover settlement CSV.

### `GET /reports/download/apk`
Download signed Android release APK (`rideledger-release-signed.apk`).
