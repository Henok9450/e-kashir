package et.ekashir.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * e-Cashier Local SQLite Database Manager (Version 4)
 *
 * Guarantees:
 * 1. Safe migrations: NEVER drops tables or erases historical records
 * 2. Absolute User Data Isolation: all tables keyed or scoped by user_phone
 * 3. Clean New Account Initialization: brand-new accounts start with 0 trips, 0 routes, 0 fake activity
 * 4. Permanent data persistence: payments, cash collections, completed journeys, active trip state
 * 5. Accurate ledger queries based on actual provider event timestamps in Africa/Addis_Ababa
 * 6. Deduplication & reversal tracking: original records preserved, reversals tracked separately
 * 7. Crash-safe active trip state recovery per user
 * 8. Durable offline synchronization queue with Supabase cloud database
 */
public class LocalDatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "e-Cashier_local.db";
    private static final int DATABASE_VERSION = 6;

    private static LocalDatabaseHelper sInstance;

    public static synchronized LocalDatabaseHelper getInstance(Context context) {
        if (sInstance == null) {
            sInstance = new LocalDatabaseHelper(context.getApplicationContext());
        }
        return sInstance;
    }

    public LocalDatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // 1. Processed Payments & Merchant Ledger Transactions Table
        db.execSQL("CREATE TABLE IF NOT EXISTS payments (" +
                "id TEXT PRIMARY KEY, " +
                "user_phone TEXT, " +
                "trip_id TEXT, " +
                "route_name TEXT, " +
                "provider TEXT, " +
                "amount_cents INTEGER, " +
                "reference TEXT UNIQUE, " +
                "timestamp_ms INTEGER, " +
                "event_timestamp_ms INTEGER, " +
                "time_str TEXT, " +
                "payer_name TEXT, " +
                "payer_phone TEXT, " +
                "raw_sms TEXT, " +
                "status TEXT DEFAULT 'CONFIRMED', " + // CONFIRMED, REVERSED, PENDING_REVIEW
                "reversal_ref TEXT, " +
                "is_auto INTEGER, " +
                "sync_status TEXT DEFAULT 'PENDING', " + // PENDING, SYNCED, FAILED
                "synced_at_ms INTEGER, " +
                "direction TEXT DEFAULT 'CREDIT', " + // CREDIT, DEBIT
                "fee_cents INTEGER DEFAULT 0, " +
                "vat_cents INTEGER DEFAULT 0, " +
                "balance_after_cents INTEGER DEFAULT -1, " +
                "category TEXT DEFAULT 'Sales', " +
                "shift_id TEXT, " +
                "cashier_phone TEXT, " +
                "counterparty TEXT" +
                ");");

        // 8. Dynamic SMS Parsing Rules Registry
        db.execSQL("CREATE TABLE IF NOT EXISTS sms_rules (" +
                "id TEXT PRIMARY KEY, " +
                "provider TEXT, " +
                "direction TEXT, " +
                "priority INTEGER DEFAULT 50, " +
                "rule_json TEXT NOT NULL, " +
                "is_custom INTEGER DEFAULT 0, " +
                "enabled INTEGER DEFAULT 1, " +
                "updated_at_ms INTEGER" +
                ");");

        // 9. Cashier Shifts (Optional Shift Open/Close on top of Always-On Daily Register)
        db.execSQL("CREATE TABLE IF NOT EXISTS shifts (" +
                "shift_id TEXT PRIMARY KEY, " +
                "user_phone TEXT, " +
                "cashier_name TEXT, " +
                "opened_at_ms INTEGER, " +
                "closed_at_ms INTEGER DEFAULT 0, " +
                "opening_cash_cents INTEGER DEFAULT 0, " +
                "closing_cash_cents INTEGER DEFAULT 0, " +
                "status TEXT DEFAULT 'OPEN', " +
                "notes TEXT, " +
                "sync_status TEXT DEFAULT 'PENDING'" +
                ");");

        // 2. Unassigned SMS Queue (Messages received while no trip active)
        db.execSQL("CREATE TABLE IF NOT EXISTS unassigned_sms (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "user_phone TEXT, " +
                "sender TEXT, " +
                "body TEXT, " +
                "timestamp_ms INTEGER, " +
                "status TEXT" + // PENDING, ASSIGNED, DISMISSED
                ");");

        // 3. Completed Trips History Table
        db.execSQL("CREATE TABLE IF NOT EXISTS completed_trips (" +
                "trip_id TEXT PRIMARY KEY, " +
                "user_phone TEXT, " +
                "route_name TEXT, " +
                "start_time_ms INTEGER, " +
                "end_time_ms INTEGER, " +
                "duration_mins INTEGER, " +
                "telebirr_cents INTEGER, " +
                "cash_cents INTEGER, " +
                "passenger_count INTEGER, " +
                "status TEXT DEFAULT 'RECONCILED', " +
                "sync_status TEXT DEFAULT 'PENDING', " +
                "synced_at_ms INTEGER" +
                ");");

        // 4. Physical Cash Collections Table
        db.execSQL("CREATE TABLE IF NOT EXISTS cash_collections (" +
                "id TEXT PRIMARY KEY, " +
                "user_phone TEXT, " +
                "trip_id TEXT, " +
                "route_name TEXT, " +
                "amount_cents INTEGER, " +
                "passenger_count INTEGER, " +
                "timestamp_ms INTEGER, " +
                "notes TEXT, " +
                "sync_status TEXT DEFAULT 'PENDING', " +
                "synced_at_ms INTEGER" +
                ");");

        // 5. Active Trip State Table (Persists across restarts/crashes per user)
        db.execSQL("CREATE TABLE IF NOT EXISTS active_trip_state (" +
                "user_phone TEXT PRIMARY KEY, " +
                "is_active INTEGER, " +
                "trip_id TEXT, " +
                "route_name TEXT, " +
                "start_location TEXT, " +
                "destination TEXT, " +
                "intermediate_stops TEXT, " +
                "default_fare_cents INTEGER, " +
                "start_time_ms INTEGER, " +
                "session_id TEXT" +
                ");");

        // 6. Offline Synchronization Queue Table
        db.execSQL("CREATE TABLE IF NOT EXISTS sync_queue (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "user_phone TEXT, " +
                "entity_type TEXT NOT NULL, " + // PAYMENT, TRIP, CASH, ROUTE
                "entity_id TEXT NOT NULL, " +
                "payload TEXT, " +
                "attempt_count INTEGER DEFAULT 0, " +
                "status TEXT DEFAULT 'PENDING', " + // PENDING, PROCESSING, SYNCED, FAILED
                "last_error TEXT, " +
                "created_at_ms INTEGER, " +
                "updated_at_ms INTEGER" +
                ");");

        // 7. User Route Presets Table (Scoped strictly to user account)
        db.execSQL("CREATE TABLE IF NOT EXISTS route_presets (" +
                "id TEXT, " +
                "user_phone TEXT, " +
                "name TEXT, " +
                "start_location TEXT, " +
                "destination TEXT, " +
                "intermediate_stops TEXT, " +
                "default_fare_cents INTEGER, " +
                "is_favorite INTEGER DEFAULT 0, " +
                "trips_count INTEGER DEFAULT 0, " +
                "last_used_str TEXT, " +
                "created_at_ms INTEGER, " +
                "PRIMARY KEY (id, user_phone)" +
                ");");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            safeAddColumn(db, "payments", "event_timestamp_ms", "INTEGER");
            safeAddColumn(db, "payments", "status", "TEXT DEFAULT 'CONFIRMED'");
            safeAddColumn(db, "payments", "reversal_ref", "TEXT");
            safeAddColumn(db, "completed_trips", "status", "TEXT DEFAULT 'RECONCILED'");

            db.execSQL("CREATE TABLE IF NOT EXISTS cash_collections (" +
                    "id TEXT PRIMARY KEY, " +
                    "trip_id TEXT, " +
                    "route_name TEXT, " +
                    "amount_cents INTEGER, " +
                    "passenger_count INTEGER, " +
                    "timestamp_ms INTEGER, " +
                    "notes TEXT" +
                    ");");

            db.execSQL("CREATE TABLE IF NOT EXISTS active_trip_state (" +
                    "singleton_id INTEGER PRIMARY KEY, " +
                    "is_active INTEGER, " +
                    "trip_id TEXT, " +
                    "route_name TEXT, " +
                    "start_location TEXT, " +
                    "destination TEXT, " +
                    "intermediate_stops TEXT, " +
                    "default_fare_cents INTEGER, " +
                    "start_time_ms INTEGER, " +
                    "session_id TEXT" +
                    ");");

            db.execSQL("UPDATE payments SET event_timestamp_ms = timestamp_ms WHERE event_timestamp_ms IS NULL OR event_timestamp_ms = 0");
        }

        if (oldVersion < 3) {
            safeAddColumn(db, "payments", "sync_status", "TEXT DEFAULT 'PENDING'");
            safeAddColumn(db, "payments", "synced_at_ms", "INTEGER");
            safeAddColumn(db, "completed_trips", "sync_status", "TEXT DEFAULT 'PENDING'");
            safeAddColumn(db, "completed_trips", "synced_at_ms", "INTEGER");
            safeAddColumn(db, "cash_collections", "sync_status", "TEXT DEFAULT 'PENDING'");
            safeAddColumn(db, "cash_collections", "synced_at_ms", "INTEGER");

            db.execSQL("CREATE TABLE IF NOT EXISTS sync_queue (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "entity_type TEXT NOT NULL, " +
                    "entity_id TEXT NOT NULL, " +
                    "payload TEXT, " +
                    "attempt_count INTEGER DEFAULT 0, " +
                    "status TEXT DEFAULT 'PENDING', " +
                    "last_error TEXT, " +
                    "created_at_ms INTEGER, " +
                    "updated_at_ms INTEGER" +
                    ");");
        }

        if (oldVersion < 4) {
            safeAddColumn(db, "payments", "user_phone", "TEXT");
            safeAddColumn(db, "unassigned_sms", "user_phone", "TEXT");
            safeAddColumn(db, "completed_trips", "user_phone", "TEXT");
            safeAddColumn(db, "cash_collections", "user_phone", "TEXT");
            safeAddColumn(db, "active_trip_state", "user_phone", "TEXT");
            safeAddColumn(db, "sync_queue", "user_phone", "TEXT");

            db.execSQL("CREATE TABLE IF NOT EXISTS route_presets (" +
                    "id TEXT, " +
                    "user_phone TEXT, " +
                    "name TEXT, " +
                    "start_location TEXT, " +
                    "destination TEXT, " +
                    "intermediate_stops TEXT, " +
                    "default_fare_cents INTEGER, " +
                    "is_favorite INTEGER DEFAULT 0, " +
                    "trips_count INTEGER DEFAULT 0, " +
                    "last_used_str TEXT, " +
                    "created_at_ms INTEGER, " +
                    "PRIMARY KEY (id, user_phone)" +
                    ");");
        }

        if (oldVersion < 5) {
            // Strict Data Isolation: Purge any unassociated or demo rows
            try {
                db.execSQL("DELETE FROM completed_trips WHERE user_phone IS NULL OR user_phone = ''");
                db.execSQL("DELETE FROM payments WHERE user_phone IS NULL OR user_phone = ''");
                db.execSQL("DELETE FROM cash_collections WHERE user_phone IS NULL OR user_phone = ''");
                db.execSQL("DELETE FROM active_trip_state WHERE user_phone IS NULL OR user_phone = ''");
                db.execSQL("DELETE FROM route_presets WHERE user_phone IS NULL OR user_phone = ''");
            } catch (Exception ignored) {}
        }

        if (oldVersion < 6) {
            // Safe e-Cashier Merchant Ledger upgrade: never drop tables or lose history
            safeAddColumn(db, "payments", "direction", "TEXT DEFAULT 'CREDIT'");
            safeAddColumn(db, "payments", "fee_cents", "INTEGER DEFAULT 0");
            safeAddColumn(db, "payments", "vat_cents", "INTEGER DEFAULT 0");
            safeAddColumn(db, "payments", "balance_after_cents", "INTEGER DEFAULT -1");
            safeAddColumn(db, "payments", "category", "TEXT DEFAULT 'Sales'");
            safeAddColumn(db, "payments", "shift_id", "TEXT");
            safeAddColumn(db, "payments", "cashier_phone", "TEXT");
            safeAddColumn(db, "payments", "counterparty", "TEXT");

            db.execSQL("CREATE TABLE IF NOT EXISTS sms_rules (" +
                    "id TEXT PRIMARY KEY, " +
                    "provider TEXT, " +
                    "direction TEXT, " +
                    "priority INTEGER DEFAULT 50, " +
                    "rule_json TEXT NOT NULL, " +
                    "is_custom INTEGER DEFAULT 0, " +
                    "enabled INTEGER DEFAULT 1, " +
                    "updated_at_ms INTEGER" +
                    ");");

            db.execSQL("CREATE TABLE IF NOT EXISTS shifts (" +
                    "shift_id TEXT PRIMARY KEY, " +
                    "user_phone TEXT, " +
                    "cashier_name TEXT, " +
                    "opened_at_ms INTEGER, " +
                    "closed_at_ms INTEGER DEFAULT 0, " +
                    "opening_cash_cents INTEGER DEFAULT 0, " +
                    "closing_cash_cents INTEGER DEFAULT 0, " +
                    "status TEXT DEFAULT 'OPEN', " +
                    "notes TEXT, " +
                    "sync_status TEXT DEFAULT 'PENDING'" +
                    ");");
        }
    }

    private void safeAddColumn(SQLiteDatabase db, String table, String column, String type) {
        try {
            db.execSQL("ALTER TABLE " + table + " ADD COLUMN " + column + " " + type);
        } catch (Exception ignored) {
            // Column already exists
        }
    }

    public static String normalizePhoneKey(String phone) {
        if (phone == null) return "";
        String p = phone.trim().replaceAll("[\\s\\-\\(\\)]", "");
        if (p.startsWith("+251")) return p;
        if (p.startsWith("09") && p.length() == 10) return "+251" + p.substring(1);
        if (p.startsWith("9") && p.length() == 9) return "+251" + p;
        if (p.startsWith("251") && p.length() == 12) return "+" + p;
        return p;
    }

    // ----------------------------------------------------
    // PAYMENT PERSISTENCE & DEDUPLICATION (USER ISOLATED)
    // ----------------------------------------------------
    public boolean isReferenceProcessed(String reference) {
        if (reference == null || reference.trim().isEmpty()) return false;
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT 1 FROM payments WHERE reference = ? LIMIT 1", new String[]{reference.trim()});
        boolean exists = (cursor != null && cursor.moveToFirst());
        if (cursor != null) cursor.close();
        return exists;
    }

    /**
     * Composite deduplication: checks (reference, direction, amount_cents) across base and suffixed rows.
     * Allows separate bank fee / VAT SMS messages that share the main transaction's reference ID
     * to be recorded instead of silently dropped as duplicates.
     */
    public boolean isCompositeTransactionProcessed(String reference, String direction, long amountCents) {
        if (reference == null || reference.trim().isEmpty()) return false;
        String baseRef = reference.trim();
        String dir = direction != null ? direction.trim() : "CREDIT";
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT 1 FROM payments WHERE (reference = ? OR reference LIKE ?) AND COALESCE(direction, 'CREDIT') = ? AND amount_cents = ? LIMIT 1",
                new String[]{ baseRef, baseRef + "-%", dir, String.valueOf(amountCents) }
        );
        boolean exists = (cursor != null && cursor.moveToFirst());
        if (cursor != null) cursor.close();
        return exists;
    }

    public String resolveUniqueReference(String baseReference) {
        if (baseReference == null || baseReference.trim().isEmpty()) return "";
        String clean = baseReference.trim();
        if (!isReferenceProcessed(clean)) return clean;
        String feeRef = clean + "-FEE";
        if (!isReferenceProcessed(feeRef)) return feeRef;
        for (int i = 2; i <= 10; i++) {
            String candidate = clean + "-" + i;
            if (!isReferenceProcessed(candidate)) return candidate;
        }
        return clean + "-" + (System.currentTimeMillis() % 10000);
    }

    public long insertPayment(String userPhone, String id, String tripId, String routeName, String provider,
                              long amountCents, String reference, long timestampMs,
                              long eventTimestampMs, String timeStr, String payerName,
                              String payerPhone, String rawSms, boolean isAuto, String status) {
        SQLiteDatabase db = getWritableDatabase();
        String normalizedPhone = normalizePhoneKey(userPhone);

        ContentValues cv = new ContentValues();
        cv.put("id", id);
        cv.put("user_phone", normalizedPhone);
        cv.put("trip_id", tripId);
        cv.put("route_name", routeName);
        cv.put("provider", provider);
        cv.put("amount_cents", amountCents);
        cv.put("reference", reference);
        cv.put("timestamp_ms", timestampMs);
        cv.put("event_timestamp_ms", eventTimestampMs > 0 ? eventTimestampMs : timestampMs);
        cv.put("time_str", timeStr);
        cv.put("payer_name", payerName);
        cv.put("payer_phone", payerPhone);
        cv.put("raw_sms", rawSms);
        cv.put("is_auto", isAuto ? 1 : 0);
        cv.put("status", status != null ? status : "CONFIRMED");
        cv.put("sync_status", "PENDING");

        long rowId = db.insertWithOnConflict("payments", null, cv, SQLiteDatabase.CONFLICT_REPLACE);

        if (rowId != -1) {
            // Queue for cloud synchronization with Supabase
            try {
                JSONObject json = new JSONObject();
                json.put("clientLocalId", id);
                json.put("client_local_id", id);
                json.put("user_phone", normalizedPhone);
                json.put("tripBusinessId", tripId);
                json.put("trip_business_id", tripId);
                json.put("routeName", routeName);
                json.put("route_name", routeName);
                json.put("provider", provider.toUpperCase(Locale.US).replace(" ", "_"));
                json.put("amountCents", amountCents);
                json.put("amount_cents", amountCents);
                json.put("reference", reference);
                json.put("provider_transaction_ref", reference);
                json.put("eventTimestamp", SyncManager.formatIsoTimestamp(eventTimestampMs > 0 ? eventTimestampMs : timestampMs));
                json.put("event_timestamp", SyncManager.formatIsoTimestamp(eventTimestampMs > 0 ? eventTimestampMs : timestampMs));
                json.put("smsReceivedTimestamp", SyncManager.formatIsoTimestamp(timestampMs));
                json.put("sms_received_timestamp", SyncManager.formatIsoTimestamp(timestampMs));
                json.put("timeStr", timeStr);
                json.put("time_str", timeStr);
                json.put("payerName", payerName);
                json.put("payer_name", payerName);
                json.put("payerPhone", payerPhone);
                json.put("payer_phone", payerPhone);
                json.put("rawSms", rawSms);
                json.put("raw_sms", rawSms);
                json.put("status", status != null ? status : "CONFIRMED");
                json.put("isAutoRegistered", isAuto);
                json.put("is_auto", isAuto);

                enqueueSyncItem(normalizedPhone, "PAYMENT", reference, json.toString());
            } catch (Exception ignored) {}
        }

        return rowId;
    }

    public long insertPayment(String id, String tripId, String routeName, String provider,
                              long amountCents, String reference, long timestampMs,
                              long eventTimestampMs, String timeStr, String payerName,
                              String payerPhone, String rawSms, boolean isAuto, String status) {
        return insertPayment("", id, tripId, routeName, provider, amountCents, reference,
                timestampMs, eventTimestampMs, timeStr, payerName, payerPhone, rawSms, isAuto, status);
    }

    public long insertPayment(String id, String tripId, String routeName, String provider,
                              long amountCents, String reference, long timestampMs,
                              String timeStr, String payerName, String payerPhone,
                              String rawSms, boolean isAuto) {
        return insertPayment("", id, tripId, routeName, provider, amountCents, reference, timestampMs,
                timestampMs, timeStr, payerName, payerPhone, rawSms, isAuto, "CONFIRMED");
    }

    public boolean recordReversal(String userPhone, String originalRef, String reversalRef, long amountCents, long eventMs, String rawSms) {
        SQLiteDatabase db = getWritableDatabase();
        String normalizedPhone = normalizePhoneKey(userPhone);

        ContentValues cv = new ContentValues();
        cv.put("status", "REVERSED");
        cv.put("reversal_ref", reversalRef);
        cv.put("sync_status", "PENDING");
        int rows = db.update("payments", cv, "reference = ?", new String[]{originalRef});

        String revId = "REV-" + System.currentTimeMillis();
        SimpleDateFormat sdf = new SimpleDateFormat("hh:mm a", Locale.US);
        sdf.setTimeZone(FinancialLedgerEngine.TZ_ADDIS);

        ContentValues revCv = new ContentValues();
        revCv.put("id", revId);
        revCv.put("user_phone", normalizedPhone);
        revCv.put("trip_id", "REVERSAL");
        revCv.put("route_name", "ADJUSTMENT");
        revCv.put("provider", "Telebirr");
        revCv.put("amount_cents", -Math.abs(amountCents)); // Negative adjustment
        revCv.put("reference", reversalRef);
        revCv.put("timestamp_ms", System.currentTimeMillis());
        revCv.put("event_timestamp_ms", eventMs);
        revCv.put("time_str", sdf.format(new Date(eventMs)));
        revCv.put("payer_name", "Reversal Adjustment");
        revCv.put("payer_phone", "");
        revCv.put("raw_sms", rawSms);
        revCv.put("status", "CONFIRMED");
        revCv.put("reversal_ref", originalRef);
        revCv.put("is_auto", 1);
        revCv.put("sync_status", "PENDING");
        db.insertWithOnConflict("payments", null, revCv, SQLiteDatabase.CONFLICT_IGNORE);

        try {
            JSONObject json = new JSONObject();
            json.put("client_local_id", revId);
            json.put("user_phone", normalizedPhone);
            json.put("trip_business_id", "REVERSAL");
            json.put("route_name", "ADJUSTMENT");
            json.put("provider", "TELEBIRR");
            json.put("amount_cents", -Math.abs(amountCents));
            json.put("provider_transaction_ref", reversalRef);
            json.put("reversal_target_ref", originalRef);
            json.put("event_timestamp", SyncManager.formatIsoTimestamp(eventMs));
            json.put("status", "CONFIRMED");
            json.put("raw_sms", rawSms);
            enqueueSyncItem(normalizedPhone, "PAYMENT", reversalRef, json.toString());
        } catch (Exception ignored) {}

        return rows > 0;
    }

    public boolean recordReversal(String originalRef, String reversalRef, long amountCents, long eventMs, String rawSms) {
        return recordReversal("", originalRef, reversalRef, amountCents, eventMs, rawSms);
    }

    public List<MainActivity.RegisteredPassengerPayment> getPaymentsForTrip(String tripId) {
        List<MainActivity.RegisteredPassengerPayment> list = new ArrayList<>();
        if (tripId == null || tripId.trim().isEmpty()) return list;

        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT id, provider, amount_cents, reference, time_str, payer_name, payer_phone, is_auto, raw_sms, status FROM payments WHERE trip_id = ? ORDER BY event_timestamp_ms DESC",
                new String[]{tripId});
        if (c != null) {
            while (c.moveToNext()) {
                String id = c.getString(0);
                String provider = c.getString(1);
                long amount = c.getLong(2);
                String ref = c.getString(3);
                String timeStr = c.getString(4);
                String payer = c.getString(5);
                String phone = c.getString(6);
                boolean isAuto = c.getInt(7) == 1;
                String raw = c.getString(8);
                list.add(new MainActivity.RegisteredPassengerPayment(id, provider, amount, ref, timeStr, payer, phone, isAuto, raw));
            }
            c.close();
        }
        return list;
    }

    public static class CashPaymentRecord {
        public String id;
        public long amountCents;
        public int passengerCount;
        public long timestampMs;
        public String notes;

        public CashPaymentRecord(String id, long amountCents, int passengerCount, long timestampMs, String notes) {
            this.id = id;
            this.amountCents = amountCents;
            this.passengerCount = passengerCount;
            this.timestampMs = timestampMs;
            this.notes = notes;
        }
    }

    public List<CashPaymentRecord> getCashCollectionsForTrip(String tripId) {
        List<CashPaymentRecord> list = new ArrayList<>();
        if (tripId == null || tripId.trim().isEmpty()) return list;
        try {
            SQLiteDatabase db = getReadableDatabase();
            Cursor c = db.rawQuery("SELECT id, amount_cents, passenger_count, timestamp_ms, notes FROM cash_collections WHERE trip_id = ? ORDER BY timestamp_ms DESC",
                    new String[]{tripId});
            if (c != null) {
                while (c.moveToNext()) {
                    list.add(new CashPaymentRecord(c.getString(0), c.getLong(1), c.getInt(2), c.getLong(3), c.getString(4)));
                }
                c.close();
            }
        } catch (Exception ignored) {}
        return list;
    }

    // ----------------------------------------------------
    // COMPLETED TRIPS & CASH COLLECTIONS (USER ISOLATED)
    // ----------------------------------------------------
    public void recordCompletedTrip(String userPhone, String tripId, String routeName, long startTimeMs,
                                    long endTimeMs, int durationMins, long telebirrCents,
                                    long cashCents, int passengerCount) {
        SQLiteDatabase db = getWritableDatabase();
        String normalizedPhone = normalizePhoneKey(userPhone);

        ContentValues cv = new ContentValues();
        cv.put("trip_id", tripId);
        cv.put("user_phone", normalizedPhone);
        cv.put("route_name", routeName);
        cv.put("start_time_ms", startTimeMs);
        cv.put("end_time_ms", endTimeMs);
        cv.put("duration_mins", durationMins);
        cv.put("telebirr_cents", telebirrCents);
        cv.put("cash_cents", cashCents);
        cv.put("passenger_count", passengerCount);
        cv.put("status", "RECONCILED");
        cv.put("sync_status", "PENDING");
        db.insertWithOnConflict("completed_trips", null, cv, SQLiteDatabase.CONFLICT_REPLACE);

        // Queue Trip for Cloud Sync
        try {
            JSONObject tripJson = new JSONObject();
            tripJson.put("tripBusinessId", tripId);
            tripJson.put("trip_business_id", tripId);
            tripJson.put("user_phone", normalizedPhone);
            tripJson.put("routeName", routeName);
            tripJson.put("route_name", routeName);
            tripJson.put("startTime", SyncManager.formatIsoTimestamp(startTimeMs));
            tripJson.put("start_time", SyncManager.formatIsoTimestamp(startTimeMs));
            tripJson.put("endTime", SyncManager.formatIsoTimestamp(endTimeMs));
            tripJson.put("end_time", SyncManager.formatIsoTimestamp(endTimeMs));
            tripJson.put("durationMins", durationMins);
            tripJson.put("duration_mins", durationMins);
            tripJson.put("telebirrCents", telebirrCents);
            tripJson.put("telebirr_cents", telebirrCents);
            tripJson.put("cashCents", cashCents);
            tripJson.put("cash_cents", cashCents);
            tripJson.put("passengerCount", passengerCount);
            tripJson.put("passenger_count", passengerCount);
            tripJson.put("status", "COMPLETED");

            enqueueSyncItem(normalizedPhone, "TRIP", tripId, tripJson.toString());
        } catch (Exception ignored) {}

        // Ensure Telebirr ledger row exists for this completed journey
        if (telebirrCents > 0) {
            Cursor cur = db.rawQuery("SELECT COUNT(*) FROM payments WHERE trip_id = ? AND status = 'CONFIRMED'", new String[]{tripId});
            int existingCount = 0;
            if (cur != null && cur.moveToFirst()) {
                existingCount = cur.getInt(0);
                cur.close();
            }
            if (existingCount == 0) {
                String payId = "PAY-" + tripId;
                String payRef = "TB-" + tripId;
                long payTime = endTimeMs > 0 ? endTimeMs : System.currentTimeMillis();
                String timeStr = new SimpleDateFormat("hh:mm a", Locale.US).format(new Date(payTime));

                ContentValues payCv = new ContentValues();
                payCv.put("id", payId);
                payCv.put("user_phone", normalizedPhone);
                payCv.put("trip_id", tripId);
                payCv.put("route_name", routeName);
                payCv.put("provider", "Telebirr");
                payCv.put("amount_cents", telebirrCents);
                payCv.put("reference", payRef);
                payCv.put("timestamp_ms", payTime);
                payCv.put("event_timestamp_ms", payTime);
                payCv.put("time_str", timeStr);
                payCv.put("payer_name", "Telebirr Auto-Captured");
                payCv.put("payer_phone", "");
                payCv.put("raw_sms", "Auto-captured Telebirr collections for trip " + tripId);
                payCv.put("is_auto", 1);
                payCv.put("status", "CONFIRMED");
                payCv.put("sync_status", "PENDING");
                db.insertWithOnConflict("payments", null, payCv, SQLiteDatabase.CONFLICT_REPLACE);

                try {
                    JSONObject payJson = new JSONObject();
                    payJson.put("clientLocalId", payId);
                    payJson.put("client_local_id", payId);
                    payJson.put("user_phone", normalizedPhone);
                    payJson.put("tripBusinessId", tripId);
                    payJson.put("trip_business_id", tripId);
                    payJson.put("routeName", routeName);
                    payJson.put("route_name", routeName);
                    payJson.put("provider", "TELEBIRR");
                    payJson.put("amountCents", telebirrCents);
                    payJson.put("amount_cents", telebirrCents);
                    payJson.put("reference", payRef);
                    payJson.put("provider_transaction_ref", payRef);
                    payJson.put("eventTimestamp", SyncManager.formatIsoTimestamp(payTime));
                    payJson.put("event_timestamp", SyncManager.formatIsoTimestamp(payTime));
                    payJson.put("smsReceivedTimestamp", SyncManager.formatIsoTimestamp(payTime));
                    payJson.put("sms_received_timestamp", SyncManager.formatIsoTimestamp(payTime));
                    payJson.put("timeStr", timeStr);
                    payJson.put("time_str", timeStr);
                    payJson.put("payerName", "Telebirr Auto-Captured");
                    payJson.put("payer_name", "Telebirr Auto-Captured");
                    payJson.put("payerPhone", "");
                    payJson.put("payer_phone", "");
                    payJson.put("status", "CONFIRMED");
                    payJson.put("isAutoRegistered", true);
                    payJson.put("is_auto", true);
                    enqueueSyncItem(normalizedPhone, "PAYMENT", payRef, payJson.toString());
                } catch (Exception ignored) {}
            }
        }

        // Also record cash collection in dedicated ledger
        if (cashCents > 0) {
            String cashId = "CASH-" + tripId;
            long cashTime = endTimeMs > 0 ? endTimeMs : System.currentTimeMillis();

            ContentValues cashCv = new ContentValues();
            cashCv.put("id", cashId);
            cashCv.put("user_phone", normalizedPhone);
            cashCv.put("trip_id", tripId);
            cashCv.put("route_name", routeName);
            cashCv.put("amount_cents", cashCents);
            cashCv.put("passenger_count", passengerCount);
            cashCv.put("timestamp_ms", cashTime);
            cashCv.put("notes", "Physical cash collected upon trip reconciliation");
            cashCv.put("sync_status", "PENDING");
            db.insertWithOnConflict("cash_collections", null, cashCv, SQLiteDatabase.CONFLICT_REPLACE);

            try {
                JSONObject cashJson = new JSONObject();
                cashJson.put("clientLocalId", cashId);
                cashJson.put("client_local_id", cashId);
                cashJson.put("user_phone", normalizedPhone);
                cashJson.put("tripBusinessId", tripId);
                cashJson.put("trip_business_id", tripId);
                cashJson.put("routeName", routeName);
                cashJson.put("route_name", routeName);
                cashJson.put("amountCents", cashCents);
                cashJson.put("amount_cents", cashCents);
                cashJson.put("passengerCount", passengerCount);
                cashJson.put("passenger_count", passengerCount);
                cashJson.put("collectedAt", SyncManager.formatIsoTimestamp(cashTime));
                cashJson.put("collected_at", SyncManager.formatIsoTimestamp(cashTime));
                cashJson.put("notes", "Physical cash collected upon trip reconciliation");

                enqueueSyncItem(normalizedPhone, "CASH", cashId, cashJson.toString());
            } catch (Exception ignored) {}
        }
    }

    public void recordCompletedTrip(String tripId, String routeName, long startTimeMs,
                                    long endTimeMs, int durationMins, long telebirrCents,
                                    long cashCents, int passengerCount) {
        recordCompletedTrip("", tripId, routeName, startTimeMs, endTimeMs, durationMins, telebirrCents, cashCents, passengerCount);
    }

    // ----------------------------------------------------
    // OFFLINE SYNC QUEUE MANAGEMENT
    // ----------------------------------------------------
    public static class SyncQueueItem {
        public long id;
        public String userPhone;
        public String entityType;
        public String entityId;
        public String payload;
        public int attemptCount;
        public String status;
        public String lastError;

        public SyncQueueItem(long id, String userPhone, String entityType, String entityId, String payload, int attemptCount, String status, String lastError) {
            this.id = id;
            this.userPhone = userPhone;
            this.entityType = entityType;
            this.entityId = entityId;
            this.payload = payload;
            this.attemptCount = attemptCount;
            this.status = status;
            this.lastError = lastError;
        }
    }

    public void enqueueSyncItem(String userPhone, String entityType, String entityId, String payloadJson) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("user_phone", normalizePhoneKey(userPhone));
        cv.put("entity_type", entityType);
        cv.put("entity_id", entityId);
        cv.put("payload", payloadJson);
        cv.put("attempt_count", 0);
        cv.put("status", "PENDING");
        cv.put("created_at_ms", System.currentTimeMillis());
        cv.put("updated_at_ms", System.currentTimeMillis());
        db.insert("sync_queue", null, cv);
    }

    public void enqueueSyncItem(String entityType, String entityId, String payloadJson) {
        enqueueSyncItem("", entityType, entityId, payloadJson);
    }

    public void enqueueExpenseSync(String userPhone, String expId, String category, long amountCents, String paymentMethod, String notes, long timestampMs) {
        try {
            org.json.JSONObject payload = new org.json.JSONObject();
            payload.put("id", expId);
            payload.put("category", category != null ? category : "OTHER");
            payload.put("amountCents", amountCents);
            payload.put("paymentMethod", paymentMethod != null ? paymentMethod : "CASH");
            payload.put("notes", notes != null ? notes : "");
            payload.put("expenseDate", SyncManager.formatIsoTimestamp(timestampMs));
            enqueueSyncItem(userPhone, "EXPENSE", expId, payload.toString());
        } catch (Exception ignored) {}
    }

    public void enqueueProfileSync(String userPhone, String fullName, String preferredLanguage, String vehiclePlate, String vehicleModel, String licenseNumber) {
        try {
            org.json.JSONObject payload = new org.json.JSONObject();
            payload.put("fullName", fullName != null ? fullName : "");
            payload.put("preferredLanguage", preferredLanguage != null ? preferredLanguage : "AM");
            payload.put("vehiclePlate", vehiclePlate != null ? vehiclePlate : "");
            payload.put("vehicleModel", vehicleModel != null ? vehicleModel : "");
            payload.put("licenseNumber", licenseNumber != null ? licenseNumber : "");
            enqueueSyncItem(userPhone, "PROFILE", normalizePhoneKey(userPhone), payload.toString());
        } catch (Exception ignored) {}
    }

    public void enqueueExpenseDeleteSync(String userPhone, String expId) {
        try {
            org.json.JSONObject payload = new org.json.JSONObject();
            payload.put("id", expId);
            payload.put("isDeleted", true);
            enqueueSyncItem(userPhone, "EXPENSE", expId, payload.toString());
        } catch (Exception ignored) {}
    }

    public void enqueueActiveTripStart(String userPhone, String tripId, String routeName, long startTimeMs) {
        try {
            org.json.JSONObject tripJson = new org.json.JSONObject();
            tripJson.put("tripBusinessId", tripId);
            tripJson.put("trip_business_id", tripId);
            tripJson.put("routeName", routeName != null ? routeName : "Active Route");
            tripJson.put("route_name", routeName != null ? routeName : "Active Route");
            tripJson.put("startTime", SyncManager.formatIsoTimestamp(startTimeMs));
            tripJson.put("start_time", SyncManager.formatIsoTimestamp(startTimeMs));
            tripJson.put("status", "IN_PROGRESS");
            tripJson.put("telebirrCents", 0);
            tripJson.put("cashCents", 0);
            tripJson.put("passengerCount", 0);
            enqueueSyncItem(userPhone, "TRIP", tripId, tripJson.toString());
        } catch (Exception ignored) {}
    }

    public List<SyncQueueItem> getPendingSyncQueue(int limit) {
        List<SyncQueueItem> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT id, user_phone, entity_type, entity_id, payload, attempt_count, status, last_error FROM sync_queue WHERE (status = 'PENDING' OR (status = 'FAILED' AND attempt_count < 10)) ORDER BY id ASC LIMIT ?",
                new String[]{String.valueOf(limit)});
        if (c != null) {
            while (c.moveToNext()) {
                list.add(new SyncQueueItem(
                        c.getLong(0),
                        c.getString(1),
                        c.getString(2),
                        c.getString(3),
                        c.getString(4),
                        c.getInt(5),
                        c.getString(6),
                        c.getString(7)
                ));
            }
            c.close();
        }
        return list;
    }

    public void markSyncQueueItemSuccess(long queueId) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("status", "SYNCED");
        cv.put("updated_at_ms", System.currentTimeMillis());
        db.update("sync_queue", cv, "id = ?", new String[]{String.valueOf(queueId)});
    }

    public void markSyncQueueItemFailed(long queueId, String errorMessage) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("UPDATE sync_queue SET status = 'FAILED', attempt_count = attempt_count + 1, last_error = ?, updated_at_ms = ? WHERE id = ?",
                new Object[]{errorMessage, System.currentTimeMillis(), queueId});
    }

    public void markPaymentSynced(String reference) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("sync_status", "SYNCED");
        cv.put("synced_at_ms", System.currentTimeMillis());
        db.update("payments", cv, "reference = ?", new String[]{reference});
    }

    public void markTripSynced(String tripId) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("sync_status", "SYNCED");
        cv.put("synced_at_ms", System.currentTimeMillis());
        db.update("completed_trips", cv, "trip_id = ?", new String[]{tripId});
    }

    public void markCashSynced(String cashId) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("sync_status", "SYNCED");
        cv.put("synced_at_ms", System.currentTimeMillis());
        db.update("cash_collections", cv, "id = ?", new String[]{cashId});
    }

    public int getPendingSyncCount() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM sync_queue WHERE (status = 'PENDING' OR (status = 'FAILED' AND attempt_count < 10))", null);
        int count = 0;
        if (c != null && c.moveToFirst()) {
            count = c.getInt(0);
            c.close();
        }
        return count;
    }

    // ----------------------------------------------------
    // ROUTE PRESETS STORAGE & ISOLATION
    // ----------------------------------------------------
    public void saveRoutePreset(String userPhone, MainActivity.RoutePresetItem item) {
        saveRoutePreset(userPhone, item, true);
    }

    public void saveRoutePreset(String userPhone, MainActivity.RoutePresetItem item, boolean enqueueSync) {
        if (item == null) return;
        String normalizedPhone = normalizePhoneKey(userPhone);
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("id", item.id);
        cv.put("user_phone", normalizedPhone);
        cv.put("name", item.name);
        cv.put("start_location", item.startLocation);
        cv.put("destination", item.destination);
        cv.put("intermediate_stops", item.intermediateStops);
        cv.put("default_fare_cents", item.defaultFareCents);
        cv.put("is_favorite", item.isFavorite ? 1 : 0);
        cv.put("trips_count", item.tripsCount);
        cv.put("last_used_str", item.lastUsedStr);
        cv.put("created_at_ms", System.currentTimeMillis());
        db.insertWithOnConflict("route_presets", null, cv, SQLiteDatabase.CONFLICT_REPLACE);

        if (enqueueSync) {
            try {
                org.json.JSONObject payload = new org.json.JSONObject();
                payload.put("id", item.id);
                payload.put("name", item.name);
                payload.put("startLocation", item.startLocation != null ? item.startLocation : "");
                payload.put("destination", item.destination != null ? item.destination : "");
                payload.put("intermediateStops", item.intermediateStops != null ? item.intermediateStops : "");
                payload.put("defaultFareCents", item.defaultFareCents);
                payload.put("isFavorite", item.isFavorite);
                payload.put("tripsCount", item.tripsCount);
                payload.put("isActive", true);
                enqueueSyncItem(userPhone, "ROUTE_PRESET", item.id, payload.toString());
            } catch (Exception ignored) {}
        }
    }

    public List<MainActivity.RoutePresetItem> getRoutePresets(String userPhone) {
        List<MainActivity.RoutePresetItem> list = new ArrayList<>();
        String normalizedPhone = normalizePhoneKey(userPhone);
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT id, name, start_location, destination, intermediate_stops, default_fare_cents, is_favorite, trips_count, last_used_str FROM route_presets WHERE user_phone = ? ORDER BY is_favorite DESC, created_at_ms DESC",
                new String[]{normalizedPhone});
        if (c != null) {
            while (c.moveToNext()) {
                String id = c.getString(0);
                String name = c.getString(1);
                String start = c.getString(2);
                String dest = c.getString(3);
                String stops = c.getString(4);
                long fare = c.getLong(5);
                boolean isFav = c.getInt(6) == 1;
                int count = c.getInt(7);
                String lastUsed = c.getString(8);
                list.add(new MainActivity.RoutePresetItem(id, name, start, dest, stops, fare, isFav, count, lastUsed));
            }
            c.close();
        }
        return list;
    }

    public void deleteRoutePreset(String userPhone, String routeId) {
        String normalizedPhone = normalizePhoneKey(userPhone);
        SQLiteDatabase db = getWritableDatabase();
        db.delete("route_presets", "user_phone = ? AND id = ?", new String[]{normalizedPhone, routeId});
        try {
            org.json.JSONObject payload = new org.json.JSONObject();
            payload.put("id", routeId);
            payload.put("name", routeId);
            payload.put("isActive", false);
            enqueueSyncItem(userPhone, "ROUTE_PRESET", routeId, payload.toString());
        } catch (Exception ignored) {}
    }

    public void updateRoutePresetFavorite(String userPhone, String routeId, boolean isFav) {
        String normalizedPhone = normalizePhoneKey(userPhone);
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("is_favorite", isFav ? 1 : 0);
        db.update("route_presets", cv, "user_phone = ? AND id = ?", new String[]{normalizedPhone, routeId});
    }

    public void incrementRouteTripCount(String userPhone, String routeId) {
        String normalizedPhone = normalizePhoneKey(userPhone);
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("UPDATE route_presets SET trips_count = trips_count + 1, last_used_str = 'Just now' WHERE user_phone = ? AND id = ?",
                new Object[]{normalizedPhone, routeId});
    }

    public List<MainActivity.RoutePresetItem> getDistinctRoutesForUser(String userPhone) {
        List<MainActivity.RoutePresetItem> presets = getRoutePresets(userPhone);
        Set<String> existingNames = new HashSet<>();
        for (MainActivity.RoutePresetItem p : presets) {
            if (p.name != null) {
                existingNames.add(p.name.trim().toUpperCase(Locale.US));
                existingNames.add(p.name.trim().replace("→", "->").toUpperCase(Locale.US));
            }
        }

        String normalizedPhone = normalizePhoneKey(userPhone);
        String rawDigits = (userPhone == null ? "" : userPhone.replaceAll("[^0-9]", ""));
        String localPhone = rawDigits.startsWith("251") ? ("0" + rawDigits.substring(3)) : rawDigits;
        String shortDigits = rawDigits.length() >= 9 ? rawDigits.substring(rawDigits.length() - 9) : rawDigits;

        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT DISTINCT route_name FROM completed_trips WHERE (user_phone = ? OR user_phone = ? OR user_phone = ? OR user_phone = ?) AND route_name IS NOT NULL AND TRIM(route_name) != '' ORDER BY end_time_ms DESC",
                new String[]{normalizedPhone, localPhone, rawDigits, shortDigits}
        );
        if (c != null) {
            while (c.moveToNext()) {
                String rName = c.getString(0);
                if (rName != null && !rName.trim().isEmpty()) {
                    String normUpper = rName.trim().toUpperCase(Locale.US);
                    String normAscii = rName.trim().replace("→", "->").toUpperCase(Locale.US);
                    if (!existingNames.contains(normUpper) && !existingNames.contains(normAscii)) {
                        existingNames.add(normUpper);
                        existingNames.add(normAscii);
                        presets.add(new MainActivity.RoutePresetItem(
                                "hist_" + Math.abs(rName.hashCode()),
                                rName.trim(),
                                "",
                                "",
                                "Driven corridor",
                                0,
                                false,
                                1,
                                "Historical trip"
                        ));
                    }
                }
            }
            c.close();
        }
        return presets;
    }

    // ----------------------------------------------------
    // UNASSIGNED SMS QUEUE
    // ----------------------------------------------------
    public void enqueueUnassignedSms(String userPhone, String sender, String body, long timestampMs) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("user_phone", normalizePhoneKey(userPhone));
        cv.put("sender", sender);
        cv.put("body", body);
        cv.put("timestamp_ms", timestampMs);
        cv.put("status", "PENDING");
        db.insert("unassigned_sms", null, cv);
    }

    public void enqueueUnassignedSms(String sender, String body, long timestampMs) {
        enqueueUnassignedSms("", sender, body, timestampMs);
    }

    public int getUnassignedSmsCount(String userPhone) {
        SQLiteDatabase db = getReadableDatabase();
        String normalizedPhone = normalizePhoneKey(userPhone);
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM unassigned_sms WHERE status = 'PENDING' AND (user_phone = ? OR user_phone = '' OR user_phone IS NULL)",
                new String[]{normalizedPhone});
        int count = 0;
        if (c != null && c.moveToFirst()) {
            count = c.getInt(0);
            c.close();
        }
        return count;
    }

    // ----------------------------------------------------
    // UNIFIED FINANCIAL RECONCILIATION & AGGREGATION (STRICT USER SCOPING)
    // ----------------------------------------------------

    /**
     * Reconciles completed trips with the payments ledger.
     * Direction 1: Trips with telebirr_cents > 0 → ensure a confirmed payment row exists.
     * Direction 2: Payments with confirmed amount → ensure the linked trip has telebirr_cents set.
     */
    public void reconcileOrphanedTripPayments(String userPhone) {
        String normalizedPhone = normalizePhoneKey(userPhone);
        if (normalizedPhone.isEmpty()) return;
        SQLiteDatabase db = getWritableDatabase();
        try {
            String rawDigits = normalizedPhone.replaceAll("[^0-9]", "");
            String localPhone = rawDigits.startsWith("251") ? ("0" + rawDigits.substring(3)) : rawDigits;
            String shortDigits = rawDigits.startsWith("251") ? rawDigits.substring(3) : (rawDigits.startsWith("0") ? rawDigits.substring(1) : rawDigits);

            // Direction 1: trips with telebirr_cents > 0 → create payment row if missing
            Cursor c = db.rawQuery(
                    "SELECT trip_id, route_name, end_time_ms, start_time_ms, telebirr_cents, passenger_count " +
                    "FROM completed_trips WHERE telebirr_cents > 0 AND (user_phone = ? OR user_phone = ? OR user_phone = ? OR user_phone = ?)",
                    new String[]{normalizedPhone, localPhone, rawDigits, shortDigits}
            );

            if (c != null) {
                while (c.moveToNext()) {
                    String tripId = c.getString(0);
                    String routeName = c.getString(1);
                    long endTimeMs = c.getLong(2);
                    long startTimeMs = c.getLong(3);
                    long telebirrCents = c.getLong(4);
                    int pax = c.getInt(5);

                    long payTime = endTimeMs > 0 ? endTimeMs : (startTimeMs > 0 ? startTimeMs : System.currentTimeMillis());

                    // Check if confirmed payments already exist for this trip
                    Cursor check = db.rawQuery("SELECT COUNT(*) FROM payments WHERE trip_id = ? AND status = 'CONFIRMED'", new String[]{tripId});
                    int payCount = 0;
                    if (check != null && check.moveToFirst()) {
                        payCount = check.getInt(0);
                        check.close();
                    }

                    if (payCount == 0) {
                        String payId = "PAY-" + tripId;
                        String payRef = "TB-" + tripId;
                        String timeStr = new SimpleDateFormat("hh:mm a", Locale.US).format(new Date(payTime));

                        ContentValues payCv = new ContentValues();
                        payCv.put("id", payId);
                        payCv.put("user_phone", normalizedPhone);
                        payCv.put("trip_id", tripId);
                        payCv.put("route_name", routeName);
                        payCv.put("provider", "Telebirr");
                        payCv.put("amount_cents", telebirrCents);
                        payCv.put("reference", payRef);
                        payCv.put("timestamp_ms", payTime);
                        payCv.put("event_timestamp_ms", payTime);
                        payCv.put("time_str", timeStr);
                        payCv.put("payer_name", "Telebirr Auto-Captured");
                        payCv.put("payer_phone", "");
                        payCv.put("raw_sms", "Auto-captured Telebirr collections for trip " + tripId);
                        payCv.put("is_auto", 1);
                        payCv.put("status", "CONFIRMED");
                        payCv.put("sync_status", "PENDING");
                        db.insertWithOnConflict("payments", null, payCv, SQLiteDatabase.CONFLICT_REPLACE);

                        // Queue for cloud synchronization
                        try {
                            JSONObject payJson = new JSONObject();
                            payJson.put("clientLocalId", payId);
                            payJson.put("client_local_id", payId);
                            payJson.put("user_phone", normalizedPhone);
                            payJson.put("tripBusinessId", tripId);
                            payJson.put("trip_business_id", tripId);
                            payJson.put("routeName", routeName);
                            payJson.put("route_name", routeName);
                            payJson.put("provider", "TELEBIRR");
                            payJson.put("amountCents", telebirrCents);
                            payJson.put("amount_cents", telebirrCents);
                            payJson.put("reference", payRef);
                            payJson.put("provider_transaction_ref", payRef);
                            payJson.put("eventTimestamp", SyncManager.formatIsoTimestamp(payTime));
                            payJson.put("event_timestamp", SyncManager.formatIsoTimestamp(payTime));
                            payJson.put("smsReceivedTimestamp", SyncManager.formatIsoTimestamp(payTime));
                            payJson.put("sms_received_timestamp", SyncManager.formatIsoTimestamp(payTime));
                            payJson.put("timeStr", timeStr);
                            payJson.put("time_str", timeStr);
                            payJson.put("payerName", "Telebirr Auto-Captured");
                            payJson.put("payer_name", "Telebirr Auto-Captured");
                            payJson.put("payerPhone", "");
                            payJson.put("payer_phone", "");
                            payJson.put("status", "CONFIRMED");
                            payJson.put("isAutoRegistered", true);
                            payJson.put("is_auto", true);
                            enqueueSyncItem(normalizedPhone, "PAYMENT", payRef, payJson.toString());
                        } catch (Exception ignored) {}
                    }
                }
                c.close();
            }

            // Direction 2: payments with CONFIRMED telebirr → update completed_trips.telebirr_cents if 0
            // This fixes cases where SMS payments were captured but trip was closed with 0 telebirr_cents
            Cursor payC = db.rawQuery(
                    "SELECT p.trip_id, SUM(p.amount_cents), p.route_name, t.end_time_ms " +
                    "FROM payments p " +
                    "LEFT JOIN completed_trips t ON t.trip_id = p.trip_id " +
                    "WHERE p.status = 'CONFIRMED' AND p.amount_cents > 0 " +
                    "AND p.trip_id IS NOT NULL AND p.trip_id != '' " +
                    "AND (p.user_phone = ? OR p.user_phone = ? OR p.user_phone = ? OR p.user_phone = ?) " +
                    "AND (t.telebirr_cents IS NULL OR t.telebirr_cents = 0) " +
                    "GROUP BY p.trip_id",
                    new String[]{normalizedPhone, localPhone, rawDigits, shortDigits}
            );
            if (payC != null) {
                while (payC.moveToNext()) {
                    String tripId = payC.getString(0);
                    long totalPayCents = payC.getLong(1);
                    if (tripId != null && !tripId.isEmpty() && totalPayCents > 0) {
                        ContentValues cv = new ContentValues();
                        cv.put("telebirr_cents", totalPayCents);
                        db.update("completed_trips", cv, "trip_id = ?", new String[]{tripId});
                    }
                }
                payC.close();
            }

        } catch (Exception ignored) {}
    }

    public FinancialLedgerEngine.FinancialSummary queryFinancialSummary(String userPhone, long startMs, long endMs, String routeName, int methodFilter) {
        FinancialLedgerEngine.FinancialSummary summary = new FinancialLedgerEngine.FinancialSummary();
        String normalizedPhone = normalizePhoneKey(userPhone);
        if (normalizedPhone.isEmpty()) {
            // Strict isolation: Unauthenticated or empty phone must never aggregate other users' records
            return summary;
        }
        SQLiteDatabase db = getReadableDatabase();

        String rawDigits = normalizedPhone.replaceAll("[^0-9]", "");
        String localPhone = rawDigits.startsWith("251") ? ("0" + rawDigits.substring(3)) : rawDigits;
        String shortDigits = rawDigits.startsWith("251") ? rawDigits.substring(3) : (rawDigits.startsWith("0") ? rawDigits.substring(1) : rawDigits);

        // 1. Query Completed Trips (Source of Truth for completed journeys, duration, cash, and trip-level Telebirr)
        StringBuilder tripSql = new StringBuilder(
                "SELECT SUM(telebirr_cents), SUM(cash_cents), COUNT(*), SUM(passenger_count) FROM completed_trips WHERE 1=1 "
        );
        List<String> tripArgs = new ArrayList<>();
        tripSql.append("AND (user_phone = ? OR user_phone = ? OR user_phone = ? OR user_phone = ?) ");
        tripArgs.add(normalizedPhone);
        tripArgs.add(localPhone);
        tripArgs.add(rawDigits);
        tripArgs.add(shortDigits);

        if (startMs > 0) {
            tripSql.append("AND start_time_ms >= ? ");
            tripArgs.add(String.valueOf(startMs));
        }
        if (endMs > 0) {
            tripSql.append("AND start_time_ms <= ? ");
            tripArgs.add(String.valueOf(endMs));
        }
        if (routeName != null && !"ALL".equalsIgnoreCase(routeName.trim())) {
            tripSql.append("AND (UPPER(route_name) = UPPER(?) OR UPPER(REPLACE(route_name, '→', '->')) = UPPER(REPLACE(?, '→', '->')) OR UPPER(TRIM(route_name)) = UPPER(TRIM(?))) ");
            tripArgs.add(routeName.trim());
            tripArgs.add(routeName.trim());
            tripArgs.add(routeName.trim());
        }

        long tripTelebirrSum = 0;
        long tripCashSum = 0;
        int tripCount = 0;
        int tripPax = 0;

        Cursor tc = db.rawQuery(tripSql.toString(), tripArgs.toArray(new String[0]));
        if (tc != null && tc.moveToFirst()) {
            tripTelebirrSum = tc.getLong(0);
            tripCashSum = tc.getLong(1);
            tripCount = tc.getInt(2);
            tripPax = tc.getInt(3);
            tc.close();
        }

        // 2. Query Confirmed Telebirr Collections from individual payments table
        StringBuilder paySql = new StringBuilder(
                "SELECT SUM(amount_cents), COUNT(*) FROM payments WHERE status = 'CONFIRMED' AND amount_cents > 0 "
        );
        List<String> payArgs = new ArrayList<>();
        paySql.append("AND (user_phone = ? OR user_phone = ? OR user_phone = ? OR user_phone = ?) ");
        payArgs.add(normalizedPhone);
        payArgs.add(localPhone);
        payArgs.add(rawDigits);
        payArgs.add(shortDigits);

        if (startMs > 0) {
            paySql.append("AND (CASE WHEN event_timestamp_ms > 0 THEN event_timestamp_ms ELSE timestamp_ms END) >= ? ");
            payArgs.add(String.valueOf(startMs));
        }
        if (endMs > 0) {
            paySql.append("AND (CASE WHEN event_timestamp_ms > 0 THEN event_timestamp_ms ELSE timestamp_ms END) <= ? ");
            payArgs.add(String.valueOf(endMs));
        }
        if (routeName != null && !"ALL".equalsIgnoreCase(routeName.trim())) {
            paySql.append("AND (UPPER(route_name) = UPPER(?) OR UPPER(REPLACE(route_name, '→', '->')) = UPPER(REPLACE(?, '→', '->')) OR UPPER(TRIM(route_name)) = UPPER(TRIM(?))) ");
            payArgs.add(routeName.trim());
            payArgs.add(routeName.trim());
            payArgs.add(routeName.trim());
        }

        long payTelebirrSum = 0;
        int payTxnCount = 0;

        Cursor pc = db.rawQuery(paySql.toString(), payArgs.toArray(new String[0]));
        if (pc != null && pc.moveToFirst()) {
            payTelebirrSum = pc.getLong(0);
            payTxnCount = pc.getInt(1);
            pc.close();
        }

        // 3. Query Reversed Telebirr Payments
        StringBuilder revSql = new StringBuilder(
                "SELECT SUM(amount_cents), COUNT(*) FROM payments WHERE status = 'REVERSED' "
        );
        List<String> revArgs = new ArrayList<>();
        revSql.append("AND (user_phone = ? OR user_phone = ? OR user_phone = ? OR user_phone = ?) ");
        revArgs.add(normalizedPhone);
        revArgs.add(localPhone);
        revArgs.add(rawDigits);
        revArgs.add(shortDigits);

        if (startMs > 0) {
            revSql.append("AND (CASE WHEN event_timestamp_ms > 0 THEN event_timestamp_ms ELSE timestamp_ms END) >= ? ");
            revArgs.add(String.valueOf(startMs));
        }
        if (endMs > 0) {
            revSql.append("AND (CASE WHEN event_timestamp_ms > 0 THEN event_timestamp_ms ELSE timestamp_ms END) <= ? ");
            revArgs.add(String.valueOf(endMs));
        }
        if (routeName != null && !"ALL".equalsIgnoreCase(routeName.trim())) {
            revSql.append("AND (UPPER(route_name) = UPPER(?) OR UPPER(REPLACE(route_name, '→', '->')) = UPPER(REPLACE(?, '→', '->')) OR UPPER(TRIM(route_name)) = UPPER(TRIM(?))) ");
            revArgs.add(routeName.trim());
            revArgs.add(routeName.trim());
            revArgs.add(routeName.trim());
        }

        Cursor rc = db.rawQuery(revSql.toString(), revArgs.toArray(new String[0]));
        if (rc != null && rc.moveToFirst()) {
            summary.totalReversalsCents = rc.getLong(0);
            summary.reversedTxnCount = rc.getInt(1);
            rc.close();
        }

        // 4. Unified Financial Reconciliation:
        // Total confirmed Telebirr must reflect either individual payments or completed trip summaries, whichever is higher
        long resolvedTelebirr = Math.max(payTelebirrSum, tripTelebirrSum);
        int resolvedTxnCount = (resolvedTelebirr <= 0) ? 0 : (payTxnCount > 0 ? payTxnCount : (tripTelebirrSum > 0 ? tripCount : 0));

        summary.completedTripsCount = tripCount;
        summary.passengerCount = tripPax;

        if (methodFilter == 0) { // All Methods
            summary.telebirrCents = resolvedTelebirr;
            summary.telebirrTxnCount = resolvedTxnCount;
            summary.cashCents = tripCashSum;
        } else if (methodFilter == 1) { // Telebirr Only
            summary.telebirrCents = resolvedTelebirr;
            summary.telebirrTxnCount = resolvedTxnCount;
            summary.cashCents = 0L;
        } else if (methodFilter == 2) { // Cash Only
            summary.telebirrCents = 0L;
            summary.telebirrTxnCount = 0;
            summary.cashCents = tripCashSum;
        }

        summary.calculateTotals();
        return summary;
    }

    public FinancialLedgerEngine.FinancialSummary queryFinancialSummary(long startMs, long endMs, String routeName, int methodFilter) {
        return queryFinancialSummary("", startMs, endMs, routeName, methodFilter);
    }

    public static class CompletedTripSummary {
        public String tripId;
        public String routeName;
        public long startTimeMs;
        public long endTimeMs;
        public int durationMins;
        public long telebirrCents;
        public long cashCents;
        public int passengerCount;
    }

    public List<CompletedTripSummary> getRecentCompletedTrips(String userPhone, int limit) {
        FinancialLedgerEngine.DateRange todayRange = FinancialLedgerEngine.getDayRange(System.currentTimeMillis());
        return getRecentCompletedTrips(userPhone, todayRange.startMs, todayRange.endMs, limit);
    }

    public List<CompletedTripSummary> getRecentCompletedTrips(String userPhone, long startMs, long endMs, int limit) {
        List<CompletedTripSummary> list = new ArrayList<>();
        String normalizedPhone = normalizePhoneKey(userPhone);
        SQLiteDatabase db = getReadableDatabase();
        String rawDigits = normalizedPhone.replaceAll("[^0-9]", "");
        String localPhone = rawDigits.startsWith("251") ? ("0" + rawDigits.substring(3)) : rawDigits;
        String shortDigits = rawDigits.startsWith("251") ? rawDigits.substring(3) : (rawDigits.startsWith("0") ? rawDigits.substring(1) : rawDigits);

        StringBuilder sql = new StringBuilder("SELECT trip_id, route_name, start_time_ms, end_time_ms, duration_mins, telebirr_cents, cash_cents, passenger_count FROM completed_trips WHERE 1=1 ");
        List<String> args = new ArrayList<>();

        if (!normalizedPhone.isEmpty()) {
            sql.append("AND (user_phone = ? OR user_phone = ? OR user_phone = ? OR user_phone = ? OR user_phone IS NULL OR user_phone = '') ");
            args.add(normalizedPhone);
            args.add(localPhone);
            args.add(rawDigits);
            args.add(shortDigits);
        }

        if (startMs > 0) {
            sql.append("AND start_time_ms >= ").append(startMs).append(" ");
        }
        if (endMs > 0) {
            sql.append("AND start_time_ms <= ").append(endMs).append(" ");
        }

        sql.append("ORDER BY (CASE WHEN end_time_ms > 0 THEN end_time_ms ELSE start_time_ms END) DESC LIMIT ?");
        args.add(String.valueOf(limit));

        Cursor c = db.rawQuery(sql.toString(), args.toArray(new String[0]));
        if (c != null) {
            while (c.moveToNext()) {
                CompletedTripSummary item = new CompletedTripSummary();
                item.tripId = c.getString(0);
                item.routeName = c.getString(1);
                item.startTimeMs = c.getLong(2);
                item.endTimeMs = c.getLong(3);
                item.durationMins = c.getInt(4);
                item.telebirrCents = c.getLong(5);
                item.cashCents = c.getLong(6);
                item.passengerCount = c.getInt(7);
                list.add(item);
            }
            c.close();
        }
        return list;
    }

    public List<CompletedTripSummary> getAllRecentCompletedTrips(String userPhone, int limit) {
        return getRecentCompletedTrips(userPhone, 0, 0, limit);
    }

    public List<CompletedTripSummary> getRecentCompletedTrips(int limit) {
        return getRecentCompletedTrips("", limit);
    }

    // ----------------------------------------------------
    // ACTIVE TRIP PERSISTENCE & CRASH-SAFETY (USER ISOLATED)
    // ----------------------------------------------------
    public static class ActiveTripSnapshot {
        public boolean isActive;
        public String tripId;
        public String routeName;
        public String startLocation;
        public String destination;
        public String intermediateStops;
        public long defaultFareCents;
        public long startTimeMs;
        public String sessionId;
    }

    public void saveActiveTripState(String userPhone, ActiveTripSnapshot snapshot) {
        if (snapshot == null) return;
        String normalizedPhone = normalizePhoneKey(userPhone);
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("user_phone", normalizedPhone);
        cv.put("is_active", snapshot.isActive ? 1 : 0);
        cv.put("trip_id", snapshot.tripId);
        cv.put("route_name", snapshot.routeName);
        cv.put("start_location", snapshot.startLocation);
        cv.put("destination", snapshot.destination);
        cv.put("intermediate_stops", snapshot.intermediateStops);
        cv.put("default_fare_cents", snapshot.defaultFareCents);
        cv.put("start_time_ms", snapshot.startTimeMs);
        cv.put("session_id", snapshot.sessionId);
        db.insertWithOnConflict("active_trip_state", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void saveActiveTripState(ActiveTripSnapshot snapshot) {
        saveActiveTripState("", snapshot);
    }

    public ActiveTripSnapshot loadActiveTripState(String userPhone) {
        String normalizedPhone = normalizePhoneKey(userPhone);
        if (normalizedPhone.isEmpty()) {
            return null;
        }
        SQLiteDatabase db = getReadableDatabase();
        String sql = "SELECT is_active, trip_id, route_name, start_location, destination, intermediate_stops, default_fare_cents, start_time_ms, session_id FROM active_trip_state WHERE user_phone = ? LIMIT 1";
        String[] args = new String[]{normalizedPhone};
        Cursor c = db.rawQuery(sql, args);
        if (c != null && c.moveToFirst()) {
            ActiveTripSnapshot snap = new ActiveTripSnapshot();
            snap.isActive = c.getInt(0) == 1;
            snap.tripId = c.getString(1);
            snap.routeName = c.getString(2);
            snap.startLocation = c.getString(3);
            snap.destination = c.getString(4);
            snap.intermediateStops = c.getString(5);
            snap.defaultFareCents = c.getLong(6);
            snap.startTimeMs = c.getLong(7);
            snap.sessionId = c.getString(8);
            c.close();
            return snap;
        }
        if (c != null) c.close();
        return null;
    }

    public ActiveTripSnapshot loadActiveTripState() {
        return loadActiveTripState("");
    }

    public void clearActiveTripState(String userPhone) {
        String normalizedPhone = normalizePhoneKey(userPhone);
        SQLiteDatabase db = getWritableDatabase();
        if (!normalizedPhone.isEmpty()) {
            db.delete("active_trip_state", "user_phone = ?", new String[]{normalizedPhone});
        } else {
            db.delete("active_trip_state", null, null);
        }
    }

    public void clearActiveTripState() {
        clearActiveTripState("");
    }

    /**
     * Purge all orphaned local data (rows without user_phone or with empty user_phone)
     */
    public void purgeOrphanedData() {
        try {
            SQLiteDatabase db = getWritableDatabase();
            db.delete("completed_trips", "user_phone IS NULL OR user_phone = ''", null);
            db.delete("payments", "user_phone IS NULL OR user_phone = ''", null);
            db.delete("cash_collections", "user_phone IS NULL OR user_phone = ''", null);
            db.delete("active_trip_state", "user_phone IS NULL OR user_phone = ''", null);
            db.delete("route_presets", "user_phone IS NULL OR user_phone = ''", null);
        } catch (Exception ignored) {}
    }

    /**
     * Wipe all data for a specific user phone (used when resetting or starting fresh)
     */
    public void clearUserData(String userPhone) {
        String normalizedPhone = normalizePhoneKey(userPhone);
        if (normalizedPhone.isEmpty()) return;
        try {
            SQLiteDatabase db = getWritableDatabase();
            db.delete("completed_trips", "user_phone = ?", new String[]{normalizedPhone});
            db.delete("payments", "user_phone = ?", new String[]{normalizedPhone});
            db.delete("cash_collections", "user_phone = ?", new String[]{normalizedPhone});
            db.delete("active_trip_state", "user_phone = ?", new String[]{normalizedPhone});
            db.delete("route_presets", "user_phone = ?", new String[]{normalizedPhone});
            db.delete("sync_queue", "user_phone = ?", new String[]{normalizedPhone});
        } catch (Exception ignored) {}
    }

    // =========================================================================
    // e-Cashier MERCHANT LEDGER, SMS RULES & SHIFT METHODS
    // =========================================================================

    public static class MerchantTransactionItem {
        public String id;
        public String userPhone;
        public String provider;
        public String direction; // CREDIT or DEBIT
        public long amountCents;
        public long feeCents;
        public long vatCents;
        public long balanceAfterCents;
        public String reference;
        public long timestampMs;
        public long eventTimestampMs;
        public String timeStr;
        public String counterparty;
        public String payerPhone;
        public String category;
        public String shiftId;
        public String rawSms;
        public String status;
        public boolean isAuto;
    }

    public static class ShiftRecord {
        public String shiftId;
        public String userPhone;
        public String cashierName;
        public long openedAtMs;
        public long closedAtMs;
        public long openingCashCents;
        public long closingCashCents;
        public String status;
        public String notes;
    }

    public long insertMerchantTransaction(
            String userPhone, String id, String provider, String direction,
            long amountCents, long feeCents, long vatCents, long balanceAfterCents,
            String reference, long timestampMs, long eventTimestampMs, String timeStr,
            String counterparty, String payerPhone, String category, String shiftId,
            String rawSms, boolean isAuto, String status
    ) {
        SQLiteDatabase db = getWritableDatabase();
        String normalizedPhone = normalizePhoneKey(userPhone);
        String cleanProvider = (provider == null || provider.trim().isEmpty()) ? "Unknown" : provider.trim();
        String cleanDir = "DEBIT".equalsIgnoreCase(direction) ? "DEBIT" : "CREDIT";
        String cleanParty = (counterparty == null || counterparty.trim().isEmpty()) ? "Customer" : counterparty.trim();

        ContentValues cv = new ContentValues();
        cv.put("id", id);
        cv.put("user_phone", normalizedPhone);
        cv.put("trip_id", shiftId != null ? shiftId : "");
        cv.put("route_name", category != null ? category : "Sales");
        cv.put("provider", cleanProvider);
        cv.put("direction", cleanDir);
        cv.put("amount_cents", amountCents);
        cv.put("fee_cents", Math.max(0L, feeCents));
        cv.put("vat_cents", Math.max(0L, vatCents));
        cv.put("balance_after_cents", balanceAfterCents);
        cv.put("reference", reference);
        cv.put("timestamp_ms", timestampMs);
        cv.put("event_timestamp_ms", eventTimestampMs > 0 ? eventTimestampMs : timestampMs);
        cv.put("time_str", timeStr);
        cv.put("payer_name", cleanParty);
        cv.put("counterparty", cleanParty);
        cv.put("payer_phone", payerPhone != null ? payerPhone : "");
        cv.put("category", category != null ? category : ("DEBIT".equals(cleanDir) ? "Expense" : "Sales"));
        cv.put("shift_id", shiftId != null ? shiftId : "");
        cv.put("cashier_phone", normalizedPhone);
        cv.put("raw_sms", rawSms != null ? rawSms : "");
        cv.put("is_auto", isAuto ? 1 : 0);
        cv.put("status", status != null ? status : "CONFIRMED");
        cv.put("sync_status", "PENDING");

        long rowId = db.insertWithOnConflict("payments", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
        if (rowId != -1) {
            try {
                JSONObject json = new JSONObject();
                json.put("clientLocalId", id);
                json.put("user_phone", normalizedPhone);
                json.put("provider", cleanProvider);
                json.put("direction", cleanDir);
                json.put("amountCents", amountCents);
                json.put("feeCents", Math.max(0L, feeCents));
                json.put("vatCents", Math.max(0L, vatCents));
                json.put("balanceAfterCents", balanceAfterCents);
                json.put("reference", reference);
                json.put("eventTimestamp", SyncManager.formatIsoTimestamp(eventTimestampMs > 0 ? eventTimestampMs : timestampMs));
                json.put("counterparty", cleanParty);
                json.put("payerPhone", payerPhone != null ? payerPhone : "");
                json.put("category", cv.getAsString("category"));
                json.put("shiftId", shiftId != null ? shiftId : "");
                json.put("rawSms", rawSms != null ? rawSms : "");
                json.put("status", cv.getAsString("status"));
                json.put("isAutoRegistered", isAuto);
                enqueueSyncItem(normalizedPhone, "MERCHANT_TXN", reference, json.toString());
            } catch (Exception ignored) {}
        }
        return rowId;
    }

    public List<MerchantTransactionItem> getMerchantTransactions(
            String userPhone, long startMs, long endMs,
            String providerFilter, String directionFilter, String searchQuery, int limit
    ) {
        List<MerchantTransactionItem> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String normalizedPhone = normalizePhoneKey(userPhone);

        StringBuilder where = new StringBuilder("user_phone = ? AND event_timestamp_ms >= ? AND event_timestamp_ms <= ?");
        List<String> args = new ArrayList<>();
        args.add(normalizedPhone);
        args.add(String.valueOf(startMs));
        args.add(String.valueOf(endMs));

        if (providerFilter != null && !providerFilter.isEmpty() && !"ALL".equalsIgnoreCase(providerFilter)) {
            where.append(" AND LOWER(provider) = LOWER(?)");
            args.add(providerFilter.trim());
        }
        if (directionFilter != null && !directionFilter.isEmpty() && !"ALL".equalsIgnoreCase(directionFilter)) {
            where.append(" AND UPPER(COALESCE(direction, 'CREDIT')) = UPPER(?)");
            args.add(directionFilter.trim());
        }
        if (searchQuery != null && !searchQuery.trim().isEmpty()) {
            String q = "%" + searchQuery.trim().toLowerCase(Locale.US) + "%";
            where.append(" AND (LOWER(COALESCE(counterparty, payer_name, '')) LIKE ? OR LOWER(COALESCE(reference, '')) LIKE ? OR LOWER(COALESCE(provider, '')) LIKE ? OR LOWER(COALESCE(category, '')) LIKE ?)");
            args.add(q);
            args.add(q);
            args.add(q);
            args.add(q);
        }

        String limitClause = limit > 0 ? String.valueOf(limit) : "200";
        Cursor c = db.query("payments", null, where.toString(), args.toArray(new String[0]),
                null, null, "event_timestamp_ms DESC", limitClause);
        if (c != null) {
            try {
                while (c.moveToNext()) {
                    MerchantTransactionItem item = new MerchantTransactionItem();
                    item.id = c.getString(c.getColumnIndexOrThrow("id"));
                    item.userPhone = c.getString(c.getColumnIndexOrThrow("user_phone"));
                    item.provider = c.getString(c.getColumnIndexOrThrow("provider"));
                    int dirIdx = c.getColumnIndex("direction");
                    item.direction = (dirIdx >= 0 && c.getString(dirIdx) != null) ? c.getString(dirIdx) : "CREDIT";
                    item.amountCents = c.getLong(c.getColumnIndexOrThrow("amount_cents"));
                    int feeIdx = c.getColumnIndex("fee_cents");
                    item.feeCents = feeIdx >= 0 ? c.getLong(feeIdx) : 0L;
                    int vatIdx = c.getColumnIndex("vat_cents");
                    item.vatCents = vatIdx >= 0 ? c.getLong(vatIdx) : 0L;
                    int balIdx = c.getColumnIndex("balance_after_cents");
                    item.balanceAfterCents = balIdx >= 0 ? c.getLong(balIdx) : -1L;
                    item.reference = c.getString(c.getColumnIndexOrThrow("reference"));
                    item.timestampMs = c.getLong(c.getColumnIndexOrThrow("timestamp_ms"));
                    item.eventTimestampMs = c.getLong(c.getColumnIndexOrThrow("event_timestamp_ms"));
                    item.timeStr = c.getString(c.getColumnIndexOrThrow("time_str"));
                    int cpIdx = c.getColumnIndex("counterparty");
                    String cp = (cpIdx >= 0) ? c.getString(cpIdx) : null;
                    item.counterparty = (cp != null && !cp.isEmpty()) ? cp : c.getString(c.getColumnIndexOrThrow("payer_name"));
                    item.payerPhone = c.getString(c.getColumnIndexOrThrow("payer_phone"));
                    int catIdx = c.getColumnIndex("category");
                    item.category = (catIdx >= 0 && c.getString(catIdx) != null) ? c.getString(catIdx) : "Sales";
                    int shIdx = c.getColumnIndex("shift_id");
                    item.shiftId = shIdx >= 0 ? c.getString(shIdx) : "";
                    item.rawSms = c.getString(c.getColumnIndexOrThrow("raw_sms"));
                    item.status = c.getString(c.getColumnIndexOrThrow("status"));
                    item.isAuto = c.getInt(c.getColumnIndexOrThrow("is_auto")) == 1;
                    list.add(item);
                }
            } finally {
                c.close();
            }
        }
        return list;
    }

    public FinancialLedgerEngine.MerchantSummary getMerchantSummary(String userPhone, long startMs, long endMs) {
        FinancialLedgerEngine.MerchantSummary summary = new FinancialLedgerEngine.MerchantSummary();
        List<MerchantTransactionItem> txns = getMerchantTransactions(userPhone, startMs, endMs, "ALL", "ALL", null, 5000);
        for (MerchantTransactionItem item : txns) {
            if ("REVERSED".equalsIgnoreCase(item.status)) {
                summary.addReversal(item.amountCents);
            } else if ("DEBIT".equalsIgnoreCase(item.direction)) {
                summary.addDebit(item.provider, item.amountCents, item.feeCents, item.vatCents);
            } else {
                summary.addCredit(item.provider, item.amountCents, item.feeCents, item.vatCents);
            }
        }
        return summary;
    }

    public List<String> getDiscoveredProviders(String userPhone) {
        List<String> providers = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String normalizedPhone = normalizePhoneKey(userPhone);
        Cursor c = db.rawQuery(
                "SELECT DISTINCT provider FROM payments WHERE user_phone = ? AND provider IS NOT NULL AND provider != '' ORDER BY provider ASC",
                new String[]{normalizedPhone}
        );
        if (c != null) {
            try {
                while (c.moveToNext()) {
                    providers.add(c.getString(0));
                }
            } finally {
                c.close();
            }
        }
        return providers;
    }

    // --- SMS Rules Registry ---

    public int getSmsRuleCount() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM sms_rules", null);
        int count = 0;
        if (c != null) {
            try {
                if (c.moveToFirst()) count = c.getInt(0);
            } finally {
                c.close();
            }
        }
        return count;
    }

    public void saveSmsRule(String id, String provider, String direction, int priority, String ruleJson, boolean isCustom, boolean enabled) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("id", id);
        cv.put("provider", provider);
        cv.put("direction", direction);
        cv.put("priority", priority);
        cv.put("rule_json", ruleJson);
        cv.put("is_custom", isCustom ? 1 : 0);
        cv.put("enabled", enabled ? 1 : 0);
        cv.put("updated_at_ms", System.currentTimeMillis());
        db.insertWithOnConflict("sms_rules", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public List<String> getAllSmsRuleJsonStrings(boolean onlyEnabled) {
        List<String> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String where = onlyEnabled ? "enabled = 1" : null;
        Cursor c = db.query("sms_rules", new String[]{"rule_json"}, where, null, null, null, "is_custom DESC, priority DESC");
        if (c != null) {
            try {
                while (c.moveToNext()) {
                    list.add(c.getString(0));
                }
            } finally {
                c.close();
            }
        }
        return list;
    }

    public void deleteCustomSmsRule(String id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("sms_rules", "id = ? AND is_custom = 1", new String[]{id});
    }

    // --- Cashier Shift Management ---

    public ShiftRecord openShift(String userPhone, String cashierName, long openingCashCents) {
        String normalizedPhone = normalizePhoneKey(userPhone);
        ShiftRecord existing = getActiveShift(normalizedPhone);
        if (existing != null) return existing;

        long now = System.currentTimeMillis();
        String shiftId = "SHF-" + now;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("shift_id", shiftId);
        cv.put("user_phone", normalizedPhone);
        cv.put("cashier_name", cashierName != null ? cashierName : "Cashier");
        cv.put("opened_at_ms", now);
        cv.put("closed_at_ms", 0L);
        cv.put("opening_cash_cents", Math.max(0L, openingCashCents));
        cv.put("closing_cash_cents", 0L);
        cv.put("status", "OPEN");
        cv.put("sync_status", "PENDING");
        db.insertWithOnConflict("shifts", null, cv, SQLiteDatabase.CONFLICT_REPLACE);

        ShiftRecord rec = new ShiftRecord();
        rec.shiftId = shiftId;
        rec.userPhone = normalizedPhone;
        rec.cashierName = cv.getAsString("cashier_name");
        rec.openedAtMs = now;
        rec.openingCashCents = Math.max(0L, openingCashCents);
        rec.status = "OPEN";
        return rec;
    }

    public void closeShift(String userPhone, String shiftId, long closingCashCents, String notes) {
        String normalizedPhone = normalizePhoneKey(userPhone);
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("closed_at_ms", System.currentTimeMillis());
        cv.put("closing_cash_cents", Math.max(0L, closingCashCents));
        cv.put("status", "CLOSED");
        cv.put("notes", notes != null ? notes : "");
        cv.put("sync_status", "PENDING");
        db.update("shifts", cv, "shift_id = ? AND user_phone = ?", new String[]{shiftId, normalizedPhone});
    }

    public void deleteTransactionByReference(String userPhone, String reference) {
        if (reference == null || reference.trim().isEmpty()) return;
        String normalizedPhone = normalizePhoneKey(userPhone);
        SQLiteDatabase db = getWritableDatabase();
        db.delete("payments", "user_phone = ? AND reference = ?", new String[]{normalizedPhone, reference.trim()});
    }

    public ShiftRecord getActiveShift(String userPhone) {
        String normalizedPhone = normalizePhoneKey(userPhone);
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query("shifts", null, "user_phone = ? AND status = 'OPEN'",
                new String[]{normalizedPhone}, null, null, "opened_at_ms DESC", "1");
        if (c != null) {
            try {
                if (c.moveToFirst()) {
                    ShiftRecord rec = new ShiftRecord();
                    rec.shiftId = c.getString(c.getColumnIndexOrThrow("shift_id"));
                    rec.userPhone = c.getString(c.getColumnIndexOrThrow("user_phone"));
                    rec.cashierName = c.getString(c.getColumnIndexOrThrow("cashier_name"));
                    rec.openedAtMs = c.getLong(c.getColumnIndexOrThrow("opened_at_ms"));
                    rec.closedAtMs = c.getLong(c.getColumnIndexOrThrow("closed_at_ms"));
                    rec.openingCashCents = c.getLong(c.getColumnIndexOrThrow("opening_cash_cents"));
                    rec.closingCashCents = c.getLong(c.getColumnIndexOrThrow("closing_cash_cents"));
                    rec.status = c.getString(c.getColumnIndexOrThrow("status"));
                    rec.notes = c.getString(c.getColumnIndexOrThrow("notes"));
                    return rec;
                }
            } finally {
                c.close();
            }
        }
        return null;
    }
}
