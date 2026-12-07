import { BadRequestException, Injectable, Logger, OnModuleInit } from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';
import { EventEmitter } from 'events';

export interface RelayEventPayload {
  id: string;
  businessId: string;
  provider: string;
  amountCents: number;
  counterparty: string;
  reference: string;
  eventTimestampMs: number;
  retracted: boolean;
  updatedAtMs: number;
}

@Injectable()
export class RelayService implements OnModuleInit {
  private readonly logger = new Logger(RelayService.name);
  public readonly emitter = new EventEmitter();

  constructor(private readonly prisma: PrismaService) {
    this.emitter.setMaxListeners(200);
  }

  async onModuleInit() {
    try {
      await this.prisma.$executeRawUnsafe(`CREATE SCHEMA IF NOT EXISTS ekashir;`);
      await this.prisma.$executeRawUnsafe(`
        CREATE TABLE IF NOT EXISTS ekashir.relay_shops (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          owner_user_id TEXT UNIQUE NOT NULL,
          shop_name VARCHAR(150) NOT NULL,
          shop_code VARCHAR(10) UNIQUE NOT NULL,
          created_at TIMESTAMPTZ DEFAULT NOW() NOT NULL
        );
      `);
      await this.prisma.$executeRawUnsafe(`
        CREATE TABLE IF NOT EXISTS ekashir.relay_members (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          shop_id UUID REFERENCES ekashir.relay_shops(id) ON DELETE CASCADE NOT NULL,
          user_id TEXT NOT NULL,
          phone_number VARCHAR(30) NOT NULL,
          full_name VARCHAR(120) NOT NULL,
          role VARCHAR(20) NOT NULL,
          created_at TIMESTAMPTZ DEFAULT NOW() NOT NULL,
          CONSTRAINT uq_relay_member UNIQUE (shop_id, user_id)
        );
      `);
      await this.prisma.$executeRawUnsafe(`
        CREATE TABLE IF NOT EXISTS ekashir.relay_events (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          shop_id UUID REFERENCES ekashir.relay_shops(id) ON DELETE CASCADE NOT NULL,
          provider TEXT NOT NULL,
          amount_cents BIGINT NOT NULL,
          counterparty VARCHAR(150) NOT NULL,
          reference_id VARCHAR(120) NOT NULL,
          event_timestamp_ms BIGINT NOT NULL,
          retracted BOOLEAN DEFAULT false NOT NULL,
          updated_at_ms BIGINT NOT NULL,
          CONSTRAINT uq_relay_shop_ref UNIQUE (shop_id, reference_id)
        );
      `);
    } catch (err: any) {
      this.logger.warn(`Relay schema init warning: ${err?.message}`);
    }
  }

  async getOrCreateShopCode(userId: string, shopName?: string) {
    const existing = await this.prisma.$queryRawUnsafe<Array<{ id: string; shop_name: string; shop_code: string }>>(
      `SELECT id::text, shop_name, shop_code FROM ekashir.relay_shops WHERE owner_user_id = $1 LIMIT 1`,
      userId,
    );
    if (existing.length > 0) {
      return {
        shopId: existing[0].id,
        shopName: existing[0].shop_name,
        shopCode: existing[0].shop_code,
      };
    }

    const code = String(Math.floor(100000 + Math.random() * 900000));
    const cleanName = (shopName && shopName.trim()) ? shopName.trim() : 'e-Cashier Shop';
    const created = await this.prisma.$queryRawUnsafe<Array<{ id: string; shop_name: string; shop_code: string }>>(
      `INSERT INTO ekashir.relay_shops (owner_user_id, shop_name, shop_code)
       VALUES ($1, $2, $3)
       RETURNING id::text, shop_name, shop_code`,
      userId,
      cleanName,
      code,
    );
    return {
      shopId: created[0].id,
      shopName: created[0].shop_name,
      shopCode: created[0].shop_code,
    };
  }

  async joinShopByCode(userId: string, phoneNumber: string, fullName: string, shopCode: string) {
    const cleanCode = (shopCode || '').trim();
    if (!/^\d{6}$/.test(cleanCode)) {
      throw new BadRequestException('Please enter a valid 6-digit Shop Code.');
    }

    const shops = await this.prisma.$queryRawUnsafe<Array<{ id: string; shop_name: string; owner_user_id: string }>>(
      `SELECT id::text, shop_name, owner_user_id FROM ekashir.relay_shops WHERE shop_code = $1 LIMIT 1`,
      cleanCode,
    );
    if (shops.length === 0) {
      throw new BadRequestException('Invalid Shop Code. Ask the shop owner for the 6-digit code.');
    }

    const shop = shops[0];
    await this.prisma.$executeRawUnsafe(
      `INSERT INTO ekashir.relay_members (shop_id, user_id, phone_number, full_name, role)
       VALUES ($1::uuid, $2, $3, $4, 'CASHIER')
       ON CONFLICT (shop_id, user_id) DO UPDATE SET full_name = EXCLUDED.full_name, phone_number = EXCLUDED.phone_number`,
      shop.id,
      userId,
      phoneNumber || '',
      fullName || 'Cashier',
    );

    return {
      linked: true,
      shopId: shop.id,
      shopName: shop.shop_name,
      role: 'CASHIER',
    };
  }

  async getRelayStatus(userId: string) {
    const owned = await this.prisma.$queryRawUnsafe<Array<{ id: string; shop_name: string; shop_code: string }>>(
      `SELECT id::text, shop_name, shop_code FROM ekashir.relay_shops WHERE owner_user_id = $1 LIMIT 1`,
      userId,
    );
    if (owned.length > 0) {
      const cntRows = await this.prisma.$queryRawUnsafe<Array<{ cnt: number }>>(
        `SELECT COUNT(*)::int AS cnt FROM ekashir.relay_members WHERE shop_id = $1::uuid`,
        owned[0].id,
      );
      return {
        linked: true,
        role: 'OWNER',
        shopId: owned[0].id,
        shopName: owned[0].shop_name,
        shopCode: owned[0].shop_code,
        cashierCount: cntRows[0]?.cnt || 0,
      };
    }

    const member = await this.prisma.$queryRawUnsafe<Array<{ shop_id: string; shop_name: string }>>(
      `SELECT m.shop_id::text, s.shop_name
       FROM ekashir.relay_members m
       JOIN ekashir.relay_shops s ON s.id = m.shop_id
       WHERE m.user_id = $1
       ORDER BY m.created_at DESC LIMIT 1`,
      userId,
    );
    if (member.length > 0) {
      return {
        linked: true,
        role: 'CASHIER',
        shopId: member[0].shop_id,
        shopName: member[0].shop_name,
        shopCode: '',
        cashierCount: 1,
      };
    }

    return { linked: false, role: 'NONE', shopId: '', shopName: '', shopCode: '', cashierCount: 0 };
  }

  async publishPayment(userId: string, body: any) {
    const owned = await this.prisma.$queryRawUnsafe<Array<{ id: string }>>(
      `SELECT id::text FROM ekashir.relay_shops WHERE owner_user_id = $1 LIMIT 1`,
      userId,
    );
    if (owned.length === 0) {
      return { ok: false, reason: 'No shop code created yet' };
    }
    const shopId = owned[0].id;
    const provider = String(body?.provider || 'Digital').trim();
    const amountCents = Math.max(0, Number(body?.amountCents) || 0);
    const counterparty = String(body?.counterparty || 'Customer').trim();
    const reference = String(body?.reference || '').trim();
    const eventTimestampMs = Number(body?.eventTimestampMs) || Date.now();
    const nowMs = Date.now();

    if (amountCents <= 0 || !reference) {
      return { ok: false, reason: 'Invalid amount or reference' };
    }

    // Strictly store ONLY sanitized payment info (never balanceAfterCents or rawSms)
    const rows = await this.prisma.$queryRawUnsafe<Array<{ id: string }>>(
      `INSERT INTO ekashir.relay_events (shop_id, provider, amount_cents, counterparty, reference_id, event_timestamp_ms, retracted, updated_at_ms)
       VALUES ($1::uuid, $2, $3, $4, $5, $6, false, $7)
       ON CONFLICT (shop_id, reference_id) DO NOTHING
       RETURNING id::text`,
      shopId,
      provider,
      amountCents,
      counterparty,
      reference,
      eventTimestampMs,
      nowMs,
    );

    if (rows.length > 0) {
      const payload: RelayEventPayload = {
        id: rows[0].id,
        businessId: shopId,
        provider,
        amountCents,
        counterparty,
        reference,
        eventTimestampMs,
        retracted: false,
        updatedAtMs: nowMs,
      };
      this.emitter.emit(`shop:${shopId}`, payload);
    }

    return { ok: true, shopId, reference };
  }

  async retractPayment(userId: string, reference: string) {
    const owned = await this.prisma.$queryRawUnsafe<Array<{ id: string }>>(
      `SELECT id::text FROM ekashir.relay_shops WHERE owner_user_id = $1 LIMIT 1`,
      userId,
    );
    if (owned.length === 0 || !reference) return { ok: false };

    const shopId = owned[0].id;
    const nowMs = Date.now();
    await this.prisma.$executeRawUnsafe(
      `UPDATE ekashir.relay_events SET retracted = true, updated_at_ms = $3 WHERE shop_id = $1::uuid AND reference_id = $2`,
      shopId,
      reference.trim(),
      nowMs,
    );

    this.emitter.emit(`shop:${shopId}`, {
      id: reference,
      businessId: shopId,
      provider: '',
      amountCents: 0,
      counterparty: '',
      reference: reference.trim(),
      eventTimestampMs: nowMs,
      retracted: true,
      updatedAtMs: nowMs,
    });
    return { ok: true };
  }

  async getPendingEventsForMember(userId: string, sinceMs: number) {
    const member = await this.prisma.$queryRawUnsafe<Array<{ shop_id: string }>>(
      `SELECT shop_id::text FROM ekashir.relay_members WHERE user_id = $1 ORDER BY created_at DESC LIMIT 1`,
      userId,
    );
    if (member.length === 0) {
      return { events: [], serverTimeMs: Date.now() };
    }
    const shopId = member[0].shop_id;
    const rows = await this.prisma.$queryRawUnsafe<Array<any>>(
      `SELECT id::text, provider, amount_cents::bigint AS "amountCents", counterparty, reference_id AS reference,
              event_timestamp_ms::bigint AS "eventTimestampMs", retracted, updated_at_ms::bigint AS "updatedAtMs"
       FROM ekashir.relay_events
       WHERE shop_id = $1::uuid AND updated_at_ms > $2
       ORDER BY updated_at_ms ASC
       LIMIT 50`,
      shopId,
      sinceMs || 0,
    );
    return {
      events: rows.map((r) => ({
        id: r.id,
        provider: r.provider,
        amountCents: Number(r.amountCents),
        counterparty: r.counterparty,
        reference: r.reference,
        eventTimestampMs: Number(r.eventTimestampMs),
        retracted: Boolean(r.retracted),
        updatedAtMs: Number(r.updatedAtMs),
      })),
      serverTimeMs: Date.now(),
    };
  }
}
