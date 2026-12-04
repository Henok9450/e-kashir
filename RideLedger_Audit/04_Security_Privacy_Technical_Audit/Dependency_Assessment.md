# Stage 4: Dependency & Supply-Chain Assessment

## 1. Dependency Footprint by Component

### 1.1 Android Mobile Client
- **External Dependencies:** **0 (Zero)**
- **Framework Libraries:** Android Standard Platform SDK (`platforms/android-34/android.jar`).
- **Third-Party SDKs:** None. Zero third-party advertising, analytics, or tracking binaries.
- **Supply-Chain Risk:** **MINIMAL.** Compiling directly against the platform SDK minimizes third-party dependency vulnerabilities and malicious SDK injection vectors.

### 1.2 Backend API (`/backend/package.json`)
- **Direct Production Dependencies (14 packages):**
  - Core: `@nestjs/common` (10.4.15), `@nestjs/core` (10.4.15), `reflect-metadata` (0.2.2), `rxjs` (7.8.1)
  - Security & Crypto: `bcryptjs` (2.4.3), `@nestjs/jwt` (10.2.0), `@nestjs/passport` (10.0.3), `passport` (0.7.0), `passport-jwt` (4.0.1)
  - Data Access: `@prisma/client` (5.22.0)
  - Validation: `class-transformer` (0.5.1), `class-validator` (0.14.1)
  - Documentation: `@nestjs/swagger` (8.1.1), `swagger-ui-express` (5.0.1)
- **Evaluation:** All backend libraries are actively maintained by recognized open-source organizations (NestJS official team, Prisma).

### 1.3 Web Portal (`/web/package.json`)
- **Direct Dependencies (5 packages):**
  - `next` (14.2.20), `react` (18.3.1), `react-dom` (18.3.1), `tailwind-merge` (2.5.5), `lucide-react` (0.468.0), `clsx` (2.1.1).
- **Evaluation:** Minimal footprint; uses patched Next.js 14 LTS release.

---

## 2. Supply-Chain Verdict

The overall supply-chain risk of RideLedger is **LOW**. The engineering team avoided dependency bloat, especially on the Android client where dependency-free compilation provides a tamper-resistant execution profile.
