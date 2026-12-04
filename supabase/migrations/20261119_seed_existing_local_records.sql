-- ==============================================================================
-- RIDELEDGER EXISTING LOCAL DATA MIGRATION INTO SUPABASE POSTGRESQL
-- Target: Supabase Cloud Database
-- Generated: 2026-11-19T05:58:42.662Z
-- ==============================================================================

-- 1. Ensure Default Driver Profile Exists
INSERT INTO public.profiles (
    id, phone_number, full_name, role, preferred_language, vehicle_plate, vehicle_model, driver_license, is_active
) VALUES (
    '00000000-0000-0000-0000-000000000001', '0911223344', 'Abebe Bikila', 'INDIVIDUAL_DRIVER', 'EN', '03-A44556', 'Toyota HiAce (Code-3 Minibus)', 'ET-DL-882910', true
) ON CONFLICT (id) DO UPDATE SET
    full_name = EXCLUDED.full_name,
    vehicle_plate = EXCLUDED.vehicle_plate,
    vehicle_model = EXCLUDED.vehicle_model;

-- 2. Migrate Historical Trips
INSERT INTO public.trips (
    trip_business_id, driver_id, route_name, start_time, end_time, duration_mins, telebirr_cents, cash_cents, passenger_count, status
) VALUES 
('TR-TODAY-01', '00000000-0000-0000-0000-000000000001', 'Mexico → Ayat', NOW() - INTERVAL '4 hours', NOW() - INTERVAL '3 hours 15 minutes', 45, 120000, 30000, 15, 'COMPLETED'),
('TR-TODAY-02', '00000000-0000-0000-0000-000000000001', 'Ayat → Megenagna', NOW() - INTERVAL '2 hours 30 minutes', NOW() - INTERVAL '1 hour 50 minutes', 40, 100000, 20000, 12, 'COMPLETED'),
('TR-YEST-01', '00000000-0000-0000-0000-000000000001', 'Piassa → Kazanchis', NOW() - INTERVAL '28 hours', NOW() - INTERVAL '27 hours 25 minutes', 35, 95000, 40000, 16, 'COMPLETED'),
('TR-20261116-4B55', '00000000-0000-0000-0000-000000000001', 'BOLE AIRPORT → MEGENAGNA', NOW() - INTERVAL '1 hour', NOW(), 60, 120000, 0, 8, 'RECONCILED')
ON CONFLICT (driver_id, trip_business_id) DO UPDATE SET
    telebirr_cents = EXCLUDED.telebirr_cents,
    cash_cents = EXCLUDED.cash_cents,
    passenger_count = EXCLUDED.passenger_count;

-- 3. Migrate Historical Telebirr Payments
INSERT INTO public.transactions (
    driver_id, trip_business_id, route_name, provider, provider_transaction_ref, amount_cents, currency, event_timestamp, time_str, payer_name, payer_phone, raw_sms, status, is_auto_registered
) VALUES 
('00000000-0000-0000-0000-000000000001', 'TR-TODAY-01', 'Mexico → Ayat', 'TELEBIRR', 'TB881001', 10000, 'ETB', NOW() - INTERVAL '3 hours 55 minutes', '07:05 AM', 'Kassahun D.', '0911000001', 'Telebirr received 100 ETB', 'CONFIRMED', true),
('00000000-0000-0000-0000-000000000001', 'TR-TODAY-01', 'Mexico → Ayat', 'TELEBIRR', 'TB881002', 10000, 'ETB', NOW() - INTERVAL '3 hours 50 minutes', '07:10 AM', 'Sara B.', '0911000002', 'Telebirr received 100 ETB', 'CONFIRMED', true),
('00000000-0000-0000-0000-000000000001', 'TR-YEST-01', 'Piassa → Kazanchis', 'TELEBIRR', 'TB771001', 15000, 'ETB', NOW() - INTERVAL '27 hours 45 minutes', '02:15 PM', 'Tewodros K.', '0912345678', 'Telebirr received 150 ETB', 'CONFIRMED', true),
('00000000-0000-0000-0000-000000000001', 'TR-20261116-4B55', 'BOLE AIRPORT → MEGENAGNA', 'TELEBIRR', 'TB992818', 15000, 'ETB', NOW() - INTERVAL '20 minutes', '10:48 AM', 'Alemayehu Tadesse', '0911554433', 'You have received ETB 150.00 from ALEMAYEHU TADESSE. Txn ID: TB992818.', 'CONFIRMED', true),
('00000000-0000-0000-0000-000000000001', 'TR-20261116-4B55', 'BOLE AIRPORT → MEGENAGNA', 'TELEBIRR', 'TB992817', 15000, 'ETB', NOW() - INTERVAL '22 minutes', '10:46 AM', 'Kidus Tilahun', '0922113344', 'You have received ETB 150.00 from KIDUS TILAHUN. Txn ID: TB992817.', 'CONFIRMED', true),
('00000000-0000-0000-0000-000000000001', 'TR-20261116-4B55', 'BOLE AIRPORT → MEGENAGNA', 'TELEBIRR', 'TB992816', 10000, 'ETB', NOW() - INTERVAL '25 minutes', '10:43 AM', 'Almaz Ayana', '0933445566', 'You have received ETB 100.00 from ALMAZ AYANA. Txn ID: TB992816.', 'CONFIRMED', true),
('00000000-0000-0000-0000-000000000001', 'TR-20261116-4B55', 'BOLE AIRPORT → MEGENAGNA', 'TELEBIRR', 'TB992815', 20000, 'ETB', NOW() - INTERVAL '28 minutes', '10:40 AM', 'Ermias Hagos', '0944556677', 'You have received ETB 200.00 from ERMIAS HAGOS. Txn ID: TB992815.', 'CONFIRMED', true),
('00000000-0000-0000-0000-000000000001', 'TR-20261116-4B55', 'BOLE AIRPORT → MEGENAGNA', 'TELEBIRR', 'TB992814', 15000, 'ETB', NOW() - INTERVAL '31 minutes', '10:37 AM', 'Selamawit Desta', '0955667788', 'You have received ETB 150.00 from SELAMAWIT DESTA. Txn ID: TB992814.', 'CONFIRMED', true),
('00000000-0000-0000-0000-000000000001', 'TR-20261116-4B55', 'BOLE AIRPORT → MEGENAGNA', 'TELEBIRR', 'TB992813', 15000, 'ETB', NOW() - INTERVAL '33 minutes', '10:35 AM', 'Yared Negash', '0966778899', 'You have received ETB 150.00 from YARED NEGASH. Txn ID: TB992813.', 'CONFIRMED', true),
('00000000-0000-0000-0000-000000000001', 'TR-20261116-4B55', 'BOLE AIRPORT → MEGENAGNA', 'TELEBIRR', 'TB992812', 15000, 'ETB', NOW() - INTERVAL '35 minutes', '10:33 AM', 'Marta Bekele', '0977889900', 'You have received ETB 150.00 from MARTA BEKELE. Txn ID: TB992812.', 'CONFIRMED', true),
('00000000-0000-0000-0000-000000000001', 'TR-20261116-4B55', 'BOLE AIRPORT → MEGENAGNA', 'TELEBIRR', 'TB992811', 15000, 'ETB', NOW() - INTERVAL '37 minutes', '10:31 AM', 'Dawit Kebede', '0988990011', 'You have received ETB 150.00 from DAWIT KEBEDE. Txn ID: TB992811.', 'CONFIRMED', true)
ON CONFLICT (driver_id, provider_transaction_ref) DO NOTHING;

-- 4. Migrate Physical Cash Collections
INSERT INTO public.cash_collections (
    driver_id, trip_business_id, route_name, amount_cents, passenger_count, collected_at, notes, client_local_id
) VALUES 
('00000000-0000-0000-0000-000000000001', 'TR-TODAY-01', 'Mexico → Ayat', 30000, 15, NOW() - INTERVAL '3 hours 15 minutes', 'Physical cash collected', 'CASH-TR-TODAY-01'),
('00000000-0000-0000-0000-000000000001', 'TR-TODAY-02', 'Ayat → Megenagna', 20000, 12, NOW() - INTERVAL '1 hour 50 minutes', 'Physical cash collected', 'CASH-TR-TODAY-02'),
('00000000-0000-0000-0000-000000000001', 'TR-YEST-01', 'Piassa → Kazanchis', 40000, 16, NOW() - INTERVAL '27 hours 25 minutes', 'Physical cash collected', 'CASH-TR-YEST-01')
ON CONFLICT (driver_id, client_local_id) DO NOTHING;

-- Verification Query: Check migrated sums
SELECT 
    (SELECT COUNT(*) FROM public.trips WHERE driver_id = '00000000-0000-0000-0000-000000000001') AS migrated_trips_count,
    (SELECT COUNT(*) FROM public.transactions WHERE driver_id = '00000000-0000-0000-0000-000000000001') AS migrated_payments_count,
    (SELECT SUM(amount_cents) FROM public.transactions WHERE driver_id = '00000000-0000-0000-0000-000000000001') AS total_telebirr_cents,
    (SELECT SUM(amount_cents) FROM public.cash_collections WHERE driver_id = '00000000-0000-0000-0000-000000000001') AS total_cash_cents;
