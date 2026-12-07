package et.ekashir.app;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * e-Cashier Offline-First Synchronization Engine
 * Connects the Android SQLite database with the central cloud database
 * via the NestJS REST API.
 *
 * Architecture:
 * Android SQLite -> NestJS REST API (:4000/api/v1/sync) -> Prisma ORM -> Supabase PostgreSQL
 *
 * Guarantees:
 * 1. 100% offline functionality: app works perfectly with zero network connectivity
 * 2. Guaranteed durability: all records saved locally in SQLite before queueing
 * 3. Idempotent background upload: repeated sync attempts never duplicate records
 * 4. Exponential backoff and retry on transient network failures
 * 5. Full cloud history pull on login or device replacement
 */
public class SyncManager {

    public interface SyncListener {
        void onSyncStatusChanged(boolean isSyncing, int pendingCount, String lastError);
    }

    private static final ExecutorService SYNC_EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final AtomicBoolean IS_SYNCING = new AtomicBoolean(false);

    private static SyncManager sInstance;
    private SyncListener mListener;

    public static synchronized SyncManager getInstance() {
        if (sInstance == null) {
            sInstance = new SyncManager();
        }
        return sInstance;
    }

    public void setListener(SyncListener listener) {
        this.mListener = listener;
    }

    public boolean isOnline(Context context) {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            NetworkInfo net = cm.getActiveNetworkInfo();
            return net != null && net.isConnected();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Trigger background synchronization of all pending records.
     * Safe to call at any time from UI or background events.
     */
    public void triggerSync(final Context context) {
        if (!isOnline(context)) {
            notifyStatus(context, "Device offline. Changes saved locally.");
            return;
        }

        if (IS_SYNCING.compareAndSet(false, true)) {
            SYNC_EXECUTOR.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        performSyncInternal(context.getApplicationContext());
                    } finally {
                        IS_SYNCING.set(false);
                    }
                }
            });
        }
    }

    private void performSyncInternal(Context context) {
        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(context);
        SupabaseClient client = SupabaseClient.getInstance();

        if (!client.isSyncEnabled(context)) {
            notifyStatus(context, "Updates paused.");
            return;
        }

        notifyStatus(context, null);

        // Fetch batch of pending items from local SQLite queue
        List<LocalDatabaseHelper.SyncQueueItem> pendingItems = db.getPendingSyncQueue(50);
        if (pendingItems.isEmpty()) {
            pullRemoteSmsRules(context, client);
            notifyStatus(context, null);
            return;
        }

        try {
            JSONArray paymentsArr = new JSONArray();
            JSONArray tripsArr = new JSONArray();
            JSONArray cashArr = new JSONArray();
            JSONArray routePresetsArr = new JSONArray();
            JSONArray expensesArr = new JSONArray();
            JSONObject profileObj = null;
            List<LocalDatabaseHelper.SyncQueueItem> batchQueue = new ArrayList<>();

            for (LocalDatabaseHelper.SyncQueueItem item : pendingItems) {
                try {
                    JSONObject payload = new JSONObject(item.payload);
                    if ("PAYMENT".equals(item.entityType)) {
                        paymentsArr.put(payload);
                        batchQueue.add(item);
                    } else if ("TRIP".equals(item.entityType)) {
                        tripsArr.put(payload);
                        batchQueue.add(item);
                    } else if ("CASH".equals(item.entityType)) {
                        cashArr.put(payload);
                        batchQueue.add(item);
                    } else if ("ROUTE_PRESET".equals(item.entityType)) {
                        routePresetsArr.put(payload);
                        batchQueue.add(item);
                    } else if ("EXPENSE".equals(item.entityType)) {
                        expensesArr.put(payload);
                        batchQueue.add(item);
                    } else if ("PROFILE".equals(item.entityType)) {
                        profileObj = payload;
                        batchQueue.add(item);
                    } else if ("SMS_RULE".equals(item.entityType)) {
                        // Share sanitized rule template only (no raw SMS)
                        SupabaseClient.ApiResponse ruleResp = client.pushSmsRule(context, item.payload);
                        if (ruleResp.isSuccess) {
                            db.markSyncQueueItemSuccess(item.id);
                        }
                    }
                } catch (Exception ignored) {
                    db.markSyncQueueItemFailed(item.id, "Malformed JSON payload");
                }
            }

            if (batchQueue.isEmpty()) {
                pullRemoteSmsRules(context, client);
                notifyStatus(context, null);
                return;
            }

            JSONObject batchRequest = new JSONObject();
            batchRequest.put("payments", paymentsArr);
            batchRequest.put("trips", tripsArr);
            batchRequest.put("cashCollections", cashArr);
            if (routePresetsArr.length() > 0) {
                batchRequest.put("routePresets", routePresetsArr);
            }
            if (expensesArr.length() > 0) {
                batchRequest.put("expenses", expensesArr);
            }
            if (profileObj != null) {
                batchRequest.put("profile", profileObj);
            }

            SupabaseClient.ApiResponse resp = client.pushSyncBatch(context, batchRequest.toString());

            if (resp.isSuccess) {
                for (LocalDatabaseHelper.SyncQueueItem item : batchQueue) {
                    db.markSyncQueueItemSuccess(item.id);
                    if ("PAYMENT".equals(item.entityType)) {
                        db.markPaymentSynced(item.entityId);
                    } else if ("TRIP".equals(item.entityType)) {
                        db.markTripSynced(item.entityId);
                    }
                }
            } else {
                for (LocalDatabaseHelper.SyncQueueItem item : batchQueue) {
                    db.markSyncQueueItemFailed(item.id, resp.errorMessage);
                }
            }
        } catch (Exception e) {
            for (LocalDatabaseHelper.SyncQueueItem item : pendingItems) {
                db.markSyncQueueItemFailed(item.id, e.getMessage());
            }
        }

        pullRemoteSmsRules(context, client);

        int remainingPending = db.getPendingSyncCount();
        notifyStatus(context, remainingPending > 0 ? (remainingPending + " records pending") : null);
    }

    private void pullRemoteSmsRules(Context context, SupabaseClient client) {
        try {
            SupabaseClient.ApiResponse rulesResp = client.fetchSmsRules(context);
            if (rulesResp.isSuccess && rulesResp.body != null) {
                JSONObject json = new JSONObject(rulesResp.body);
                JSONArray rules = json.optJSONArray("rules");
                if (rules != null && rules.length() > 0) {
                    DynamicSmsParserEngine.upsertRemoteRules(context, rules);
                }
            }
        } catch (Exception ignored) {}
    }

    /**
     * Download cloud historical records for this driver and merge into local SQLite.
     * Essential for device replacement or multi-device access.
     */
    public void fetchAndMergeCloudHistory(final Context context, final Runnable onComplete) {
        if (!isOnline(context)) {
            if (onComplete != null) onComplete.run();
            return;
        }

        SYNC_EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    SupabaseClient client = SupabaseClient.getInstance();
                    LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(context);

                    SupabaseClient.ApiResponse pullResp = client.pullCloudHistory(context);
                    if (pullResp.isSuccess && pullResp.body != null) {
                        String userPhone = context.getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE).getString("userPhone", "");
                        JSONObject pullData = new JSONObject(pullResp.body);
                        SimpleDateFormat isoSdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
                        isoSdf.setTimeZone(TimeZone.getTimeZone("UTC"));

                        // 1. Process Transactions (Payments)
                        JSONArray txns = pullData.optJSONArray("payments");
                        if (txns != null) {
                            for (int i = 0; i < txns.length(); i++) {
                                JSONObject obj = txns.getJSONObject(i);
                                String ref = obj.optString("providerTransactionRef", obj.optString("provider_transaction_ref"));
                                if (ref != null && !ref.isEmpty() && !db.isReferenceProcessed(ref)) {
                                    String id = obj.optString("id", "TXN-" + System.currentTimeMillis());
                                    String tripId = obj.optString("tripBusinessId", obj.optString("trip_business_id", ""));
                                    String route = obj.optString("routeName", obj.optString("route_name", "Corridor"));
                                    String provider = obj.optString("providerName", obj.optString("provider", "Telebirr"));
                                    long amount = obj.optLong("amountCents", obj.optLong("amount_cents", 15000));
                                    String timeStr = obj.optString("timeStr", obj.optString("time_str", "12:00 PM"));
                                    String payer = obj.optString("senderName", obj.optString("payer_name", "Passenger"));
                                    String phone = obj.optString("senderPhone", obj.optString("payer_phone", ""));
                                    String raw = obj.optString("rawMessageText", obj.optString("raw_sms", "Synced payment"));
                                    boolean isRev = obj.optBoolean("isReversed", false);
                                    String status = isRev ? "REVERSED" : "CONFIRMED";

                                    long eventMs = System.currentTimeMillis();
                                    String eventTs = obj.optString("transactionTimestamp", obj.optString("event_timestamp"));
                                    if (eventTs != null && !eventTs.isEmpty()) {
                                        try {
                                            Date d = isoSdf.parse(eventTs.substring(0, Math.min(19, eventTs.length())));
                                            if (d != null) eventMs = d.getTime();
                                        } catch (Exception ignored) {}
                                    }

                                    db.insertPayment(userPhone, id, tripId, route, provider, amount, ref, eventMs, eventMs, timeStr, payer, phone, raw, true, status);
                                    db.markPaymentSynced(ref);
                                }
                            }
                        }

                        // 2. Process Completed Trips
                        JSONArray trips = pullData.optJSONArray("trips");
                        if (trips != null) {
                            for (int i = 0; i < trips.length(); i++) {
                                JSONObject obj = trips.getJSONObject(i);
                                String tripId = obj.optString("id", obj.optString("trip_business_id"));
                                if (tripId != null && !tripId.isEmpty()) {
                                    String route = obj.optString("routeName", obj.optString("route_name", "General Route"));
                                    int duration = obj.optInt("durationMins", obj.optInt("duration_mins", 30));
                                    long telebirr = obj.optLong("telebirrCollectionCents", obj.optLong("telebirr_cents", 0));
                                    long cash = obj.optLong("cashCents", obj.optLong("cash_cents", 0));
                                    int pax = obj.optInt("passengerCount", obj.optInt("passenger_count", 0));

                                    long startMs = System.currentTimeMillis();
                                    String startTs = obj.optString("startTime", obj.optString("start_time"));
                                    if (startTs != null && !startTs.isEmpty()) {
                                        try {
                                            Date d = isoSdf.parse(startTs.substring(0, Math.min(19, startTs.length())));
                                            if (d != null) startMs = d.getTime();
                                        } catch (Exception ignored) {}
                                    }

                                    String tStatus = obj.optString("status", "COMPLETED");
                                    if ("IN_PROGRESS".equalsIgnoreCase(tStatus)) {
                                        LocalDatabaseHelper.ActiveTripSnapshot curSnap = db.loadActiveTripState(userPhone);
                                        if (curSnap == null || !curSnap.isActive) {
                                            LocalDatabaseHelper.ActiveTripSnapshot newSnap = new LocalDatabaseHelper.ActiveTripSnapshot();
                                            newSnap.isActive = true;
                                            newSnap.tripId = tripId;
                                            newSnap.routeName = route;
                                            newSnap.startTimeMs = startMs;
                                            newSnap.sessionId = "SMS-SESS-SYNC";
                                            db.saveActiveTripState(userPhone, newSnap);
                                        }
                                    } else {
                                        db.recordCompletedTrip(userPhone, tripId, route, startMs, startMs + (duration * 60000L), duration, telebirr, cash, pax);
                                        db.markTripSynced(tripId);
                                    }
                                }
                            }
                        }

                        // 3. Process Saved Route Presets (with fallback from pulled trips if routePresets empty)
                        JSONArray routesArr = pullData.optJSONArray("routePresets");
                        int restoredPresetCount = 0;
                        if (routesArr != null) {
                            for (int i = 0; i < routesArr.length(); i++) {
                                JSONObject rObj = routesArr.getJSONObject(i);
                                String rId = rObj.optString("id");
                                String rName = rObj.optString("name");
                                String rStart = rObj.optString("startLocation", rObj.optString("start_location", ""));
                                String rDest = rObj.optString("destination", "");
                                String rStops = rObj.optString("intermediateStops", rObj.optString("intermediate_stops", ""));
                                long rFare = rObj.optLong("defaultFareCents", rObj.optLong("default_fare_cents", 0));
                                boolean rFav = rObj.optBoolean("isFavorite", rObj.optBoolean("is_favorite", false));
                                int rCount = rObj.optInt("tripsCount", rObj.optInt("trips_count", 0));
                                if (rId != null && !rId.isEmpty() && rName != null && !rName.isEmpty()) {
                                    db.saveRoutePreset(userPhone, new MainActivity.RoutePresetItem(
                                            rId, rName, rStart, rDest, rStops, rFare, rFav, rCount, "Synced"
                                    ), false);
                                    restoredPresetCount++;
                                }
                            }
                        }
                        if (restoredPresetCount == 0 && trips != null && trips.length() > 0) {
                            java.util.HashSet<String> seenRouteNames = new java.util.HashSet<>();
                            for (int i = 0; i < trips.length(); i++) {
                                JSONObject tObj = trips.getJSONObject(i);
                                String rName = tObj.optString("routeName", tObj.optString("route_name", "")).trim();
                                if (rName.isEmpty() || "General Route".equalsIgnoreCase(rName) || "Unknown Route".equalsIgnoreCase(rName)) continue;
                                String key = rName.toUpperCase(Locale.US);
                                if (seenRouteNames.contains(key)) continue;
                                seenRouteNames.add(key);
                                String[] parts = rName.split("→|->");
                                String startLoc = parts.length > 0 ? parts[0].trim() : rName;
                                String destLoc = parts.length > 1 ? parts[1].trim() : rName;
                                db.saveRoutePreset(userPhone, new MainActivity.RoutePresetItem(
                                        "RT-RESTORE-" + Math.abs(key.hashCode()), rName, startLoc, destLoc, "", 0, false, 1, "Restored"
                                ), false);
                            }
                        }

                        // 4. Process Expenses
                        JSONArray expArr = pullData.optJSONArray("expenses");
                        if (expArr != null && expArr.length() > 0) {
                            String normPhone = LocalDatabaseHelper.normalizePhoneKey(userPhone);
                            String expKey = "daily_expenses_" + (normPhone.isEmpty() ? "default" : normPhone);
                            android.content.SharedPreferences sp = context.getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);
                            JSONArray localExp = new JSONArray();
                            java.util.HashSet<String> seenIds = new java.util.HashSet<>();
                            try {
                                localExp = new JSONArray(sp.getString(expKey, "[]"));
                                for (int k = 0; k < localExp.length(); k++) {
                                    String eid = localExp.getJSONObject(k).optString("id");
                                    if (!eid.isEmpty()) seenIds.add(eid);
                                }
                            } catch (Exception ignored) {}

                            SimpleDateFormat addisDateFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                            addisDateFmt.setTimeZone(FinancialLedgerEngine.TZ_ADDIS);
                            SimpleDateFormat addisTimeFmt = new SimpleDateFormat("hh:mm a", Locale.US);
                            addisTimeFmt.setTimeZone(FinancialLedgerEngine.TZ_ADDIS);

                            for (int i = 0; i < expArr.length(); i++) {
                                JSONObject eObj = expArr.getJSONObject(i);
                                String eId = eObj.optString("id");
                                if (eId.isEmpty() || seenIds.contains(eId)) continue;
                                long tsMs = System.currentTimeMillis();
                                String expTs = eObj.optString("expenseDate", "");
                                if (!expTs.isEmpty()) {
                                    try {
                                        Date d = isoSdf.parse(expTs.substring(0, Math.min(19, expTs.length())));
                                        if (d != null) tsMs = d.getTime();
                                    } catch (Exception ignored) {}
                                }
                                JSONObject item = new JSONObject();
                                item.put("id", eId);
                                item.put("dateStr", addisDateFmt.format(new Date(tsMs)));
                                item.put("timeStr", addisTimeFmt.format(new Date(tsMs)));
                                item.put("timestampMs", tsMs);
                                item.put("amountCents", eObj.optLong("amountCents", 0));
                                item.put("provider", eObj.optString("paymentMethod", "Telebirr"));
                                item.put("reference", eId);
                                item.put("recipientName", eObj.optString("notes", eObj.optString("category", "Expense")));
                                item.put("recipientPhone", "");
                                item.put("category", eObj.optString("category", "Expense"));
                                item.put("balanceAfterCents", -1L);
                                item.put("rawSms", "");
                                localExp.put(item);
                                seenIds.add(eId);
                            }
                            sp.edit().putString(expKey, localExp.toString()).commit();
                        }

                        // 5. Restore Vehicle / Profile details if missing locally
                        JSONObject profObj = pullData.optJSONObject("profile");
                        JSONArray vehArr = pullData.optJSONArray("vehicles");
                        if (profObj != null || (vehArr != null && vehArr.length() > 0)) {
                            android.content.SharedPreferences sp = context.getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);
                            android.content.SharedPreferences.Editor ed = sp.edit();
                            if (profObj != null) {
                                JSONObject dp = profObj.optJSONObject("driverProfile");
                                if (dp != null && sp.getString("userLicense", "").isEmpty()) {
                                    String lic = dp.optString("licenseNumber", "");
                                    if (!lic.isEmpty()) ed.putString("userLicense", lic);
                                }
                            }
                            if (vehArr != null && vehArr.length() > 0) {
                                JSONObject v = vehArr.getJSONObject(0);
                                String plate = v.optString("registrationNumber", "");
                                String model = (v.optString("make", "") + " " + v.optString("model", "")).trim();
                                if (!plate.isEmpty() && sp.getString("userVehiclePlate", "").isEmpty()) {
                                    ed.putString("userVehiclePlate", plate);
                                }
                                if (!model.isEmpty() && sp.getString("userVehicleModel", "").isEmpty()) {
                                    ed.putString("userVehicleModel", model);
                                }
                            }
                            ed.commit();
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    notifyStatus(context, null);
                    if (onComplete != null) {
                        MAIN_HANDLER.post(onComplete);
                    }
                }
            }
        });
    }

    private void notifyStatus(final Context context, final String error) {
        MAIN_HANDLER.post(new Runnable() {
            @Override
            public void run() {
                if (mListener != null) {
                    LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(context);
                    int pending = db.getPendingSyncCount();
                    mListener.onSyncStatusChanged(IS_SYNCING.get(), pending, error);
                }
            }
        });
    }

    public static String formatIsoTimestamp(long timeMs) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
        return sdf.format(new Date(timeMs));
    }
}
