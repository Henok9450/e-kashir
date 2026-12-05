import { NestFactory } from '@nestjs/core';
import { AppModule } from './app.module';
import { ValidationPipe } from '@nestjs/common';
import { DocumentBuilder, SwaggerModule } from '@nestjs/swagger';

function validateProductionEnv() {
  const isProd = process.env.NODE_ENV === 'production';
  const required = [
    'DATABASE_URL',
    'DIRECT_URL',
    'JWT_SECRET',
    'OTP_SALT',
  ];

  const missing: string[] = [];
  for (const key of required) {
    if (!process.env[key] || process.env[key]!.trim() === '') {
      missing.push(key);
    }
  }

  if (missing.length > 0) {
    throw new Error(
      `❌ Critical Startup Failure: Missing required environment variables: ${missing.join(', ')}`,
    );
  }

  if (process.env.JWT_SECRET && process.env.JWT_SECRET.length < 32) {
    throw new Error(
      '❌ Security Violation: JWT_SECRET must be at least 32 characters long for production cryptographic safety.',
    );
  }

  if (isProd && process.env.ALLOW_DEV_MASTER_OTP === 'true') {
    throw new Error(
      '❌ Security Violation: ALLOW_DEV_MASTER_OTP cannot be "true" in production mode.',
    );
  }

  // Hardened Production CORS Validation
  if (isProd) {
    const corsEnv = process.env.CORS_ORIGIN;
    if (!corsEnv || corsEnv.trim() === '') {
      throw new Error(
        '❌ Security Violation: CORS_ORIGIN must be explicitly configured in production mode.',
      );
    }
    const origins = corsEnv.split(',').map((o) => o.trim());
    if (origins.some((o) => o === '*' || o === '')) {
      throw new Error(
        '❌ Security Violation: Wildcard "*" or empty origin is strictly forbidden in production CORS_ORIGIN.',
      );
    }
    for (const origin of origins) {
      try {
        const parsed = new URL(origin);
        if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') {
          throw new Error(`Invalid protocol: ${origin}`);
        }
      } catch (err: any) {
        throw new Error(
          `❌ Security Violation: Invalid production CORS origin "${origin}": ${err.message}`,
        );
      }
    }
  }
}

async function bootstrap() {
  validateProductionEnv();

  const app = await NestFactory.create(AppModule);

  const isProd = process.env.NODE_ENV === 'production';
  const corsOriginEnv = process.env.CORS_ORIGIN;
  const allowedOrigins = corsOriginEnv
    ? corsOriginEnv.split(',').map((o) => o.trim()).filter((o) => o.length > 0)
    : [];

  app.enableCors({
    origin: (origin, callback) => {
      // 1. Mobile native Android clients (which send no Origin header) are preserved
      if (!origin) {
        return callback(null, true);
      }

      // 2. Development mode: allow wildcard if explicitly set or omitted
      if (!isProd && (!corsOriginEnv || corsOriginEnv === '*')) {
        return callback(null, true);
      }

      // 3. Strict allowlist match (case-insensitive for hostnames)
      if (allowedOrigins.some((o) => o.toLowerCase() === origin.toLowerCase())) {
        return callback(null, true);
      }

      // 4. Unauthorized origin: decline CORS headers (browser blocks request) without throwing 500
      return callback(null, false);
    },
    methods: 'GET,HEAD,PUT,PATCH,POST,DELETE,OPTIONS',
    credentials: true,
  });

  app.setGlobalPrefix('api/v1', {
    exclude: ['/', 'health'],
  });

  app.useGlobalPipes(
    new ValidationPipe({
      whitelist: true,
      transform: true,
      forbidNonWhitelisted: false,
    }),
  );

  app.enableShutdownHooks();

  const config = new DocumentBuilder()
    .setTitle('e-ካሸር (e-Cashier) API')
    .setDescription(
      'e-ካሸር (e-Cashier) — Ethiopian SME Automated Payment Verification, Voice Alerts & Daily Ledger REST API',
    )
    .setVersion('1.0')
    .addBearerAuth()
    .addTag('auth', 'Authentication and Business Onboarding')
    .addTag('transactions', 'Dynamic Financial SMS Ingestion and Verification')
    .addTag('expenses', 'Merchant Expense & Supplier Payout Tracking')
    .addTag('reports', 'Daily P&L and Per-Provider Settlement Reports')
    .addTag('sync', 'Offline-First Merchant Sync & SMS Rule Registry')
    .build();

  const document = SwaggerModule.createDocument(app, config);
  SwaggerModule.setup('api/docs', app, document, {
    customSiteTitle: 'e-ካሸር (e-Cashier) — API Docs',
    customfavIcon: 'https://e-kashir-download.onrender.com/logo.svg',
  });

  const port = process.env.PORT || 4000;
  await app.listen(port, '0.0.0.0');
  console.log(`🚀 e-Cashier Backend running on http://localhost:${port}`);
  console.log(`📚 Swagger documentation at http://localhost:${port}/api/docs`);
}

bootstrap();
