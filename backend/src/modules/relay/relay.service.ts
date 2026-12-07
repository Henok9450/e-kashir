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
          is_active BOOLEAN DEFAULT true NOT NULL,
          created_at TIMESTAMPTZ DEFAULT NOW() NOT NULL,
          CONSTRAINT uq_relay_member UNIQUE (shop_id, user_id)
        );
      `);
      await this.prisma.$executeRawUnsafe(`ALTER TABLE ekashir.relay_members ADD COLUMN IF NOT EXISTS is_active BOOLEAN DEFAULT true NOT NULL;`);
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
          claim_status VARCHAR(20) DEFAULT 'UNCLAIMED' NOT NULL,
          claimed_by_user_id TEXT,
          claimed_by_name VARCHAR(120),
          CONSTRAINT uq_relay_shop_ref UNIQUE (shop_id, reference_id)
        );
      `);
      await this.prisma.$executeRawUnsafe(`ALTER TABLE ekashir.relay_events ADD COLUMN IF NOT EXISTS claim_status VARCHAR(20) DEFAULT 'UNCLAIMED' NOT NULL;`);
      await this.prisma.$executeRawUnsafe(`ALTER TABLE ekashir.relay_events ADD COLUMN IF NOT EXISTS claimed_by_user_id TEXT;`);
      await this.prisma.$executeRawUnsafe(`ALTER TABLE ekashir.relay_events ADD COLUMN IF NOT EXISTS claimed_by_name VARCHAR(120);`);
      await this.prisma.$executeRawUnsafe(`
        CREATE TABLE IF NOT EXISTS ekashir.relay_intents (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          shop_id UUID REFERENCES ekashir.relay_shops(id) ON DELETE CASCADE NOT NULL,
          cashier_user_id TEXT NOT NULL,
          cashier_name VARCHAR(120) NOT NULL,
          amount_cents BIGINT NOT NULL,
          status VARCHAR(20) DEFAULT 'OPEN' NOT NULL,
          created_at_ms BIGINT NOT NULL,
          expires_at_ms BIGINT NOT NULL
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
      `INSERT INTO ekashir.relay_members (shop_id, user_id, phone_number, full_name, role, is_active)
       VALUES ($1::uuid, $2, $3, $4, 'CASHIER', true)
       ON CONFLICT (shop_id, user_id) DO UPDATE SET full_name = EXCLUDED.full_name, phone_number = EXCLUDED.phone_number, is_active = true`,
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

    // Expire stale intents and check for a unique matching OPEN expect-intent
    await this.prisma.$executeRawUnsafe(
      `UPDATE ekashir.relay_intents SET status = 'EXPIRED' WHERE shop_id = $1::uuid AND status = 'OPEN' AND expires_at_ms < $2`,
      shopId,
      nowMs,
    );
    const openIntents = await this.prisma.$queryRawUnsafe<Array<{ id: string; cashier_user_id: string; cashier_name: string }>>(
      `SELECT id::text, cashier_user_id, cashier_name
       FROM ekashir.relay_intents
       WHERE shop_id = $1::uuid AND status = 'OPEN' AND amount_cents = $2
       ORDER BY created_at_ms DESC`,
      shopId,
      amountCents,
    );

    let claimStatus = 'UNCLAIMED';
    let claimedByUserId: string | null = null;
    let claimedByName: string | null = null;
    if (openIntents.length === 1) {
      claimStatus = 'AUTO_MATCHED';
      claimedByUserId = openIntents[0].cashier_user_id;
      claimedByName = openIntents[0].cashier_name;
      await this.prisma.$executeRawUnsafe(
        `UPDATE ekashir.relay_intents SET status = 'MATCHED' WHERE id = $1::uuid`,
        openIntents[0].id,
      );
    }

    // Strictly store ONLY sanitized payment info (never balanceAfterCents or rawSms)
    const rows = await this.prisma.$queryRawUnsafe<Array<{ id: string }>>(
      `INSERT INTO ekashir.relay_events (shop_id, provider, amount_cents, counterparty, reference_id, event_timestamp_ms, retracted, updated_at_ms, claim_status, claimed_by_user_id, claimed_by_name)
       VALUES ($1::uuid, $2, $3, $4, $5, $6, false, $7, $8, $9, $10)
       ON CONFLICT (shop_id, reference_id) DO NOTHING
       RETURNING id::text`,
      shopId,
      provider,
      amountCents,
      counterparty,
      reference,
      eventTimestampMs,
      nowMs,
      claimStatus,
      claimedByUserId,
      claimedByName,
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

  async listCashiers(ownerUserId: string) {
    const owned = await this.prisma.$queryRawUnsafe<Array<{ id: string }>>(
      `SELECT id::text FROM ekashir.relay_shops WHERE owner_user_id = $1 LIMIT 1`,
      ownerUserId,
    );
    if (owned.length === 0) {
      return { cashiers: [] };
    }
    const rows = await this.prisma.$queryRawUnsafe<Array<any>>(
      `SELECT id::text, user_id AS "userId", full_name AS "fullName", phone_number AS "phoneNumber",
              is_active AS "isActive", EXTRACT(EPOCH FROM created_at)::bigint * 1000 AS "createdAtMs"
       FROM ekashir.relay_members
       WHERE shop_id = $1::uuid
       ORDER BY created_at ASC`,
      owned[0].id,
    );
    return {
      cashiers: rows.map((r) => ({
        id: r.id,
        userId: r.userId,
        fullName: r.fullName || 'Cashier',
        phoneNumber: r.phoneNumber || '',
        isActive: Boolean(r.isActive),
        createdAtMs: Number(r.createdAtMs) || 0,
      })),
    };
  }

  async updateCashier(ownerUserId: string, memberId: string, fullName?: string, isActive?: boolean) {
    if (!memberId) throw new BadRequestException('Missing memberId');
    const owned = await this.prisma.$queryRawUnsafe<Array<{ id: string }>>(
      `SELECT id::text FROM ekashir.relay_shops WHERE owner_user_id = $1 LIMIT 1`,
      ownerUserId,
    );
    if (owned.length === 0) throw new BadRequestException('Shop not found');
    const shopId = owned[0].id;

    if (typeof fullName === 'string' && fullName.trim().length > 0) {
      await this.prisma.$executeRawUnsafe(
        `UPDATE ekashir.relay_members SET full_name = $1 WHERE id = $2::uuid AND shop_id = $3::uuid`,
        fullName.trim().slice(0, 120),
        memberId,
        shopId,
      );
    }
    if (typeof isActive === 'boolean') {
      await this.prisma.$executeRawUnsafe(
        `UPDATE ekashir.relay_members SET is_active = $1 WHERE id = $2::uuid AND shop_id = $3::uuid`,
        isActive,
        memberId,
        shopId,
      );
      if (!isActive) {
        await this.prisma.$executeRawUnsafe(
          `UPDATE ekashir.relay_intents SET status = 'EXPIRED'
           WHERE shop_id = $1::uuid AND status = 'OPEN'
             AND cashier_user_id = (SELECT user_id FROM ekashir.relay_members WHERE id = $2::uuid LIMIT 1)`,
          shopId,
          memberId,
        );
      }
    }
    return this.listCashiers(ownerUserId);
  }

  async removeCashier(ownerUserId: string, memberId: string) {
    if (!memberId) throw new BadRequestException('Missing memberId');
    const owned = await this.prisma.$queryRawUnsafe<Array<{ id: string }>>(
      `SELECT id::text FROM ekashir.relay_shops WHERE owner_user_id = $1 LIMIT 1`,
      ownerUserId,
    );
    if (owned.length === 0) throw new BadRequestException('Shop not found');
    const shopId = owned[0].id;

    const deleted = await this.prisma.$queryRawUnsafe<Array<{ user_id: string }>>(
      `DELETE FROM ekashir.relay_members WHERE id = $1::uuid AND shop_id = $2::uuid RETURNING user_id`,
      memberId,
      shopId,
    );
    if (deleted.length > 0) {
      await this.prisma.$executeRawUnsafe(
        `UPDATE ekashir.relay_intents SET status = 'EXPIRED' WHERE shop_id = $1::uuid AND cashier_user_id = $2 AND status = 'OPEN'`,
        shopId,
        deleted[0].user_id,
      );
    }
    return this.listCashiers(ownerUserId);
  }

  async createExpectIntent(userId: string, fullName: string, amountCents: number) {
    if (!amountCents || amountCents <= 0) {
      throw new BadRequestException('Amount must be greater than zero.');
    }
    const member = await this.prisma.$queryRawUnsafe<Array<{ shop_id: string; full_name: string; is_active: boolean }>>(
      `SELECT shop_id::text, full_name, is_active FROM ekashir.relay_members WHERE user_id = $1 ORDER BY created_at DESC LIMIT 1`,
      userId,
    );
    if (member.length === 0) {
      throw new BadRequestException('Join a shop first using the 6-digit Shop Code.');
    }
    if (!member[0].is_active) {
      throw new BadRequestException('Your cashier access is paused by the shop owner.');
    }
    const shopId = member[0].shop_id;
    const cashierName = member[0].full_name || fullName || 'Cashier';
    const nowMs = Date.now();
    const expiresAtMs = nowMs + 5 * 60 * 1000;

    // Expire previous OPEN intents from this same cashier so only the active sale is open
    await this.prisma.$executeRawUnsafe(
      `UPDATE ekashir.relay_intents SET status = 'EXPIRED' WHERE shop_id = $1::uuid AND cashier_user_id = $2 AND status = 'OPEN'`,
      shopId,
      userId,
    );
    const inserted = await this.prisma.$queryRawUnsafe<Array<{ id: string }>>(
      `INSERT INTO ekashir.relay_intents (shop_id, cashier_user_id, cashier_name, amount_cents, status, created_at_ms, expires_at_ms)
       VALUES ($1::uuid, $2, $3, $4, 'OPEN', $5, $6)
       RETURNING id::text`,
      shopId,
      userId,
      cashierName,
      Math.round(amountCents),
      nowMs,
      expiresAtMs,
    );
    return { ok: true, intentId: inserted[0].id, amountCents: Math.round(amountCents), expiresAtMs };
  }

  async claimRelayEvent(userId: string, fullName: string, eventId: string) {
    if (!eventId) {
      throw new BadRequestException('Missing eventId');
    }
    const member = await this.prisma.$queryRawUnsafe<Array<{ shop_id: string; full_name: string; is_active: boolean }>>(
      `SELECT shop_id::text, full_name, is_active FROM ekashir.relay_members WHERE user_id = $1 ORDER BY created_at DESC LIMIT 1`,
      userId,
    );
    if (member.length === 0) {
      throw new BadRequestException('Not paired with a shop.');
    }
    if (!member[0].is_active) {
      throw new BadRequestException('Your cashier access is paused by the shop owner.');
    }
    const shopId = member[0].shop_id;
    const cashierName = member[0].full_name || fullName || 'Cashier';
    const nowMs = Date.now();

    const updated = await this.prisma.$queryRawUnsafe<Array<any>>(
      `UPDATE ekashir.relay_events
       SET claim_status = 'CLAIMED', claimed_by_user_id = $1, claimed_by_name = $2, updated_at_ms = $3
       WHERE id = $4::uuid AND shop_id = $5::uuid AND claim_status = 'UNCLAIMED' AND retracted = false
       RETURNING id::text, provider, amount_cents::bigint AS "amountCents", counterparty, reference_id AS reference,
                 event_timestamp_ms::bigint AS "eventTimestampMs", claim_status AS "claimStatus",
                 claimed_by_user_id AS "claimedByUserId", claimed_by_name AS "claimedByName", updated_at_ms::bigint AS "updatedAtMs"`,
      userId,
      cashierName,
      nowMs,
      eventId,
      shopId,
    );

    if (updated.length === 0) {
      const existing = await this.prisma.$queryRawUnsafe<Array<{ claim_status: string; claimed_by_name: string }>>(
        `SELECT claim_status, claimed_by_name FROM ekashir.relay_events WHERE id = $1::uuid LIMIT 1`,
        eventId,
      );
      const who = existing[0]?.claimed_by_name || 'another cashier';
      return { claimed: false, message: `Already claimed by ${who}` };
    }

    const r = updated[0];
    return {
      claimed: true,
      event: {
        id: r.id,
        provider: r.provider,
        amountCents: Number(r.amountCents),
        counterparty: r.counterparty,
        reference: r.reference,
        eventTimestampMs: Number(r.eventTimestampMs),
        claimStatus: r.claimStatus,
        claimedByUserId: r.claimedByUserId,
        claimedByName: r.claimedByName,
        updatedAtMs: Number(r.updatedAtMs),
      },
    };
  }

  async getPendingEventsForMember(userId: string, sinceMs: number) {
    const member = await this.prisma.$queryRawUnsafe<Array<{ shop_id: string; is_active: boolean }>>(
      `SELECT shop_id::text, is_active FROM ekashir.relay_members WHERE user_id = $1 ORDER BY created_at DESC LIMIT 1`,
      userId,
    );
    if (member.length === 0) {
      return { events: [], unclaimed: [], removed: true, serverTimeMs: Date.now() };
    }
    if (!member[0].is_active) {
      return { events: [], unclaimed: [], paused: true, serverTimeMs: Date.now() };
    }
    const shopId = member[0].shop_id;
    const rows = await this.prisma.$queryRawUnsafe<Array<any>>(
      `SELECT id::text, provider, amount_cents::bigint AS "amountCents", counterparty, reference_id AS reference,
              event_timestamp_ms::bigint AS "eventTimestampMs", retracted, updated_at_ms::bigint AS "updatedAtMs",
              claim_status AS "claimStatus", claimed_by_user_id AS "claimedByUserId", claimed_by_name AS "claimedByName"
       FROM ekashir.relay_events
       WHERE shop_id = $1::uuid AND updated_at_ms > $2
       ORDER BY updated_at_ms ASC
       LIMIT 50`,
      shopId,
      sinceMs || 0,
    );

    const visibleEvents = rows.filter((r) => {
      if (r.claimStatus === 'AUTO_MATCHED' && !r.retracted) {
        return r.claimedByUserId === userId;
      }
      return true;
    });

    const twoHoursAgo = Date.now() - 2 * 60 * 60 * 1000;
    const unclaimedRows = await this.prisma.$queryRawUnsafe<Array<any>>(
      `SELECT id::text, provider, amount_cents::bigint AS "amountCents", counterparty, reference_id AS reference,
              event_timestamp_ms::bigint AS "eventTimestampMs", updated_at_ms::bigint AS "updatedAtMs"
       FROM ekashir.relay_events
       WHERE shop_id = $1::uuid AND retracted = false AND claim_status = 'UNCLAIMED' AND event_timestamp_ms > $2
       ORDER BY event_timestamp_ms DESC
       LIMIT 20`,
      shopId,
      twoHoursAgo,
    );

    return {
      events: visibleEvents.map((r) => ({
        id: r.id,
        provider: r.provider,
        amountCents: Number(r.amountCents),
        counterparty: r.counterparty,
        reference: r.reference,
        eventTimestampMs: Number(r.eventTimestampMs),
        retracted: Boolean(r.retracted),
        updatedAtMs: Number(r.updatedAtMs),
        claimStatus: r.claimStatus || 'UNCLAIMED',
        isMine: r.claimedByUserId === userId,
        claimedByName: r.claimedByName || '',
      })),
      unclaimed: unclaimedRows.map((u) => ({
        id: u.id,
        provider: u.provider,
        amountCents: Number(u.amountCents),
        counterparty: u.counterparty,
        reference: u.reference,
        eventTimestampMs: Number(u.eventTimestampMs),
      })),
      serverTimeMs: Date.now(),
    };
  }
}
