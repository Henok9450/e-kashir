-- ==============================================================================
-- RIDELEDGER PRODUCTION SUPABASE POSTGRESQL SCHEMA & ROW LEVEL SECURITY (RLS)
-- Migration: 20261119_initial_rideledger_schema.sql
-- ==============================================================================

-- 1. EXTENSIONS
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- 2. ENUM TYPES
DO $$ BEGIN
    CREATE TYPE user_role AS ENUM ('INDIVIDUAL_DRIVER', 'FLEET_DRIVER', 'FLEET_OWNER', 'ADMIN');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

DO $$ BEGIN
    CREATE TYPE payment_provider AS ENUM ('TELEBIRR', 'CBE_BIRR', 'BOA', 'AWASH', 'CASH');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

DO $$ BEGIN
    CREATE TYPE transaction_status AS ENUM ('CONFIRMED', 'REVERSED', 'PENDING_REVIEW', 'DISPUTED');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

DO $$ BEGIN
    CREATE TYPE trip_status AS ENUM ('IN_PROGRESS', 'COMPLETED', 'RECONCILED', 'CANCELLED');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

DO $$ BEGIN
    CREATE TYPE sync_status_type AS ENUM ('PENDING', 'SYNCED', 'CONFLICT', 'FAILED');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

-- ==============================================================================
-- 3. PROFILES TABLE (Linked directly to Supabase Auth users)
-- ==============================================================================
CREATE TABLE IF NOT EXISTS public.profiles (
    id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    phone_number VARCHAR(20) UNIQUE NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    role user_role DEFAULT 'INDIVIDUAL_DRIVER'::user_role NOT NULL,
    preferred_language VARCHAR(5) DEFAULT 'EN' NOT NULL,
    vehicle_plate VARCHAR(20),
    vehicle_model VARCHAR(50),
    driver_license VARCHAR(50),
    is_active BOOLEAN DEFAULT true NOT NULL,
    created_at TIMESTAMPTZ DEFAULT TIMEZONE('UTC'::text, NOW()) NOT NULL,
    updated_at TIMESTAMPTZ DEFAULT TIMEZONE('UTC'::text, NOW()) NOT NULL
);

-- Index
CREATE INDEX IF NOT EXISTS idx_profiles_phone ON public.profiles(phone_number);

-- ==============================================================================
-- 4. ROUTE PRESETS TABLE
-- ==============================================================================
CREATE TABLE IF NOT EXISTS public.route_presets (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    driver_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE NOT NULL,
    name VARCHAR(150) NOT NULL,
    start_location VARCHAR(150) NOT NULL,
    destination VARCHAR(150) NOT NULL,
    intermediate_stops TEXT,
    default_fare_cents BIGINT CHECK (default_fare_cents >= 0) DEFAULT 15000 NOT NULL, -- Stored in ETB cents
    is_active BOOLEAN DEFAULT true NOT NULL,
    is_favorite BOOLEAN DEFAULT false NOT NULL,
    trips_count INT DEFAULT 0 NOT NULL,
    last_used_at TIMESTAMPTZ,
    client_local_id VARCHAR(100),
    created_at TIMESTAMPTZ DEFAULT TIMEZONE('UTC'::text, NOW()) NOT NULL,
    updated_at TIMESTAMPTZ DEFAULT TIMEZONE('UTC'::text, NOW()) NOT NULL,
    CONSTRAINT uq_driver_route_client_id UNIQUE (driver_id, client_local_id)
);

CREATE INDEX IF NOT EXISTS idx_routes_driver ON public.route_presets(driver_id, is_active);

-- ==============================================================================
-- 5. TRIPS TABLE (Completed & Active Journeys)
-- ==============================================================================
CREATE TABLE IF NOT EXISTS public.trips (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    trip_business_id VARCHAR(50) NOT NULL, -- e.g. TR-20261119-4B55
    driver_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE NOT NULL,
    route_name VARCHAR(150) NOT NULL,
    start_location VARCHAR(150),
    destination VARCHAR(150),
    intermediate_stops TEXT,
    start_time TIMESTAMPTZ NOT NULL,
    end_time TIMESTAMPTZ,
    duration_mins INT DEFAULT 0,
    telebirr_cents BIGINT CHECK (telebirr_cents >= 0) DEFAULT 0 NOT NULL,
    cash_cents BIGINT CHECK (cash_cents >= 0) DEFAULT 0 NOT NULL,
    passenger_count INT DEFAULT 0 NOT NULL,
    status trip_status DEFAULT 'COMPLETED'::trip_status NOT NULL,
    session_id VARCHAR(50),
    client_local_id VARCHAR(100),
    sync_status sync_status_type DEFAULT 'SYNCED'::sync_status_type NOT NULL,
    created_at TIMESTAMPTZ DEFAULT TIMEZONE('UTC'::text, NOW()) NOT NULL,
    updated_at TIMESTAMPTZ DEFAULT TIMEZONE('UTC'::text, NOW()) NOT NULL,
    CONSTRAINT uq_driver_trip_business_id UNIQUE (driver_id, trip_business_id)
);

CREATE INDEX IF NOT EXISTS idx_trips_driver_time ON public.trips(driver_id, start_time DESC);
CREATE INDEX IF NOT EXISTS idx_trips_business_id ON public.trips(trip_business_id);

-- ==============================================================================
-- 6. TRANSACTIONS TABLE (Telebirr & Digital Payments)
-- ==============================================================================
CREATE TABLE IF NOT EXISTS public.transactions (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    driver_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE NOT NULL,
    trip_id UUID REFERENCES public.trips(id) ON DELETE SET NULL,
    trip_business_id VARCHAR(50),
    route_name VARCHAR(150),
    provider payment_provider DEFAULT 'TELEBIRR'::payment_provider NOT NULL,
    provider_transaction_ref VARCHAR(100) NOT NULL, -- e.g. TB992818 (Unique per driver)
    amount_cents BIGINT NOT NULL,                   -- Positive for incoming, negative for adjustment
    currency VARCHAR(10) DEFAULT 'ETB' NOT NULL,
    event_timestamp TIMESTAMPTZ NOT NULL,           -- Provider event timestamp in EAT/UTC
    sms_received_timestamp TIMESTAMPTZ,             -- Device SMS reception time
    time_str VARCHAR(30),
    payer_name VARCHAR(150),
    payer_phone VARCHAR(50),
    raw_sms TEXT,
    status transaction_status DEFAULT 'CONFIRMED'::transaction_status NOT NULL,
    reversal_target_ref VARCHAR(100),               -- Links to target ref if reversed
    is_auto_registered BOOLEAN DEFAULT true NOT NULL,
    client_local_id VARCHAR(100),
    sync_status sync_status_type DEFAULT 'SYNCED'::sync_status_type NOT NULL,
    created_at TIMESTAMPTZ DEFAULT TIMEZONE('UTC'::text, NOW()) NOT NULL,
    updated_at TIMESTAMPTZ DEFAULT TIMEZONE('UTC'::text, NOW()) NOT NULL,
    CONSTRAINT uq_driver_transaction_ref UNIQUE (driver_id, provider_transaction_ref)
);

CREATE INDEX IF NOT EXISTS idx_txns_driver_event ON public.transactions(driver_id, event_timestamp DESC);
CREATE INDEX IF NOT EXISTS idx_txns_ref ON public.transactions(provider_transaction_ref);
CREATE INDEX IF NOT EXISTS idx_txns_trip ON public.transactions(trip_id);

-- ==============================================================================
-- 7. CASH COLLECTIONS TABLE (Physical Cash in Hand Ledger)
-- ==============================================================================
CREATE TABLE IF NOT EXISTS public.cash_collections (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    driver_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE NOT NULL,
    trip_id UUID REFERENCES public.trips(id) ON DELETE CASCADE,
    trip_business_id VARCHAR(50),
    route_name VARCHAR(150),
    amount_cents BIGINT CHECK (amount_cents >= 0) NOT NULL,
    passenger_count INT DEFAULT 0,
    collected_at TIMESTAMPTZ NOT NULL,
    notes TEXT,
    client_local_id VARCHAR(100),
    created_at TIMESTAMPTZ DEFAULT TIMEZONE('UTC'::text, NOW()) NOT NULL,
    CONSTRAINT uq_driver_cash_client_id UNIQUE (driver_id, client_local_id)
);

CREATE INDEX IF NOT EXISTS idx_cash_driver_time ON public.cash_collections(driver_id, collected_at DESC);

-- ==============================================================================
-- 8. SYNC AUDIT LOG TABLE
-- ==============================================================================
CREATE TABLE IF NOT EXISTS public.audit_logs (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    driver_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE NOT NULL,
    action VARCHAR(50) NOT NULL, -- MIGRATION, UPLOAD, REVERSAL, RECONCILIATION
    entity_name VARCHAR(50) NOT NULL,
    entity_id VARCHAR(100) NOT NULL,
    details JSONB,
    created_at TIMESTAMPTZ DEFAULT TIMEZONE('UTC'::text, NOW()) NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_audit_driver ON public.audit_logs(driver_id, created_at DESC);

-- ==============================================================================
-- 9. ROW LEVEL SECURITY (RLS) POLICIES
-- Strict Isolation: Each driver can ONLY access their own records!
-- ==============================================================================

-- Enable RLS on all tables
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.route_presets ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.trips ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.cash_collections ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.audit_logs ENABLE ROW LEVEL SECURITY;

-- Profiles Policies
CREATE POLICY "Drivers can view their own profile"
    ON public.profiles FOR SELECT
    USING (auth.uid() = id);

CREATE POLICY "Drivers can update their own profile"
    ON public.profiles FOR UPDATE
    USING (auth.uid() = id);

CREATE POLICY "Drivers can insert their own profile"
    ON public.profiles FOR INSERT
    WITH CHECK (auth.uid() = id);

-- Route Presets Policies
CREATE POLICY "Drivers can select their own routes"
    ON public.route_presets FOR SELECT
    USING (auth.uid() = driver_id);

CREATE POLICY "Drivers can insert their own routes"
    ON public.route_presets FOR INSERT
    WITH CHECK (auth.uid() = driver_id);

CREATE POLICY "Drivers can update their own routes"
    ON public.route_presets FOR UPDATE
    USING (auth.uid() = driver_id);

CREATE POLICY "Drivers can delete their own routes"
    ON public.route_presets FOR DELETE
    USING (auth.uid() = driver_id);

-- Trips Policies
CREATE POLICY "Drivers can select their own trips"
    ON public.trips FOR SELECT
    USING (auth.uid() = driver_id);

CREATE POLICY "Drivers can insert their own trips"
    ON public.trips FOR INSERT
    WITH CHECK (auth.uid() = driver_id);

CREATE POLICY "Drivers can update their own trips"
    ON public.trips FOR UPDATE
    USING (auth.uid() = driver_id);

-- Transactions Policies
CREATE POLICY "Drivers can select their own transactions"
    ON public.transactions FOR SELECT
    USING (auth.uid() = driver_id);

CREATE POLICY "Drivers can insert their own transactions"
    ON public.transactions FOR INSERT
    WITH CHECK (auth.uid() = driver_id);

CREATE POLICY "Drivers can update their own transactions"
    ON public.transactions FOR UPDATE
    USING (auth.uid() = driver_id);

-- Cash Collections Policies
CREATE POLICY "Drivers can select their own cash collections"
    ON public.cash_collections FOR SELECT
    USING (auth.uid() = driver_id);

CREATE POLICY "Drivers can insert their own cash collections"
    ON public.cash_collections FOR INSERT
    WITH CHECK (auth.uid() = driver_id);

-- Audit Logs Policies
CREATE POLICY "Drivers can view their own audit logs"
    ON public.audit_logs FOR SELECT
    USING (auth.uid() = driver_id);

CREATE POLICY "Drivers can insert their own audit logs"
    ON public.audit_logs FOR INSERT
    WITH CHECK (auth.uid() = driver_id);

-- ==============================================================================
-- 10. DATABASE TRIGGERS FOR UPDATED_AT
-- ==============================================================================
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = TIMEZONE('UTC'::text, NOW());
    RETURN NEW;
END;
$$ language 'plpgsql';

DROP TRIGGER IF EXISTS tr_profiles_updated_at ON public.profiles;
CREATE TRIGGER tr_profiles_updated_at BEFORE UPDATE ON public.profiles FOR EACH ROW EXECUTE PROCEDURE update_updated_at_column();

DROP TRIGGER IF EXISTS tr_routes_updated_at ON public.route_presets;
CREATE TRIGGER tr_routes_updated_at BEFORE UPDATE ON public.route_presets FOR EACH ROW EXECUTE PROCEDURE update_updated_at_column();

DROP TRIGGER IF EXISTS tr_trips_updated_at ON public.trips;
CREATE TRIGGER tr_trips_updated_at BEFORE UPDATE ON public.trips FOR EACH ROW EXECUTE PROCEDURE update_updated_at_column();

DROP TRIGGER IF EXISTS tr_txns_updated_at ON public.transactions;
CREATE TRIGGER tr_txns_updated_at BEFORE UPDATE ON public.transactions FOR EACH ROW EXECUTE PROCEDURE update_updated_at_column();

-- ==============================================================================
-- 11. RPC FUNCTION: GET FINANCIAL SUMMARY (Africa/Addis_Ababa)
-- Allows server-side verified aggregation matching mobile logic exactly.
-- ==============================================================================
CREATE OR REPLACE FUNCTION get_driver_financial_summary(
    p_driver_id UUID,
    p_start_timestamptz TIMESTAMPTZ,
    p_end_timestamptz TIMESTAMPTZ,
    p_route_name TEXT DEFAULT NULL
)
RETURNS TABLE (
    total_telebirr_cents BIGINT,
    total_cash_cents BIGINT,
    total_gross_cents BIGINT,
    total_reversals_cents BIGINT,
    total_net_cents BIGINT,
    telebirr_txn_count INT,
    completed_trips_count INT,
    passenger_count INT
)
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_tb_cents BIGINT := 0;
    v_cash_cents BIGINT := 0;
    v_rev_cents BIGINT := 0;
    v_tb_count INT := 0;
    v_trips_count INT := 0;
    v_pax_count INT := 0;
BEGIN
    -- Query Confirmed Telebirr
    SELECT COALESCE(SUM(amount_cents), 0), COUNT(*)
    INTO v_tb_cents, v_tb_count
    FROM public.transactions
    WHERE driver_id = p_driver_id
      AND status = 'CONFIRMED'
      AND amount_cents > 0
      AND event_timestamp >= p_start_timestamptz
      AND event_timestamp <= p_end_timestamptz
      AND (p_route_name IS NULL OR p_route_name = 'ALL' OR route_name = p_route_name);

    -- Query Reversals
    SELECT COALESCE(SUM(amount_cents), 0)
    INTO v_rev_cents
    FROM public.transactions
    WHERE driver_id = p_driver_id
      AND status = 'REVERSED'
      AND event_timestamp >= p_start_timestamptz
      AND event_timestamp <= p_end_timestamptz
      AND (p_route_name IS NULL OR p_route_name = 'ALL' OR route_name = p_route_name);

    -- Query Completed Trips & Cash
    SELECT COALESCE(SUM(cash_cents), 0), COUNT(*), COALESCE(SUM(trips.passenger_count), 0)
    INTO v_cash_cents, v_trips_count, v_pax_count
    FROM public.trips
    WHERE driver_id = p_driver_id
      AND start_time >= p_start_timestamptz
      AND start_time <= p_end_timestamptz
      AND (p_route_name IS NULL OR p_route_name = 'ALL' OR route_name = p_route_name);

    total_telebirr_cents := v_tb_cents;
    total_cash_cents := v_cash_cents;
    total_gross_cents := v_tb_cents + v_cash_cents;
    total_reversals_cents := v_rev_cents;
    total_net_cents := (v_tb_cents + v_cash_cents) - v_rev_cents;
    telebirr_txn_count := v_tb_count;
    completed_trips_count := v_trips_count;
    passenger_count := v_pax_count;

    RETURN NEXT;
END;
$$;
