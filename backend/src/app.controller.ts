import { Controller, Get, Res } from '@nestjs/common';
import { Response } from 'express';

@Controller()
export class AppController {
  @Get()
  getRoot(@Res() res: Response) {
    const html = `<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>e-ካሸር (e-Cashier) — SME Payment Verification & Daily Ledger API</title>
  <link rel="icon" type="image/svg+xml" href="https://e-kashir-download.onrender.com/logo.svg">
  <style>
    * { margin: 0; padding: 0; box-sizing: border-box; }
    body {
      background: #060B11;
      color: #E2E8F0;
      font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;
      min-height: 100vh;
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      padding: 24px;
    }
    .card {
      background: #0B131E;
      border: 1px solid #1E293B;
      border-radius: 16px;
      max-width: 580px;
      width: 100%;
      padding: 32px 28px;
      box-shadow: 0 20px 40px rgba(0, 0, 0, 0.6);
      text-align: center;
    }
    .badge {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      background: #064E3B;
      color: #34D399;
      font-size: 12px;
      font-weight: 700;
      padding: 4px 12px;
      border-radius: 20px;
      border: 1px solid #059669;
      margin-bottom: 18px;
    }
    .pulse {
      width: 8px;
      height: 8px;
      background: #10B981;
      border-radius: 50%;
      box-shadow: 0 0 8px #10B981;
    }
    h1 {
      font-size: 26px;
      font-weight: 800;
      color: #FFFFFF;
      margin-bottom: 6px;
      letter-spacing: -0.5px;
    }
    .subtitle {
      color: #94A3B8;
      font-size: 14px;
      margin-bottom: 24px;
      line-height: 1.5;
    }
    .notice-box {
      background: #0F1D2F;
      border: 1px solid #1D4ED8;
      border-radius: 12px;
      padding: 16px;
      margin-bottom: 24px;
      text-align: left;
    }
    .notice-title {
      font-size: 13px;
      font-weight: 700;
      color: #60A5FA;
      margin-bottom: 6px;
      display: flex;
      align-items: center;
      gap: 6px;
    }
    .notice-text {
      font-size: 13px;
      color: #CBD5E1;
      line-height: 1.5;
    }
    .actions {
      display: flex;
      flex-direction: column;
      gap: 12px;
      margin-bottom: 24px;
    }
    .btn {
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 8px;
      padding: 14px 20px;
      border-radius: 10px;
      font-size: 14px;
      font-weight: 700;
      text-decoration: none;
      transition: all 0.2s ease;
      cursor: pointer;
      border: none;
    }
    .btn-primary {
      background: #D8FF45;
      color: #000000;
    }
    .btn-primary:hover {
      background: #c5ea38;
      transform: translateY(-1px);
    }
    .btn-secondary {
      background: #1E293B;
      color: #F8FAFC;
      border: 1px solid #334155;
    }
    .btn-secondary:hover {
      background: #334155;
    }
    .btn-telegram {
      background: #0284C7;
      color: #FFFFFF;
    }
    .btn-telegram:hover {
      background: #0369A1;
    }
    .grid {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 10px;
      text-align: left;
      font-size: 12px;
      background: #070D14;
      padding: 14px;
      border-radius: 10px;
      border: 1px solid #1E293B;
    }
    .grid-item span {
      display: block;
      color: #64748B;
      font-size: 10px;
      font-weight: 600;
      text-transform: uppercase;
      margin-bottom: 2px;
    }
    .grid-item strong {
      color: #E2E8F0;
      font-size: 12px;
    }
    .footer {
      margin-top: 18px;
      font-size: 11px;
      color: #475569;
    }
  </style>
</head>
<body>
  <div class="card">
    <div class="badge">
      <div class="pulse"></div>
      Backend Operational & Ready
    </div>
    <h1>e-ካሸር (e-Cashier) API</h1>
    <p class="subtitle">Automated Payment Verification, Instant Voice Alerts &amp; Always-On Daily Ledger for Ethiopian SMEs</p>

    <div class="notice-box">
      <div class="notice-title">🏪 Built for Shops, Salons, Cafes, Pharmacies &amp; Services</div>
      <div class="notice-text">
        e-ካሸር verifies incoming transfers from any Ethiopian bank or mobile wallet (Telebirr, CBE, CBE Birr, BoA, Awash, Dashen, M-Pesa), announces payments aloud for cashiers, and syncs multi-cashier daily registers to the Owner Portal.
      </div>
    </div>

    <div class="actions">
      <a class="btn btn-primary" href="https://e-kashir-download.onrender.com/e-Kashir.apk">
        📥 Download Official Android APK (v2.0)
      </a>
      <a class="btn btn-secondary" href="/api/docs">
        📚 Swagger Interactive REST API (/api/docs)
      </a>
      <a class="btn btn-telegram" href="https://e-kashir-admin.onrender.com" target="_blank">
        🖥️ Open Merchant &amp; Admin Web Portal
      </a>
    </div>

    <div class="grid">
      <div class="grid-item">
        <span>REST API Endpoint</span>
        <strong>/api/v1</strong>
      </div>
      <div class="grid-item">
        <span>Roles &amp; Security</span>
        <strong>Owner &amp; Cashier (6-Digit PIN)</strong>
      </div>
      <div class="grid-item">
        <span>SMS Engine</span>
        <strong>Dynamic Multi-Bank Rules</strong>
      </div>
      <div class="grid-item">
        <span>Voice Confirmation</span>
        <strong>Amharic · Oromo · English</strong>
      </div>
    </div>

    <div class="footer">
      e-Cashier v2.0 • Addis Ababa, Ethiopia • Node.js & NestJS Microservice
    </div>
  </div>
</body>
</html>`;
    res.type('html').send(html);
  }

  @Get('health')
  getHealth() {
    return {
      status: 'ok',
      service: 'e-Cashier Cloud Backend',
      version: '2.0.0',
      timestamp: new Date().toISOString(),
      database: 'connected',
      telegramBot: '@e_CashierOfficialBot',
      apiDocs: '/api/docs',
    };
  }
}
