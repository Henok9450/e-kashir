package et.ekashir.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Owner-to-Cashier Real-Time Relay & Privacy Filter Manager.
 *
 * - Owner phone: relays only sanitized CREDIT payment confirmations (never balances or raw SMS),
 *   respecting Shop Relay ON/PAUSED toggle, Allowed Providers filter, and Personal Senders exclusion list.
 * - Cashier phone: polls /relay/pending in real time, records incoming shop credits into the local
 *   Daily Register, triggers Voice Confirmation, and removes any transaction marked as Personal by Owner.
 */
public class RelayManager {

    public interface RelayListener {
        void onRelayPaymentArrived(String provider, long amountCents, String counterparty);
        void onRelayRetracted(String reference);
    }

    private static final String PREF = "e-CashierPrefs";
    private static final String KEY_RELAY_ENABLED = "shop_relay_enabled";
    private static final String KEY_ALLOWED_PROVIDERS = "shop_relay_allowed_providers";
    private static final String KEY_PERSONAL_SENDERS = "shop_relay_personal_senders";
    private static final String KEY_LAST_RELAY_MS = "cashier_last_relay_ms";
    private static final String KEY_PAIRED_SHOP_NAME = "relay_paired_shop_name";
    private static final String KEY_OWNER_SHOP_CODE = "relay_owner_shop_code";

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static RelayManager sInstance;

    private boolean isPolling = false;
    private RelayListener listener;
    private Runnable pollRunnable;

    public static synchronized RelayManager getInstance() {
        if (sInstance == null) {
            sInstance = new RelayManager();
        }
        return sInstance;
    }

    public boolean isShopRelayEnabled(Context ctx) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY_RELAY_ENABLED, true);
    }

    public void setShopRelayEnabled(Context ctx, boolean enabled) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(KEY_RELAY_ENABLED, enabled).apply();
    }

    public String getAllowedProvidersCsv(Context ctx) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_ALLOWED_PROVIDERS, "");
    }

    public void setAllowedProvidersCsv(Context ctx, String csv) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_ALLOWED_PROVIDERS, csv != null ? csv.trim() : "").apply();
    }

    public String getOwnerShopCode(Context ctx) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_OWNER_SHOP_CODE, "");
    }

    public void setOwnerShopCode(Context ctx, String code) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_OWNER_SHOP_CODE, code != null ? code : "").apply();
    }

    public String getPairedShopName(Context ctx) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_PAIRED_SHOP_NAME, "");
    }

    public void setPairedShopName(Context ctx, String name) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_PAIRED_SHOP_NAME, name != null ? name : "").apply();
    }

    public boolean isPersonalSender(Context ctx, String counterparty) {
        if (TextUtils.isEmpty(counterparty)) return false;
        String clean = counterparty.trim().toLowerCase(Locale.US);
        if ("customer".equals(clean) || "walk-in customer".equals(clean)) return false;
        Set<String> set = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getStringSet(KEY_PERSONAL_SENDERS, null);
        return set != null && set.contains(clean);
    }

    public void addPersonalSender(Context ctx, String counterparty) {
        if (TextUtils.isEmpty(counterparty)) return;
        String clean = counterparty.trim().toLowerCase(Locale.US);
        if ("customer".equals(clean) || "walk-in customer".equals(clean)) return;
        SharedPreferences sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        Set<String> existing = sp.getStringSet(KEY_PERSONAL_SENDERS, new HashSet<String>());
        Set<String> updated = new HashSet<>(existing);
        updated.add(clean);
        sp.edit().putStringSet(KEY_PERSONAL_SENDERS, updated).apply();
    }

    private boolean isProviderAllowed(Context ctx, String provider) {
        String csv = getAllowedProvidersCsv(ctx);
        if (TextUtils.isEmpty(csv)) return true; // Empty means all providers allowed
        String pLower = provider != null ? provider.trim().toLowerCase(Locale.US) : "";
        for (String part : csv.split(",")) {
            String clean = part.trim().toLowerCase(Locale.US);
            if (!clean.isEmpty() && pLower.contains(clean)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Called on Owner phone when a CREDIT SMS is parsed.
     * Publishes ONLY sanitized payment confirmation (no balance, no raw SMS).
     */
    public void maybeRelayCreditAsync(final Context ctx, final String provider, final long amountCents,
                                      final String counterparty, final String reference, final long eventTs) {
        final Context appCtx = ctx.getApplicationContext();
        SharedPreferences sp = appCtx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String role = sp.getString("merchantRole", "OWNER");
        if (!"OWNER".equalsIgnoreCase(role)) return;
        if (!isShopRelayEnabled(appCtx)) return;
        if (!isProviderAllowed(appCtx, provider)) return;
        if (isPersonalSender(appCtx, counterparty)) return;

        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject payload = new JSONObject();
                    payload.put("provider", provider);
                    payload.put("amountCents", amountCents);
                    payload.put("counterparty", counterparty);
                    payload.put("reference", reference);
                    payload.put("eventTimestampMs", eventTs);
                    SupabaseClient.getInstance().publishRelayPayment(appCtx, payload.toString());
                } catch (Exception ignored) {}
            }
        });
    }

    public void markAsPersonalAndRetractAsync(final Context ctx, final String userPhone,
                                              final String counterparty, final String reference,
                                              final Runnable onUiDone) {
        final Context appCtx = ctx.getApplicationContext();
        addPersonalSender(appCtx, counterparty);
        LocalDatabaseHelper.getInstance(appCtx).deleteTransactionByReference(userPhone, reference);

        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                SupabaseClient.getInstance().retractRelayPayment(appCtx, reference);
                if (onUiDone != null) {
                    MAIN.post(onUiDone);
                }
            }
        });
    }

    public void startCashierPolling(final Context ctx, final RelayListener relayListener) {
        this.listener = relayListener;
        final Context appCtx = ctx.getApplicationContext();
        SharedPreferences sp = appCtx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String role = sp.getString("merchantRole", "OWNER");
        if (!"CASHIER".equalsIgnoreCase(role)) {
            stopCashierPolling();
            return;
        }
        if (isPolling) return;
        isPolling = true;

        pollRunnable = new Runnable() {
            @Override
            public void run() {
                if (!isPolling) return;
                EXECUTOR.execute(new Runnable() {
                    @Override
                    public void run() {
                        pollOnce(appCtx);
                    }
                });
                MAIN.postDelayed(this, 4000);
            }
        };
        MAIN.post(pollRunnable);
    }

    public void stopCashierPolling() {
        isPolling = false;
        if (pollRunnable != null) {
            MAIN.removeCallbacks(pollRunnable);
            pollRunnable = null;
        }
    }

    private void pollOnce(final Context appCtx) {
        SharedPreferences sp = appCtx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String userPhone = sp.getString("userPhone", "");
        String userLang = sp.getString("userLanguage", "AM");
        if (TextUtils.isEmpty(userPhone)) return;

        long sinceMs = sp.getLong(KEY_LAST_RELAY_MS, 0L);
        SupabaseClient.ApiResponse resp = SupabaseClient.getInstance().fetchPendingRelayEvents(appCtx, sinceMs);
        if (!resp.isSuccess || TextUtils.isEmpty(resp.body)) return;

        try {
            JSONObject json = new JSONObject(resp.body);
            JSONArray events = json.optJSONArray("events");
            if (events == null || events.length() == 0) return;

            LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(appCtx);
            long maxUpdatedMs = sinceMs;

            for (int i = 0; i < events.length(); i++) {
                JSONObject ev = events.getJSONObject(i);
                long updatedAtMs = ev.optLong("updatedAtMs", 0L);
                if (updatedAtMs > maxUpdatedMs) maxUpdatedMs = updatedAtMs;

                final String ref = ev.optString("reference", "");
                boolean retracted = ev.optBoolean("retracted", false);
                if (retracted) {
                    db.deleteTransactionByReference(userPhone, ref);
                    if (listener != null) {
                        MAIN.post(new Runnable() {
                            @Override public void run() { listener.onRelayRetracted(ref); }
                        });
                    }
                    continue;
                }

                if (TextUtils.isEmpty(ref) || db.isReferenceProcessed(ref)) continue;

                final String provider = ev.optString("provider", "Digital");
                final long amountCents = ev.optLong("amountCents", 0L);
                final String counterparty = ev.optString("counterparty", "Customer");
                long eventTs = ev.optLong("eventTimestampMs", System.currentTimeMillis());
                if (amountCents <= 0) continue;

                String timeStr = new SimpleDateFormat("hh:mm a", Locale.US).format(new Date(eventTs));
                LocalDatabaseHelper.ShiftRecord activeShift = db.getActiveShift(userPhone);
                String shiftId = activeShift != null ? activeShift.shiftId : ("RELAY-" + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(eventTs)));
                String txnId = "RLY-" + System.currentTimeMillis() + "-" + i;

                db.insertMerchantTransaction(
                        userPhone, txnId, provider, "CREDIT",
                        amountCents, 0L, 0L, -1L,
                        ref, System.currentTimeMillis(), eventTs, timeStr,
                        counterparty, "", "Relayed Sale", shiftId,
                        "", true, "CONFIRMED"
                );

                try {
                    Vibrator v = (Vibrator) appCtx.getSystemService(Context.VIBRATOR_SERVICE);
                    if (v != null) v.vibrate(250);
                } catch (Exception ignored) {}

                VoiceAnnouncementManager.getInstance(appCtx).enqueuePaymentAnnouncement(
                        ref, amountCents, counterparty, provider, true, userLang
                );

                if (listener != null) {
                    MAIN.post(new Runnable() {
                        @Override public void run() { listener.onRelayPaymentArrived(provider, amountCents, counterparty); }
                    });
                }
            }

            if (maxUpdatedMs > sinceMs) {
                sp.edit().putLong(KEY_LAST_RELAY_MS, maxUpdatedMs).apply();
            }
        } catch (Exception ignored) {}
    }
}
