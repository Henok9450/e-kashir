# Stage 4: Backend API Security Assessment

## 1. API Architecture & Design

The RideLedger backend is implemented using NestJS with TypeScript, Prisma ORM, and PostgreSQL. It exposes a modular REST API configured with OpenAPI / Swagger documentation (`/api/docs`).

---

## 2. OWASP API Security Top 10 Evaluation

| OWASP API Top 10 Risk | Evaluation in RideLedger | Status | Evidence |
|---|---|---|---|
| **API1: Broken Object Level Auth (BOLA)** | Endpoints scope database operations to `driverId` extracted from JWT claims | **PASS** | `TripsController`, `TransactionsController` |
| **API2: Broken Authentication** | Passwords hashed with `bcryptjs` (cost 10); JWT validated via Passport | **PASS (Prod) / RISK (Dev)** | Master OTP code `123456` in non-prod |
| **API3: Broken Object Property Level Auth** | DTOs use `class-validator` and `whitelist: true` to prevent mass assignment | **PASS** | `ValidationPipe` in `main.ts` |
| **API4: Unrestricted Resource Consumption** | Rate limiting / throttler is **NOT** configured on login or OTP endpoints | **FAIL (Defect SEC-002)** | Absence of `@nestjs/throttler` |
| **API5: Broken Function Level Auth** | Role-based access control (`@Roles(UserRole.ADMIN)`) protects admin routes | **PASS** | `RolesGuard` in `auth/guards/roles.guard.ts` |
| **API6: Unrestricted Access to Sensitive Business Flows** | SMS transaction import enforces idempotency `[driverId, providerTransactionRef]` | **PASS** | Schema unique constraints |
| **API7: Server Side Request Forgery (SSRF)** | No arbitrary outbound URL fetching from user inputs | **PASS** | No external webhook client in controllers |
| **API8: Security Misconfiguration** | CORS configured; Swagger UI publicly exposed without authentication | **PARTIAL** | `main.ts: CORS & Swagger` |
| **API9: Improper Inventory Management** | API routes explicitly documented via Swagger tags | **PASS** | Clean API versioning |
| **API10: Unsafe Consumption of APIs** | Backend does not consume unvalidated third-party REST APIs | **PASS** | Isolated ingestion pipeline |

---

## 3. SQL Injection & Database Query Safety

- **Prisma ORM Parameterization:** All database operations utilize Prisma's generated type-safe client (`this.prisma.trip.findMany`, etc.).
- **Raw SQL Inspection:** No instances of `$queryRawUnsafe` or concatenated SQL strings exist in the codebase.
- **Verdict:** **PASS.** SQL injection risk is effectively eliminated.
