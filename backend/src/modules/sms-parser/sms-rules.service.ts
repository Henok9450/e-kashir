import { BadRequestException, Injectable, Logger, OnModuleInit } from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';

export interface SmsRuleDto {
  id?: string;
  provider: string;
  direction: 'CREDIT' | 'DEBIT';
  priority?: number;
  sender_patterns: string[];
  body_must_contain: string[];
  body_must_not_contain?: string[];
  amount_regex: string;
  reference_regex?: string;
  counterparty_regex?: string;
  fee_regex?: string;
  vat_regex?: string;
  balance_regex?: string;
  enabled?: boolean;
}

@Injectable()
export class SmsRulesService implements OnModuleInit {
  private readonly logger = new Logger(SmsRulesService.name);

  constructor(private readonly prisma: PrismaService) {}

  async onModuleInit() {
    try {
      await this.prisma.$executeRawUnsafe(`CREATE SCHEMA IF NOT EXISTS ekashir;`);
      await this.prisma.$executeRawUnsafe(`
        CREATE TABLE IF NOT EXISTS ekashir.global_sms_rules (
          id VARCHAR(120) PRIMARY KEY,
          provider VARCHAR(120) NOT NULL,
          direction VARCHAR(20) NOT NULL DEFAULT 'CREDIT',
          priority INTEGER NOT NULL DEFAULT 90,
          sender_patterns JSONB NOT NULL DEFAULT '[]'::jsonb,
          body_must_contain JSONB NOT NULL DEFAULT '[]'::jsonb,
          body_must_not_contain JSONB NOT NULL DEFAULT '[]'::jsonb,
          amount_regex TEXT NOT NULL DEFAULT '',
          reference_regex TEXT NOT NULL DEFAULT '',
          counterparty_regex TEXT NOT NULL DEFAULT '',
          fee_regex TEXT NOT NULL DEFAULT '',
          vat_regex TEXT NOT NULL DEFAULT '',
          balance_regex TEXT NOT NULL DEFAULT '',
          enabled BOOLEAN NOT NULL DEFAULT true,
          updated_at_ms BIGINT NOT NULL
        );
      `);
    } catch (err: any) {
      this.logger.warn(`global_sms_rules init warning: ${err?.message}`);
    }
  }

  private mapRow(r: any) {
    return {
      id: r.id,
      provider: r.provider,
      direction: r.direction || 'CREDIT',
      priority: Number(r.priority) || 90,
      sender_patterns: Array.isArray(r.sender_patterns) ? r.sender_patterns : [],
      body_must_contain: Array.isArray(r.body_must_contain) ? r.body_must_contain : [],
      body_must_not_contain: Array.isArray(r.body_must_not_contain) ? r.body_must_not_contain : [],
      amount_regex: r.amount_regex || '',
      reference_regex: r.reference_regex || '',
      counterparty_regex: r.counterparty_regex || '',
      fee_regex: r.fee_regex || '',
      vat_regex: r.vat_regex || '',
      balance_regex: r.balance_regex || '',
      is_custom: false,
      enabled: Boolean(r.enabled),
      updated_at_ms: Number(r.updated_at_ms) || 0,
    };
  }

  async getPublicRules(sinceMs = 0) {
    const rows = await this.prisma.$queryRawUnsafe<Array<any>>(
      `SELECT id, provider, direction, priority, sender_patterns, body_must_contain, body_must_not_contain,
              amount_regex, reference_regex, counterparty_regex, fee_regex, vat_regex, balance_regex,
              enabled, updated_at_ms::bigint AS updated_at_ms
       FROM ekashir.global_sms_rules
       WHERE updated_at_ms > $1
       ORDER BY priority DESC, updated_at_ms ASC`,
      sinceMs || 0,
    );
    return {
      rules: rows.map((r) => this.mapRow(r)),
      serverTimeMs: Date.now(),
    };
  }

  async listAllRulesAdmin() {
    const rows = await this.prisma.$queryRawUnsafe<Array<any>>(
      `SELECT id, provider, direction, priority, sender_patterns, body_must_contain, body_must_not_contain,
              amount_regex, reference_regex, counterparty_regex, fee_regex, vat_regex, balance_regex,
              enabled, updated_at_ms::bigint AS updated_at_ms
       FROM ekashir.global_sms_rules
       ORDER BY updated_at_ms DESC`,
    );
    return { rules: rows.map((r) => this.mapRow(r)) };
  }

  async upsertRuleAdmin(dto: SmsRuleDto) {
    const provider = (dto?.provider || '').trim();
    if (!provider) {
      throw new BadRequestException('Financial organization / provider name is required.');
    }
    const direction = dto?.direction === 'DEBIT' ? 'DEBIT' : 'CREDIT';
    const amountRegex = (dto?.amount_regex || '').trim();
    if (!amountRegex) {
      throw new BadRequestException('Amount regex is required.');
    }

    const slug = provider
      .toLowerCase()
      .replace(/[^a-z0-9]+/g, '_')
      .replace(/^_+|_+$/g, '');
    const id = (dto?.id && dto.id.trim())
      ? dto.id.trim()
      : `${slug || 'org'}_${direction.toLowerCase()}_${Date.now().toString().slice(-4)}`;

    const priority = Number(dto?.priority) || 90;
    const senderPatterns = JSON.stringify((dto?.sender_patterns || []).map((s) => String(s).trim()).filter(Boolean));
    const bodyMustContain = JSON.stringify((dto?.body_must_contain || []).map((s) => String(s).trim()).filter(Boolean));
    const bodyMustNotContain = JSON.stringify((dto?.body_must_not_contain || []).map((s) => String(s).trim()).filter(Boolean));
    const enabled = dto?.enabled !== false;
    const nowMs = Date.now();

    const rows = await this.prisma.$queryRawUnsafe<Array<any>>(
      `INSERT INTO ekashir.global_sms_rules (
         id, provider, direction, priority, sender_patterns, body_must_contain, body_must_not_contain,
         amount_regex, reference_regex, counterparty_regex, fee_regex, vat_regex, balance_regex,
         enabled, updated_at_ms
       )
       VALUES ($1, $2, $3, $4, $5::jsonb, $6::jsonb, $7::jsonb, $8, $9, $10, $11, $12, $13, $14, $15)
       ON CONFLICT (id) DO UPDATE SET
         provider = EXCLUDED.provider,
         direction = EXCLUDED.direction,
         priority = EXCLUDED.priority,
         sender_patterns = EXCLUDED.sender_patterns,
         body_must_contain = EXCLUDED.body_must_contain,
         body_must_not_contain = EXCLUDED.body_must_not_contain,
         amount_regex = EXCLUDED.amount_regex,
         reference_regex = EXCLUDED.reference_regex,
         counterparty_regex = EXCLUDED.counterparty_regex,
         fee_regex = EXCLUDED.fee_regex,
         vat_regex = EXCLUDED.vat_regex,
         balance_regex = EXCLUDED.balance_regex,
         enabled = EXCLUDED.enabled,
         updated_at_ms = EXCLUDED.updated_at_ms
       RETURNING id, provider, direction, priority, sender_patterns, body_must_contain, body_must_not_contain,
                 amount_regex, reference_regex, counterparty_regex, fee_regex, vat_regex, balance_regex,
                 enabled, updated_at_ms::bigint AS updated_at_ms`,
      id,
      provider,
      direction,
      priority,
      senderPatterns,
      bodyMustContain,
      bodyMustNotContain,
      amountRegex,
      (dto?.reference_regex || '').trim(),
      (dto?.counterparty_regex || '').trim(),
      (dto?.fee_regex || '').trim(),
      (dto?.vat_regex || '').trim(),
      (dto?.balance_regex || '').trim(),
      enabled,
      nowMs,
    );

    return { ok: true, rule: this.mapRow(rows[0]) };
  }

  async deleteRuleAdmin(id: string) {
    if (!id) throw new BadRequestException('Rule ID is required');
    await this.prisma.$executeRawUnsafe(`DELETE FROM ekashir.global_sms_rules WHERE id = $1`, id);
    return { ok: true, deletedId: id };
  }

  testRuleOnSample(body: { rule: SmsRuleDto; sampleSender?: string; sampleSms: string }) {
    const rule = body?.rule;
    const sampleSender = (body?.sampleSender || '').toLowerCase();
    const sms = body?.sampleSms || '';
    const smsLower = sms.toLowerCase();

    if (!rule || !sms.trim()) {
      throw new BadRequestException('Rule and sampleSms are required.');
    }

    const senderPatterns = (rule.sender_patterns || []).map((s) => s.trim().toLowerCase()).filter(Boolean);
    if (senderPatterns.length > 0 && sampleSender) {
      const senderMatch = senderPatterns.some((p) => sampleSender.includes(p));
      if (!senderMatch) {
        return { matched: false, reason: `Sender "${body.sampleSender}" did not match sender_patterns` };
      }
    }

    for (const kwGroup of (rule.body_must_contain || [])) {
      const alts = String(kwGroup).split('|').map((s) => s.trim().toLowerCase()).filter(Boolean);
      if (alts.length > 0 && !alts.some((alt) => smsLower.includes(alt))) {
        return { matched: false, reason: `SMS body missing required keyword: ${kwGroup}` };
      }
    }

    for (const neg of (rule.body_must_not_contain || [])) {
      const clean = String(neg).trim().toLowerCase();
      if (clean && smsLower.includes(clean)) {
        return { matched: false, reason: `SMS body contains excluded keyword: ${neg}` };
      }
    }

    const extract = (pattern?: string): string => {
      if (!pattern || !pattern.trim()) return '';
      const cleaned = pattern.trim().replace(/^\(\?i\)/i, '');
      try {
        const re = new RegExp(cleaned, 'i');
        const m = sms.match(re);
        return m ? (m[1] || m[0] || '').trim() : '';
      } catch (e: any) {
        throw new BadRequestException(`Invalid regex "${pattern}": ${e?.message}`);
      }
    };

    const amount = extract(rule.amount_regex);
    if (!amount) {
      return { matched: false, reason: 'Amount regex did not match any number in sample SMS' };
    }

    return {
      matched: true,
      provider: rule.provider,
      direction: rule.direction || 'CREDIT',
      amount,
      reference: extract(rule.reference_regex),
      counterparty: extract(rule.counterparty_regex),
      fee: extract(rule.fee_regex),
      vat: extract(rule.vat_regex),
      balance: extract(rule.balance_regex),
    };
  }
}
