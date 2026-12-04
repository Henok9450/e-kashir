# RideLedger Production Deployment Guide

## 1. Local & Development Environment
All services are running live locally:
- **PostgreSQL 16**: `localhost:5432` (`postgres:postgres`, DB: `rideledger`)
- **Backend NestJS API**: `http://localhost:4000/api/v1` (Swagger: `http://localhost:4000/api/docs`)
- **Web Portal Next.js**: `http://localhost:3000`
- **Android APK**: `mobile/rideledger-release-signed.apk`

---

## 2. Docker & Containerized Production Deployment

### Prerequisites
- Docker Engine 24+ & Docker Compose v2+
- Domain name with SSL (HTTPS) configured via Nginx or Cloudflare

### Running with Docker Compose
```bash
# 1. Clone repository & configure environment variables
cp backend/.env.example backend/.env

# 2. Build and launch all containers
docker-compose up -d --build

# 3. Apply Prisma migrations
docker-compose exec backend npx prisma db push
```

---

## 3. Production Cloud Hosting Options

### Option A: Railway / Render / DigitalOcean App Platform
1. Create a PostgreSQL 16 database instance.
2. Deploy the backend from `docker/Dockerfile.backend` with environment variables:
   - `DATABASE_URL`: `postgresql://...`
   - `JWT_SECRET`: 64-character random key
   - `PORT`: `4000`
   - `CORS_ORIGIN`: `https://admin.rideledger.et`
3. Deploy the Next.js web portal from `docker/Dockerfile.web` with:
   - `NEXT_PUBLIC_API_URL`: `https://api.rideledger.et/api/v1`

### Option B: VPS (Ubuntu 22.04 / 24.04 with PM2 & Nginx)
1. Install Node.js 22, PostgreSQL 16, Nginx, and Certbot.
2. Build backend: `cd backend && npm ci && npm run build`.
3. Start backend daemon with PM2: `pm2 start dist/src/main.js --name rideledger-api`.
4. Build and start web frontend: `cd web && npm ci && npm run build && pm2 start npm --name rideledger-web -- start`.
5. Configure Nginx reverse proxy with SSL for `api.rideledger.et` and `app.rideledger.et`.

---

## 4. Google Play Store Readiness Checklist for Android
- [x] Application ID: `et.rideledger.app`
- [x] `targetSdkVersion`: 34 (Android 14)
- [x] `minSdkVersion`: 24 (Covers 98%+ of Ethiopian Android devices)
- [x] Signed with production RSA-2048 keystore (`rideledger-release.keystore`)
- [x] Verified with APK Signature Scheme v1, v2, v3
- [x] No forbidden `READ_SMS` or `READ_CALL_LOG` permissions
- [x] Uses standard Android `ACTION_SEND` Intent for SMS share
- [x] Proclamation No. 1321/2024 Privacy policy referenced in `SECURITY.md`
