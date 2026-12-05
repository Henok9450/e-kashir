-- ==============================================================================
-- e-ካሸር (e-Cashier) ISOLATED MERCHANT SUPABASE SCHEMA & ROW LEVEL SECURITY (RLS)
-- Migration: 20261204_ekashir_merchant_schema.sql
--
-- Uses dedicated `ekashir` schema so merchant data is strictly isolated from
-- any legacy `public` RideLedger / e-ረዳት tables.
-- ==============================================================================

CREATE SCHEMA IF NOT EXISTS ekashir;

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- 1. BUSINESSES (Multi-tenant SME shops, salons, cafes, pharmacies, services)
CREATE TABLE IF NOT EXISTS ekashir.businesses (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    owner_user_id UUID REFERENCES auth.users(id) ON DELETE CASCADE NOT NULL,
    name VARCHAR(150) NOT NULL,
    category VARCHAR(80) DEFAULT 'Retail / Mini-Market' NOT NULL,
    phone_number VARCHAR(20) NOT NULL,
    preferred_language VARCHAR(5) DEFAULT 'AM' NOT NULL,
    is_active BOOLEAN DEFAULT true NOT NULL,
    created_at TIMESTAMPTZ DEFAULT TIMEZONE('UTC'::text, NOW()) NOT NULL,
    updated_at TIMESTAMPTZ DEFAULT TIMEZONE('UTC'::text, NOW()) NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ekashir_businesses_owner ON ekashir.businesses(owner_user_id);

-- 2. BUSINESS MEMBERS (Owner & Cashier roles per business)
CREATE TABLE IF NOT EXISTS ekashir.business_members (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    business_id UUID REFERENCES ekashir.businesses(id) ON DELETE CASCADE NOT NULL,
    user_id UUID REFERENCES auth.users(id) ON DELETE CASCADE,
    phone_number VARCHAR(20) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    role VARCHAR(20) CHECK (role IN ('OWNER', 'CASHIER')) DEFAULT 'CASHIER' NOT NULL,
    is_active BOOLEAN DEFAULT true NOT NULL,
    created_at TIMESTAMPTZ DEFAULT TIMEZONE('UTC'::text, NOW()) NOT NULL,
    CONSTRAINT uq_ekashir_business_member_phone UNIQUE (business_id, phone_number)
);

CREATE INDEX IF NOT EXISTS idx_ekashir_members_user ON ekashir.business_members(user_id);

-- 3. CASHIER SHIFTS (Optional Open/Close on top of Always-On Daily Register)
CREATE TABLE IF NOT EXISTS ekashir.shifts (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    business_id UUID REFERENCES ekashir.businesses(id) ON DELETE CASCADE NOT NULL,
    member_id UUID REFERENCES ekashir.business_members(id) ON DELETE SET NULL,
    client_shift_id VARCHAR(100) NOT NULL,
    cashier_name VARCHAR(120),
    opened_at TIMESTAMPTZ NOT NULL,
    closed_at TIMESTAMPTZ,
    opening_cash_cents BIGINT DEFAULT 0 NOT NULL,
    closing_cash_cents BIGINT DEFAULT 0 NOT NULL,
    status VARCHAR(20) CHECK (status IN ('OPEN', 'CLOSED')) DEFAULT 'OPEN' NOT NULL,
    notes TEXT,
    created_at TIMESTAMPTZ DEFAULT TIMEZONE('UTC'::text, NOW()) NOT NULL,
    CONSTRAINT uq_ekashir_shift_client UNIQUE (business_id, client_shift_id)
);

-- 4. MERCHANT TRANSACTIONS (Provider-agnostic, CREDIT/DEBIT, strict deduplication)
CREATE TABLE IF NOT EXISTS ekashir.merchant_transactions (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    business_id UUID REFERENCES ekashir.businesses(id) ON DELETE CASCADE NOT NULL,
    member_id UUID REFERENCES ekashir.business_members(id) ON DELETE SET NULL,
    shift_id UUID REFERENCES ekashir.shifts(id) ON DELETE SET NULL,
    provider TEXT NOT NULL, -- Free-form provider name (never hardcoded enum)
    direction VARCHAR(10) CHECK (direction IN ('CREDIT', 'DEBIT')) NOT NULL,
    amount_cents BIGINT CHECK (amount_cents >= 0) NOT NULL,
    fee_cents BIGINT DEFAULT 0 NOT NULL,
    vat_cents BIGINT DEFAULT 0 NOT NULL,
    balance_after_cents BIGINT,
    reference_id VARCHAR(120) NOT NULL,
    counterparty VARCHAR(150),
    category VARCHAR(80) DEFAULT 'Sales' NOT NULL,
    event_timestamp TIMESTAMPTZ NOT NULL,
    raw_sms TEXT,
    status VARCHAR(25) DEFAULT 'CONFIRMED' NOT NULL,
    is_auto_registered BOOLEAN DEFAULT true NOT NULL,
    client_local_id VARCHAR(100),
    created_at TIMESTAMPTZ DEFAULT TIMEZONE('UTC'::text, NOW()) NOT NULL,
    CONSTRAINT uq_ekashir_biz_ref UNIQUE (business_id, reference_id)
);

CREATE INDEX IF NOT EXISTS idx_ekashir_txns_biz_time ON ekashir.merchant_transactions(business_id, event_timestamp DESC);
CREATE INDEX IF NOT EXISTS idx_ekashir_txns_provider ON ekashir.merchant_transactions(business_id, provider);

-- 5. DYNAMIC SMS PARSING RULES REGISTRY (Global + Business-Custom)
CREATE TABLE IF NOT EXISTS ekashir.sms_rules (
    id VARCHAR(100) PRIMARY KEY,
    business_id UUID REFERENCES ekashir.businesses(id) ON DELETE CASCADE,
    provider TEXT NOT NULL,
    direction VARCHAR(10) CHECK (direction IN ('CREDIT', 'DEBIT')) NOT NULL,
    priority INT DEFAULT 50 NOT NULL,
    rule_json JSONB NOT NULL,
    is_custom BOOLEAN DEFAULT false NOT NULL,
    enabled BOOLEAN DEFAULT true NOT NULL,
    updated_at TIMESTAMPTZ DEFAULT TIMEZONE('UTC'::text, NOW()) NOT NULL
);

-- ==============================================================================
-- 6. ROW LEVEL SECURITY (RLS)
-- ==============================================================================
ALTER TABLE ekashir.businesses ENABLE ROW LEVEL SECURITY;
ALTER TABLE ekashir.business_members ENABLE ROW LEVEL SECURITY;
ALTER TABLE ekashir.shifts ENABLE ROW LEVEL SECURITY;
ALTER TABLE ekashir.merchant_transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE ekashir.sms_rules ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Members can view their business"
    ON ekashir.businesses FOR SELECT
    USING (
        owner_user_id = auth.uid()
        OR EXISTS (
            SELECT 1 FROM ekashir.business_members m
            WHERE m.business_id = id AND m.user_id = auth.uid() AND m.is_active = true
        )
    );

CREATE POLICY "Owners manage their business"
    ON ekashir.businesses FOR ALL
    USING (owner_user_id = auth.uid());

CREATE POLICY "Members can view and insert business transactions"
    ON ekashir.merchant_transactions FOR SELECT
    USING (
        EXISTS (
            SELECT 1 FROM ekashir.businesses b
            WHERE b.id = business_id AND (
                b.owner_user_id = auth.uid()
                OR EXISTS (
                    SELECT 1 FROM ekashir.business_members m
                    WHERE m.business_id = b.id AND m.user_id = auth.uid() AND m.is_active = true
                )
            )
        )
    );

CREATE POLICY "Members can insert business transactions"
    ON ekashir.merchant_transactions FOR INSERT
    WITH CHECK (
        EXISTS (
            SELECT 1 FROM ekashir.businesses b
            WHERE b.id = business_id AND (
                b.owner_user_id = auth.uid()
                OR EXISTS (
                    SELECT 1 FROM ekashir.business_members m
                    WHERE m.business_id = b.id AND m.user_id = auth.uid() AND m.is_active = true
                )
            )
        )
    );

CREATE POLICY "Anyone authenticated can read global sms_rules"
    ON ekashir.sms_rules FOR SELECT
    USING (business_id IS NULL OR EXISTS (
        SELECT 1 FROM ekashir.businesses b WHERE b.id = business_id AND b.owner_user_id = auth.uid()
    ));
