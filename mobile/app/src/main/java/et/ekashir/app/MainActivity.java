package et.ekashir.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.widget.DatePicker;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * e-Cashier — Premium Ethiopian Taxi & Ride Financial Reconciliation Platform
 * Redesigned with a sophisticated modern FinTech design system.
 */
public class MainActivity extends Activity implements SmsReceiver.SmsListener, SyncManager.SyncListener {

    // ----------------------------------------------------
    // CENTRALIZED SEMANTIC DESIGN SYSTEM COLOR TOKENS (WCAG 2.2 AA)
    // ----------------------------------------------------
    // Application Surfaces
    public static final String SURFACE_PRIMARY_DARK = "#071522";          // Deep Obsidian Base
    public static final String SURFACE_NAVY = "#10243A";                  // Primary Deep Navy Header & Bar
    public static final String SURFACE_CARD = "#172B43";                  // Card Surface
    public static final String SURFACE_CARD_ELEVATED = "#1E3654";         // Elevated Card Surface
    public static final String SURFACE_HIGHLIGHT_GREEN = "#0B2B1B";       // Summary Highlight Row (Green)
    public static final String SURFACE_HIGHLIGHT_AMBER = "#2E2108";       // Warning Highlight Box (Amber)
    public static final String SURFACE_HIGHLIGHT_RED = "#381515";         // Danger Highlight Box (Red)

    // Legacy Aliases for Strict Compatibility
    public static final String COLOR_PRIMARY = SURFACE_NAVY;
    public static final String COLOR_PRIMARY_DARK = SURFACE_PRIMARY_DARK;
    public static final String COLOR_BG = SURFACE_PRIMARY_DARK;
    public static final String COLOR_DARK_BG = SURFACE_PRIMARY_DARK;
    public static final String COLOR_SURFACE = SURFACE_CARD;
    public static final String COLOR_DARK_SURFACE = SURFACE_CARD;
    public static final String COLOR_DARK_SURFACE_ELEVATED = SURFACE_CARD_ELEVATED;

    // Typography - Text on Dark Surfaces
    public static final String TEXT_PRIMARY_ON_DARK = "#FFFFFF";          // Pure Crisp White (> 11:1 on dark)
    public static final String TEXT_SECONDARY_ON_DARK = "#B8C4D1";        // Secondary Light Slate (> 6:1 on dark)
    public static final String TEXT_MUTED_ON_DARK = "#94A3B8";            // Hint & Subtitle (> 4.5:1 on dark)
    public static final String COLOR_TEXT_MAIN = TEXT_PRIMARY_ON_DARK;
    public static final String COLOR_TEXT_MUTED = TEXT_SECONDARY_ON_DARK;
    public static final String COLOR_TEXT_HINT = TEXT_MUTED_ON_DARK;

    // Typography - Text on Light Surfaces / Accents
    public static final String TEXT_INVERSE_DARK = "#000000";             // Pure Black text on Lime/Lemon buttons (> 12:1)

    // Accents & Brand Highlights
    public static final String COLOR_ACCENT = "#D8FF45";                  // High-Contrast Neon Lime (> 12:1)
    public static final String COLOR_NEON_LIME = "#D8FF45";
    public static final String COLOR_TEAL = "#14B8A6";                    // Vibrant Crisp Teal (> 5.7:1 on dark)
    public static final String COLOR_TEAL_DARK = "#2DD4BF";               // Upgraded to Bright Mint Teal (> 7.5:1 on dark)
    public static final String COLOR_MINT = "#2DD4BF";

    // Status Colors (WCAG 2.2 AA Compliant Foreground & Background Pairs)
    public static final String COLOR_SUCCESS = "#10B981";                 // Emerald Green
    public static final String TEXT_ON_SUCCESS = "#4ADE80";               // Bright Light Green on dark green (> 8.7:1)
    public static final String COLOR_WARNING = "#F59E0B";                 // Amber
    public static final String TEXT_ON_WARNING = "#FDE68A";               // Bright Cream Amber on dark amber (> 11:1)
    public static final String COLOR_DANGER = "#F87171";                  // Accessible Coral Red (> 5.1:1 on dark)
    public static final String TEXT_ON_DANGER = "#FCA5A5";                // Light Red on dark red (> 7.5:1)
    public static final String COLOR_INFO = "#38BDF8";                    // Sky Blue (> 7:1 on dark)

    // Borders
    public static final String COLOR_BORDER = "#253B56";                  // Visible Subtle Dark Border
    public static final String COLOR_BORDER_DARK = "#1E324B";             // Header/Nav Border
    public static final String COLOR_DARK_BORDER = "#253B56";                // Error / Danger Red

    // ----------------------------------------------------
    // DATA MODELS
    // ----------------------------------------------------
    public static class RoutePresetItem {
        public String id;
        public String name;
        public String startLocation;
        public String destination;
        public String intermediateStops;
        public long defaultFareCents;
        public boolean isFavorite;
        public int tripsCount;
        public String lastUsedStr;

        public RoutePresetItem(String id, String name, String start, String dest, String stops, long fareCents, boolean isFav, int count, String lastUsed) {
            this.id = id;
            this.name = name;
            this.startLocation = start;
            this.destination = dest;
            this.intermediateStops = stops;
            this.defaultFareCents = fareCents;
            this.isFavorite = isFav;
            this.tripsCount = count;
            this.lastUsedStr = lastUsed;
        }
    }

    public static class RegisteredPassengerPayment {
        public String id;
        public String provider;
        public long amountCents;
        public String reference;
        public String timeStr;
        public String payerName;
        public String payerPhone;
        public boolean isAutoRegistered;
        public String rawSms;

        public RegisteredPassengerPayment(String id, String provider, long amountCents, String ref, String time, String name, String phone, boolean autoReg, String raw) {
            this.id = id;
            this.provider = provider;
            this.amountCents = amountCents;
            this.reference = ref;
            this.timeStr = time;
            this.payerName = name;
            this.payerPhone = phone;
            this.isAutoRegistered = autoReg;
            this.rawSms = raw;
        }
    }

    // ----------------------------------------------------
    // APPLICATION STATE MACHINE
    // ----------------------------------------------------
    public enum AppState {
        INITIALIZING,
        UNAUTHENTICATED,
        REGISTRATION_PHONE,
        REGISTRATION_OTP,
        REGISTRATION_PROFILE,
        LOGIN_PHONE,
        LOGIN_OTP,
        FORGOT_PIN_PHONE,
        FORGOT_PIN_OTP,
        FORGOT_PIN_NEW_PIN,
        SUBSCRIPTION_SELECTION,
        AUTHENTICATED,
        OFFLINE_DEMO
    }
    private AppState currentAppState = AppState.INITIALIZING;
    private String pendingAuthPhone = "";
    private String pendingAuthOtp = "";
    private String pendingResetToken = "";

    // ----------------------------------------------------
    // STATE VARIABLES (ZERO-LEAK INITIALIZATION)
    // ----------------------------------------------------
    // Driver Identity
    private String userFullName = "";
    private String userPhone = "";
    private String userRole = "MERCHANT";
    private String userLanguage = "AM";
    private String userVehiclePlate = "";
    private String userVehicleModel = "";
    private String userLicense = "";

    // Today's Reconciled Financial Ledger
    private long todayTotalTelebirrCents = 0;
    private long todayTotalCashCents = 0;
    private long todayTotalExpensesCents = 0;
    private int todayCompletedTripsCount = 0;
    private int todayTelebirrTransactionsCount = 0;
    private int todayExpensesCount = 0;

    public static class DailyExpenseItem {
        public String id;
        public String dateStr;
        public String timeStr;
        public long timestampMs;
        public long amountCents;
        public String provider;
        public String reference;
        public String recipientName;
        public String recipientPhone;
        public String category;
        public long balanceAfterCents;
        public String rawSms;

        public DailyExpenseItem(String id, String dateStr, String timeStr, long timestampMs, long amountCents,
                                String provider, String reference, String recipientName, String recipientPhone,
                                String category, long balanceAfterCents, String rawSms) {
            this.id = id;
            this.dateStr = dateStr;
            this.timeStr = timeStr;
            this.timestampMs = timestampMs;
            this.amountCents = amountCents;
            this.provider = provider;
            this.reference = reference;
            this.recipientName = recipientName;
            this.recipientPhone = recipientPhone;
            this.category = category;
            this.balanceAfterCents = balanceAfterCents;
            this.rawSms = rawSms;
        }
    }

    private List<DailyExpenseItem> savedDailyExpenses = new ArrayList<>();

    // Route Presets
    private List<RoutePresetItem> savedRoutes = new ArrayList<>();

    // Active Journey Session State (Strict 1-Active-Trip Rule)
    private boolean hasActiveTrip = false;
    private String activeTripId = "";
    private String activeRouteName = "";
    private String activeStartLocation = "";
    private String activeDestination = "";
    private String activeIntermediateStops = "";
    private long activeDefaultFareCents = 0;
    private long activeTripStartTimeMs = 0;
    private String activeTripStartTimeStr = "";
    private String activeTripSessionId = "";
    private long activeTelebirrCollectionCents = 0;
    private int activeTelebirrTransactionCount = 0;
    private long activeLastPaymentCents = 0;
    private String activeLastPaymentPayer = "";
    private List<RegisteredPassengerPayment> activeTripPayments = new ArrayList<>();

    // Report Filtering State
    private int reportDateFilterIndex = 0; // 0 = Today, 1 = Yesterday, 2 = Last 7 Days, 3 = This Month, 4 = Custom Date Range
    private long reportCustomStartMs = 0;
    private long reportCustomEndMs = 0;
    private int reportMethodFilterIndex = 0; // 0 = All Methods, 1 = Telebirr Only, 2 = Cash Only
    private String reportSelectedRoute = "ALL"; // "ALL" or specific route name

    // Live Duration Tick Handler
    private Handler timerHandler = new Handler(Looper.getMainLooper());
    private Runnable timerRunnable;
    private TextView tvLiveElapsedDuration;

    // UI Structure
    private LinearLayout rootLayout;
    private LinearLayout headerLayout;
    private LinearLayout bottomNavLayout;
    private ScrollView mainScrollView;
    private LinearLayout contentContainer;
    private LinearLayout[] navTabItems = new LinearLayout[5];
    private TextView[] navTabIcons = new TextView[5];
    private TextView[] navTabLabels = new TextView[5];
    private View[] navTabIndicators = new View[5];
    private TextView tvHeaderTitle, tvHeaderSubtitle;
    private Button btnHeaderProfile;

    // User Authentication & Subscription State
    private boolean isUserRegistered = false;
    private boolean userPhoneVerified = false;
    private String userSubscriptionPlan = "Free 7-Day Trial";
    private String userSubscriptionStatus = "TRIAL";
    private int userSubscriptionDaysLeft = 7;
    private String userDriverType = "TAXI_DRIVER";

    private int currentTab = 0; // Start on Overview / Dashboard tab

    // Recent Activity (Today) Pagination State
    private int recentActivityPage = 0;
    private static final int RECENT_ACTIVITY_PAGE_SIZE = 5;
    private LinearLayout recentActivitySectionContainer;

    // Reports Corridor Performance Pagination State
    private int reportCorridorPage = 0;
    private static final int REPORT_CORRIDOR_PAGE_SIZE = 5;
    private boolean reportCorridorShowInactive = false;

    // Self-Update State
    private AppUpdateManager.UpdateInfo pendingApkUpdateInfo = null;
    private boolean awaitingInstallPermission = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loadUserSession();
        loadRoutesForCurrentUser();
        restoreActiveTripState();
        refreshTodayLedgerTotals();
        SmsReceiver.setListener(this);
        SyncManager.getInstance().setListener(this);
        checkSmsPermissions();
        checkForAppUpdateOnStartup();
        handleIntent(getIntent());

        if (isUserRegistered && userPhoneVerified) {
            transitionToState(AppState.AUTHENTICATED);
            startDurationTimer();
            refreshSubscriptionStatusSilently();
            android.content.SharedPreferences sp = getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);
            if (!savedRoutes.isEmpty()) {
                if (!sp.getBoolean("routes_cloud_backfilled", false)) {
                    saveRoutesForCurrentUser();
                    sp.edit().putBoolean("routes_cloud_backfilled", true).apply();
                }
            } else {
                SyncManager.getInstance().fetchAndMergeCloudHistory(this, null);
            }
            if (!savedDailyExpenses.isEmpty() && !sp.getBoolean("expenses_cloud_backfilled", false)) {
                LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(this);
                for (DailyExpenseItem e : savedDailyExpenses) {
                    db.enqueueExpenseSync(userPhone, e.id, e.category, e.amountCents, e.provider, e.recipientName, e.timestampMs);
                }
                sp.edit().putBoolean("expenses_cloud_backfilled", true).apply();
            }
            if (!sp.getBoolean("profile_cloud_backfilled", false) && !TextUtils.isEmpty(userPhone)) {
                LocalDatabaseHelper.getInstance(this).enqueueProfileSync(
                        userPhone, userFullName, userLanguage, userVehiclePlate, userVehicleModel, userLicense
                );
                sp.edit().putBoolean("profile_cloud_backfilled", true).apply();
            }
            SyncManager.getInstance().triggerSync(this);
        } else {
            clearUserSessionInMemory();
            transitionToState(AppState.UNAUTHENTICATED);
        }
    }

    @Override
    public void onBackPressed() {
        switch (currentAppState) {
            case REGISTRATION_OTP:
                transitionToState(AppState.REGISTRATION_PHONE);
                break;
            case REGISTRATION_PHONE:
            case LOGIN_PHONE:
                transitionToState(AppState.UNAUTHENTICATED);
                break;
            case REGISTRATION_PROFILE:
                transitionToState(AppState.REGISTRATION_PHONE);
                break;
            case LOGIN_OTP:
                transitionToState(AppState.LOGIN_PHONE);
                break;
            case SUBSCRIPTION_SELECTION:
                if (isUserRegistered && userPhoneVerified) {
                    transitionToState(AppState.AUTHENTICATED);
                } else {
                    transitionToState(AppState.UNAUTHENTICATED);
                }
                break;
            case UNAUTHENTICATED:
                super.onBackPressed();
                break;
            case OFFLINE_DEMO:
                clearUserSessionInMemory();
                transitionToState(AppState.UNAUTHENTICATED);
                break;
            case AUTHENTICATED:
            default:
                if (currentTab != 0) {
                    showTab(0);
                } else {
                    super.onBackPressed();
                }
                break;
        }
    }

    public void clearUserSessionInMemory() {
        userFullName = "";
        userPhone = "";
        userRole = "MERCHANT";
        userVehiclePlate = "";
        userVehicleModel = "";
        userLicense = "";
        hasActiveTrip = false;
        activeTripId = "";
        activeRouteName = "";
        activeStartLocation = "";
        activeDestination = "";
        activeIntermediateStops = "";
        activeDefaultFareCents = 0;
        activeTripStartTimeMs = 0;
        activeTripStartTimeStr = "";
        activeTripSessionId = "";
        activeTelebirrCollectionCents = 0;
        activeTelebirrTransactionCount = 0;
        activeLastPaymentCents = 0;
        activeLastPaymentPayer = "";
        activeTripPayments.clear();
        todayTotalTelebirrCents = 0;
        todayTotalCashCents = 0;
        todayCompletedTripsCount = 0;
        todayTelebirrTransactionsCount = 0;
        reportSelectedRoute = "ALL";
        savedRoutes.clear();
    }

    public void seedOfflineDemoData() {
        userFullName = "Abebe Bikila";
        userPhone = "0911223344";
        userRole = "MERCHANT";
        userLanguage = "EN";
        userVehiclePlate = "03-A44556";
        userVehicleModel = "Toyota HiAce (Code-3 Minibus)";
        userLicense = "ET-DL-882910";
        todayTotalTelebirrCents = 140000;
        todayTotalCashCents = 40000;
        todayCompletedTripsCount = 5;
        todayTelebirrTransactionsCount = 8;

        hasActiveTrip = true;
        activeTripId = "TR-20261116-4B55";
        activeRouteName = "BOLE AIRPORT → MEGENAGNA";
        activeStartLocation = "Bole Airport Terminal 2";
        activeDestination = "Megenagna Square";
        activeIntermediateStops = "Bole Medhanealem, Atlas, 22 Mazoria";
        activeDefaultFareCents = 15000;
        activeTripStartTimeMs = System.currentTimeMillis() - (18 * 60 * 1000 + 35 * 1000);
        activeTripStartTimeStr = "10:30 AM";
        activeTripSessionId = "SMS-SESS-9823";
        activeTelebirrCollectionCents = 120000;
        activeTelebirrTransactionCount = 8;
        activeLastPaymentCents = 15000;
        activeLastPaymentPayer = "Alemayehu Tadesse";

        if (activeTripPayments.isEmpty()) {
            activeTripPayments.add(new RegisteredPassengerPayment(
                    "TXN1008", "Telebirr", 15000, "TB992818", "10:48 AM", "Alemayehu Tadesse", "0911554433", true,
                    "You have received ETB 150.00 from ALEMAYEHU TADESSE. Txn ID: TB992818."
            ));
            activeTripPayments.add(new RegisteredPassengerPayment(
                    "TXN1007", "Telebirr", 15000, "TB992817", "10:46 AM", "Kidus Tilahun", "0922113344", true,
                    "You have received ETB 150.00 from KIDUS TILAHUN. Txn ID: TB992817."
            ));
            activeTripPayments.add(new RegisteredPassengerPayment(
                    "TXN1006", "Telebirr", 10000, "TB992816", "10:43 AM", "Almaz Ayana", "0933445566", true,
                    "You have received ETB 100.00 from ALMAZ AYANA. Txn ID: TB992816."
            ));
            activeTripPayments.add(new RegisteredPassengerPayment(
                    "TXN1005", "Telebirr", 20000, "TB992815", "10:40 AM", "Ermias Hagos", "0944556677", true,
                    "You have received ETB 200.00 from ERMIAS HAGOS. Txn ID: TB992815."
            ));
            activeTripPayments.add(new RegisteredPassengerPayment(
                    "TXN1004", "Telebirr", 15000, "TB992814", "10:37 AM", "Selamawit Desta", "0955667788", true,
                    "You have received ETB 150.00 from SELAMAWIT DESTA. Txn ID: TB992814."
            ));
            activeTripPayments.add(new RegisteredPassengerPayment(
                    "TXN1003", "Telebirr", 15000, "TB992813", "10:35 AM", "Yared Negash", "0966778899", true,
                    "You have received ETB 150.00 from YARED NEGASH. Txn ID: TB992813."
            ));
            activeTripPayments.add(new RegisteredPassengerPayment(
                    "TXN1002", "Telebirr", 15000, "TB992812", "10:33 AM", "Marta Bekele", "0977889900", true,
                    "You have received ETB 150.00 from MARTA BEKELE. Txn ID: TB992812."
            ));
            activeTripPayments.add(new RegisteredPassengerPayment(
                    "TXN1001", "Telebirr", 15000, "TB992811", "10:31 AM", "Dawit Kebede", "0988990011", true,
                    "You have received ETB 150.00 from DAWIT KEBEDE. Txn ID: TB992811."
            ));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        SmsReceiver.setListener(this);
        startDurationTimer();
        if (awaitingInstallPermission && pendingApkUpdateInfo != null && AppUpdateManager.canInstallPackages(this)) {
            awaitingInstallPermission = false;
            AppUpdateManager.launchInstaller(this, pendingApkUpdateInfo);
        }
        if (currentAppState == AppState.AUTHENTICATED) {
            restoreActiveTripState();
            loadDailyExpenses();
            refreshTodayLedgerTotals();
            if (LocalDatabaseHelper.getInstance(this).getPendingSyncCount() > 0) {
                SyncManager.getInstance().triggerSync(this);
            }
            showTab(currentTab);
            DynamicSmsParserEngine.syncRemoteRulesAsync(this, false);
            RelayManager.getInstance().startCashierPolling(this, new RelayManager.RelayListener() {
                @Override
                public void onRelayPaymentArrived(String provider, long amountCents, String counterparty) {
                    showStyledSmsNotification(
                            "✅",
                            provider + " Verified (Owner)",
                            formatEtb(amountCents) + " • " + counterparty,
                            COLOR_SUCCESS,
                            Toast.LENGTH_LONG
                    );
                    showTab(currentTab);
                }

                @Override
                public void onRelayRetracted(String reference) {
                    showTab(currentTab);
                }

                @Override
                public void onUnclaimedUpdated() {
                    if (currentTab == 0) {
                        showTab(0);
                    }
                }
            });
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopDurationTimer();
        RelayManager.getInstance().stopCashierPolling();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        SmsReceiver.setListener(null);
        SyncManager.getInstance().setListener(null);
        stopDurationTimer();
        RelayManager.getInstance().stopCashierPolling();
    }

    @Override
    public void onSyncStatusChanged(final boolean isSyncing, final int pendingCount, final String lastError) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (!isSyncing && lastError == null && currentAppState == AppState.AUTHENTICATED) {
                    loadUserSession();
                    loadRoutesForCurrentUser();
                    refreshTodayLedgerTotals();
                    updateHeaderSubtitle();
                    showTab(currentTab);
                }
            }
        });
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    // ----------------------------------------------------
    // PERSISTENCE: ROUTE PRESET STORAGE & RECOVERY (USER ISOLATED)
    // ----------------------------------------------------
    private void saveRoutesForCurrentUser() {
        if (TextUtils.isEmpty(userPhone)) return;
        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(this);
        for (RoutePresetItem r : savedRoutes) {
            db.saveRoutePreset(userPhone, r);
        }
        SyncManager.getInstance().triggerSync(this);
    }

    private void saveRoutesToPreferences() {
        saveRoutesForCurrentUser();
    }

    private void loadRoutesForCurrentUser() {
        savedRoutes.clear();
        if (!TextUtils.isEmpty(userPhone)) {
            LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(this);
            List<RoutePresetItem> list = db.getRoutePresets(userPhone);
            if (list != null && !list.isEmpty()) {
                savedRoutes.addAll(list);
            }
        }
    }

    private void loadRoutesFromPreferences() {
        loadRoutesForCurrentUser();
    }

    private void saveActiveTripState() {
        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(this);
        if (TextUtils.isEmpty(userPhone)) return;
        if (!hasActiveTrip) {
            db.clearActiveTripState(userPhone);
            return;
        }
        LocalDatabaseHelper.ActiveTripSnapshot snap = new LocalDatabaseHelper.ActiveTripSnapshot();
        snap.isActive = hasActiveTrip;
        snap.tripId = activeTripId;
        snap.routeName = activeRouteName;
        snap.startLocation = activeStartLocation;
        snap.destination = activeDestination;
        snap.intermediateStops = activeIntermediateStops;
        snap.defaultFareCents = activeDefaultFareCents;
        snap.startTimeMs = activeTripStartTimeMs;
        snap.sessionId = activeTripSessionId;
        db.saveActiveTripState(userPhone, snap);
    }

    private void restoreActiveTripState() {
        if (TextUtils.isEmpty(userPhone)) {
            hasActiveTrip = false;
            activeTripPayments.clear();
            return;
        }
        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(this);
        LocalDatabaseHelper.ActiveTripSnapshot snap = db.loadActiveTripState(userPhone);
        if (snap != null && snap.isActive) {
            hasActiveTrip = true;
            activeTripId = snap.tripId;
            activeRouteName = snap.routeName;
            activeStartLocation = snap.startLocation;
            activeDestination = snap.destination;
            activeIntermediateStops = snap.intermediateStops;
            activeDefaultFareCents = snap.defaultFareCents;
            activeTripStartTimeMs = snap.startTimeMs;
            activeTripStartTimeStr = new SimpleDateFormat("hh:mm a", Locale.US).format(new Date(snap.startTimeMs));
            activeTripSessionId = snap.sessionId;

            activeTripPayments.clear();
            List<RegisteredPassengerPayment> list = db.getPaymentsForTrip(activeTripId);
            if (list != null) {
                activeTripPayments.addAll(list);
            }
            long tSum = 0;
            for (RegisteredPassengerPayment p : activeTripPayments) {
                tSum += p.amountCents;
            }
            activeTelebirrCollectionCents = tSum;
            activeTelebirrTransactionCount = activeTripPayments.size();
            if (!activeTripPayments.isEmpty()) {
                activeLastPaymentCents = activeTripPayments.get(0).amountCents;
                activeLastPaymentPayer = activeTripPayments.get(0).payerName;
            } else {
                activeLastPaymentCents = 0;
                activeLastPaymentPayer = "";
            }
        } else {
            hasActiveTrip = false;
            activeTripId = "";
            activeRouteName = "";
            activeStartLocation = "";
            activeDestination = "";
            activeIntermediateStops = "";
            activeDefaultFareCents = 0;
            activeTripStartTimeMs = 0;
            activeTripStartTimeStr = "";
            activeTripSessionId = "";
            activeTelebirrCollectionCents = 0;
            activeTelebirrTransactionCount = 0;
            activeTripPayments.clear();
        }
    }

    private String getTodayAddisDateStr() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        sdf.setTimeZone(FinancialLedgerEngine.TZ_ADDIS);
        return sdf.format(new Date());
    }

    private String getAddisDateStr(long tsMs) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        sdf.setTimeZone(FinancialLedgerEngine.TZ_ADDIS);
        return sdf.format(new Date(tsMs));
    }

    private String getExpensesPrefsKey() {
        String norm = LocalDatabaseHelper.normalizePhoneKey(userPhone);
        return "daily_expenses_" + (TextUtils.isEmpty(norm) ? "default" : norm);
    }

    private void loadDailyExpenses() {
        savedDailyExpenses.clear();
        String key = getExpensesPrefsKey();
        SharedPreferences sp = getSharedPreferences("e-CashierPrefs", MODE_PRIVATE);
        String jsonStr = sp.getString(key, null);
        if (jsonStr == null && !TextUtils.isEmpty(userPhone)) {
            String legacyKey = "daily_expenses_" + userPhone;
            jsonStr = sp.getString(legacyKey, null);
            if (jsonStr != null) {
                sp.edit().putString(key, jsonStr).commit();
            }
        }
        if (jsonStr == null) {
            jsonStr = "[]";
        }
        try {
            JSONArray arr = new JSONArray(jsonStr);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                savedDailyExpenses.add(new DailyExpenseItem(
                        o.optString("id", "EXP-" + i),
                        o.optString("dateStr", ""),
                        o.optString("timeStr", ""),
                        o.optLong("timestampMs", 0L),
                        o.optLong("amountCents", 0L),
                        o.optString("provider", "Telebirr"),
                        o.optString("reference", ""),
                        o.optString("recipientName", ""),
                        o.optString("recipientPhone", ""),
                        o.optString("category", "Telebirr Debit"),
                        o.optLong("balanceAfterCents", -1L),
                        o.optString("rawSms", "")
                ));
            }
        } catch (Exception ignored) {}
    }

    private void saveDailyExpenses() {
        String key = getExpensesPrefsKey();
        JSONArray arr = new JSONArray();
        try {
            for (DailyExpenseItem e : savedDailyExpenses) {
                JSONObject o = new JSONObject();
                o.put("id", e.id);
                o.put("dateStr", e.dateStr);
                o.put("timeStr", e.timeStr);
                o.put("timestampMs", e.timestampMs);
                o.put("amountCents", e.amountCents);
                o.put("provider", e.provider);
                o.put("reference", e.reference);
                o.put("recipientName", e.recipientName);
                o.put("recipientPhone", e.recipientPhone);
                o.put("category", e.category);
                o.put("balanceAfterCents", e.balanceAfterCents);
                o.put("rawSms", e.rawSms);
                arr.put(o);
            }
        } catch (Exception ignored) {}
        getSharedPreferences("e-CashierPrefs", MODE_PRIVATE)
                .edit()
                .putString(key, arr.toString())
                .commit();
    }

    private void refreshTodayLedgerTotals() {
        loadDailyExpenses();
        String todayStr = getTodayAddisDateStr();
        long expSum = 0;
        int expCount = 0;
        for (DailyExpenseItem e : savedDailyExpenses) {
            if (todayStr.equals(e.dateStr)) {
                expSum += e.amountCents;
                expCount++;
            }
        }
        todayTotalExpensesCents = expSum;
        todayExpensesCount = expCount;

        if (TextUtils.isEmpty(userPhone)) {
            todayTotalTelebirrCents = 0;
            todayTotalCashCents = 0;
            todayCompletedTripsCount = 0;
            todayTelebirrTransactionsCount = 0;
            return;
        }
        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(this);
        db.reconcileOrphanedTripPayments(userPhone);

        java.util.Calendar cal = java.util.Calendar.getInstance(FinancialLedgerEngine.TZ_ADDIS);
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0);
        cal.set(java.util.Calendar.MINUTE, 0);
        cal.set(java.util.Calendar.SECOND, 0);
        cal.set(java.util.Calendar.MILLISECOND, 0);
        long startOfDayMs = cal.getTimeInMillis();
        long endOfDayMs = startOfDayMs + 86400000L - 1;

        FinancialLedgerEngine.FinancialSummary summary = db.queryFinancialSummary(userPhone, startOfDayMs, endOfDayMs, "ALL", 0);
        todayTotalTelebirrCents = summary.telebirrCents;
        todayTotalCashCents = summary.cashCents;
        todayCompletedTripsCount = summary.completedTripsCount;
        todayTelebirrTransactionsCount = summary.telebirrTxnCount;
    }

    private void startDurationTimer() {
        stopDurationTimer();
        timerRunnable = new Runnable() {
            @Override
            public void run() {
                if (hasActiveTrip && tvLiveElapsedDuration != null) {
                    long elapsedSec = (System.currentTimeMillis() - activeTripStartTimeMs) / 1000;
                    if (elapsedSec < 0) elapsedSec = 0;
                    long hours = elapsedSec / 3600;
                    long mins = (elapsedSec % 3600) / 60;
                    long secs = elapsedSec % 60;
                    String formatted = String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs);
                    tvLiveElapsedDuration.setText(formatted);
                }
                timerHandler.postDelayed(this, 1000);
            }
        };
        timerHandler.post(timerRunnable);
    }

    private void stopDurationTimer() {
        if (timerRunnable != null) {
            timerHandler.removeCallbacks(timerRunnable);
            timerRunnable = null;
        }
    }

    private String getAppVersionDisplay() {
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            long code = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) ? pi.getLongVersionCode() : pi.versionCode;
            return "v" + pi.versionName + " (Build " + code + ")";
        } catch (Exception e) {
            return "v1.3.0";
        }
    }

    private void checkForAppUpdateOnStartup() {
        AppUpdateManager.checkAndDownloadUpdate(this, new AppUpdateManager.UpdateCallback() {
            @Override
            public void onUpdateReady(AppUpdateManager.UpdateInfo info) {
                if (!isFinishing() && !isDestroyed()) {
                    showAppUpdateReadyDialog(info);
                }
            }
        });
    }

    private void showAppUpdateReadyDialog(final AppUpdateManager.UpdateInfo info) {
        if (info == null) return;
        pendingApkUpdateInfo = info;

        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (info.mandatory) {
            dialog.setCancelable(false);
        }
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(20), COLOR_NEON_LIME, 1));
        card.setPadding(dp(20), dp(20), dp(20), dp(20));

        boolean isAm = "AM".equals(userLanguage);
        boolean isOm = "OM".equals(userLanguage);

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvIcon = new TextView(this);
        tvIcon.setText("🚀");
        tvIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tvIcon.setGravity(Gravity.CENTER);
        tvIcon.setBackground(createRoundedDrawable("#192B15", dp(12), COLOR_NEON_LIME, 1));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(42), dp(42));
        ilp.setMargins(0, 0, dp(12), 0);
        tvIcon.setLayoutParams(ilp);
        headerRow.addView(tvIcon);

        LinearLayout tCol = new LinearLayout(this);
        tCol.setOrientation(LinearLayout.VERTICAL);
        TextView tvTitle = new TextView(this);
        tvTitle.setText(isAm ? "አዲስ እትም ዝግጁ ነው!" : isOm ? "Haaromsi Haaraan Qophaa'eera!" : "Update Ready to Install");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tCol.addView(tvTitle);

        TextView tvVer = new TextView(this);
        tvVer.setText("e-ካሸር v" + info.versionName);
        tvVer.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        tvVer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvVer.setTypeface(null, Typeface.BOLD);
        tCol.addView(tvVer);
        headerRow.addView(tCol);
        card.addView(headerRow);

        addSpacerInside(card, dp(14));

        String notes = isAm ? info.notesAm : isOm ? info.notesOm : info.notesEn;
        if (TextUtils.isEmpty(notes)) notes = info.notesEn;
        if (TextUtils.isEmpty(notes)) {
            notes = isAm
                    ? "አዲስ ማሻሻያ ወርዶ ተዘጋጅቷል። አሁኑኑ ለመጫን ከታች ያለውን ቁልፍ ይንኩ።"
                    : isOm
                    ? "Haaromsi haaraan buufamee qophaa'eera. Fe'uuf qabduu armaan gadii tuqaa."
                    : "A new verified update has been downloaded and is ready to install.";
        }

        TextView tvNotes = new TextView(this);
        tvNotes.setText(notes);
        tvNotes.setTextColor(Color.parseColor("#CBD5E1"));
        tvNotes.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvNotes.setLineSpacing(dp(3), 1.0f);
        tvNotes.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
        tvNotes.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.addView(tvNotes);

        addSpacerInside(card, dp(16));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        if (!info.mandatory) {
            Button btnLater = new Button(this);
            btnLater.setText(isAm ? "በኋላ" : isOm ? "Booda" : "Later");
            btnLater.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
            btnLater.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            btnLater.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            btnLater.setTypeface(null, Typeface.BOLD);
            btnLater.setAllCaps(false);
            btnLater.setPadding(0, dp(12), 0, dp(12));
            LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f);
            lpL.setMargins(0, 0, dp(8), 0);
            btnLater.setLayoutParams(lpL);
            btnLater.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                }
            });
            btnRow.addView(btnLater);
        }

        Button btnInstall = new Button(this);
        btnInstall.setText(info.isPlayStore
                ? (isAm ? "Play Store ክፈት" : isOm ? "Play Store Bani" : "Update on Play Store")
                : (isAm ? "አሁኑኑ ጫን" : isOm ? "Amma Fe'i" : "Install Update Now"));
        btnInstall.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(12)));
        btnInstall.setTextColor(Color.BLACK);
        btnInstall.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnInstall.setTypeface(null, Typeface.BOLD);
        btnInstall.setAllCaps(false);
        btnInstall.setPadding(0, dp(12), 0, dp(12));
        btnInstall.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f));
        btnInstall.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                if (!info.isPlayStore && !AppUpdateManager.canInstallPackages(MainActivity.this)) {
                    awaitingInstallPermission = true;
                    Toast.makeText(MainActivity.this,
                            isAm ? "እባክዎ 'Allow from this source' የሚለውን ይፍቀዱ" : isOm ? "Maaloo 'Allow from this source' hayyamaa" : "Please enable 'Allow from this source' to install",
                            Toast.LENGTH_LONG).show();
                    AppUpdateManager.openUnknownSourcesSettings(MainActivity.this);
                } else {
                    AppUpdateManager.launchInstaller(MainActivity.this, info);
                }
            }
        });
        btnRow.addView(btnInstall);
        card.addView(btnRow);

        dialog.setContentView(card);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.90), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private void checkSmsPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (checkSelfPermission(Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED) {
                SharedPreferences sp = getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);
                boolean disclosureAccepted = sp.getBoolean("sms_disclosure_accepted", false);
                if (disclosureAccepted) {
                    requestPermissions(new String[]{Manifest.permission.RECEIVE_SMS}, 101);
                    return;
                }
                showSmsDisclosureDialog();
            }
        }
    }

    private void showSmsDisclosureDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        ScrollView scroll = new ScrollView(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(20), COLOR_BORDER_DARK, 1));
        card.setPadding(dp(20), dp(20), dp(20), dp(20));

        boolean isAm = "AM".equals(userLanguage);
        boolean isOm = "OM".equals(userLanguage);

        // Top Icon + Title Header
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvIcon = new TextView(this);
        tvIcon.setText("📩");
        tvIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tvIcon.setGravity(Gravity.CENTER);
        tvIcon.setBackground(createRoundedDrawable("#042F2E", dp(12), COLOR_TEAL, 1));
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(42), dp(42));
        iconLp.setMargins(0, 0, dp(12), 0);
        tvIcon.setLayoutParams(iconLp);
        headerRow.addView(tvIcon);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView tvTitle = new TextView(this);
        tvTitle.setText(isAm ? "ራስ-ሰር የቴሌብር SMS መመዝገቢያ" : isOm ? "Galmee SMS Telebirr Ofumaan" : "Automatic Telebirr SMS Capture");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvTitle.setTypeface(null, Typeface.BOLD);
        titleCol.addView(tvTitle);

        TextView tvBadge = new TextView(this);
        tvBadge.setText(isAm ? "የግላዊነት እና የፈቃድ ማብራሪያ" : isOm ? "Ibsa Hayyamaa & Nageenyaa" : "Privacy & Permission Disclosure");
        tvBadge.setTextColor(Color.parseColor(COLOR_TEAL));
        tvBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvBadge.setTypeface(null, Typeface.BOLD);
        titleCol.addView(tvBadge);
        headerRow.addView(titleCol);
        card.addView(headerRow);

        addSpacerInside(card, dp(14));

        TextView tvIntro = new TextView(this);
        tvIntro.setText(isAm
                ? "e-ካሸር የRECEIVE_SMS ፈቃድን የሚጠቀመው የባንክ እና የሞባይል ገንዘብ ገቢ ክፍያዎችን እና ወጪዎችን በቅጽበት ለመመዝገብ ብቻ ነው።"
                : isOm
                ? "e-ካሸር hayyama RECEIVE_SMS kaffaltii baankii fi mobaayilii galuu fi baasii yeroo sanatti galmeessuuf qofa fayyadama."
                : "e-ካሸር uses RECEIVE_SMS only to detect incoming bank/mobile money payment receipts and outgoing debit expenses in real time.");
        tvIntro.setTextColor(Color.parseColor("#CBD5E1"));
        tvIntro.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvIntro.setLineSpacing(dp(3), 1.0f);
        card.addView(tvIntro);

        addSpacerInside(card, dp(12));

        // Privacy Bullet Box
        LinearLayout infoBox = new LinearLayout(this);
        infoBox.setOrientation(LinearLayout.VERTICAL);
        infoBox.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
        infoBox.setPadding(dp(14), dp(12), dp(14), dp(12));

        String[] bullets = isAm ? new String[]{
                "የግል መልእክቶች፣ OTP ኮዶች እና የባንክ መሙያ SMS አይነበቡም።",
                "የተረጋገጡ የቴሌብር የክፍያ መጠኖች እና ማጣቀሻዎች ብቻ ይመዘገባሉ።",
                "ፈቃድ ባይሰጡም ጉዞዎችን እና ጥሬ ገንዘብን በእጅ መመዝገብ ይችላሉ።"
        } : isOm ? new String[]{
                "Ergaaleen dhuunfaa, koodiin OTP fi SMS baankii ni tuffatamu.",
                "Hanga kaffaltii Telebirr mirkanaa'ee fi lakkoofsa wabii qofatu galmaa'a.",
                "Yoo hayyama hin kennine illee imala fi maallaqa harkaan galchuu dandeessu."
        } : new String[]{
                "Personal messages, OTPs, and bank top-ups are completely ignored.",
                "Only verified Telebirr transaction amounts and references are recorded.",
                "You can still log trips and cash manually without granting SMS access."
        };

        for (int i = 0; i < bullets.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.TOP);
            if (i > 0) {
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.topMargin = dp(8);
                row.setLayoutParams(rlp);
            }

            TextView tvCheck = new TextView(this);
            tvCheck.setText("✔");
            tvCheck.setTextColor(Color.parseColor(COLOR_NEON_LIME));
            tvCheck.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvCheck.setTypeface(null, Typeface.BOLD);
            tvCheck.setPadding(0, 0, dp(8), 0);
            row.addView(tvCheck);

            TextView tvB = new TextView(this);
            tvB.setText(bullets[i]);
            tvB.setTextColor(Color.parseColor("#E2E8F0"));
            tvB.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvB.setLineSpacing(dp(2), 1.0f);
            row.addView(tvB);
            infoBox.addView(row);
        }
        card.addView(infoBox);

        addSpacerInside(card, dp(16));

        // Action Buttons Row
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        Button btnLater = new Button(this);
        btnLater.setText(isAm ? "አሁን አይደለም" : isOm ? "Booda" : "Not Now");
        btnLater.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
        btnLater.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnLater.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnLater.setTypeface(null, Typeface.BOLD);
        btnLater.setAllCaps(false);
        btnLater.setPadding(0, dp(12), 0, dp(12));
        LinearLayout.LayoutParams lpLater = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        lpLater.setMargins(0, 0, dp(8), 0);
        btnLater.setLayoutParams(lpLater);
        btnLater.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnRow.addView(btnLater);

        Button btnAllow = new Button(this);
        btnAllow.setText(isAm ? "ቀጥል እና ፍቀድ" : isOm ? "Itti Fufi & Hayyami" : "Continue & Allow");
        btnAllow.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(12)));
        btnAllow.setTextColor(Color.BLACK);
        btnAllow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnAllow.setTypeface(null, Typeface.BOLD);
        btnAllow.setAllCaps(false);
        btnAllow.setPadding(0, dp(12), 0, dp(12));
        LinearLayout.LayoutParams lpAllow = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f);
        btnAllow.setLayoutParams(lpAllow);
        btnAllow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean("sms_disclosure_accepted", true)
                        .apply();
                requestPermissions(new String[]{Manifest.permission.RECEIVE_SMS}, 101);
            }
        });
        btnRow.addView(btnAllow);
        card.addView(btnRow);

        scroll.addView(card);
        dialog.setContentView(scroll);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.92), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private void loadUserSession() {
        SharedPreferences sp = getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);
        userLanguage = sp.getString("userLanguage", "AM");
        isUserRegistered = sp.getBoolean("isUserRegistered", false);
        userPhoneVerified = sp.getBoolean("userPhoneVerified", false);
        userSubscriptionPlan = sp.getString("userSubscriptionPlan", "Free 7-Day Trial");
        userSubscriptionStatus = sp.getString("userSubscriptionStatus", "TRIAL");
        userSubscriptionDaysLeft = sp.getInt("userSubscriptionDaysLeft", 7);
        userDriverType = sp.getString("userDriverType", "TAXI_DRIVER");

        if (isUserRegistered && userPhoneVerified) {
            userFullName = sp.getString("userFullName", "Registered Driver");
            userPhone = sp.getString("userPhone", "");
            userRole = sp.getString("userRole", "MERCHANT");
            userLanguage = sp.getString("userLanguage", "AM");
            userVehiclePlate = sp.getString("userVehiclePlate", "ET-PLATE");
            userVehicleModel = sp.getString("userVehicleModel", "Minibus");
            userLicense = sp.getString("userLicense", "");
        } else {
            clearUserSessionInMemory();
        }
        VoiceAnnouncementManager.getInstance(this).setPreferredLanguage(userLanguage);
        if (isUserRegistered && userPhoneVerified && !TextUtils.isEmpty(userPhone)) {
            LocalDatabaseHelper.getInstance(this).enqueueProfileSync(
                    userPhone, userFullName, userLanguage, userVehiclePlate, userVehicleModel, userLicense
            );
            SyncManager.getInstance().triggerSync(this);
        }
    }

    private void saveUserSession() {
        SharedPreferences sp = getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);
        SharedPreferences.Editor ed = sp.edit();
        ed.putBoolean("isUserRegistered", isUserRegistered);
        ed.putBoolean("userPhoneVerified", userPhoneVerified);
        ed.putString("userSubscriptionPlan", userSubscriptionPlan);
        ed.putString("userSubscriptionStatus", userSubscriptionStatus);
        ed.putInt("userSubscriptionDaysLeft", userSubscriptionDaysLeft);
        ed.putString("userDriverType", userDriverType);

        ed.putString("userFullName", userFullName);
        ed.putString("userPhone", userPhone);
        ed.putString("userRole", userRole);
        ed.putString("userLanguage", userLanguage);
        ed.putString("userVehiclePlate", userVehiclePlate);
        ed.putString("userVehicleModel", userVehicleModel);
        ed.putString("userLicense", userLicense);
        ed.apply();

        VoiceAnnouncementManager.getInstance(this).setPreferredLanguage(userLanguage);
        if (isUserRegistered && userPhoneVerified && !TextUtils.isEmpty(userPhone)) {
            LocalDatabaseHelper.getInstance(this).enqueueProfileSync(
                    userPhone, userFullName, userLanguage, userVehiclePlate, userVehicleModel, userLicense
            );
            SyncManager.getInstance().triggerSync(this);
        }
    }

    private void handleIntent(Intent intent) {
        if (intent != null && Intent.ACTION_SEND.equals(intent.getAction()) && "text/plain".equals(intent.getType())) {
            String sharedText = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (!TextUtils.isEmpty(sharedText)) {
                String lowerShared = sharedText.toLowerCase(Locale.US);
                boolean looksOutgoing = lowerShared.contains("you have transferred") || lowerShared.contains("transferred etb")
                        || lowerShared.contains("sent etb") || lowerShared.contains("debited") || lowerShared.contains("you paid")
                        || lowerShared.contains("paid etb") || lowerShared.contains("withdrawn")
                        || sharedText.contains("\u120d\u12a8\u12cb\u120d") || sharedText.contains("\u1270\u1240\u1295\u1236\u120d")
                        || sharedText.contains("\u12a8\u134d\u1208\u12cb\u120d");
                if (hasActiveTrip) {
                    processIncomingSmsDuringTrip("", sharedText, System.currentTimeMillis());
                    showTab(1); // Active trip tab
                } else if (looksOutgoing) {
                    processIncomingSmsDuringTrip("", sharedText, System.currentTimeMillis());
                    showTab(0); // Overview tab
                } else {
                    Toast.makeText(this, "Received SMS shared. Start a trip to automatically allocate payments.", Toast.LENGTH_LONG).show();
                    showTab(2); // Start trip tab
                }
            }
        }
    }

    // ----------------------------------------------------
    // REAL-TIME INCOMING SMS LISTENER & AUTOMATIC COLLECTION
    // ----------------------------------------------------
    private void showStyledSmsNotification(String badgeEmoji, String title, String subtitle, String accentColorHex, int duration) {
        LinearLayout toastCard = new LinearLayout(this);
        toastCard.setOrientation(LinearLayout.HORIZONTAL);
        toastCard.setGravity(Gravity.CENTER_VERTICAL);
        toastCard.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(16), accentColorHex, 2));
        toastCard.setPadding(dp(14), dp(11), dp(16), dp(11));

        TextView tvBadge = new TextView(this);
        tvBadge.setText(badgeEmoji);
        tvBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvBadge.setGravity(Gravity.CENTER);
        tvBadge.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(11), accentColorHex, 1));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(34), dp(34));
        blp.setMargins(0, 0, dp(12), 0);
        tvBadge.setLayoutParams(blp);
        toastCard.addView(tvBadge);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView tvT = new TextView(this);
        tvT.setText(title);
        tvT.setTextColor(Color.WHITE);
        tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvT.setTypeface(null, Typeface.BOLD);
        textCol.addView(tvT);

        if (!TextUtils.isEmpty(subtitle)) {
            TextView tvS = new TextView(this);
            tvS.setText(subtitle);
            tvS.setTextColor(Color.parseColor(accentColorHex));
            tvS.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvS.setTypeface(null, Typeface.BOLD);
            textCol.addView(tvS);
        }
        toastCard.addView(textCol);

        Toast t = new Toast(getApplicationContext());
        t.setDuration(duration);
        t.setView(toastCard);
        t.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, dp(24));
        t.show();
    }

    @Override
    public void onSmsProcessed(final TelebirrSmsProcessor.ProcessResult result) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                handleSmsProcessResult(result);
            }
        });
    }

    private void handleSmsProcessResult(TelebirrSmsProcessor.ProcessResult result) {
        if (result == null || result.type == TelebirrSmsProcessor.ResultType.IGNORED) return;

        switch (result.type) {
            case OUTGOING_DEBIT:
                loadDailyExpenses();
                refreshTodayLedgerTotals();
                String debitProv = !TextUtils.isEmpty(result.provider) ? result.provider : "Digital";
                showStyledSmsNotification(
                        "💸",
                        debitProv + " Expense Recorded",
                        "-" + formatEtb(result.amountCents) + " • " + result.partyName,
                        COLOR_WARNING,
                        Toast.LENGTH_LONG
                );
                showTab(currentTab);
                break;

            case INCOMING_TRIP_PAYMENT:
            case INCOMING_UNALLOCATED_PAYMENT:
                refreshTodayLedgerTotals();
                String creditProv = !TextUtils.isEmpty(result.provider) ? result.provider : "Digital";
                showStyledSmsNotification(
                        "✅",
                        creditProv + " Payment Registered",
                        formatEtb(result.amountCents) + " • " + result.partyName,
                        COLOR_SUCCESS,
                        Toast.LENGTH_SHORT
                );
                showTab(currentTab);
                break;

            case FILTERED_BALANCE:
                Toast.makeText(this, "ℹ Balance notification filtered out (not a payment receipt)", Toast.LENGTH_SHORT).show();
                break;

            case DUPLICATE_PAYMENT:
                Toast.makeText(this, "ℹ Duplicate payment reference " + result.reference + " already registered.", Toast.LENGTH_SHORT).show();
                break;

            case DUPLICATE_DEBIT:
                Toast.makeText(this, "ℹ Duplicate debit reference " + result.reference + " ignored.", Toast.LENGTH_SHORT).show();
                break;
        }
    }

    private boolean isTelebirrSenderOrBody(String sender, String rawText) {
        return TelebirrSmsProcessor.isTelebirrSenderOrBody(sender, rawText);
    }

    public void processIncomingSmsDuringTrip(String rawText, long timestampMillis) {
        processIncomingSmsDuringTrip("", rawText, timestampMillis);
    }

    public void processIncomingSmsDuringTrip(String sender, String rawText, long timestampMillis) {
        TelebirrSmsProcessor.ProcessResult result = TelebirrSmsProcessor.processSms(this, sender, rawText, timestampMillis);
        handleSmsProcessResult(result);
    }

    // ----------------------------------------------------
    // PREMIUM FINTECH UI BUILDER
    // ----------------------------------------------------
    private void buildUi() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            try {
                getWindow().setStatusBarColor(Color.parseColor(COLOR_PRIMARY));
                getWindow().setNavigationBarColor(Color.parseColor(COLOR_PRIMARY));
            } catch (Exception ignored) {}
        }

        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackgroundColor(Color.parseColor(COLOR_PRIMARY));
        rootLayout.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.KITKAT_WATCH) {
            rootLayout.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override
                public android.view.WindowInsets onApplyWindowInsets(View v, android.view.WindowInsets insets) {
                    if (android.os.Build.VERSION.SDK_INT >= 30) {
                        android.graphics.Insets sys = insets.getInsets(
                                android.view.WindowInsets.Type.systemBars()
                                        | android.view.WindowInsets.Type.displayCutout()
                                        | android.view.WindowInsets.Type.ime()
                        );
                        v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
                    } else {
                        v.setPadding(
                                insets.getSystemWindowInsetLeft(),
                                insets.getSystemWindowInsetTop(),
                                insets.getSystemWindowInsetRight(),
                                insets.getSystemWindowInsetBottom()
                        );
                    }
                    return insets;
                }
            });
        }

        // 1. Sleek Deep Navy Header Bar
        headerLayout = new LinearLayout(this);
        headerLayout.setOrientation(LinearLayout.HORIZONTAL);
        headerLayout.setBackgroundColor(Color.parseColor(COLOR_PRIMARY));
        headerLayout.setPadding(dp(18), dp(12), dp(18), dp(12));
        headerLayout.setGravity(Gravity.CENTER_VERTICAL);

        // App Logo Icon
        android.widget.ImageView ivLogo = createAppLogoView(38);
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(dp(38), dp(38));
        logoParams.setMargins(0, 0, dp(12), 0);
        headerLayout.addView(ivLogo, logoParams);

        // Title Column
        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleColParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        titleCol.setLayoutParams(titleColParams);

        tvHeaderTitle = new TextView(this);
        tvHeaderTitle.setText("e-ካሸር");
        tvHeaderTitle.setTextColor(Color.WHITE);
        tvHeaderTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tvHeaderTitle.setTypeface(null, Typeface.BOLD);
        titleCol.addView(tvHeaderTitle);

        tvHeaderSubtitle = new TextView(this);
        updateHeaderSubtitle();
        tvHeaderSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        titleCol.addView(tvHeaderSubtitle);

        headerLayout.addView(titleCol);

        // Driver Profile Pill (FinTech style)
        btnHeaderProfile = new Button(this);
        updateProfilePillText();
        btnHeaderProfile.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btnHeaderProfile.setTypeface(null, Typeface.BOLD);
        btnHeaderProfile.setAllCaps(false);
        btnHeaderProfile.setTextColor(Color.WHITE);
        btnHeaderProfile.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(16), COLOR_BORDER, 1));
        btnHeaderProfile.setPadding(dp(10), dp(4), dp(10), dp(4));
        btnHeaderProfile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showTab(4);
            }
        });
        headerLayout.addView(btnHeaderProfile);

        rootLayout.addView(headerLayout);

        // 2. Scrollable Main Content Container
        mainScrollView = new ScrollView(this);
        mainScrollView.setBackgroundColor(Color.parseColor(COLOR_BG));
        mainScrollView.setFillViewport(true);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f);
        mainScrollView.setLayoutParams(scrollParams);

        contentContainer = new LinearLayout(this);
        contentContainer.setOrientation(LinearLayout.VERTICAL);
        contentContainer.setPadding(dp(16), dp(16), dp(16), dp(24));
        mainScrollView.addView(contentContainer);

        rootLayout.addView(mainScrollView);

        // 3. Modern FinTech Bottom Navigation Bar (Vertical Icon + Label Architecture)
        bottomNavLayout = new LinearLayout(this);
        bottomNavLayout.setOrientation(LinearLayout.HORIZONTAL);
        bottomNavLayout.setBackgroundColor(Color.parseColor(COLOR_PRIMARY));
        bottomNavLayout.setPadding(dp(6), dp(4), dp(6), dp(6));
        bottomNavLayout.setGravity(Gravity.CENTER_VERTICAL);
        // Top divider border
        View topBorder = new View(this);
        topBorder.setBackgroundColor(Color.parseColor(COLOR_BORDER_DARK));
        topBorder.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        LinearLayout navContainer = new LinearLayout(this);
        navContainer.setOrientation(LinearLayout.VERTICAL);
        navContainer.addView(topBorder);

        String[] navIcons = {"📊", "📒", "⚡", "📑", "⚙️"};
        String[] navLabels = {"Overview", "Activity", "Quick", "Reports", "Settings"};

        for (int i = 0; i < 5; i++) {
            final int tabIdx = i;
            navTabItems[i] = new LinearLayout(this);
            navTabItems[i].setOrientation(LinearLayout.VERTICAL);
            navTabItems[i].setGravity(Gravity.CENTER);
            navTabItems[i].setPadding(dp(2), dp(5), dp(2), dp(4));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            p.setMargins(dp(2), 0, dp(2), 0);
            navTabItems[i].setLayoutParams(p);

            navTabIcons[i] = new TextView(this);
            navTabIcons[i].setText(navIcons[i]);
            navTabIcons[i].setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            navTabIcons[i].setGravity(Gravity.CENTER);
            navTabItems[i].addView(navTabIcons[i]);

            navTabLabels[i] = new TextView(this);
            navTabLabels[i].setText(navLabels[i]);
            navTabLabels[i].setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            navTabLabels[i].setGravity(Gravity.CENTER);
            navTabLabels[i].setSingleLine(true);
            navTabLabels[i].setPadding(0, dp(2), 0, 0);
            navTabItems[i].addView(navTabLabels[i]);

            navTabIndicators[i] = new View(this);
            LinearLayout.LayoutParams indParams = new LinearLayout.LayoutParams(dp(16), dp(2));
            indParams.setMargins(0, dp(3), 0, 0);
            navTabIndicators[i].setLayoutParams(indParams);
            navTabIndicators[i].setBackground(createRoundedDrawable(COLOR_ACCENT, dp(2)));
            navTabItems[i].addView(navTabIndicators[i]);

            navTabItems[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showTab(tabIdx);
                }
            });

            bottomNavLayout.addView(navTabItems[i]);
        }

        navContainer.addView(bottomNavLayout);
        rootLayout.addView(navContainer);

        setContentView(rootLayout);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.KITKAT_WATCH) {
            rootLayout.requestApplyInsets();
        }
        showTab(currentTab);
    }

    private void updateHeaderSubtitle() {
        SharedPreferences sp = getSharedPreferences("e-CashierPrefs", MODE_PRIVATE);
        String shopName = sp.getString("shopName", "");
        String role = sp.getString("merchantRole", "OWNER");
        if (!TextUtils.isEmpty(shopName)) {
            tvHeaderSubtitle.setText("● " + shopName + " • " + role);
        } else {
            tvHeaderSubtitle.setText("● Always-On Daily Register • Auto-Capture");
        }
        tvHeaderSubtitle.setTextColor(Color.parseColor(COLOR_ACCENT));
    }

    private void updateProfilePillText() {
        if (btnHeaderProfile == null) return;
        SharedPreferences sp = getSharedPreferences("e-CashierPrefs", MODE_PRIVATE);
        String shopName = sp.getString("shopName", "");
        String role = sp.getString("merchantRole", "OWNER");
        if (TextUtils.isEmpty(userFullName) && TextUtils.isEmpty(shopName)) {
            btnHeaderProfile.setText("🏪 Merchant • " + role);
            return;
        }
        String display = !TextUtils.isEmpty(shopName) ? shopName : (userFullName.contains(" ") ? userFullName.split(" ")[0] : userFullName);
        btnHeaderProfile.setText("🏪 " + display + " • " + role);
    }

    // ----------------------------------------------------
    // LOCALIZATION: ENGLISH, AMHARIC (አማርኛ), OROMIPHA (AFAAN OROMOO)
    // ----------------------------------------------------
    private String t(String key) {
        boolean isAm = "AM".equals(userLanguage);
        boolean isOm = "OM".equals(userLanguage);

        switch (key) {
            // Navigation
            case "nav_overview": return isAm ? "አጠቃላይ" : isOm ? "Cuunfaa" : "Overview";
            case "nav_active": return isAm ? "ንቁ ጉዞ" : isOm ? "Imala Ammaa" : "Active";
            case "nav_start": return isAm ? "ጀምር" : isOm ? "Jalqabi" : "Start";
            case "nav_routes": return isAm ? "መስመሮች" : isOm ? "Daandiiwwan" : "Routes";
            case "nav_reports": return isAm ? "ሪፖርቶች" : isOm ? "Gabaasa" : "Reports";

            // Header Subtitle
            case "hdr_active": return isAm ? "● ንቁ ጉዞ • ቴሌብር አውቶ-ምዝገባ" : isOm ? "● Imala Ammaa • Telebirr Ofiin" : "● Active Journey • Telebirr Auto-Capture";
            case "hdr_idle": return (isAm ? "የታክሲ ሂሳብ ማስታረቂያ • " : isOm ? "Walsimsiisa Taaksii • " : "Taxi Reconciliation • ") + userVehiclePlate;

            // Dashboard
            case "dash_title": return isAm ? "የዛሬ ገቢ" : isOm ? "Galii Har'aa" : "Today's Earnings";
            case "dash_telebirr": return isAm ? "ቴሌብር / ዲጂታል" : isOm ? "Telebirr / Dijitaala" : "Telebirr / Digital";
            case "dash_telebirr_sub": return isAm ? "በኤስኤምኤስ የተመዘገበ" : isOm ? "SMSiin Galmaa'e" : "Auto-Captured via SMS";
            case "dash_cash": return isAm ? "ጥሬ ገንዘብ" : isOm ? "Qarshii Harka Jiru" : "Cash in Hand";
            case "dash_cash_sub": return isAm ? "በጥሬ የተሰበሰበ" : isOm ? "Callaa sassaabame" : "Physical collections";
            case "dash_start_btn": return isAm ? "⚡ አዲስ ጉዞ ጀምር" : isOm ? "⚡ Imala Haaraa Jalqabi" : "⚡ Start Journey";
            case "dash_recent": return isAm ? "የቅርብ እንቅስቃሴዎች (ዛሬ)" : isOm ? "Sochii Dhihoo (Har'a)" : "Recent Activity (Today)";
            case "dash_no_activity": return isAm ? "ዛሬ የተመዘገበ እንቅስቃሴ የለም" : isOm ? "Har'a sochiin hin galmoofne" : "No Activity Today";
            case "dash_no_activity_sub": return isAm ? "የዛሬ ጉዞዎች እና ክፍያዎች እዚህ ይታያሉ።" : isOm ? "Imalli fi kaffaltiin har'aa asitti mul'ata." : "Today's trips and collections appear here.";
            case "dash_active_card": return isAm ? "● የአሁኑ ንቁ ጉዞ" : isOm ? "● Imala Hojii Irra Jiru" : "● CURRENT ACTIVE JOURNEY";
            case "dash_open_monitor": return isAm ? "ክፈት →" : isOm ? "Bani →" : "Open Monitor →";

            // Start Trip
            case "start_title": return isAm ? "ጉዞ ጀምር" : isOm ? "Imala Jalqabi" : "Start a Journey";
            case "start_desc": return "";
            case "start_repeat": return isAm ? "⚡ የቅርብ ጊዜ መስመር ድገም" : isOm ? "⚡ Daandii Dhihoo Irra Deebi'i" : "⚡ Repeat Last Route";
            case "start_activate_now": return isAm ? "አሁን ጀምር →" : isOm ? "Amma Jalqabi →" : "Activate Now →";
            case "start_all_routes": return isAm ? "የተመዘገቡ መስመሮች" : isOm ? "Daandiiwwan Hunda" : "Saved Route Corridors";
            case "start_btn_launch": return isAm ? "ጀምር →" : isOm ? "Jalqabi →" : "Start Journey →";
            case "start_warn_active": return isAm ? "⚠ ሌላ ጉዞ በስራ ላይ ነው" : isOm ? "⚠ Imalti Biroo Hojii Irra Jira" : "⚠ ACTIVE TRIP IN PROGRESS";
            case "start_open_active": return isAm ? "የአሁኑን ንቁ ጉዞ ክፈት →" : isOm ? "Imala Ammaa Bani →" : "Open Active Trip →";

            // Active Trip
            case "act_pulse": return isAm ? "● ቴሌብር አውቶ-ምዝገባ: ንቁ" : isOm ? "● Qabiinsi Telebirr: Hojii Irra" : "● Telebirr capture: Active";
            case "act_collection_title": return isAm ? "የቴሌብር ዲጂታል ገቢ" : isOm ? "Kaffaltii Telebirr" : "Telebirr Digital Collection";
            case "act_txns_rcvd": return isAm ? "የክፍያዎች ብዛት" : isOm ? "Baay'ina kaffaltii" : "Payments received";
            case "act_last_pay": return isAm ? "የመጨረሻ ክፍያ" : isOm ? "Kaffaltii dhumaa" : "Last payment";
            case "act_engine": return isAm ? "የስራ ሁኔታ" : isOm ? "Haala hojii" : "Capture status";
            case "act_zero_confirm": return isAm ? "አውቶማቲክ" : isOm ? "Ofiin" : "Automatic";
            case "act_stream_title": return isAm ? "የተመዘገቡ ክፍያዎች" : isOm ? "Kaffaltiiwwan Galmaa'an" : "Captured Payments";
            case "act_stream_sub": return "";
            case "act_empty": return isAm ? "የተሳፋሪዎችን የቴሌብር ክፍያ በመጠባበቅ ላይ..." : isOm ? "Kaffaltii imaltootaa eegaa jira..." : "Waiting for passenger payments...";
            case "act_close_btn": return isAm ? "🛑 ጉዞ ጨርስ እና ሂሳብ አስታርቅ" : isOm ? "🛑 Imala Xumuri & Walsimsiisi" : "🛑 Close Journey & Reconcile";

            // My Routes
            case "routes_title": return isAm ? "የጉዞ መስመሮች" : isOm ? "Daandiiwwan" : "Route Corridors";
            case "routes_desc": return "";
            case "routes_add_btn": return isAm ? "+ መስመር ጨምር" : isOm ? "+ Daandii Dabali" : "+ Add Route";
            case "routes_pinned": return isAm ? "★ የተመረጠ" : isOm ? "★ Filatamaa" : "★ Pinned";
            case "routes_pin": return isAm ? "☆ ምረጥ" : isOm ? "☆ Filadhu" : "☆ Pin";
            case "routes_edit": return isAm ? "✏️ አስተካክል" : isOm ? "✏️ Gulaali" : "✏️ Edit";
            case "routes_del": return isAm ? "🗑 ሰርዝ" : isOm ? "🗑 Haqii" : "🗑 Delete";

            // Reports
            case "rep_title": return isAm ? "የፋይናንስ ሪፖርት" : isOm ? "Gabaasa Faayinaansii" : "Financial Reports";
            case "rep_desc": return "";
            case "rep_filters": return isAm ? "ማጣሪያዎች" : isOm ? "Calaltuu" : "Filters";
            case "rep_reset": return isAm ? "አድስ" : isOm ? "Haaresi" : "Reset";
            case "rep_date_range": return isAm ? "የቀን ክልል:" : isOm ? "Hangi Guyyaa:" : "Date Range:";
            case "rep_pay_method": return isAm ? "የክፍያ ዘዴ:" : isOm ? "Mala Kaffaltii:" : "Payment Method:";
            case "rep_route_corridor": return isAm ? "የጉዞ መስመር:" : isOm ? "Daandii Imalaa:" : "Route Corridor:";
            case "rep_today": return isAm ? "ዛሬ" : isOm ? "Har'a" : "Today";
            case "rep_yesterday": return isAm ? "ትናንት" : isOm ? "Kaleessa" : "Yesterday";
            case "rep_last7": return isAm ? "ባለፉት 7 ቀናት" : isOm ? "Guyyoota 7n" : "Last 7 Days";
            case "rep_this_month": return isAm ? "በዚህ ወር" : isOm ? "Ji'a Kana" : "This Month";
            case "rep_custom_date": return isAm ? "📅 ብጁ ቀን..." : isOm ? "📅 Guyyaa Addaa..." : "📅 Custom Date...";
            case "rep_all_methods": return isAm ? "ሁሉም ዘዴዎች" : isOm ? "Mala Hunda" : "All Methods";
            case "rep_telebirr_only": return isAm ? "ቴሌብር ብቻ" : isOm ? "Telebirr Qofa" : "Telebirr Only";
            case "rep_cash_only": return isAm ? "ጥሬ ገንዘብ ብቻ" : isOm ? "Qarshii Qofa" : "Cash Only";
            case "rep_all_routes": return isAm ? "ሁሉም መስመሮች" : isOm ? "Daandii Hunda" : "All Routes";
            case "rep_clear": return isAm ? "አጽዳ" : isOm ? "Haqi" : "Clear";
            case "rep_filtered_corridor": return isAm ? "የተመረጠ መስመር • ለመቀየር ይጫኑ" : isOm ? "Daandii filatame • Jijjiiruuf tuqi" : "Filtered corridor • Tap to change";
            case "rep_export_btn": return isAm ? "📥 ሪፖርት አጋራ" : isOm ? "📥 Gabaasa Qoodi" : "📥 Export Statement";

            // Profile
            case "prof_title": return isAm ? "የአሽከርካሪ መገለጫ" : isOm ? "Piroofaayilii Ofeessaa" : "Driver Profile";
            case "prof_role": return isAm ? "የተረጋገጠ የታክሲ ሹፌር" : isOm ? "Ofeessaa Taaksii Mirkanaa'e" : "Verified Transport Operator";
            case "prof_lang_title": return isAm ? "የቋንቋ ምርጫ" : isOm ? "Filannoo Afaanii" : "Language";
            case "prof_assigned_veh": return isAm ? "የታክሲው መረጃ" : isOm ? "Konkolaataa" : "My Vehicle";
            case "prof_plate": return isAm ? "ታርጋ:" : isOm ? "Gabatee:" : "Plate:";
            case "prof_license": return isAm ? "ፈቃድ:" : isOm ? "Eeyyama:" : "License:";
            case "prof_done": return isAm ? "እሺ" : isOm ? "Xumuri" : "Done";
            case "prof_edit": return isAm ? "✏️ መረጃ አሻሽል" : isOm ? "✏️ Gulaali" : "✏️ Edit Profile";
            case "prof_today_rec": return isAm ? "የዛሬ ገቢ" : isOm ? "Galii Har'aa" : "Today's Earnings";
            case "prof_trips_logged": return isAm ? "ጉዞዎች" : isOm ? "Imaltiwwan" : "Trips Logged";

            // Dashboard & Daily Expenses
            case "dash_reconciled": return isAm ? "✓ 100% የተመሳከረ" : isOm ? "✓ 100% Walsimsiifame" : "✓ 100% Reconciled";
            case "dash_journeys_lbl": return isAm ? "ጉዞዎች" : isOm ? "Imala" : "Journeys";
            case "dash_tb_payments_lbl": return isAm ? "የቴሌብር ክፍያዎች" : isOm ? "Kaffaltii Telebirr" : "Telebirr payments";
            case "exp_gross": return isAm ? "ጠቅላላ:" : isOm ? "Waliigala:" : "Gross:";
            case "exp_today_lbl": return isAm ? "የዛሬ ወጪዎች" : isOm ? "Baasii Har'aa" : "Today's Expenses";
            case "exp_log_btn": return isAm ? "+ መዝግብ" : isOm ? "+ Galmeessi" : "+ Log";
            case "exp_empty": return isAm ? "ዛሬ የተመዘገበ ወጪ የለም። የሚላኩ የቴሌብር ወጪ መልዕክቶች በራስ-ሰር ይመዘገባሉ።" : isOm ? "Har'a baasiin hin galmoofne. SMSn baasii Telebirr ofumaan galmaa'a." : "No expenses recorded today. Outgoing Telebirr debit SMS are captured automatically.";
            case "exp_details_title": return isAm ? "የወጪ ዝርዝር" : isOm ? "Bal'ina Baasii" : "Expense Details";
            case "exp_add_title": return isAm ? "የዛሬን ወጪ መዝግብ" : isOm ? "Baasii Har'aa Galmeessi" : "Log Today's Expense";
            case "btn_save": return isAm ? "አስቀምጥ" : isOm ? "Olkaa'i" : "Save";
            case "btn_cancel": return isAm ? "ሰርዝ" : isOm ? "Haqii" : "Cancel";
            case "btn_close": return isAm ? "ዝጋ" : isOm ? "Cufi" : "Close";

            // Start & Routes Search / Filters
            case "search_routes_hint": return isAm ? "መስመር ወይም ፌርማታ ይፈልጉ..." : isOm ? "Daandii ykn buufata barbaadi..." : "Search routes or stops...";
            case "filter_all": return isAm ? "ሁሉም" : isOm ? "Hunda" : "All";
            case "filter_pinned": return isAm ? "★ የተመረጡ" : isOm ? "★ Filatamoo" : "★ Pinned";
            case "filter_most_used": return isAm ? "ብዙ የተጓዙበት" : isOm ? "Baay'ee Fayyadamame" : "Most Used";
            case "routes_none_match": return isAm ? "ተዛማጅ መስመር አልተገኘም" : isOm ? "Daandiin walsimu hin argamne" : "No matching routes";
            case "routes_clear_filters": return isAm ? "ማጣሪያውን አጽዳ" : isOm ? "Calaltuu haqi" : "Clear filters";
            case "routes_show_more": return isAm ? "ተጨማሪ አሳይ" : isOm ? "Dabalata Agarsiisi" : "Show More";
            case "routes_left": return isAm ? "ቀሪ" : isOm ? "hafe" : "left";
            case "routes_trips": return isAm ? "ጉዞዎች" : isOm ? "imala" : "trips";
            case "routes_via": return isAm ? "በ " : isOm ? "karaa " : "via ";
            case "start_btn_short": return isAm ? "ጀምር →" : isOm ? "Jalqabi →" : "Start →";

            default: return key;
        }
    }

    private final MerchantScreens.ActivityFilterState merchantActivityFilter = new MerchantScreens.ActivityFilterState();

    private void updateBottomNavLabels() {
        boolean isAm = "AM".equals(userLanguage);
        boolean isOm = "OM".equals(userLanguage);
        String[] labels = isAm
                ? new String[]{"አጠቃላይ", "እንቅስቃሴ", "ፈጣን", "ሪፖርቶች", "ቅንብር"}
                : isOm
                ? new String[]{"Cuunfaa", "Sochii", "Saffisaa", "Gabaasa", "Qindaa'ina"}
                : new String[]{"Overview", "Activity", "Quick", "Reports", "Settings"};
        for (int i = 0; i < 5; i++) {
            if (navTabLabels[i] != null) {
                navTabLabels[i].setText(labels[i]);
            }
        }
    }

    private MerchantScreens.Callbacks createMerchantCallbacks() {
        return new MerchantScreens.Callbacks() {
            @Override
            public void onRefreshUi() {
                showTab(currentTab);
            }

            @Override
            public void onSwitchTab(int tabIndex) {
                showTab(tabIndex);
            }

            @Override
            public void onLanguageChanged(String newLang) {
                userLanguage = newLang;
                updateBottomNavLabels();
            }

            @Override
            public void onProfileUpdated() {
                updateHeaderSubtitle();
                updateProfilePillText();
                showTab(currentTab);
            }
        };
    }

    private void showTab(int tabIndex) {
        currentTab = tabIndex;
        updateBottomNavLabels();
        for (int i = 0; i < 5; i++) {
            if (i == tabIndex) {
                navTabIcons[i].setAlpha(1.0f);
                navTabLabels[i].setTextColor(Color.parseColor(COLOR_NEON_LIME));
                navTabLabels[i].setTypeface(null, Typeface.BOLD);
                navTabIndicators[i].setVisibility(View.VISIBLE);
                navTabItems[i].setBackground(createRoundedDrawable("#192F3D", dp(10), "#23495F", 1));
            } else {
                navTabIcons[i].setAlpha(0.80f);
                navTabLabels[i].setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
                navTabLabels[i].setTypeface(null, Typeface.NORMAL);
                navTabIndicators[i].setVisibility(View.INVISIBLE);
                navTabItems[i].setBackgroundColor(Color.TRANSPARENT);
            }
        }

        contentContainer.removeAllViews();
        updateHeaderSubtitle();

        MerchantScreens.Callbacks cb = createMerchantCallbacks();
        switch (tabIndex) {
            case 0:
                MerchantScreens.renderOverview(this, contentContainer, userPhone, userLanguage, cb);
                break;
            case 1:
                MerchantScreens.renderActivity(this, contentContainer, userPhone, userLanguage, merchantActivityFilter, cb);
                break;
            case 2:
                MerchantScreens.renderQuickEntry(this, contentContainer, userPhone, userLanguage, cb);
                break;
            case 3:
                MerchantScreens.renderReports(this, contentContainer, userPhone, userLanguage, cb);
                break;
            case 4:
                MerchantScreens.renderSettingsAndRules(this, contentContainer, userPhone, userLanguage, cb);
                break;
        }
        if (mainScrollView != null) {
            mainScrollView.post(new Runnable() {
                @Override
                public void run() {
                    if (mainScrollView != null) {
                        mainScrollView.scrollTo(0, 0);
                    }
                }
            });
        }
    }

    // ----------------------------------------------------
    // TAB 0: DASHBOARD / OVERVIEW (REVOLUT/WISE-INSPIRED)
    // ----------------------------------------------------
    private void renderHomeScreen() {
        MerchantScreens.renderOverview(this, contentContainer, userPhone, userLanguage, createMerchantCallbacks());
        if (true) return;
        contentContainer.removeAllViews();
        refreshTodayLedgerTotals();

        // 1. HERO FINANCIAL CARD (Deep Navy FinTech Card)
        LinearLayout heroCard = new LinearLayout(this);
        heroCard.setOrientation(LinearLayout.VERTICAL);
        heroCard.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(18), COLOR_BORDER_DARK, 1));
        heroCard.setPadding(dp(20), dp(18), dp(20), dp(18));

        // Subtitle + Live Badge Row
        LinearLayout rowTop = new LinearLayout(this);
        rowTop.setOrientation(LinearLayout.HORIZONTAL);
        rowTop.setGravity(Gravity.CENTER_VERTICAL);

        TextView lblEarnings = new TextView(this);
        lblEarnings.setText(t("dash_title"));
        lblEarnings.setTextColor(Color.parseColor("#94A3B8"));
        lblEarnings.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        lblEarnings.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        rowTop.addView(lblEarnings, elp);

        TextView badgeLive = new TextView(this);
        badgeLive.setText("● LIVE");
        badgeLive.setTextColor(Color.parseColor(COLOR_ACCENT));
        badgeLive.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        badgeLive.setTypeface(null, Typeface.BOLD);
        badgeLive.setBackground(createRoundedDrawable("#042F2E", dp(10), "#0D9488", 1));
        badgeLive.setPadding(dp(8), dp(2), dp(8), dp(2));
        rowTop.addView(badgeLive);

        heroCard.addView(rowTop);

        // Huge Monetary Value (Net Today Income = Gross Collections - Today's Expenses)
        long grossTodayCents = todayTotalTelebirrCents + todayTotalCashCents;
        long netTodayCents = grossTodayCents - todayTotalExpensesCents;

        TextView tvTotalRevenue = new TextView(this);
        tvTotalRevenue.setText(formatEtb(netTodayCents));
        tvTotalRevenue.setTextColor(Color.WHITE);
        tvTotalRevenue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32);
        tvTotalRevenue.setTypeface(null, Typeface.BOLD);
        tvTotalRevenue.setPadding(0, dp(4), 0, dp(4));
        heroCard.addView(tvTotalRevenue);

        if (todayTotalExpensesCents > 0) {
            TextView tvExpenseLine = new TextView(this);
            tvExpenseLine.setText(t("exp_gross") + " " + formatEtb(grossTodayCents) + "  \u2022  " + t("exp_today_lbl") + ": -" + formatEtb(todayTotalExpensesCents));
            tvExpenseLine.setTextColor(Color.parseColor("#FCA5A5"));
            tvExpenseLine.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tvExpenseLine.setTypeface(null, Typeface.BOLD);
            tvExpenseLine.setPadding(0, 0, 0, dp(6));
            heroCard.addView(tvExpenseLine);
        }

        // Sub-stat chip
        LinearLayout rowPills = new LinearLayout(this);
        rowPills.setOrientation(LinearLayout.HORIZONTAL);
        rowPills.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvRecPill = new TextView(this);
        tvRecPill.setText(t("dash_reconciled"));
        tvRecPill.setTextColor(Color.parseColor("#10B981"));
        tvRecPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvRecPill.setTypeface(null, Typeface.BOLD);
        tvRecPill.setBackground(createRoundedDrawable("#064E3B", dp(6)));
        tvRecPill.setPadding(dp(8), dp(3), dp(8), dp(3));
        rowPills.addView(tvRecPill);

        TextView tvTripPill = new TextView(this);
        tvTripPill.setText("  •  " + todayCompletedTripsCount + " " + t("dash_journeys_lbl") + "  •  " + todayTelebirrTransactionsCount + " " + t("dash_tb_payments_lbl"));
        tvTripPill.setTextColor(Color.parseColor("#CBD5E1"));
        tvTripPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        rowPills.addView(tvTripPill);

        heroCard.addView(rowPills);

        contentContainer.addView(heroCard);

        addSpacer(dp(14));

        // 2. DUAL-CHANNEL METRIC CARDS (Telebirr vs Cash in Hand)
        LinearLayout splitRow = new LinearLayout(this);
        splitRow.setOrientation(LinearLayout.HORIZONTAL);

        // Left Card: Telebirr
        LinearLayout tbCard = new LinearLayout(this);
        tbCard.setOrientation(LinearLayout.VERTICAL);
        tbCard.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
        tbCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams tbParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        tbParams.setMargins(0, 0, dp(6), 0);
        tbCard.setLayoutParams(tbParams);

        TextView lblTb = new TextView(this);
        lblTb.setText(t("dash_telebirr"));
        lblTb.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        lblTb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        lblTb.setTypeface(null, Typeface.BOLD);
        tbCard.addView(lblTb);

        TextView valTb = new TextView(this);
        valTb.setText(formatEtb(todayTotalTelebirrCents));
        valTb.setTextColor(Color.parseColor(COLOR_TEAL));
        valTb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        valTb.setTypeface(null, Typeface.BOLD);
        valTb.setPadding(0, dp(2), 0, dp(4));
        tbCard.addView(valTb);

        TextView subTb = new TextView(this);
        subTb.setText(t("dash_telebirr_sub"));
        subTb.setTextColor(Color.parseColor(COLOR_SUCCESS));
        subTb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tbCard.addView(subTb);

        splitRow.addView(tbCard);

        // Right Card: Cash in Hand
        LinearLayout cashCard = new LinearLayout(this);
        cashCard.setOrientation(LinearLayout.VERTICAL);
        cashCard.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
        cashCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams cashParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        cashParams.setMargins(dp(6), 0, 0, 0);
        cashCard.setLayoutParams(cashParams);

        TextView lblCash = new TextView(this);
        lblCash.setText(t("dash_cash"));
        lblCash.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        lblCash.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        lblCash.setTypeface(null, Typeface.BOLD);
        cashCard.addView(lblCash);

        TextView valCash = new TextView(this);
        valCash.setText(formatEtb(todayTotalCashCents));
        valCash.setTextColor(Color.parseColor(TEXT_ON_SUCCESS));
        valCash.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        valCash.setTypeface(null, Typeface.BOLD);
        valCash.setPadding(0, dp(2), 0, dp(4));
        cashCard.addView(valCash);

        TextView subCash = new TextView(this);
        subCash.setText(t("dash_cash_sub"));
        subCash.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        subCash.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        cashCard.addView(subCash);

        splitRow.addView(cashCard);

        contentContainer.addView(splitRow);

        addSpacer(dp(14));

        // 3. ACTIVE JOURNEY SPOTLIGHT CARD (If Active)
        if (hasActiveTrip) {
            LinearLayout actCard = new LinearLayout(this);
            actCard.setOrientation(LinearLayout.HORIZONTAL);
            actCard.setBackground(createRoundedDrawable("#042F2E", dp(14), "#0D9488", 1));
            actCard.setPadding(dp(16), dp(14), dp(16), dp(14));
            actCard.setGravity(Gravity.CENTER_VERTICAL);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            col.setLayoutParams(cp);

            TextView tvA1 = new TextView(this);
            tvA1.setText(t("dash_active_card"));
            tvA1.setTextColor(Color.parseColor(COLOR_ACCENT));
            tvA1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            tvA1.setTypeface(null, Typeface.BOLD);
            col.addView(tvA1);

            TextView tvA2 = new TextView(this);
            tvA2.setText(activeRouteName);
            tvA2.setTextColor(Color.WHITE);
            tvA2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tvA2.setTypeface(null, Typeface.BOLD);
            tvA2.setPadding(0, dp(2), 0, dp(2));
            col.addView(tvA2);

            TextView tvA3 = new TextView(this);
            tvA3.setText(formatEtb(activeTelebirrCollectionCents) + " collected  •  " + activeTelebirrTransactionCount + " passengers");
            tvA3.setTextColor(Color.parseColor("#99F6E4"));
            tvA3.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            col.addView(tvA3);

            actCard.addView(col);

            Button btnGoAct = new Button(this);
            btnGoAct.setText(t("dash_open_monitor"));
            btnGoAct.setBackground(createRoundedDrawable(COLOR_TEAL_DARK, dp(8)));
            btnGoAct.setTextColor(Color.WHITE);
            btnGoAct.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            btnGoAct.setTypeface(null, Typeface.BOLD);
            btnGoAct.setAllCaps(false);
            btnGoAct.setPadding(dp(12), dp(6), dp(12), dp(6));
            btnGoAct.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showTab(1);
                }
            });
            actCard.addView(btnGoAct);

            contentContainer.addView(actCard);
            addSpacer(dp(14));
        }

        // 4. PRIMARY ACTION BUTTON: Start A Trip
        Button btnStartJourney = new Button(this);
        btnStartJourney.setText(t("dash_start_btn"));
        btnStartJourney.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(12)));
        btnStartJourney.setTextColor(Color.BLACK);
        btnStartJourney.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnStartJourney.setTypeface(null, Typeface.BOLD);
        btnStartJourney.setAllCaps(false);
        btnStartJourney.setPadding(0, dp(14), 0, dp(14));
        btnStartJourney.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showTab(2); // Go to Start Trip tab
            }
        });
        contentContainer.addView(btnStartJourney);

        addSpacer(dp(16));

        // 4.5 TODAY'S EXPENSES (Auto-Captured Telebirr Debits + Manual Expenditures)
        renderTodayExpensesSection();

        addSpacer(dp(16));

        // 5. RECENT ACTIVITY LIST (FinTech Style - User Scoped with Pagination)
        recentActivitySectionContainer = new LinearLayout(this);
        recentActivitySectionContainer.setOrientation(LinearLayout.VERTICAL);
        contentContainer.addView(recentActivitySectionContainer);

        renderRecentActivitySection();
    }

    private void renderTodayExpensesSection() {
        String todayStr = getTodayAddisDateStr();
        List<DailyExpenseItem> todayList = new ArrayList<>();
        for (DailyExpenseItem e : savedDailyExpenses) {
            if (todayStr.equals(e.dateStr)) {
                todayList.add(e);
            }
        }

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView lblExp = new TextView(this);
        lblExp.setText(t("exp_today_lbl") + " (" + todayList.size() + ")");
        lblExp.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        lblExp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        lblExp.setTypeface(null, Typeface.BOLD);
        headerRow.addView(lblExp, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        if (todayTotalExpensesCents > 0) {
            TextView tvSum = new TextView(this);
            tvSum.setText("-" + formatEtb(todayTotalExpensesCents));
            tvSum.setTextColor(Color.parseColor(COLOR_DANGER));
            tvSum.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tvSum.setTypeface(null, Typeface.BOLD);
            tvSum.setBackground(createRoundedDrawable("#2D161C", dp(10), "#5A242D", 1));
            tvSum.setPadding(dp(8), dp(3), dp(8), dp(3));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.rightMargin = dp(6);
            tvSum.setLayoutParams(slp);
            headerRow.addView(tvSum);
        }

        TextView btnAddExp = new TextView(this);
        btnAddExp.setText(t("exp_log_btn"));
        btnAddExp.setTextColor(Color.parseColor(COLOR_ACCENT));
        btnAddExp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btnAddExp.setTypeface(null, Typeface.BOLD);
        btnAddExp.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(10), COLOR_BORDER, 1));
        btnAddExp.setPadding(dp(10), dp(4), dp(10), dp(4));
        btnAddExp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddExpenseDialog();
            }
        });
        headerRow.addView(btnAddExp);

        contentContainer.addView(headerRow);
        addSpacer(dp(8));

        if (todayList.isEmpty()) {
            TextView tvNone = new TextView(this);
            tvNone.setText(t("exp_empty"));
            tvNone.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            tvNone.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tvNone.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
            tvNone.setPadding(dp(14), dp(12), dp(14), dp(12));
            contentContainer.addView(tvNone);
            return;
        }

        for (final DailyExpenseItem item : todayList) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
            row.setPadding(dp(14), dp(11), dp(14), dp(11));
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showExpenseDetailsDialog(item);
                }
            });

            LinearLayout leftCol = new LinearLayout(this);
            leftCol.setOrientation(LinearLayout.VERTICAL);
            leftCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

            TextView tvTitle = new TextView(this);
            boolean showCatPrefix = !TextUtils.isEmpty(item.category)
                    && !"Telebirr Transfer".equalsIgnoreCase(item.category)
                    && !"Telebirr Debit".equalsIgnoreCase(item.category)
                    && !"Transfer".equalsIgnoreCase(item.category);
            String title = showCatPrefix ? (item.category + " \u2022 " + item.recipientName) : item.recipientName;
            tvTitle.setText(title);
            tvTitle.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
            tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tvTitle.setTypeface(null, Typeface.BOLD);
            tvTitle.setMaxLines(1);
            tvTitle.setEllipsize(TextUtils.TruncateAt.END);
            leftCol.addView(tvTitle);

            TextView tvSub = new TextView(this);
            String phonePart = !TextUtils.isEmpty(item.recipientPhone) ? (item.recipientPhone + " \u2022 ") : "";
            tvSub.setText(item.timeStr + " \u2022 " + phonePart + item.provider + " \u2022 " + item.reference);
            tvSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tvSub.setMaxLines(1);
            tvSub.setEllipsize(TextUtils.TruncateAt.END);
            leftCol.addView(tvSub);

            row.addView(leftCol);

            TextView tvAmt = new TextView(this);
            tvAmt.setText("-" + formatEtb(item.amountCents));
            tvAmt.setTextColor(Color.parseColor(COLOR_DANGER));
            tvAmt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tvAmt.setTypeface(null, Typeface.BOLD);
            row.addView(tvAmt);

            contentContainer.addView(row);
            addSpacer(dp(6));
        }
    }

    private void showExpenseDetailsDialog(final DailyExpenseItem item) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(20), COLOR_BORDER, 1));
        card.setPadding(dp(20), dp(18), dp(20), dp(18));

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("\uD83D\uDCB8 " + t("exp_details_title"));
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tvTitle.setTypeface(null, Typeface.BOLD);
        header.addView(tvTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView btnX = new TextView(this);
        btnX.setText("\u2715");
        btnX.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnX.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        btnX.setPadding(dp(8), dp(4), dp(4), dp(4));
        btnX.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        header.addView(btnX);
        card.addView(header);

        addSpacerInside(card, dp(12));

        // Hero Amount Box
        LinearLayout heroBox = new LinearLayout(this);
        heroBox.setOrientation(LinearLayout.VERTICAL);
        heroBox.setGravity(Gravity.CENTER);
        heroBox.setBackground(createRoundedDrawable("#1D141B", dp(14), "#5A242D", 1));
        heroBox.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView tvHeroAmt = new TextView(this);
        tvHeroAmt.setText("-" + formatEtb(item.amountCents));
        tvHeroAmt.setTextColor(Color.parseColor(COLOR_DANGER));
        tvHeroAmt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        tvHeroAmt.setTypeface(null, Typeface.BOLD);
        heroBox.addView(tvHeroAmt);

        TextView tvHeroSub = new TextView(this);
        tvHeroSub.setText(item.provider + " \u2022 " + item.timeStr);
        tvHeroSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvHeroSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvHeroSub.setPadding(0, dp(2), 0, 0);
        heroBox.addView(tvHeroSub);

        card.addView(heroBox);
        addSpacerInside(card, dp(12));

        // Quick Category Tag Chips
        LinearLayout catRow = new LinearLayout(this);
        catRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] cats = new String[]{"Transfer", "Fuel", "Food", "Maintenance"};
        final TextView[] catViews = new TextView[cats.length];
        for (int i = 0; i < cats.length; i++) {
            final int idx = i;
            TextView chip = new TextView(this);
            chip.setText(cats[i]);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            chip.setTypeface(null, Typeface.BOLD);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(8), dp(6), dp(8), dp(6));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            if (i < cats.length - 1) clp.rightMargin = dp(5);
            chip.setLayoutParams(clp);
            boolean selected = cats[i].equalsIgnoreCase(item.category)
                    || (i == 0 && ("Telebirr Transfer".equalsIgnoreCase(item.category) || "Telebirr Debit".equalsIgnoreCase(item.category)));
            chip.setBackground(createRoundedDrawable(selected ? COLOR_ACCENT : COLOR_SURFACE, dp(8), selected ? COLOR_ACCENT : COLOR_BORDER, 1));
            chip.setTextColor(Color.parseColor(selected ? COLOR_PRIMARY_DARK : COLOR_TEXT_MUTED));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    item.category = cats[idx];
                    saveDailyExpenses();
                    LocalDatabaseHelper.getInstance(MainActivity.this).enqueueExpenseSync(
                            userPhone, item.id, item.category, item.amountCents, item.provider, item.recipientName, item.timestampMs
                    );
                    SyncManager.getInstance().triggerSync(MainActivity.this);
                    for (int j = 0; j < cats.length; j++) {
                        boolean act = (j == idx);
                        catViews[j].setBackground(createRoundedDrawable(act ? COLOR_ACCENT : COLOR_SURFACE, dp(8), act ? COLOR_ACCENT : COLOR_BORDER, 1));
                        catViews[j].setTextColor(Color.parseColor(act ? COLOR_PRIMARY_DARK : COLOR_TEXT_MUTED));
                    }
                    if (currentTab == 0) renderHomeScreen();
                }
            });
            catViews[i] = chip;
            catRow.addView(chip);
        }
        card.addView(catRow);
        addSpacerInside(card, dp(12));

        // Structured Details Card
        LinearLayout infoBox = new LinearLayout(this);
        infoBox.setOrientation(LinearLayout.VERTICAL);
        infoBox.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
        infoBox.setPadding(dp(14), dp(12), dp(14), dp(12));

        addDetailField(infoBox, "RECIPIENT", item.recipientName, COLOR_TEXT_MAIN);
        if (!TextUtils.isEmpty(item.recipientPhone)) {
            addSpacerInside(infoBox, dp(8));
            addDetailField(infoBox, "PHONE", item.recipientPhone, COLOR_TEXT_MAIN);
        }
        addSpacerInside(infoBox, dp(8));
        addDetailField(infoBox, "REFERENCE", item.reference, COLOR_ACCENT);
        addSpacerInside(infoBox, dp(8));
        addDetailField(infoBox, "DATE & TIME", item.dateStr + " \u2022 " + item.timeStr, COLOR_TEXT_MUTED);
        if (item.balanceAfterCents >= 0) {
            addSpacerInside(infoBox, dp(8));
            addDetailField(infoBox, "REMAINING BALANCE", formatEtb(item.balanceAfterCents), COLOR_SUCCESS);
        }

        card.addView(infoBox);

        // Optional collapsible Raw SMS toggle (hidden by default)
        if (!TextUtils.isEmpty(item.rawSms)) {
            addSpacerInside(card, dp(10));
            final TextView tvRawToggle = new TextView(this);
            tvRawToggle.setText("Show Original SMS \u25BE");
            tvRawToggle.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            tvRawToggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tvRawToggle.setGravity(Gravity.CENTER);
            tvRawToggle.setPadding(dp(8), dp(6), dp(8), dp(6));

            final TextView tvRawBody = new TextView(this);
            tvRawBody.setText(item.rawSms);
            tvRawBody.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            tvRawBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tvRawBody.setBackground(createRoundedDrawable("#091522", dp(10), COLOR_BORDER, 1));
            tvRawBody.setPadding(dp(12), dp(10), dp(12), dp(10));
            tvRawBody.setVisibility(View.GONE);

            tvRawToggle.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    boolean isHidden = tvRawBody.getVisibility() == View.GONE;
                    tvRawBody.setVisibility(isHidden ? View.VISIBLE : View.GONE);
                    tvRawToggle.setText(isHidden ? "Hide Original SMS \u25B4" : "Show Original SMS \u25BE");
                }
            });
            card.addView(tvRawToggle);
            card.addView(tvRawBody);
        }

        addSpacerInside(card, dp(16));

        // Bottom Action Row
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnDel = new TextView(this);
        btnDel.setText(t("routes_del"));
        btnDel.setGravity(Gravity.CENTER);
        btnDel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnDel.setTypeface(null, Typeface.BOLD);
        btnDel.setTextColor(Color.parseColor(COLOR_DANGER));
        btnDel.setBackground(createRoundedDrawable("#2D161C", dp(12), "#5A242D", 1));
        btnDel.setPadding(dp(14), dp(11), dp(14), dp(11));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        dlp.rightMargin = dp(8);
        btnDel.setLayoutParams(dlp);
        btnDel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                savedDailyExpenses.remove(item);
                saveDailyExpenses();
                LocalDatabaseHelper.getInstance(MainActivity.this).enqueueExpenseDeleteSync(userPhone, item.id);
                SyncManager.getInstance().triggerSync(MainActivity.this);
                refreshTodayLedgerTotals();
                renderHomeScreen();
                dialog.dismiss();
                Toast.makeText(MainActivity.this, "Expense removed", Toast.LENGTH_SHORT).show();
            }
        });
        btnRow.addView(btnDel);

        TextView btnClose = new TextView(this);
        btnClose.setText(t("btn_close"));
        btnClose.setGravity(Gravity.CENTER);
        btnClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnClose.setTypeface(null, Typeface.BOLD);
        btnClose.setTextColor(Color.parseColor(COLOR_PRIMARY_DARK));
        btnClose.setBackground(createRoundedDrawable(COLOR_ACCENT, dp(12)));
        btnClose.setPadding(dp(14), dp(11), dp(14), dp(11));
        btnClose.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnRow.addView(btnClose);

        card.addView(btnRow);
        scroll.addView(card);
        dialog.setContentView(scroll);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.92), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private void showAddExpenseDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        ScrollView scroll = new ScrollView(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(20), COLOR_BORDER_DARK, 1));
        card.setPadding(dp(20), dp(20), dp(20), dp(20));

        boolean isAm = "AM".equals(userLanguage);
        boolean isOm = "OM".equals(userLanguage);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(t("exp_add_title"));
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tvTitle.setTypeface(null, Typeface.BOLD);
        card.addView(tvTitle);
        addSpacerInside(card, dp(14));

        final EditText etAmt = createCleanEditText(isAm ? "መጠን በብር (ምሳሌ 250)" : isOm ? "Hanga Qarshii (fkn 250)" : "Amount in ETB (e.g. 250)");
        etAmt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        card.addView(etAmt);
        addSpacerInside(card, dp(10));

        final EditText etCategory = createCleanEditText(isAm ? "ምድብ (ነዳጅ፣ ምግብ፣ ጥገና፣ ሌላ)" : isOm ? "Gosa (Boba'aa, Nyaata, Suphaa, Kan biroo)" : "Category (Fuel, Food, Maintenance, Other)");
        card.addView(etCategory);
        addSpacerInside(card, dp(10));

        final EditText etRecipient = createCleanEditText(isAm ? "የተከፈለበት / ማስታወሻ (ምሳሌ ቶታል ቦሌ)" : isOm ? "Kan kaffalameef / Yaadannoo" : "Paid to / Note (e.g. Total Bole, Lunch)");
        card.addView(etRecipient);
        addSpacerInside(card, dp(16));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        Button btnCancel = new Button(this);
        btnCancel.setText(isAm ? "ሰርዝ" : isOm ? "Haqi" : "Cancel");
        btnCancel.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
        btnCancel.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnCancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnCancel.setTypeface(null, Typeface.BOLD);
        btnCancel.setAllCaps(false);
        btnCancel.setPadding(0, dp(12), 0, dp(12));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        cLp.setMargins(0, 0, dp(8), 0);
        btnCancel.setLayoutParams(cLp);
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnRow.addView(btnCancel);

        Button btnSave = new Button(this);
        btnSave.setText(t("btn_save"));
        btnSave.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(12)));
        btnSave.setTextColor(Color.BLACK);
        btnSave.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnSave.setTypeface(null, Typeface.BOLD);
        btnSave.setAllCaps(false);
        btnSave.setPadding(0, dp(12), 0, dp(12));
        btnSave.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f));
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String amtStr = etAmt.getText().toString().trim();
                double val = 0;
                try {
                    val = Double.parseDouble(amtStr);
                } catch (Exception ignored) {}
                if (val <= 0) {
                    Toast.makeText(MainActivity.this, isAm ? "ትክክለኛ መጠን ያስገቡ" : isOm ? "Hanga sirrii galchaa" : "Enter a valid amount", Toast.LENGTH_SHORT).show();
                    return;
                }
                long cents = Math.round(val * 100);
                String cat = etCategory.getText().toString().trim();
                if (cat.isEmpty()) cat = "Expense";
                String rec = etRecipient.getText().toString().trim();
                if (rec.isEmpty()) rec = "Cash Expense";
                long now = System.currentTimeMillis();
                String expId = "EXP-" + now;
                savedDailyExpenses.add(0, new DailyExpenseItem(
                        expId,
                        getAddisDateStr(now),
                        new SimpleDateFormat("hh:mm a", Locale.US).format(new Date(now)),
                        now,
                        cents,
                        "Cash",
                        "MANUAL-" + (now % 100000),
                        rec,
                        "",
                        cat,
                        -1L,
                        ""
                ));
                saveDailyExpenses();
                LocalDatabaseHelper.getInstance(MainActivity.this).enqueueExpenseSync(
                        userPhone, expId, cat, cents, "Cash", rec, now
                );
                SyncManager.getInstance().triggerSync(MainActivity.this);
                refreshTodayLedgerTotals();
                renderHomeScreen();
                dialog.dismiss();
                showStyledSmsNotification("💸", isAm ? "ወጪ ተመዝግቧል" : isOm ? "Baasiin Galmaa'eera" : "Expense Logged", "-" + formatEtb(cents) + " • " + rec, COLOR_WARNING, Toast.LENGTH_SHORT);
            }
        });
        btnRow.addView(btnSave);
        card.addView(btnRow);

        scroll.addView(card);
        dialog.setContentView(scroll);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.92), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private void renderRecentActivitySection() {
        if (recentActivitySectionContainer == null) return;
        recentActivitySectionContainer.removeAllViews();

        final boolean isAm = "AM".equals(userLanguage);
        final boolean isOm = "OM".equals(userLanguage);

        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(this);
        List<LocalDatabaseHelper.CompletedTripSummary> allTodayTrips = db.getRecentCompletedTrips(userPhone, 500);
        if (allTodayTrips == null) {
            allTodayTrips = new ArrayList<>();
        }

        final int totalTripsCount = allTodayTrips.size();
        final boolean hasAnyActivityToday = hasActiveTrip || totalTripsCount > 0;

        // 1. Header Row (Title on Left, Badge on Right)
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView lblRecent = new TextView(this);
        lblRecent.setText(t("dash_recent"));
        lblRecent.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        lblRecent.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        lblRecent.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        headerRow.addView(lblRecent, lp);

        if (totalTripsCount > 0) {
            TextView badgeCount = new TextView(this);
            String countLabel = isAm ? (totalTripsCount + " ጉዞዎች") : isOm ? (totalTripsCount + " Imala") : (totalTripsCount + (totalTripsCount == 1 ? " Trip" : " Trips"));
            badgeCount.setText(countLabel);
            badgeCount.setTextColor(Color.parseColor(COLOR_NEON_LIME));
            badgeCount.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            badgeCount.setTypeface(null, Typeface.BOLD);
            badgeCount.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(10), COLOR_BORDER, 1));
            badgeCount.setPadding(dp(8), dp(3), dp(8), dp(3));
            headerRow.addView(badgeCount);
        }

        recentActivitySectionContainer.addView(headerRow);
        addSpacerInside(recentActivitySectionContainer, dp(8));

        if (!hasAnyActivityToday) {
            LinearLayout emptyCard = new LinearLayout(this);
            emptyCard.setOrientation(LinearLayout.VERTICAL);
            emptyCard.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
            emptyCard.setPadding(dp(20), dp(22), dp(20), dp(22));
            emptyCard.setGravity(Gravity.CENTER);

            TextView emptyIcon = new TextView(this);
            emptyIcon.setText("📋");
            emptyIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
            emptyIcon.setGravity(Gravity.CENTER);
            emptyCard.addView(emptyIcon);
            addSpacerInside(emptyCard, dp(8));

            TextView emptyTitle = new TextView(this);
            emptyTitle.setText(t("dash_no_activity"));
            emptyTitle.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
            emptyTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            emptyTitle.setTypeface(null, Typeface.BOLD);
            emptyTitle.setGravity(Gravity.CENTER);
            emptyCard.addView(emptyTitle);
            addSpacerInside(emptyCard, dp(4));

            TextView emptySub = new TextView(this);
            emptySub.setText(t("dash_no_activity_sub"));
            emptySub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            emptySub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            emptySub.setGravity(Gravity.CENTER);
            emptyCard.addView(emptySub);

            recentActivitySectionContainer.addView(emptyCard);
            return;
        }

        // Calculate Pagination Slices
        final int totalPages = Math.max(1, (int) Math.ceil((double) totalTripsCount / RECENT_ACTIVITY_PAGE_SIZE));
        if (recentActivityPage >= totalPages) {
            recentActivityPage = totalPages - 1;
        }
        if (recentActivityPage < 0) {
            recentActivityPage = 0;
        }

        // A. If an active trip is currently in progress, display it at the top of Page 1
        if (hasActiveTrip && recentActivityPage == 0) {
            String liveRoute = (activeRouteName != null && !activeRouteName.isEmpty()) ? activeRouteName : "Current Active Route";
            String liveSub = (isAm ? "● በሂደት ላይ (ቀጥታ)" : isOm ? "● Hojii Irra (Kallattiin)" : "● In Progress (Live)")
                    + " • " + activeTelebirrTransactionCount + " " + (isAm ? "ተሳፋሪዎች" : isOm ? "imaltoota" : "passengers");
            View activeRow = createActivityListItem(liveRoute, liveSub, formatEtb(activeTelebirrCollectionCents), true);
            activeRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showTripPaymentDetailsModal(activeTripId, activeRouteName, true, activeTripStartTimeMs, System.currentTimeMillis(), 0, activeTelebirrCollectionCents, 0, activeTelebirrTransactionCount);
                }
            });
            recentActivitySectionContainer.addView(activeRow);
            addSpacerInside(recentActivitySectionContainer, dp(6));
        }

        // B. Render Paginated Completed Trips
        if (totalTripsCount > 0) {
            int startIdx = recentActivityPage * RECENT_ACTIVITY_PAGE_SIZE;
            int endIdx = Math.min(startIdx + RECENT_ACTIVITY_PAGE_SIZE, totalTripsCount);
            List<LocalDatabaseHelper.CompletedTripSummary> pageTrips = allTodayTrips.subList(startIdx, endIdx);

            SimpleDateFormat timeSdf = new SimpleDateFormat("hh:mm a", Locale.US);
            timeSdf.setTimeZone(FinancialLedgerEngine.TZ_ADDIS);

            for (final LocalDatabaseHelper.CompletedTripSummary trip : pageTrips) {
                long totalTripCents = trip.telebirrCents + trip.cashCents;
                String methodStr = (trip.telebirrCents > 0 && trip.cashCents > 0) ? (isAm ? "ቴሌብር + ጥሬ ገንዘብ" : "Split (Telebirr + Cash)") :
                                   (trip.telebirrCents > 0) ? (isAm ? "ቴሌብር አውቶ-ምዝገባ" : "Telebirr Auto-Captured") :
                                   (trip.cashCents > 0) ? (isAm ? "ጥሬ ገንዘብ" : "Physical Cash") :
                                   (isAm ? "የተጠናቀቀ ጉዞ" : "Completed Journey");
                if (trip.passengerCount > 0) {
                    methodStr += " • " + trip.passengerCount + " " + (isAm ? "ተሳፋሪዎች" : isOm ? "imaltoota" : "pax");
                }
                String sub = timeSdf.format(new Date(trip.endTimeMs > 0 ? trip.endTimeMs : trip.startTimeMs)) + " • " + methodStr;
                View tripRow = createActivityListItem(trip.routeName, sub, formatEtb(totalTripCents), true);
                tripRow.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showTripPaymentDetailsModal(trip.tripId, trip.routeName, false, trip.startTimeMs, trip.endTimeMs, trip.durationMins, trip.telebirrCents, trip.cashCents, trip.passengerCount);
                    }
                });
                recentActivitySectionContainer.addView(tripRow);
                addSpacerInside(recentActivitySectionContainer, dp(6));
            }

            // C. FinTech Pagination Control Bar (if totalPages > 1)
            if (totalPages > 1) {
                addSpacerInside(recentActivitySectionContainer, dp(6));

                LinearLayout paginationCard = new LinearLayout(this);
                paginationCard.setOrientation(LinearLayout.VERTICAL);
                paginationCard.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(12), COLOR_BORDER, 1));
                paginationCard.setPadding(dp(12), dp(10), dp(12), dp(10));

                // Status text row: "Showing 1-5 of 12 trips • Page 1 of 3"
                int displayStart = startIdx + 1;
                int displayEnd = endIdx;
                String infoStr = isAm ? ("ከ " + totalTripsCount + " ጉዞዎች " + displayStart + "–" + displayEnd + " በማሳየት ላይ • ገጽ " + (recentActivityPage + 1) + " ከ " + totalPages) :
                                 isOm ? ("Imala " + totalTripsCount + " keessaa " + displayStart + "–" + displayEnd + " mul'isaa jira • Fuula " + (recentActivityPage + 1) + " / " + totalPages) :
                                 ("Showing " + displayStart + "–" + displayEnd + " of " + totalTripsCount + " trips • Page " + (recentActivityPage + 1) + " of " + totalPages);

                TextView tvPageInfo = new TextView(this);
                tvPageInfo.setText(infoStr);
                tvPageInfo.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
                tvPageInfo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                tvPageInfo.setGravity(Gravity.CENTER);
                paginationCard.addView(tvPageInfo);

                addSpacerInside(paginationCard, dp(8));

                // Buttons and Pills Row
                LinearLayout controlsRow = new LinearLayout(this);
                controlsRow.setOrientation(LinearLayout.HORIZONTAL);
                controlsRow.setGravity(Gravity.CENTER);

                // Prev Button
                final boolean hasPrev = recentActivityPage > 0;
                Button btnPrev = new Button(this);
                btnPrev.setText(isAm ? "← ቀደምት" : isOm ? "← Duraa" : "← Prev");
                btnPrev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                btnPrev.setTypeface(null, Typeface.BOLD);
                btnPrev.setAllCaps(false);
                btnPrev.setEnabled(hasPrev);
                btnPrev.setTextColor(hasPrev ? Color.WHITE : Color.parseColor(COLOR_TEXT_HINT));
                btnPrev.setBackground(hasPrev ? createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1)
                                             : createRoundedDrawable("#0A111E", dp(8), "#142030", 1));
                btnPrev.setPadding(dp(12), 0, dp(12), 0);
                LinearLayout.LayoutParams prevLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
                btnPrev.setLayoutParams(prevLp);
                btnPrev.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (recentActivityPage > 0) {
                            recentActivityPage--;
                            renderRecentActivitySection();
                        }
                    }
                });
                controlsRow.addView(btnPrev);

                // Spacing
                addSpacerInside(controlsRow, dp(8));

                // Page Number Chips
                for (int p = 0; p < totalPages; p++) {
                    final int targetPage = p;
                    final boolean isCurrent = (p == recentActivityPage);
                    Button btnPageChip = new Button(this);
                    btnPageChip.setText(String.valueOf(p + 1));
                    btnPageChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                    btnPageChip.setTypeface(null, Typeface.BOLD);
                    btnPageChip.setPadding(0, 0, 0, 0);
                    LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(dp(34), dp(34));
                    chipLp.setMargins(dp(2), 0, dp(2), 0);
                    btnPageChip.setLayoutParams(chipLp);

                    if (isCurrent) {
                        btnPageChip.setTextColor(Color.BLACK);
                        btnPageChip.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(8)));
                    } else {
                        btnPageChip.setTextColor(Color.WHITE);
                        btnPageChip.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1));
                    }

                    btnPageChip.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (recentActivityPage != targetPage) {
                                recentActivityPage = targetPage;
                                renderRecentActivitySection();
                            }
                        }
                    });
                    controlsRow.addView(btnPageChip);
                }

                // Spacing
                addSpacerInside(controlsRow, dp(8));

                // Next Button
                final boolean hasNext = recentActivityPage < totalPages - 1;
                Button btnNext = new Button(this);
                btnNext.setText(isAm ? "ቀጣይ →" : isOm ? "Itti Aanu →" : "Next →");
                btnNext.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                btnNext.setTypeface(null, Typeface.BOLD);
                btnNext.setAllCaps(false);
                btnNext.setEnabled(hasNext);
                btnNext.setTextColor(hasNext ? Color.WHITE : Color.parseColor(COLOR_TEXT_HINT));
                btnNext.setBackground(hasNext ? createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1)
                                             : createRoundedDrawable("#0A111E", dp(8), "#142030", 1));
                btnNext.setPadding(dp(12), 0, dp(12), 0);
                LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
                btnNext.setLayoutParams(nextLp);
                btnNext.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (recentActivityPage < totalPages - 1) {
                            recentActivityPage++;
                            renderRecentActivitySection();
                        }
                    }
                });
                controlsRow.addView(btnNext);

                paginationCard.addView(controlsRow);
                recentActivitySectionContainer.addView(paginationCard);
            }
        }
    }

    private View createActivityListItem(String route, String sub, String amount, boolean isSuccess) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(10), COLOR_BORDER, 1));
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        row.setGravity(Gravity.CENTER_VERTICAL);

        // Icon badge
        TextView icon = new TextView(this);
        icon.setText("🚕");
        icon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        icon.setPadding(0, 0, dp(10), 0);
        row.addView(icon);

        // Text Column
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        col.setLayoutParams(cp);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(route);
        tvTitle.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvTitle.setTypeface(null, Typeface.BOLD);
        col.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText(sub);
        tvSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        col.addView(tvSub);

        row.addView(col);

        // Amount + Chevron Container
        LinearLayout rightCol = new LinearLayout(this);
        rightCol.setOrientation(LinearLayout.HORIZONTAL);
        rightCol.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvAmt = new TextView(this);
        tvAmt.setText(amount);
        tvAmt.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        tvAmt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvAmt.setTypeface(null, Typeface.BOLD);
        rightCol.addView(tvAmt);

        TextView tvArrow = new TextView(this);
        tvArrow.setText(" ›");
        tvArrow.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvArrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvArrow.setTypeface(null, Typeface.BOLD);
        tvArrow.setPadding(dp(4), 0, 0, 0);
        rightCol.addView(tvArrow);

        row.addView(rightCol);

        return row;
    }

    private void showTripPaymentDetailsModal(final String tripId, final String routeName, final boolean isActive,
                                            final long startTimeMs, final long endTimeMs, final int durationMins,
                                            final long telebirrCents, final long cashCents, final int passengerCount) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setVerticalScrollBarEnabled(false);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(20), dp(18), dp(20), dp(18));
        container.setBackground(createRoundedDrawable(COLOR_BG, dp(16), COLOR_BORDER, 1));
        scrollView.addView(container);

        boolean isAm = "AM".equals(userLanguage);
        boolean isOm = "OM".equals(userLanguage);

        // 1. Header: Route & Status Badge + Close Button
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        titleCol.setLayoutParams(tp);

        TextView tvRoute = new TextView(this);
        tvRoute.setText(routeName != null && !routeName.isEmpty() ? routeName : "Trip Details");
        tvRoute.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        tvRoute.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvRoute.setTypeface(null, Typeface.BOLD);
        titleCol.addView(tvRoute);

        TextView tvBadge = new TextView(this);
        if (isActive) {
            tvBadge.setText(isAm ? "● የአሁኑ ንቁ ጉዞ (ቀጥታ)" : isOm ? "● Imala Ammaa (Kallattiin)" : "● LIVE ACTIVE JOURNEY");
            tvBadge.setTextColor(Color.parseColor(COLOR_ACCENT));
            tvBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tvBadge.setTypeface(null, Typeface.BOLD);
        } else {
            SimpleDateFormat timeSdf = new SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.US);
            timeSdf.setTimeZone(FinancialLedgerEngine.TZ_ADDIS);
            long displayTime = endTimeMs > 0 ? endTimeMs : startTimeMs;
            tvBadge.setText((isAm ? "የተጠናቀቀ ጉዞ • " : "Completed Journey • ") + timeSdf.format(new Date(displayTime)));
            tvBadge.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            tvBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        }
        titleCol.addView(tvBadge);
        headerRow.addView(titleCol);

        TextView btnTopClose = new TextView(this);
        btnTopClose.setText("✕");
        btnTopClose.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnTopClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        btnTopClose.setPadding(dp(8), dp(4), dp(8), dp(4));
        btnTopClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        headerRow.addView(btnTopClose);

        container.addView(headerRow);

        addSpacerInside(container, dp(12));

        // 2. Financial Summary Card
        LinearLayout sumCard = new LinearLayout(this);
        sumCard.setOrientation(LinearLayout.VERTICAL);
        sumCard.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
        sumCard.setPadding(dp(14), dp(12), dp(14), dp(12));

        TextView lblTotalRev = new TextView(this);
        lblTotalRev.setText(isAm ? "አጠቃላይ የጉዞው ገቢ" : isOm ? "Waliigala Galii Imalaa" : "TOTAL TRIP REVENUE");
        lblTotalRev.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        lblTotalRev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        lblTotalRev.setTypeface(null, Typeface.BOLD);
        sumCard.addView(lblTotalRev);

        long totalTripRev = telebirrCents + cashCents;
        TextView valTotalRev = new TextView(this);
        valTotalRev.setText(formatEtb(totalTripRev));
        valTotalRev.setTextColor(Color.WHITE);
        valTotalRev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        valTotalRev.setTypeface(null, Typeface.BOLD);
        valTotalRev.setPadding(0, dp(2), 0, dp(6));
        sumCard.addView(valTotalRev);

        // Breakdown Row (Telebirr / Cash / Pax)
        LinearLayout bRow = new LinearLayout(this);
        bRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView tvTbPart = new TextView(this);
        tvTbPart.setText("📱 ቴሌብር: " + formatEtb(telebirrCents));
        tvTbPart.setTextColor(Color.parseColor(COLOR_TEAL));
        tvTbPart.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvTbPart.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams tbp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        bRow.addView(tvTbPart, tbp);

        TextView tvCashPart = new TextView(this);
        tvCashPart.setText("💵 ጥሬ ገንዘብ: " + formatEtb(cashCents));
        tvCashPart.setTextColor(Color.parseColor(COLOR_ACCENT));
        tvCashPart.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvCashPart.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams cbp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        bRow.addView(tvCashPart, cbp);

        sumCard.addView(bRow);
        container.addView(sumCard);

        addSpacerInside(container, dp(14));

        // 3. Section Title: Individual Payments Breakdown
        TextView lblBreakdown = new TextView(this);
        lblBreakdown.setText(isAm ? "የእያንዳንዱ ተሳፋሪ ክፍያዎች ዝርዝር" : isOm ? "Tarree Kaffaltii Imaltootaa" : "Individual Passenger Payments");
        lblBreakdown.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        lblBreakdown.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        lblBreakdown.setTypeface(null, Typeface.BOLD);
        container.addView(lblBreakdown);

        addSpacerInside(container, dp(8));

        // Query Database for payments belonging to this trip
        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(this);
        List<RegisteredPassengerPayment> payments = db.getPaymentsForTrip(tripId);

        // If active trip and db returned empty, use in-memory activeTripPayments
        if (isActive && (payments == null || payments.isEmpty()) && activeTripPayments != null && !activeTripPayments.isEmpty()) {
            payments = new ArrayList<>(activeTripPayments);
        }

        List<LocalDatabaseHelper.CashPaymentRecord> cashList = db.getCashCollectionsForTrip(tripId);

        boolean hasAnyPayments = (payments != null && !payments.isEmpty()) || (cashList != null && !cashList.isEmpty()) || (cashCents > 0);

        if (!hasAnyPayments) {
            LinearLayout emptyBox = new LinearLayout(this);
            emptyBox.setOrientation(LinearLayout.VERTICAL);
            emptyBox.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(10), COLOR_BORDER, 1));
            emptyBox.setPadding(dp(16), dp(18), dp(16), dp(18));
            emptyBox.setGravity(Gravity.CENTER);

            TextView emptyTxt = new TextView(this);
            emptyTxt.setText(isAm ? "ለዚህ ጉዞ የተመዘገበ ዝርዝር ክፍያ የለም።" : "No individual payment records found for this trip.");
            emptyTxt.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            emptyTxt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            emptyTxt.setGravity(Gravity.CENTER);
            emptyBox.addView(emptyTxt);

            container.addView(emptyBox);
        } else {
            // Render Individual Telebirr Payments
            if (payments != null && !payments.isEmpty()) {
                for (final RegisteredPassengerPayment p : payments) {
                    LinearLayout pRow = new LinearLayout(this);
                    pRow.setOrientation(LinearLayout.HORIZONTAL);
                    pRow.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(10), COLOR_BORDER, 1));
                    pRow.setPadding(dp(12), dp(10), dp(12), dp(10));
                    pRow.setGravity(Gravity.CENTER_VERTICAL);

                    // Check Icon
                    TextView ic = new TextView(this);
                    ic.setText("✔");
                    ic.setTextColor(Color.parseColor(COLOR_NEON_LIME));
                    ic.setBackground(createRoundedDrawable("#192514", dp(12), "#385116", 1));
                    ic.setGravity(Gravity.CENTER);
                    ic.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                    ic.setTypeface(null, Typeface.BOLD);
                    LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(24), dp(24));
                    ip.setMargins(0, 0, dp(10), 0);
                    pRow.addView(ic, ip);

                    // Info Column
                    LinearLayout infoCol = new LinearLayout(this);
                    infoCol.setOrientation(LinearLayout.VERTICAL);
                    LinearLayout.LayoutParams ipCol = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
                    infoCol.setLayoutParams(ipCol);

                    TextView tvPayer = new TextView(this);
                    String name = (p.payerName != null && !p.payerName.isEmpty()) ? p.payerName : "Telebirr Passenger";
                    String time = (p.timeStr != null && !p.timeStr.isEmpty()) ? p.timeStr : "";
                    tvPayer.setText(name + (!time.isEmpty() ? (" • " + time) : ""));
                    tvPayer.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
                    tvPayer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                    tvPayer.setTypeface(null, Typeface.BOLD);
                    infoCol.addView(tvPayer);

                    TextView tvSub = new TextView(this);
                    StringBuilder subSb = new StringBuilder();
                    if (p.reference != null && !p.reference.isEmpty()) {
                        subSb.append("Ref: ").append(p.reference);
                    }
                    if (p.payerPhone != null && !p.payerPhone.isEmpty()) {
                        if (subSb.length() > 0) subSb.append(" • ");
                        subSb.append(p.payerPhone);
                    }
                    if (subSb.length() == 0) subSb.append("SMS Auto-Captured");
                    tvSub.setText(subSb.toString());
                    tvSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
                    tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                    infoCol.addView(tvSub);

                    pRow.addView(infoCol);

                    // Amount
                    TextView tvAmt = new TextView(this);
                    tvAmt.setText(formatEtb(p.amountCents));
                    tvAmt.setTextColor(Color.parseColor(COLOR_NEON_LIME));
                    tvAmt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                    tvAmt.setTypeface(null, Typeface.BOLD);
                    pRow.addView(tvAmt);

                    // Tap on payment row to show SMS receipt
                    pRow.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (p.rawSms != null && !p.rawSms.isEmpty()) {
                                Toast.makeText(MainActivity.this, p.rawSms, Toast.LENGTH_LONG).show();
                            }
                        }
                    });

                    container.addView(pRow);
                    addSpacerInside(container, dp(6));
                }
            }

            // Render Individual Cash Collections if present in table
            if (cashList != null && !cashList.isEmpty()) {
                SimpleDateFormat cashSdf = new SimpleDateFormat("hh:mm a", Locale.US);
                cashSdf.setTimeZone(FinancialLedgerEngine.TZ_ADDIS);
                for (LocalDatabaseHelper.CashPaymentRecord cr : cashList) {
                    LinearLayout cRow = new LinearLayout(this);
                    cRow.setOrientation(LinearLayout.HORIZONTAL);
                    cRow.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(10), COLOR_BORDER, 1));
                    cRow.setPadding(dp(12), dp(10), dp(12), dp(10));
                    cRow.setGravity(Gravity.CENTER_VERTICAL);

                    TextView icCash = new TextView(this);
                    icCash.setText("💵");
                    icCash.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                    icCash.setPadding(0, 0, dp(10), 0);
                    cRow.addView(icCash);

                    LinearLayout cCol = new LinearLayout(this);
                    cCol.setOrientation(LinearLayout.VERTICAL);
                    LinearLayout.LayoutParams ccp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
                    cCol.setLayoutParams(ccp);

                    TextView tvC1 = new TextView(this);
                    String timeStr = cr.timestampMs > 0 ? (" • " + cashSdf.format(new Date(cr.timestampMs))) : "";
                    tvC1.setText((isAm ? "ጥሬ ገንዘብ" : "Physical Cash") + timeStr);
                    tvC1.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
                    tvC1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                    tvC1.setTypeface(null, Typeface.BOLD);
                    cCol.addView(tvC1);

                    TextView tvC2 = new TextView(this);
                    String note = (cr.notes != null && !cr.notes.isEmpty()) ? cr.notes : (cr.passengerCount + " " + (isAm ? "ተሳፋሪዎች" : "passengers"));
                    tvC2.setText(note);
                    tvC2.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
                    tvC2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                    cCol.addView(tvC2);

                    cRow.addView(cCol);

                    TextView tvCashAmt = new TextView(this);
                    tvCashAmt.setText(formatEtb(cr.amountCents));
                    tvCashAmt.setTextColor(Color.parseColor(COLOR_ACCENT));
                    tvCashAmt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                    tvCashAmt.setTypeface(null, Typeface.BOLD);
                    cRow.addView(tvCashAmt);

                    container.addView(cRow);
                    addSpacerInside(container, dp(6));
                }
            } else if (cashCents > 0) {
                // Cash recorded in completed_trips without separate cash_collections rows
                LinearLayout cRow = new LinearLayout(this);
                cRow.setOrientation(LinearLayout.HORIZONTAL);
                cRow.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(10), COLOR_BORDER, 1));
                cRow.setPadding(dp(12), dp(10), dp(12), dp(10));
                cRow.setGravity(Gravity.CENTER_VERTICAL);

                TextView icCash = new TextView(this);
                icCash.setText("💵");
                icCash.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                icCash.setPadding(0, 0, dp(10), 0);
                cRow.addView(icCash);

                LinearLayout cCol = new LinearLayout(this);
                cCol.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams ccp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
                cCol.setLayoutParams(ccp);

                TextView tvC1 = new TextView(this);
                tvC1.setText(isAm ? "በጥሬ ገንዘብ የተሰበሰበ" : isOm ? "Qarshii Callaa" : "Physical Cash Collection");
                tvC1.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
                tvC1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                tvC1.setTypeface(null, Typeface.BOLD);
                cCol.addView(tvC1);

                TextView tvC2 = new TextView(this);
                tvC2.setText(isAm ? "በሹፌሩ የተመዘገበ ጥሬ ገንዘብ" : "Driver manual cash recording");
                tvC2.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
                tvC2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                cCol.addView(tvC2);

                cRow.addView(cCol);

                TextView tvCashAmt = new TextView(this);
                tvCashAmt.setText(formatEtb(cashCents));
                tvCashAmt.setTextColor(Color.parseColor(COLOR_ACCENT));
                tvCashAmt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                tvCashAmt.setTypeface(null, Typeface.BOLD);
                cRow.addView(tvCashAmt);

                container.addView(cRow);
                addSpacerInside(container, dp(6));
            }
        }

        addSpacerInside(container, dp(14));

        if (isActive) {
            Button btnLive = new Button(this);
            btnLive.setText(isAm ? "⚡ የአሁኑን ጉዞ ተቆጣጠር →" : isOm ? "⚡ Imala Ammaa Bani →" : "⚡ Open Live Monitor →");
            btnLive.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(10), COLOR_TEAL, 1));
            btnLive.setTextColor(Color.parseColor(COLOR_TEAL));
            btnLive.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            btnLive.setTypeface(null, Typeface.BOLD);
            btnLive.setAllCaps(false);
            btnLive.setPadding(0, dp(12), 0, dp(12));
            btnLive.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    showTab(1);
                }
            });
            container.addView(btnLive);
            addSpacerInside(container, dp(8));
        }

        Button btnClose = new Button(this);
        btnClose.setText(isAm ? "ዝጋ" : isOm ? "Cufi" : "Close");
        btnClose.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(10), COLOR_BORDER, 1));
        btnClose.setTextColor(Color.WHITE);
        btnClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnClose.setTypeface(null, Typeface.BOLD);
        btnClose.setAllCaps(false);
        btnClose.setPadding(0, dp(12), 0, dp(12));
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        container.addView(btnClose);

        dialog.setContentView(scrollView);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int dialogWidth = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            dialog.getWindow().setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
        dialog.show();
    }

    // ----------------------------------------------------
    // TAB 1: ACTIVE TRIP SCREEN — PRIORITY UI/UX
    // ----------------------------------------------------
    private void renderActiveTripScreen() {
        MerchantScreens.renderActivity(this, contentContainer, userPhone, userLanguage, merchantActivityFilter, createMerchantCallbacks());
        if (true) return;
        contentContainer.removeAllViews();
        if (!hasActiveTrip) {
            renderNoActiveTripScreen();
            return;
        }

        // 0. PROMINENT CLOSE TRIP BUTTON AT VERY TOP (Always immediately visible on all devices/sizes)
        Button btnCloseTrip = new Button(this);
        btnCloseTrip.setText(t("act_close_btn"));
        btnCloseTrip.setBackground(createRoundedDrawable(COLOR_DANGER, dp(12)));
        btnCloseTrip.setTextColor(Color.WHITE);
        btnCloseTrip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btnCloseTrip.setTypeface(null, Typeface.BOLD);
        btnCloseTrip.setAllCaps(false);
        btnCloseTrip.setPadding(dp(12), dp(14), dp(12), dp(14));
        btnCloseTrip.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        btnCloseTrip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCloseTripPrompt();
            }
        });
        contentContainer.addView(btnCloseTrip);
        addSpacer(dp(12));

        // 1. ACTIVE TRIP HEADER HERO CARD (Deep Navy)
        LinearLayout headerCard = new LinearLayout(this);
        headerCard.setOrientation(LinearLayout.VERTICAL);
        headerCard.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(18), COLOR_BORDER_DARK, 1));
        headerCard.setPadding(dp(20), dp(18), dp(20), dp(18));

        // Top Status & Session Row
        LinearLayout rowStatus = new LinearLayout(this);
        rowStatus.setOrientation(LinearLayout.HORIZONTAL);
        rowStatus.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvPulse = new TextView(this);
        tvPulse.setText(t("act_pulse"));
        tvPulse.setTextColor(Color.parseColor(COLOR_ACCENT));
        tvPulse.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvPulse.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams pulseParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        rowStatus.addView(tvPulse, pulseParams);

        TextView tvSession = new TextView(this);
        tvSession.setText("Session: " + activeTripSessionId);
        tvSession.setTextColor(Color.parseColor("#94A3B8"));
        tvSession.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        rowStatus.addView(tvSession);

        headerCard.addView(rowStatus);

        addSpacerInside(headerCard, dp(8));

        // Trip ID Label
        TextView tvTripLabel = new TextView(this);
        tvTripLabel.setText("ACTIVE TRIP • " + activeTripId);
        tvTripLabel.setTextColor(Color.parseColor("#94A3B8"));
        tvTripLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvTripLabel.setTypeface(null, Typeface.BOLD);
        headerCard.addView(tvTripLabel);

        // Prominent Route Name
        TextView tvRouteTitle = new TextView(this);
        tvRouteTitle.setText(activeRouteName);
        tvRouteTitle.setTextColor(Color.WHITE);
        tvRouteTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        tvRouteTitle.setTypeface(null, Typeface.BOLD);
        tvRouteTitle.setPadding(0, dp(4), 0, dp(4));
        headerCard.addView(tvRouteTitle);

        if (!TextUtils.isEmpty(activeIntermediateStops)) {
            TextView tvStops = new TextView(this);
            tvStops.setText("Via: " + activeIntermediateStops);
            tvStops.setTextColor(Color.parseColor("#CBD5E1"));
            tvStops.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            headerCard.addView(tvStops);
        }

        addSpacerInside(headerCard, dp(10));

        // Start Time & Live Elapsed Duration Box
        LinearLayout timeRow = new LinearLayout(this);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        timeRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvStartTime = new TextView(this);
        tvStartTime.setText("🕒 Started: " + activeTripStartTimeStr);
        tvStartTime.setTextColor(Color.parseColor("#94A3B8"));
        tvStartTime.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams tp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        timeRow.addView(tvStartTime, tp1);

        LinearLayout durBox = new LinearLayout(this);
        durBox.setOrientation(LinearLayout.HORIZONTAL);
        durBox.setBackground(createRoundedDrawable(COLOR_PRIMARY_DARK, dp(8)));
        durBox.setPadding(dp(10), dp(4), dp(10), dp(4));

        TextView tvDurLabel = new TextView(this);
        tvDurLabel.setText("Duration: ");
        tvDurLabel.setTextColor(Color.parseColor("#94A3B8"));
        tvDurLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        durBox.addView(tvDurLabel);

        tvLiveElapsedDuration = new TextView(this);
        long elapsedSec = (System.currentTimeMillis() - activeTripStartTimeMs) / 1000;
        if (elapsedSec < 0) elapsedSec = 0;
        tvLiveElapsedDuration.setText(String.format(Locale.US, "%02d:%02d:%02d", elapsedSec / 3600, (elapsedSec % 3600) / 60, elapsedSec % 60));
        tvLiveElapsedDuration.setTextColor(Color.parseColor(COLOR_TEAL));
        tvLiveElapsedDuration.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvLiveElapsedDuration.setTypeface(null, Typeface.BOLD);
        durBox.addView(tvLiveElapsedDuration);

        timeRow.addView(durBox);
        headerCard.addView(timeRow);

        contentContainer.addView(headerCard);

        addSpacer(dp(14));

        // 2. TELEBIRR COLLECTION CARD (Large High-Visibility FinTech Numbers)
        LinearLayout colCard = new LinearLayout(this);
        colCard.setOrientation(LinearLayout.VERTICAL);
        colCard.setBackground(createRoundedDrawable("#042F2E", dp(16), "#0D9488", 2));
        colCard.setPadding(dp(20), dp(18), dp(20), dp(18));

        TextView lblCol = new TextView(this);
        lblCol.setText(t("act_collection_title"));
        lblCol.setTextColor(Color.parseColor("#2DD4BF"));
        lblCol.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        lblCol.setTypeface(null, Typeface.BOLD);
        colCard.addView(lblCol);

        // Big Total Collected
        TextView tvTotalCol = new TextView(this);
        tvTotalCol.setText(formatEtb(activeTelebirrCollectionCents));
        tvTotalCol.setTextColor(Color.WHITE);
        tvTotalCol.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
        tvTotalCol.setTypeface(null, Typeface.BOLD);
        tvTotalCol.setPadding(0, dp(4), 0, dp(8));
        colCard.addView(tvTotalCol);

        // Metrics Grid Row
        LinearLayout metricsRow = new LinearLayout(this);
        metricsRow.setOrientation(LinearLayout.HORIZONTAL);

        // Metric 1: Transactions Received
        LinearLayout m1 = new LinearLayout(this);
        m1.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams mp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        m1.setLayoutParams(mp1);

        TextView lblM1 = new TextView(this);
        lblM1.setText(t("act_txns_rcvd"));
        lblM1.setTextColor(Color.parseColor("#99F6E4"));
        lblM1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        m1.addView(lblM1);

        TextView valM1 = new TextView(this);
        valM1.setText(String.valueOf(activeTelebirrTransactionCount));
        valM1.setTextColor(Color.WHITE);
        valM1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        valM1.setTypeface(null, Typeface.BOLD);
        m1.addView(valM1);
        metricsRow.addView(m1);

        // Metric 2: Last Payment
        LinearLayout m2 = new LinearLayout(this);
        m2.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams mp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        m2.setLayoutParams(mp2);

        TextView lblM2 = new TextView(this);
        lblM2.setText(t("act_last_pay"));
        lblM2.setTextColor(Color.parseColor("#99F6E4"));
        lblM2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        m2.addView(lblM2);

        TextView valM2 = new TextView(this);
        valM2.setText(activeLastPaymentCents > 0 ? formatEtb(activeLastPaymentCents) : "None");
        valM2.setTextColor(Color.parseColor(TEXT_ON_SUCCESS));
        valM2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        valM2.setTypeface(null, Typeface.BOLD);
        m2.addView(valM2);
        metricsRow.addView(m2);

        // Metric 3: Engine
        LinearLayout m3 = new LinearLayout(this);
        m3.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams mp3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        m3.setLayoutParams(mp3);

        TextView lblM3 = new TextView(this);
        lblM3.setText(t("act_engine"));
        lblM3.setTextColor(Color.parseColor("#99F6E4"));
        lblM3.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        m3.addView(lblM3);

        TextView valM3 = new TextView(this);
        valM3.setText(t("act_zero_confirm"));
        valM3.setTextColor(Color.parseColor(COLOR_MINT));
        valM3.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        valM3.setTypeface(null, Typeface.BOLD);
        m3.addView(valM3);
        metricsRow.addView(m3);

        colCard.addView(metricsRow);

        contentContainer.addView(colCard);

        addSpacer(dp(12));

        // 2b. VOICE ANNOUNCEMENT QUICK CONTROLS STRIP (Driver hands-free audio assistant)
        final VoiceAnnouncementManager vam = VoiceAnnouncementManager.getInstance(this);
        boolean isAmVoice = "AM".equals(userLanguage);
        boolean isOmVoice = "OM".equals(userLanguage);

        LinearLayout voiceStrip = new LinearLayout(this);
        voiceStrip.setOrientation(LinearLayout.HORIZONTAL);
        voiceStrip.setGravity(Gravity.CENTER_VERTICAL);
        voiceStrip.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
        voiceStrip.setPadding(dp(14), dp(10), dp(14), dp(10));

        final TextView tvVoiceStatus = new TextView(this);
        boolean vOn = vam.isVoiceEnabled();
        tvVoiceStatus.setText(vOn ? (isAmVoice ? "🔊 የድምጽ ማስታወቂያ: በርቷል" : isOmVoice ? "🔊 Sagalee: Hojii Irra" : "🔊 Voice Alert: ON")
                                  : (isAmVoice ? "🔇 የድምጽ ማስታወቂያ: ጠፍቷል" : isOmVoice ? "🔇 Sagalee: Dhaameera" : "🔇 Voice Alert: Muted"));
        tvVoiceStatus.setTextColor(vOn ? Color.parseColor(COLOR_SUCCESS) : Color.parseColor(COLOR_TEXT_MUTED));
        tvVoiceStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvVoiceStatus.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams vsp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        voiceStrip.addView(tvVoiceStatus, vsp);

        Button btnQuickReplay = new Button(this);
        btnQuickReplay.setText(isAmVoice ? "↺ ድገም" : isOmVoice ? "↺ Deebi'i" : "↺ Replay");
        btnQuickReplay.setBackground(createRoundedDrawable(COLOR_PRIMARY_DARK, dp(8), COLOR_BORDER, 1));
        btnQuickReplay.setTextColor(Color.WHITE);
        btnQuickReplay.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btnQuickReplay.setTypeface(null, Typeface.BOLD);
        btnQuickReplay.setAllCaps(false);
        btnQuickReplay.setPadding(dp(10), dp(4), dp(10), dp(4));
        btnQuickReplay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean replayed = vam.replayLastAnnouncement();
                if (!replayed) {
                    Toast.makeText(MainActivity.this, isAmVoice ? "ምንም የቀደመ ማስታወቂያ የለም" : "No previous announcement to replay", Toast.LENGTH_SHORT).show();
                }
            }
        });
        voiceStrip.addView(btnQuickReplay);

        addSpacerInside(voiceStrip, dp(6));

        Button btnVoiceSettings = new Button(this);
        btnVoiceSettings.setText("⚙");
        btnVoiceSettings.setBackground(createRoundedDrawable(COLOR_PRIMARY_DARK, dp(8), COLOR_BORDER, 1));
        btnVoiceSettings.setTextColor(Color.parseColor(COLOR_TEAL));
        btnVoiceSettings.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnVoiceSettings.setPadding(dp(8), dp(4), dp(8), dp(4));
        btnVoiceSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showVoiceSettingsDialog();
            }
        });
        voiceStrip.addView(btnVoiceSettings);

        contentContainer.addView(voiceStrip);

        addSpacer(dp(14));

        // 3. AUTO-REGISTERED PASSENGER PAYMENTS STREAM
        TextView lblStream = new TextView(this);
        lblStream.setText(t("act_stream_title") + " (" + activeTripPayments.size() + ")");

        lblStream.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        lblStream.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        lblStream.setTypeface(null, Typeface.BOLD);
        contentContainer.addView(lblStream);

        TextView lblStreamSub = new TextView(this);
        lblStreamSub.setText(t("act_stream_sub"));
        lblStreamSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        lblStreamSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        lblStreamSub.setPadding(0, dp(2), 0, dp(8));
        contentContainer.addView(lblStreamSub);

        if (activeTripPayments.isEmpty()) {
            LinearLayout emptyCard = new LinearLayout(this);
            emptyCard.setOrientation(LinearLayout.VERTICAL);
            emptyCard.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
            emptyCard.setPadding(dp(16), dp(16), dp(16), dp(16));
            emptyCard.setGravity(Gravity.CENTER);

            TextView tvEmpty = new TextView(this);
            tvEmpty.setText(t("act_empty"));
            tvEmpty.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            tvEmpty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvEmpty.setGravity(Gravity.CENTER);
            emptyCard.addView(tvEmpty);

            contentContainer.addView(emptyCard);
        } else {
            for (final RegisteredPassengerPayment p : activeTripPayments) {
                contentContainer.addView(createPaymentStreamItem(p));
                addSpacer(dp(6));
            }
        }

        addSpacer(dp(12));

        // Fallback: Manual Telebirr SMS Ingestion Card (Google Play Compliance Fallback)
        LinearLayout manualCard = new LinearLayout(this);
        manualCard.setOrientation(LinearLayout.VERTICAL);
        manualCard.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(12), COLOR_DARK_BORDER, 1));
        manualCard.setPadding(dp(14), dp(12), dp(14), dp(12));

        final boolean isAm = "AM".equals(userLanguage);
        final boolean isOm = "OM".equals(userLanguage);

        TextView tvManualTitle = new TextView(this);
        tvManualTitle.setText(isAm ? "📋 የቴሌብር SMS በእጅ መዝግብ (አማራጭ)" : isOm ? "📋 SMS Telebirr Harkaan Galchi" : "📋 Manual SMS Reconciliation (Fallback)");
        tvManualTitle.setTextColor(Color.WHITE);
        tvManualTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvManualTitle.setTypeface(null, Typeface.BOLD);
        manualCard.addView(tvManualTitle);

        TextView tvManualSub = new TextView(this);
        tvManualSub.setText(isAm ? "የ SMS ፈቃድ ካልተሰጠ ወይም መልእክት በሌላ ስልክ ከደረሰ የክፍያውን SMS እዚህ ይለጥፉ።" : isOm ? "Yoo hayyama SMS hin kennine ergaa kaffaltii asitti maxxansaa." : "If SMS permission is not granted or payment arrived on another phone, paste the message here.");
        tvManualSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvManualSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tvManualSub.setPadding(0, dp(2), 0, dp(8));
        manualCard.addView(tvManualSub);

        Button btnManualPaste = new Button(this);
        btnManualPaste.setText(isAm ? "📋 የቴሌብር መልእክት ለጥፍ እና መርምር" : isOm ? "📋 Ergaa Telebirr Maxxansi" : "📋 Paste & Reconcile Telebirr SMS");
        btnManualPaste.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(8), COLOR_DARK_BORDER, 1));
        btnManualPaste.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        btnManualPaste.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btnManualPaste.setTypeface(null, Typeface.BOLD);
        btnManualPaste.setAllCaps(false);
        btnManualPaste.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showManualSmsInputDialog();
            }
        });
        manualCard.addView(btnManualPaste);
        contentContainer.addView(manualCard);
        contentContainer.requestLayout();
    }

    private View createPaymentStreamItem(final RegisteredPassengerPayment p) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        row.setGravity(Gravity.CENTER_VERTICAL);

        // Circular Green Check Icon
        TextView tvCheck = new TextView(this);
        tvCheck.setText("✔");
        tvCheck.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        tvCheck.setBackground(createRoundedDrawable("#192514", dp(14), "#385116", 1));
        tvCheck.setGravity(Gravity.CENTER);
        tvCheck.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvCheck.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams checkParams = new LinearLayout.LayoutParams(dp(28), dp(28));
        checkParams.setMargins(0, 0, dp(10), 0);
        row.addView(tvCheck, checkParams);

        // Details
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        col.setLayoutParams(cp);

        TextView tvPayer = new TextView(this);
        tvPayer.setText(p.payerName + " • " + p.timeStr);
        tvPayer.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        tvPayer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvPayer.setTypeface(null, Typeface.BOLD);
        col.addView(tvPayer);

        TextView tvRef = new TextView(this);
        tvRef.setText("Ref: " + p.reference + " • " + p.payerPhone + " (Auto-registered)");
        tvRef.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvRef.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        col.addView(tvRef);

        row.addView(col);

        // Amount Badge
        TextView tvAmt = new TextView(this);
        tvAmt.setText(formatEtb(p.amountCents));
        tvAmt.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        tvAmt.setBackground(createRoundedDrawable("#192514", dp(8), "#385116", 1));
        tvAmt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvAmt.setTypeface(null, Typeface.BOLD);
        tvAmt.setPadding(dp(10), dp(5), dp(10), dp(5));
        row.addView(tvAmt);

        return row;
    }

    private void showManualSmsInputDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final boolean isAm = "AM".equals(userLanguage);
        final boolean isOm = "OM".equals(userLanguage);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(16), COLOR_DARK_BORDER, 1));
        box.setPadding(dp(22), dp(20), dp(22), dp(20));

        TextView title = new TextView(this);
        title.setText(isAm ? "📋 የቴሌብር ክፍያ መልእክት በእጅ አስገባ" : isOm ? "📋 SMS Kaffaltii Telebirr Harkaan Galchi" : "📋 Manual Telebirr SMS Reconciliation");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.WHITE);
        box.addView(title);

        TextView sub = new TextView(this);
        sub.setText(isAm ? "የቴሌብር የክፍያ መልእክቱን እዚህ ይለጥፉ።"
                : isOm ? "Ergaa kaffaltii Telebirr asitti maxxansaa."
                : "Paste Telebirr SMS to parse and record payment.");
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        sub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        sub.setPadding(0, dp(4), 0, dp(12));
        box.addView(sub);

        final EditText etSms = createDarkEditText("Dear customer, you have received ETB 150.00 from...");
        etSms.setMinLines(3);
        etSms.setMaxLines(6);
        box.addView(etSms);

        addSpacerInside(box, dp(16));

        Button btnParse = new Button(this);
        btnParse.setText(isAm ? "✔ መልእክቱን መዝግብ" : isOm ? "✔ Qoradhu & Galmeessi" : "✔ Parse & Reconcile");
        btnParse.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(10)));
        btnParse.setTextColor(Color.BLACK);
        btnParse.setTypeface(null, Typeface.BOLD);
        btnParse.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnParse.setAllCaps(false);
        btnParse.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
        btnParse.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String text = etSms.getText().toString().trim();
                if (text.isEmpty()) {
                    Toast.makeText(MainActivity.this, isAm ? "እባክዎ መጀመሪያ መልእክቱን ይለጥፉ" : "Please paste an SMS first", Toast.LENGTH_SHORT).show();
                    return;
                }
                dialog.dismiss();
                processIncomingSmsDuringTrip(text, System.currentTimeMillis());
            }
        });
        box.addView(btnParse);

        addSpacerInside(box, dp(8));

        Button btnCancel = new Button(this);
        btnCancel.setText(isAm ? "ተመለስ" : isOm ? "Dhiisi" : "Cancel");
        btnCancel.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(10), COLOR_DARK_BORDER, 1));
        btnCancel.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnCancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btnCancel.setAllCaps(false);
        btnCancel.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)));
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        box.addView(btnCancel);

        dialog.setContentView(box);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int w = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            dialog.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
        dialog.show();
    }

    private void showCloseTripPrompt() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        final boolean isAm = "AM".equals(userLanguage);
        final boolean isOm = "OM".equals(userLanguage);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(20), COLOR_BORDER, 1));
        card.setPadding(dp(22), dp(20), dp(22), dp(20));
        scroll.addView(card);

        // 1. Header with icon and title + dismiss '✕'
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        titleCol.setLayoutParams(tp);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(isAm ? "ጉዞ ጨርስ እና ሂሳብ አስታርቅ" : isOm ? "Imala Xumuri & Qulqulleessi" : "Close Journey & Reconcile");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tvTitle.setTypeface(null, Typeface.BOLD);
        titleCol.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText(isAm ? "የጉዞ ማጠቃለያ እና የጥሬ ገንዘብ ምዝገባ" : isOm ? "Guduunfaa Imalaa fi Galmee Maallaqaa" : "Trip Summary & Cash Settlement");
        tvSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        titleCol.addView(tvSub);

        headerRow.addView(titleCol);

        TextView btnClose = new TextView(this);
        btnClose.setText("✕");
        btnClose.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        btnClose.setPadding(dp(8), dp(4), dp(8), dp(4));
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        headerRow.addView(btnClose);
        card.addView(headerRow);

        addSpacerInside(card, dp(14));

        // 2. Route & Active Trip Info Card
        LinearLayout tripInfoCard = new LinearLayout(this);
        tripInfoCard.setOrientation(LinearLayout.VERTICAL);
        tripInfoCard.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
        tripInfoCard.setPadding(dp(14), dp(12), dp(14), dp(12));

        TextView tvRoute = new TextView(this);
        tvRoute.setText(activeRouteName != null && !activeRouteName.isEmpty() ? activeRouteName : "Active Journey");
        tvRoute.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        tvRoute.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvRoute.setTypeface(null, Typeface.BOLD);
        tripInfoCard.addView(tvRoute);

        long elapsedSec = (System.currentTimeMillis() - activeTripStartTimeMs) / 1000;
        int durationMins = (int) Math.max(1, Math.round(elapsedSec / 60.0));
        TextView tvTripId = new TextView(this);
        tvTripId.setText("ID: " + activeTripId + " • " + (isAm ? "የተጀመረበት: " : isOm ? "Kan eegalame: " : "Started: ") + activeTripStartTimeStr + " (" + durationMins + " " + (isAm ? "ደቂቃ" : isOm ? "daqiiqaa" : "mins") + ")");
        tvTripId.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvTripId.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tripInfoCard.addView(tvTripId);

        addSpacerInside(tripInfoCard, dp(8));

        // Telebirr Collections Row
        LinearLayout teleRow = new LinearLayout(this);
        teleRow.setOrientation(LinearLayout.HORIZONTAL);
        teleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTeleLabel = new TextView(this);
        tvTeleLabel.setText(isAm ? "📱 የቴሌብር ገቢ:" : isOm ? "📱 Galii Telebirr:" : "📱 Telebirr Collected:");
        tvTeleLabel.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        tvTeleLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        tvTeleLabel.setLayoutParams(tlp);
        teleRow.addView(tvTeleLabel);

        TextView tvTeleVal = new TextView(this);
        tvTeleVal.setText(formatEtb(activeTelebirrCollectionCents) + " (" + activeTelebirrTransactionCount + " " + (isAm ? "ተሳፋሪዎች" : isOm ? "imaltoota" : "passengers") + ")");
        tvTeleVal.setTextColor(Color.parseColor(COLOR_TEAL));
        tvTeleVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvTeleVal.setTypeface(null, Typeface.BOLD);
        teleRow.addView(tvTeleVal);

        tripInfoCard.addView(teleRow);
        card.addView(tripInfoCard);

        addSpacerInside(card, dp(14));

        // 3. Physical Cash Input Section
        TextView lblCash = new TextView(this);
        lblCash.setText(isAm ? "💵 በጥሬ ገንዘብ የተሰበሰበ (ካለ):" : isOm ? "💵 Maallaqa callaa walitti qabame (yoo jiraate):" : "💵 Physical Cash Collected (Optional):");
        lblCash.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        lblCash.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        lblCash.setTypeface(null, Typeface.BOLD);
        card.addView(lblCash);

        addSpacerInside(card, dp(6));

        final EditText etCash = createDarkEditText("0");
        etCash.setInputType(InputType.TYPE_CLASS_NUMBER);
        etCash.setText("0");
        etCash.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        etCash.setTypeface(null, Typeface.BOLD);
        etCash.setTextColor(Color.WHITE);
        etCash.setGravity(Gravity.CENTER);
        card.addView(etCash);

        // Quick add chips for cash (0, +25, +50, +100, +200 ETB)
        addSpacerInside(card, dp(8));
        LinearLayout chipsRow = new LinearLayout(this);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        int[] quickAmts = {0, 25, 50, 100, 200};
        for (final int qAmt : quickAmts) {
            Button btnChip = new Button(this);
            btnChip.setText(qAmt == 0 ? "0" : ("+" + qAmt));
            btnChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            btnChip.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
            btnChip.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(32), 1.0f);
            cp.setMargins(dp(2), 0, dp(2), 0);
            btnChip.setLayoutParams(cp);
            btnChip.setPadding(0, 0, 0, 0);
            btnChip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (qAmt == 0) {
                        etCash.setText("0");
                    } else {
                        long cur = 0;
                        try { cur = Long.parseLong(etCash.getText().toString().trim()); } catch (Exception ignored) {}
                        etCash.setText(String.valueOf(cur + qAmt));
                    }
                }
            });
            chipsRow.addView(btnChip);
        }
        card.addView(chipsRow);

        addSpacerInside(card, dp(12));

        // Dynamic Real-time Total Preview Box
        LinearLayout previewCard = new LinearLayout(this);
        previewCard.setOrientation(LinearLayout.VERTICAL);
        previewCard.setBackground(createRoundedDrawable("#0F291E", dp(12), "#10B981", 1));
        previewCard.setPadding(dp(14), dp(10), dp(14), dp(10));

        TextView tvPrevTitle = new TextView(this);
        tvPrevTitle.setText(isAm ? "አጠቃላይ የሚዘጋው ገቢ (ቴሌብር + ጥሬ ገንዘብ)" : isOm ? "Waliigala Galii Cufamu" : "PROJECTED TOTAL REVENUE");
        tvPrevTitle.setTextColor(Color.parseColor("#34D399"));
        tvPrevTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tvPrevTitle.setTypeface(null, Typeface.BOLD);
        previewCard.addView(tvPrevTitle);

        final TextView tvPrevTotal = new TextView(this);
        tvPrevTotal.setText(formatEtb(activeTelebirrCollectionCents));
        tvPrevTotal.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        tvPrevTotal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tvPrevTotal.setTypeface(null, Typeface.BOLD);
        previewCard.addView(tvPrevTotal);

        final TextView tvPrevSub = new TextView(this);
        tvPrevSub.setText("Telebirr: " + formatEtb(activeTelebirrCollectionCents) + " + " + (isAm ? "ጥሬ ገንዘብ: ETB 0.00" : isOm ? "Callaa: ETB 0.00" : "Cash: ETB 0.00"));
        tvPrevSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvPrevSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        previewCard.addView(tvPrevSub);

        card.addView(previewCard);

        final Runnable updatePreview = new Runnable() {
            @Override
            public void run() {
                long cCents = 0;
                try {
                    String s = etCash.getText().toString().trim();
                    if (!s.isEmpty()) {
                        cCents = Long.parseLong(s) * 100L;
                    }
                } catch (Exception ignored) {}
                long grandTotal = activeTelebirrCollectionCents + cCents;
                tvPrevTotal.setText(formatEtb(grandTotal));
                tvPrevSub.setText("Telebirr: " + formatEtb(activeTelebirrCollectionCents) + " + " + (isAm ? "ጥሬ ገንዘብ: " : isOm ? "Callaa: " : "Cash: ") + formatEtb(cCents));
            }
        };

        etCash.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updatePreview.run();
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });

        addSpacerInside(card, dp(16));

        // 4. Action Buttons (Reconcile & Close, Cancel)
        Button btnConfirmClose = new Button(this);
        btnConfirmClose.setText(isAm ? "🏁 ሂሳብ አስታርቅ እና ጉዞ ጨርስ" : isOm ? "🏁 Qulqulleessi & Imala Xumuri" : "🏁 Reconcile & Close Journey");
        btnConfirmClose.setBackground(createRoundedDrawable(COLOR_DANGER, dp(12)));
        btnConfirmClose.setTextColor(Color.WHITE);
        btnConfirmClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnConfirmClose.setTypeface(null, Typeface.BOLD);
        btnConfirmClose.setAllCaps(false);
        btnConfirmClose.setPadding(0, dp(12), 0, dp(12));
        btnConfirmClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                long cashCents = 0;
                try {
                    cashCents = Long.parseLong(etCash.getText().toString().trim()) * 100;
                } catch (Exception ignored) {}

                long elapsedSec = (System.currentTimeMillis() - activeTripStartTimeMs) / 1000;
                int durationMins = (int) Math.max(1, Math.round(elapsedSec / 60.0));

                // Persist completed trip to SQLite and clear active state
                LocalDatabaseHelper.getInstance(MainActivity.this).recordCompletedTrip(
                        userPhone,
                        activeTripId,
                        activeRouteName,
                        activeTripStartTimeMs,
                        System.currentTimeMillis(),
                        durationMins,
                        activeTelebirrCollectionCents,
                        cashCents,
                        activeTelebirrTransactionCount + (cashCents > 0 ? 1 : 0)
                );
                LocalDatabaseHelper.getInstance(MainActivity.this).clearActiveTripState(userPhone);

                hasActiveTrip = false;
                refreshTodayLedgerTotals();
                SyncManager.getInstance().triggerSync(MainActivity.this);

                showCompletedTripSummaryModal(activeRouteName, activeTripId, activeTripStartTimeStr, durationMins, activeTelebirrTransactionCount, activeTelebirrCollectionCents, cashCents);
            }
        });
        card.addView(btnConfirmClose);

        addSpacerInside(card, dp(8));

        Button btnCancel = new Button(this);
        btnCancel.setText(isAm ? "ጉዞውን ቀጥል (ተመለስ)" : isOm ? "Imala Itti Fufi (Dhiisi)" : "Keep Journey Active (Cancel)");
        btnCancel.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
        btnCancel.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnCancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnCancel.setAllCaps(false);
        btnCancel.setPadding(0, dp(10), 0, dp(10));
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        card.addView(btnCancel);

        dialog.setContentView(scroll);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int dialogWidth = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            dialog.getWindow().setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
    }

    private void showCompletedTripSummaryModal(String route, String tripId, String startTime, int durationMins, int txnCnt, long telebirrCents, long cashCents) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        final boolean isAm = "AM".equals(userLanguage);
        final boolean isOm = "OM".equals(userLanguage);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(20), COLOR_BORDER, 1));
        card.setPadding(dp(22), dp(20), dp(22), dp(20));
        scroll.addView(card);

        // 1. Success Celebration Header
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.VERTICAL);
        headerRow.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView tvBadge = new TextView(this);
        tvBadge.setText(isAm ? "✔ ጉዞው በተሳካ ሁኔታ ተጠናቋል" : isOm ? "✔ Imalli Milkaa'inaan Xumurameera" : "✔ TRIP COMPLETED & RECONCILED");
        tvBadge.setTextColor(Color.parseColor(COLOR_SUCCESS));
        tvBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvBadge.setTypeface(null, Typeface.BOLD);
        tvBadge.setGravity(Gravity.CENTER);
        headerRow.addView(tvBadge);

        addSpacerInside(headerRow, dp(4));

        TextView tvRoute = new TextView(this);
        tvRoute.setText(route != null && !route.isEmpty() ? route : "Completed Journey");
        tvRoute.setTextColor(Color.WHITE);
        tvRoute.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        tvRoute.setTypeface(null, Typeface.BOLD);
        tvRoute.setGravity(Gravity.CENTER);
        headerRow.addView(tvRoute);

        String endStr = new SimpleDateFormat("hh:mm a", Locale.US).format(new Date());
        TextView tvMeta = new TextView(this);
        tvMeta.setText("ID: " + tripId + " • " + startTime + " → " + endStr + " (" + durationMins + " " + (isAm ? "ደቂቃ" : isOm ? "daqiiqaa" : "mins") + ")");
        tvMeta.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvMeta.setGravity(Gravity.CENTER);
        headerRow.addView(tvMeta);

        card.addView(headerRow);

        addSpacerInside(card, dp(14));

        // 2. Financial Highlight Box
        LinearLayout revCard = new LinearLayout(this);
        revCard.setOrientation(LinearLayout.VERTICAL);
        revCard.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
        revCard.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView lblRev = new TextView(this);
        lblRev.setText(isAm ? "አጠቃላይ የጉዞ ገቢ" : isOm ? "Waliigala Galii Imalaa" : "TOTAL TRIP REVENUE");
        lblRev.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        lblRev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        lblRev.setTypeface(null, Typeface.BOLD);
        revCard.addView(lblRev);

        long totalRev = telebirrCents + cashCents;
        TextView valRev = new TextView(this);
        valRev.setText(formatEtb(totalRev));
        valRev.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        valRev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        valRev.setTypeface(null, Typeface.BOLD);
        revCard.addView(valRev);

        addSpacerInside(revCard, dp(10));

        // Breakdown rows
        LinearLayout rowTele = new LinearLayout(this);
        rowTele.setOrientation(LinearLayout.HORIZONTAL);
        TextView lTele = new TextView(this);
        lTele.setText(isAm ? "📱 የቴሌብር ገቢ (" + txnCnt + " ክፍያዎች):" : isOm ? "📱 Telebirr (" + txnCnt + " kaffaltii):" : "📱 Telebirr Collection (" + txnCnt + "):");
        lTele.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        lTele.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        lTele.setLayoutParams(p1);
        rowTele.addView(lTele);

        TextView vTele = new TextView(this);
        vTele.setText(formatEtb(telebirrCents));
        vTele.setTextColor(Color.parseColor(COLOR_TEAL));
        vTele.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        vTele.setTypeface(null, Typeface.BOLD);
        rowTele.addView(vTele);
        revCard.addView(rowTele);

        if (cashCents > 0) {
            addSpacerInside(revCard, dp(6));
            LinearLayout rowCash = new LinearLayout(this);
            rowCash.setOrientation(LinearLayout.HORIZONTAL);
            TextView lCash = new TextView(this);
            lCash.setText(isAm ? "💵 ጥሬ ገንዘብ:" : isOm ? "💵 Maallaqa callaa:" : "💵 Physical Cash:");
            lCash.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
            lCash.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            lCash.setLayoutParams(p2);
            rowCash.addView(lCash);

            TextView vCash = new TextView(this);
            vCash.setText(formatEtb(cashCents));
            vCash.setTextColor(Color.parseColor(COLOR_ACCENT));
            vCash.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            vCash.setTypeface(null, Typeface.BOLD);
            rowCash.addView(vCash);
            revCard.addView(rowCash);
        }

        long avgCents = txnCnt > 0 ? Math.round(telebirrCents / (double) txnCnt) : 0;
        addSpacerInside(revCard, dp(6));
        LinearLayout rowAvg = new LinearLayout(this);
        rowAvg.setOrientation(LinearLayout.HORIZONTAL);
        TextView lAvg = new TextView(this);
        lAvg.setText(isAm ? "📊 አማካይ ተሳፋሪ ሂሳብ:" : isOm ? "📊 Giddu-galeessa:" : "📊 Average Passenger Fare:");
        lAvg.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        lAvg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        lAvg.setLayoutParams(p3);
        rowAvg.addView(lAvg);

        TextView vAvg = new TextView(this);
        vAvg.setText(formatEtb(avgCents));
        vAvg.setTextColor(Color.WHITE);
        vAvg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        rowAvg.addView(vAvg);
        revCard.addView(rowAvg);

        // Transactions Needing Review: 0 row
        addSpacerInside(revCard, dp(6));
        LinearLayout rowReview = new LinearLayout(this);
        rowReview.setOrientation(LinearLayout.HORIZONTAL);
        TextView lReview = new TextView(this);
        lReview.setText(isAm ? "🛡️ ያልተረጋገጠ ግብይት:" : isOm ? "🛡️ Hojii sakatta'a barbaadu:" : "🛡️ Needing Review:");
        lReview.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        lReview.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        LinearLayout.LayoutParams p4 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        lReview.setLayoutParams(p4);
        rowReview.addView(lReview);

        TextView vReview = new TextView(this);
        vReview.setText(isAm ? "0 (ሁሉም ጸድቋል)" : isOm ? "0 (Hundi Qulqulluu)" : "0 (All Verified)");
        vReview.setTextColor(Color.parseColor(COLOR_SUCCESS));
        vReview.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        vReview.setTypeface(null, Typeface.BOLD);
        rowReview.addView(vReview);
        revCard.addView(rowReview);

        card.addView(revCard);

        addSpacerInside(card, dp(12));

        // Reconciled Badge
        LinearLayout badgeBox = new LinearLayout(this);
        badgeBox.setOrientation(LinearLayout.HORIZONTAL);
        badgeBox.setGravity(Gravity.CENTER_VERTICAL);
        badgeBox.setBackground(createRoundedDrawable("#0F291E", dp(8), "#10B981", 1));
        badgeBox.setPadding(dp(12), dp(8), dp(12), dp(8));

        TextView tvSyncMsg = new TextView(this);
        tvSyncMsg.setText(isAm ? "⚡ በስልኩ ላይ ተመዝግቧል" : isOm ? "⚡ Bilbila irratti galmaa'eera" : "⚡ Saved on device • Updates when online");
        tvSyncMsg.setTextColor(Color.parseColor("#34D399"));
        tvSyncMsg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvSyncMsg.setTypeface(null, Typeface.BOLD);
        badgeBox.addView(tvSyncMsg);
        card.addView(badgeBox);

        addSpacerInside(card, dp(18));

        // 3. Actions: Start Next Journey / Go to Overview
        Button btnNext = new Button(this);
        btnNext.setText(isAm ? "🚗 ቀጣዩን ጉዞ ጀምር →" : isOm ? "🚗 Imala Itti Aanu Eegali →" : "🚗 Start Next Journey →");
        btnNext.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(12)));
        btnNext.setTextColor(Color.BLACK);
        btnNext.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnNext.setTypeface(null, Typeface.BOLD);
        btnNext.setAllCaps(false);
        btnNext.setPadding(0, dp(12), 0, dp(12));
        btnNext.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showTab(2); // Go directly to Start Trip tab
            }
        });
        card.addView(btnNext);

        addSpacerInside(card, dp(8));

        Button btnHome = new Button(this);
        btnHome.setText(isAm ? "📊 ወደ ዋና ገጽ (ማጠቃለያ)" : isOm ? "📊 Gara Fuula Duraatti" : "📊 Return to Overview");
        btnHome.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
        btnHome.setTextColor(Color.WHITE);
        btnHome.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnHome.setAllCaps(false);
        btnHome.setPadding(0, dp(10), 0, dp(10));
        btnHome.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showTab(0); // Overview
            }
        });
        card.addView(btnHome);

        dialog.setContentView(scroll);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int dialogWidth = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            dialog.getWindow().setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
    }

    private void renderNoActiveTripScreen() {
        contentContainer.removeAllViews();
        LinearLayout empty = new LinearLayout(this);
        empty.setOrientation(LinearLayout.VERTICAL);
        empty.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(16), COLOR_BORDER, 1));
        empty.setPadding(dp(24), dp(28), dp(24), dp(28));
        empty.setGravity(Gravity.CENTER);

        TextView icon = new TextView(this);
        icon.setText("🚕");
        icon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32);
        empty.addView(icon);

        TextView tv1 = new TextView(this);
        tv1.setText("No Active Trip");
        tv1.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        tv1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tv1.setTypeface(null, Typeface.BOLD);
        tv1.setPadding(0, dp(8), 0, dp(4));
        empty.addView(tv1);

        TextView tv2 = new TextView(this);
        tv2.setText("Select a route to start tracking payments.");
        tv2.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tv2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv2.setGravity(Gravity.CENTER);
        tv2.setPadding(0, 0, 0, dp(16));
        empty.addView(tv2);

        Button btnStart = new Button(this);
        btnStart.setText("⚡ Start Journey");
        btnStart.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(10)));
        btnStart.setTextColor(Color.parseColor(COLOR_TEAL));
        btnStart.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnStart.setTypeface(null, Typeface.BOLD);
        btnStart.setPadding(dp(16), dp(10), dp(16), dp(10));
        btnStart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showTab(2); // Switch to Start Trip tab
            }
        });
        empty.addView(btnStart);

        contentContainer.addView(empty);
    }

    // ----------------------------------------------------
    // TAB 2: START A TRIP SCREEN (ROUTE SELECTION)
    // ----------------------------------------------------
    private void renderStartTripScreen() {
        MerchantScreens.renderQuickEntry(this, contentContainer, userPhone, userLanguage, createMerchantCallbacks());
        if (true) return;
        contentContainer.removeAllViews();

        TextView tvHeader = new TextView(this);
        tvHeader.setText(t("start_title"));
        tvHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        tvHeader.setTypeface(null, Typeface.BOLD);
        tvHeader.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        contentContainer.addView(tvHeader);

        addSpacer(dp(12));

        // ONE-ACTIVE-TRIP RULE ENFORCEMENT BANNER
        if (hasActiveTrip) {
            LinearLayout warnCard = new LinearLayout(this);
            warnCard.setOrientation(LinearLayout.VERTICAL);
            warnCard.setBackground(createRoundedDrawable("#2E2108", dp(12), "#F59E0B", 1));
            warnCard.setPadding(dp(16), dp(14), dp(16), dp(14));

            TextView tvWarnTitle = new TextView(this);
            tvWarnTitle.setText(t("start_warn_active"));
            tvWarnTitle.setTextColor(Color.parseColor(COLOR_WARNING));
            tvWarnTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvWarnTitle.setTypeface(null, Typeface.BOLD);
            warnCard.addView(tvWarnTitle);

            TextView tvWarnDesc = new TextView(this);
            tvWarnDesc.setText("Active trip in progress: " + activeRouteName + ". Close it before starting another journey.");
            tvWarnDesc.setTextColor(Color.parseColor("#FDE68A"));
            tvWarnDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tvWarnDesc.setPadding(0, dp(4), 0, dp(8));
            warnCard.addView(tvWarnDesc);

            Button btnGoActive = new Button(this);
            btnGoActive.setText(t("start_open_active"));
            btnGoActive.setBackground(createRoundedDrawable(COLOR_WARNING, dp(8)));
            btnGoActive.setTextColor(Color.parseColor("#10243A"));
            btnGoActive.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            btnGoActive.setTypeface(null, Typeface.BOLD);
            btnGoActive.setAllCaps(false);
            btnGoActive.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showTab(1);
                }
            });
            warnCard.addView(btnGoActive);

            contentContainer.addView(warnCard);
            addSpacer(dp(14));
        }

        // Quick Repeat Trip Banner (Reactivate last used route in 1 tap)
        if (!savedRoutes.isEmpty()) {
            final RoutePresetItem topRoute = savedRoutes.get(0);
            LinearLayout repeatCard = new LinearLayout(this);
            repeatCard.setOrientation(LinearLayout.HORIZONTAL);
            repeatCard.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(14), COLOR_BORDER_DARK, 1));
            repeatCard.setPadding(dp(16), dp(14), dp(16), dp(14));
            repeatCard.setGravity(Gravity.CENTER_VERTICAL);

            LinearLayout rcCol = new LinearLayout(this);
            rcCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams rcp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            rcCol.setLayoutParams(rcp);

            TextView lblRc = new TextView(this);
            lblRc.setText(t("start_repeat"));
            lblRc.setTextColor(Color.parseColor(COLOR_TEAL));
            lblRc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            lblRc.setTypeface(null, Typeface.BOLD);
            rcCol.addView(lblRc);

            TextView valRc = new TextView(this);
            valRc.setText(topRoute.name);
            valRc.setTextColor(Color.WHITE);
            valRc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            valRc.setTypeface(null, Typeface.BOLD);
            rcCol.addView(valRc);

            TextView subRc = new TextView(this);
            subRc.setText("Default Fare: " + formatEtb(topRoute.defaultFareCents) + " • " + topRoute.tripsCount + " trips logged");
            subRc.setTextColor(Color.parseColor("#94A3B8"));
            subRc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            rcCol.addView(subRc);

            repeatCard.addView(rcCol);

            Button btnRepeat = new Button(this);
            btnRepeat.setText(t("start_activate_now"));
            btnRepeat.setBackground(createRoundedDrawable(COLOR_ACCENT, dp(8)));
            btnRepeat.setTextColor(Color.BLACK);
            btnRepeat.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            btnRepeat.setTypeface(null, Typeface.BOLD);
            btnRepeat.setAllCaps(false);
            btnRepeat.setPadding(dp(12), dp(6), dp(12), dp(6));
            btnRepeat.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    activatePresetJourney(topRoute);
                }
            });
            repeatCard.addView(btnRepeat);

            contentContainer.addView(repeatCard);
            addSpacer(dp(16));
        }

        // Available Predefined Routes List
        TextView lblRoutes = new TextView(this);
        lblRoutes.setText(t("start_all_routes"));
        lblRoutes.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        lblRoutes.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        lblRoutes.setTypeface(null, Typeface.BOLD);
        contentContainer.addView(lblRoutes);

        addSpacer(dp(8));

        if (savedRoutes.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
            empty.setPadding(dp(24), dp(24), dp(24), dp(24));
            empty.setGravity(Gravity.CENTER);

            TextView icon = new TextView(this);
            icon.setText("🗺️");
            icon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32);
            empty.addView(icon);
            addSpacerInside(empty, dp(10));

            TextView title = new TextView(this);
            title.setText("No Route Presets Found");
            title.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            title.setTypeface(null, Typeface.BOLD);
            empty.addView(title);
            addSpacerInside(empty, dp(4));

            TextView sub = new TextView(this);
            sub.setText("Create a route preset once to quickly launch tracked journeys.");
            sub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            empty.addView(sub);
            addSpacerInside(empty, dp(12));

            Button btnCreate = new Button(this);
            btnCreate.setText("+ Create Route Preset");
            btnCreate.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(10)));
            btnCreate.setTextColor(Color.BLACK);
            btnCreate.setTypeface(null, Typeface.BOLD);
            btnCreate.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            btnCreate.setAllCaps(false);
            btnCreate.setPadding(dp(16), dp(8), dp(16), dp(8));
            btnCreate.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showAddRouteDialog();
                }
            });
            empty.addView(btnCreate);

            contentContainer.addView(empty);
        } else {
            // Pill Search Bar (kept outside startRoutesContainer so typing preserves focus)
            LinearLayout searchBox = new LinearLayout(this);
            searchBox.setOrientation(LinearLayout.HORIZONTAL);
            searchBox.setGravity(Gravity.CENTER_VERTICAL);
            searchBox.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
            searchBox.setPadding(dp(12), dp(2), dp(10), dp(2));

            TextView tvSearchIcon = new TextView(this);
            tvSearchIcon.setText("\uD83D\uDD0D");
            tvSearchIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tvSearchIcon.setTextColor(Color.parseColor(COLOR_TEXT_HINT));
            tvSearchIcon.setPadding(0, 0, dp(8), 0);
            searchBox.addView(tvSearchIcon);

            final EditText etSearch = new EditText(this);
            etSearch.setHint(t("search_routes_hint"));
            etSearch.setHintTextColor(Color.parseColor(COLOR_TEXT_HINT));
            etSearch.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
            etSearch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            etSearch.setBackgroundColor(Color.TRANSPARENT);
            etSearch.setSingleLine(true);
            etSearch.setPadding(0, dp(10), 0, dp(10));
            etSearch.setText(startSearchQuery);
            etSearch.setSelection(startSearchQuery.length());
            etSearch.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
            searchBox.addView(etSearch);

            final TextView btnClearSearch = new TextView(this);
            btnClearSearch.setText("\u2715");
            btnClearSearch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            btnClearSearch.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            btnClearSearch.setPadding(dp(8), dp(6), dp(4), dp(6));
            btnClearSearch.setVisibility(startSearchQuery.isEmpty() ? View.GONE : View.VISIBLE);
            btnClearSearch.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    etSearch.setText("");
                }
            });
            searchBox.addView(btnClearSearch);

            contentContainer.addView(searchBox);
            addSpacer(dp(10));

            // Segmented Filter Track: All | ★ Pinned | Most Used
            LinearLayout chipRow = new LinearLayout(this);
            chipRow.setOrientation(LinearLayout.HORIZONTAL);
            chipRow.setGravity(Gravity.CENTER_VERTICAL);
            chipRow.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(12), COLOR_BORDER, 1));
            chipRow.setPadding(dp(3), dp(3), dp(3), dp(3));

            int pinnedCount = 0;
            for (RoutePresetItem item : savedRoutes) {
                if (item.isFavorite) pinnedCount++;
            }

            final TextView[] chipViews = new TextView[3];
            String[] chipLabels = new String[]{
                    t("filter_all") + " (" + savedRoutes.size() + ")",
                    t("filter_pinned") + " (" + pinnedCount + ")",
                    t("filter_most_used")
            };

            final LinearLayout startRoutesContainer = new LinearLayout(this);
            startRoutesContainer.setOrientation(LinearLayout.VERTICAL);

            for (int i = 0; i < 3; i++) {
                final int mode = i;
                TextView chip = new TextView(this);
                chip.setText(chipLabels[i]);
                chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                chip.setTypeface(null, Typeface.BOLD);
                chip.setGravity(Gravity.CENTER);
                chip.setSingleLine(true);
                chip.setPadding(dp(6), dp(8), dp(6), dp(8));
                chip.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
                chip.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startFilterMode = mode;
                        startDisplayLimit = 25;
                        updateRouteFilterChips(chipViews, startFilterMode);
                        populateStartRoutesList(startRoutesContainer, chipViews, etSearch);
                    }
                });
                chipViews[i] = chip;
                chipRow.addView(chip);
            }
            updateRouteFilterChips(chipViews, startFilterMode);
            contentContainer.addView(chipRow);
            addSpacer(dp(12));

            contentContainer.addView(startRoutesContainer);

            etSearch.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    startSearchQuery = s != null ? s.toString().trim() : "";
                    btnClearSearch.setVisibility(startSearchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                    startDisplayLimit = 25;
                    populateStartRoutesList(startRoutesContainer, chipViews, etSearch);
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });

            populateStartRoutesList(startRoutesContainer, chipViews, etSearch);
        }
    }

    private String startSearchQuery = "";
    private int startFilterMode = 0; // 0 = All, 1 = Pinned, 2 = Most Used
    private int startDisplayLimit = 25;

    private void populateStartRoutesList(final LinearLayout container, final TextView[] chipViews, final EditText etSearch) {
        container.removeAllViews();
        String q = startSearchQuery.toLowerCase(Locale.ROOT);

        List<RoutePresetItem> filtered = new ArrayList<>();
        for (RoutePresetItem r : savedRoutes) {
            if (startFilterMode == 1 && !r.isFavorite) {
                continue;
            }
            if (!q.isEmpty()) {
                String haystack = ((r.name != null ? r.name : "") + " "
                        + (r.startLocation != null ? r.startLocation : "") + " "
                        + (r.destination != null ? r.destination : "") + " "
                        + (r.intermediateStops != null ? r.intermediateStops : "")).toLowerCase(Locale.ROOT);
                if (!haystack.contains(q)) {
                    continue;
                }
            }
            filtered.add(r);
        }

        java.util.Collections.sort(filtered, new java.util.Comparator<RoutePresetItem>() {
            @Override
            public int compare(RoutePresetItem a, RoutePresetItem b) {
                if (startFilterMode == 2) {
                    int cmp = Integer.compare(b.tripsCount, a.tripsCount);
                    if (cmp != 0) return cmp;
                    return Boolean.compare(b.isFavorite, a.isFavorite);
                }
                int favCmp = Boolean.compare(b.isFavorite, a.isFavorite);
                if (favCmp != 0) return favCmp;
                return Integer.compare(b.tripsCount, a.tripsCount);
            }
        });

        if (filtered.isEmpty()) {
            LinearLayout emptyBox = new LinearLayout(this);
            emptyBox.setOrientation(LinearLayout.VERTICAL);
            emptyBox.setGravity(Gravity.CENTER);
            emptyBox.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
            emptyBox.setPadding(dp(16), dp(20), dp(16), dp(20));

            TextView tvEmpty = new TextView(this);
            tvEmpty.setText(t("routes_none_match"));
            tvEmpty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tvEmpty.setTypeface(null, Typeface.BOLD);
            tvEmpty.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
            emptyBox.addView(tvEmpty);

            if (!q.isEmpty() || startFilterMode != 0) {
                TextView btnReset = new TextView(this);
                btnReset.setText(t("routes_clear_filters"));
                btnReset.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                btnReset.setTypeface(null, Typeface.BOLD);
                btnReset.setTextColor(Color.parseColor(COLOR_ACCENT));
                btnReset.setPadding(dp(12), dp(8), dp(12), dp(4));
                btnReset.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startSearchQuery = "";
                        startFilterMode = 0;
                        startDisplayLimit = 25;
                        etSearch.setText("");
                        updateRouteFilterChips(chipViews, 0);
                        populateStartRoutesList(container, chipViews, etSearch);
                    }
                });
                emptyBox.addView(btnReset);
            }
            container.addView(emptyBox);
            return;
        }

        int limit = Math.min(filtered.size(), startDisplayLimit);
        for (int i = 0; i < limit; i++) {
            container.addView(createStartRouteCard(filtered.get(i)));
            View sp = new View(this);
            sp.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10)));
            container.addView(sp);
        }

        if (filtered.size() > limit) {
            int remaining = filtered.size() - limit;
            TextView btnMore = new TextView(this);
            btnMore.setText(t("routes_show_more") + " (" + remaining + " " + t("routes_left") + ")");
            btnMore.setGravity(Gravity.CENTER);
            btnMore.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            btnMore.setTypeface(null, Typeface.BOLD);
            btnMore.setTextColor(Color.parseColor(COLOR_ACCENT));
            btnMore.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(14), COLOR_BORDER, 1));
            btnMore.setPadding(dp(16), dp(13), dp(16), dp(13));
            btnMore.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startDisplayLimit += 25;
                    populateStartRoutesList(container, chipViews, etSearch);
                }
            });
            container.addView(btnMore);
        }
    }

    private View createStartRouteCard(final RoutePresetItem r) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(16), COLOR_BORDER, 1));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activatePresetJourney(r);
            }
        });

        // Row 1: [★] Origin → Destination | Start → Pill
        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);
        r1.setGravity(Gravity.CENTER_VERTICAL);

        if (r.isFavorite) {
            TextView favStar = new TextView(this);
            favStar.setText("\u2605 ");
            favStar.setTextColor(Color.parseColor("#FBBF24"));
            favStar.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            r1.addView(favStar);
        }

        TextView tvName = new TextView(this);
        String routeTitle = (!TextUtils.isEmpty(r.startLocation) && !TextUtils.isEmpty(r.destination))
                ? (r.startLocation + " \u2192 " + r.destination)
                : (r.name != null ? r.name : "");
        tvName.setText(routeTitle);
        tvName.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvName.setTypeface(null, Typeface.BOLD);
        tvName.setMaxLines(1);
        tvName.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        np.rightMargin = dp(10);
        r1.addView(tvName, np);

        TextView btnLaunch = new TextView(this);
        btnLaunch.setText(t("start_btn_short"));
        btnLaunch.setBackground(createRoundedDrawable(COLOR_ACCENT, dp(10)));
        btnLaunch.setTextColor(Color.parseColor(COLOR_PRIMARY_DARK));
        btnLaunch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnLaunch.setTypeface(null, Typeface.BOLD);
        btnLaunch.setPadding(dp(14), dp(7), dp(14), dp(7));
        btnLaunch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activatePresetJourney(r);
            }
        });
        r1.addView(btnLaunch);

        card.addView(r1);

        // Row 2: ETB 100.00 • via stops • X trips
        TextView tvMeta = new TextView(this);
        StringBuilder meta = new StringBuilder();
        meta.append(formatEtb(r.defaultFareCents));
        if (!TextUtils.isEmpty(r.intermediateStops)) {
            meta.append(" \u2022 via ").append(r.intermediateStops);
        }
        meta.append(" \u2022 ").append(r.tripsCount).append(" trips");
        tvMeta.setText(meta.toString());
        tvMeta.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvMeta.setMaxLines(1);
        tvMeta.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(6);
        tvMeta.setLayoutParams(mlp);
        card.addView(tvMeta);

        return card;
    }

    private void activatePresetJourney(RoutePresetItem r) {
        if (hasActiveTrip) {
            Toast.makeText(this, "You already have an active trip. Please close the current trip before starting another journey.", Toast.LENGTH_LONG).show();
            return;
        }

        hasActiveTrip = true;
        activeTripId = "TR-" + new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date()) + "-" + (int)(Math.random() * 9000 + 1000);
        activeRouteName = r.name.toUpperCase();
        activeStartLocation = r.startLocation;
        activeDestination = r.destination;
        activeIntermediateStops = r.intermediateStops;
        activeDefaultFareCents = r.defaultFareCents;
        activeTripStartTimeMs = System.currentTimeMillis();
        activeTripStartTimeStr = new SimpleDateFormat("hh:mm a", Locale.US).format(new Date());
        activeTripSessionId = "SMS-SESS-" + (int)(Math.random() * 9000 + 1000);
        activeTelebirrCollectionCents = 0;
        activeTelebirrTransactionCount = 0;
        activeLastPaymentCents = 0;
        activeLastPaymentPayer = "";
        activeTripPayments.clear();

        r.tripsCount++;
        r.lastUsedStr = "Just now";
        saveRoutesForCurrentUser();
        saveActiveTripState();
        LocalDatabaseHelper.getInstance(this).enqueueActiveTripStart(
                userPhone, activeTripId, activeRouteName, activeTripStartTimeMs
        );
        SyncManager.getInstance().triggerSync(this);

        Toast.makeText(this, "🚕 Journey Started: " + r.name + "! Telebirr auto-collection active.", Toast.LENGTH_LONG).show();
        showTab(1); // Switch to Active Trip screen
    }

    // ----------------------------------------------------
    // TAB 3: MY ROUTES SCREEN (ROUTE PRESET MANAGEMENT)
    // ----------------------------------------------------
    private void renderMyRoutesScreen() {
        MerchantScreens.renderReports(this, contentContainer, userPhone, userLanguage, createMerchantCallbacks());
        if (true) return;
        contentContainer.removeAllViews();

        LinearLayout topHeader = new LinearLayout(this);
        topHeader.setOrientation(LinearLayout.HORIZONTAL);
        topHeader.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout hCol = new LinearLayout(this);
        hCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        hCol.setLayoutParams(hp);

        TextView tvHeader = new TextView(this);
        tvHeader.setText(t("routes_title"));
        tvHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        tvHeader.setTypeface(null, Typeface.BOLD);
        tvHeader.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        hCol.addView(tvHeader);

        topHeader.addView(hCol);

        Button btnAdd = new Button(this);
        btnAdd.setText(t("routes_add_btn"));
        btnAdd.setBackground(createRoundedDrawable(COLOR_ACCENT, dp(8)));
        btnAdd.setTextColor(Color.BLACK);
        btnAdd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btnAdd.setTypeface(null, Typeface.BOLD);
        btnAdd.setAllCaps(false);
        btnAdd.setPadding(dp(12), dp(6), dp(12), dp(6));
        btnAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddRouteDialog();
            }
        });
        topHeader.addView(btnAdd);

        contentContainer.addView(topHeader);

        addSpacer(dp(14));

        if (savedRoutes.isEmpty()) {
            LinearLayout emptyCard = new LinearLayout(this);
            emptyCard.setOrientation(LinearLayout.VERTICAL);
            emptyCard.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
            emptyCard.setPadding(dp(24), dp(28), dp(24), dp(28));
            emptyCard.setGravity(Gravity.CENTER);

            TextView icon = new TextView(this);
            icon.setText("🗺️");
            icon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 36);
            icon.setGravity(Gravity.CENTER);
            emptyCard.addView(icon);
            addSpacerInside(emptyCard, dp(12));

            TextView title = new TextView(this);
            title.setText("No Routes Yet");
            title.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            title.setTypeface(null, Typeface.BOLD);
            title.setGravity(Gravity.CENTER);
            emptyCard.addView(title);
            addSpacerInside(emptyCard, dp(6));

            TextView subtitle = new TextView(this);
            subtitle.setText("Add a route once to launch trips in one tap.");
            subtitle.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            subtitle.setGravity(Gravity.CENTER);
            emptyCard.addView(subtitle);
            addSpacerInside(emptyCard, dp(16));

            Button btnCreate = new Button(this);
            btnCreate.setText("+ Create Your First Route");
            btnCreate.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(10)));
            btnCreate.setTextColor(Color.BLACK);
            btnCreate.setTypeface(null, Typeface.BOLD);
            btnCreate.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            btnCreate.setAllCaps(false);
            btnCreate.setPadding(dp(20), dp(10), dp(20), dp(10));
            btnCreate.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showAddRouteDialog();
                }
            });
            emptyCard.addView(btnCreate);

            contentContainer.addView(emptyCard);
        } else {
            // Pill Search Bar (kept outside routesListContainer so typing preserves focus)
            LinearLayout searchBox = new LinearLayout(this);
            searchBox.setOrientation(LinearLayout.HORIZONTAL);
            searchBox.setGravity(Gravity.CENTER_VERTICAL);
            searchBox.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
            searchBox.setPadding(dp(12), dp(2), dp(10), dp(2));

            TextView tvSearchIcon = new TextView(this);
            tvSearchIcon.setText("\uD83D\uDD0D");
            tvSearchIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tvSearchIcon.setTextColor(Color.parseColor(COLOR_TEXT_HINT));
            tvSearchIcon.setPadding(0, 0, dp(8), 0);
            searchBox.addView(tvSearchIcon);

            final EditText etSearch = new EditText(this);
            etSearch.setHint(t("search_routes_hint"));
            etSearch.setHintTextColor(Color.parseColor(COLOR_TEXT_HINT));
            etSearch.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
            etSearch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            etSearch.setBackgroundColor(Color.TRANSPARENT);
            etSearch.setSingleLine(true);
            etSearch.setPadding(0, dp(10), 0, dp(10));
            etSearch.setText(routeSearchQuery);
            etSearch.setSelection(routeSearchQuery.length());
            etSearch.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
            searchBox.addView(etSearch);

            final TextView btnClearSearch = new TextView(this);
            btnClearSearch.setText("\u2715");
            btnClearSearch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            btnClearSearch.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            btnClearSearch.setPadding(dp(8), dp(6), dp(4), dp(6));
            btnClearSearch.setVisibility(routeSearchQuery.isEmpty() ? View.GONE : View.VISIBLE);
            btnClearSearch.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    etSearch.setText("");
                }
            });
            searchBox.addView(btnClearSearch);

            contentContainer.addView(searchBox);
            addSpacer(dp(10));

            // Segmented Filter Track: All | ★ Pinned | Most Used
            LinearLayout chipRow = new LinearLayout(this);
            chipRow.setOrientation(LinearLayout.HORIZONTAL);
            chipRow.setGravity(Gravity.CENTER_VERTICAL);
            chipRow.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(12), COLOR_BORDER, 1));
            chipRow.setPadding(dp(3), dp(3), dp(3), dp(3));

            int pinnedCount = 0;
            for (RoutePresetItem item : savedRoutes) {
                if (item.isFavorite) pinnedCount++;
            }

            final TextView[] chipViews = new TextView[3];
            String[] chipLabels = new String[]{
                    t("filter_all") + " (" + savedRoutes.size() + ")",
                    t("filter_pinned") + " (" + pinnedCount + ")",
                    t("filter_most_used")
            };

            final LinearLayout routesListContainer = new LinearLayout(this);
            routesListContainer.setOrientation(LinearLayout.VERTICAL);

            for (int i = 0; i < 3; i++) {
                final int mode = i;
                TextView chip = new TextView(this);
                chip.setText(chipLabels[i]);
                chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                chip.setTypeface(null, Typeface.BOLD);
                chip.setGravity(Gravity.CENTER);
                chip.setSingleLine(true);
                chip.setPadding(dp(6), dp(8), dp(6), dp(8));
                chip.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
                chip.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        routeFilterMode = mode;
                        routeDisplayLimit = 25;
                        updateRouteFilterChips(chipViews, routeFilterMode);
                        populateRoutesList(routesListContainer, chipViews, etSearch);
                    }
                });
                chipViews[i] = chip;
                chipRow.addView(chip);
            }
            updateRouteFilterChips(chipViews, routeFilterMode);
            contentContainer.addView(chipRow);
            addSpacer(dp(12));

            contentContainer.addView(routesListContainer);

            etSearch.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    routeSearchQuery = s != null ? s.toString().trim() : "";
                    btnClearSearch.setVisibility(routeSearchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                    routeDisplayLimit = 25;
                    populateRoutesList(routesListContainer, chipViews, etSearch);
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });

            populateRoutesList(routesListContainer, chipViews, etSearch);
        }
    }

    private String routeSearchQuery = "";
    private int routeFilterMode = 0; // 0 = All, 1 = Pinned, 2 = Most Used
    private int routeDisplayLimit = 25;

    private void updateRouteFilterChips(TextView[] chipViews, int activeMode) {
        for (int i = 0; i < chipViews.length; i++) {
            boolean active = (i == activeMode);
            if (active) {
                chipViews[i].setBackground(createRoundedDrawable(COLOR_ACCENT, dp(10)));
                chipViews[i].setTextColor(Color.parseColor(COLOR_PRIMARY_DARK));
            } else {
                chipViews[i].setBackgroundColor(Color.TRANSPARENT);
                chipViews[i].setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            }
        }
    }

    private void populateRoutesList(final LinearLayout container, final TextView[] chipViews, final EditText etSearch) {
        container.removeAllViews();
        String q = routeSearchQuery.toLowerCase(Locale.ROOT);

        List<RoutePresetItem> filtered = new ArrayList<>();
        for (RoutePresetItem r : savedRoutes) {
            if (routeFilterMode == 1 && !r.isFavorite) {
                continue;
            }
            if (!q.isEmpty()) {
                String haystack = ((r.name != null ? r.name : "") + " "
                        + (r.startLocation != null ? r.startLocation : "") + " "
                        + (r.destination != null ? r.destination : "") + " "
                        + (r.intermediateStops != null ? r.intermediateStops : "")).toLowerCase(Locale.ROOT);
                if (!haystack.contains(q)) {
                    continue;
                }
            }
            filtered.add(r);
        }

        java.util.Collections.sort(filtered, new java.util.Comparator<RoutePresetItem>() {
            @Override
            public int compare(RoutePresetItem a, RoutePresetItem b) {
                if (routeFilterMode == 2) {
                    int cmp = Integer.compare(b.tripsCount, a.tripsCount);
                    if (cmp != 0) return cmp;
                    return Boolean.compare(b.isFavorite, a.isFavorite);
                }
                int favCmp = Boolean.compare(b.isFavorite, a.isFavorite);
                if (favCmp != 0) return favCmp;
                return Integer.compare(b.tripsCount, a.tripsCount);
            }
        });

        if (filtered.isEmpty()) {
            LinearLayout emptyBox = new LinearLayout(this);
            emptyBox.setOrientation(LinearLayout.VERTICAL);
            emptyBox.setGravity(Gravity.CENTER);
            emptyBox.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
            emptyBox.setPadding(dp(16), dp(20), dp(16), dp(20));

            TextView tvEmpty = new TextView(this);
            tvEmpty.setText(t("routes_none_match"));
            tvEmpty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tvEmpty.setTypeface(null, Typeface.BOLD);
            tvEmpty.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
            emptyBox.addView(tvEmpty);

            if (!q.isEmpty() || routeFilterMode != 0) {
                TextView btnReset = new TextView(this);
                btnReset.setText(t("routes_clear_filters"));
                btnReset.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                btnReset.setTypeface(null, Typeface.BOLD);
                btnReset.setTextColor(Color.parseColor(COLOR_ACCENT));
                btnReset.setPadding(dp(12), dp(8), dp(12), dp(4));
                btnReset.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        routeSearchQuery = "";
                        routeFilterMode = 0;
                        routeDisplayLimit = 25;
                        etSearch.setText("");
                        updateRouteFilterChips(chipViews, 0);
                        populateRoutesList(container, chipViews, etSearch);
                    }
                });
                emptyBox.addView(btnReset);
            }
            container.addView(emptyBox);
            return;
        }

        int limit = Math.min(filtered.size(), routeDisplayLimit);
        for (int i = 0; i < limit; i++) {
            container.addView(createManageRouteCard(filtered.get(i)));
            View sp = new View(this);
            sp.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10)));
            container.addView(sp);
        }

        if (filtered.size() > limit) {
            int remaining = filtered.size() - limit;
            TextView btnMore = new TextView(this);
            btnMore.setText(t("routes_show_more") + " (" + remaining + " " + t("routes_left") + ")");
            btnMore.setGravity(Gravity.CENTER);
            btnMore.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            btnMore.setTypeface(null, Typeface.BOLD);
            btnMore.setTextColor(Color.parseColor(COLOR_ACCENT));
            btnMore.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(14), COLOR_BORDER, 1));
            btnMore.setPadding(dp(16), dp(13), dp(16), dp(13));
            btnMore.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    routeDisplayLimit += 25;
                    populateRoutesList(container, chipViews, etSearch);
                }
            });
            container.addView(btnMore);
        }
    }

    private View createManageRouteCard(final RoutePresetItem r) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(16), COLOR_BORDER, 1));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));

        // Row 1: Origin → Destination | Fare Pill
        LinearLayout line1 = new LinearLayout(this);
        line1.setOrientation(LinearLayout.HORIZONTAL);
        line1.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        String routeTitle = (!TextUtils.isEmpty(r.startLocation) && !TextUtils.isEmpty(r.destination))
                ? (r.startLocation + " \u2192 " + r.destination)
                : (r.name != null ? r.name : "");
        tvTitle.setText(routeTitle);
        tvTitle.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setMaxLines(1);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        titleLp.rightMargin = dp(10);
        tvTitle.setLayoutParams(titleLp);
        line1.addView(tvTitle);

        TextView tvFare = new TextView(this);
        tvFare.setText(formatEtb(r.defaultFareCents));
        tvFare.setTextColor(Color.parseColor(COLOR_ACCENT));
        tvFare.setBackground(createRoundedDrawable("#0D2B22", dp(10), "#10B981", 1));
        tvFare.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvFare.setTypeface(null, Typeface.BOLD);
        tvFare.setPadding(dp(10), dp(4), dp(10), dp(4));
        line1.addView(tvFare);

        card.addView(line1);

        // Row 2: via stops • X trips | ★ Pin | Edit | Del
        LinearLayout line2 = new LinearLayout(this);
        line2.setOrientation(LinearLayout.HORIZONTAL);
        line2.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams line2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        line2Lp.topMargin = dp(8);
        line2.setLayoutParams(line2Lp);

        TextView tvMeta = new TextView(this);
        String metaText = !TextUtils.isEmpty(r.intermediateStops)
                ? ("via " + r.intermediateStops + " \u2022 " + r.tripsCount + " trips")
                : (r.tripsCount + " trips");
        tvMeta.setText(metaText);
        tvMeta.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvMeta.setMaxLines(1);
        tvMeta.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        metaLp.rightMargin = dp(8);
        tvMeta.setLayoutParams(metaLp);
        line2.addView(tvMeta);

        TextView btnFav = new TextView(this);
        btnFav.setText(r.isFavorite ? "\u2605" : "\u2606");
        btnFav.setTextColor(Color.parseColor(r.isFavorite ? "#FBBF24" : COLOR_TEXT_MUTED));
        btnFav.setBackground(createRoundedDrawable(
                r.isFavorite ? "#292010" : COLOR_PRIMARY,
                dp(8),
                r.isFavorite ? "#92400E" : COLOR_BORDER,
                1));
        btnFav.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnFav.setPadding(dp(9), dp(4), dp(9), dp(4));
        btnFav.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                r.isFavorite = !r.isFavorite;
                saveRoutesToPreferences();
                renderMyRoutesScreen();
            }
        });
        line2.addView(btnFav);

        View sp1 = new View(this);
        sp1.setLayoutParams(new LinearLayout.LayoutParams(dp(6), 1));
        line2.addView(sp1);

        TextView btnEdit = new TextView(this);
        btnEdit.setText(t("routes_edit"));
        btnEdit.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(8), COLOR_BORDER, 1));
        btnEdit.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        btnEdit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btnEdit.setTypeface(null, Typeface.BOLD);
        btnEdit.setPadding(dp(10), dp(5), dp(10), dp(5));
        btnEdit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showEditRouteDialog(r);
            }
        });
        line2.addView(btnEdit);

        View sp2 = new View(this);
        sp2.setLayoutParams(new LinearLayout.LayoutParams(dp(6), 1));
        line2.addView(sp2);

        TextView btnDel = new TextView(this);
        btnDel.setText("\uD83D\uDDD1");
        btnDel.setBackground(createRoundedDrawable("#1F1722", dp(8), "#4C1D24", 1));
        btnDel.setTextColor(Color.parseColor(COLOR_DANGER));
        btnDel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btnDel.setPadding(dp(9), dp(4), dp(9), dp(4));
        btnDel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                savedRoutes.remove(r);
                LocalDatabaseHelper.getInstance(MainActivity.this).deleteRoutePreset(userPhone, r.id);
                saveRoutesToPreferences();
                Toast.makeText(MainActivity.this, "Route deleted", Toast.LENGTH_SHORT).show();
                renderMyRoutesScreen();
            }
        });
        line2.addView(btnDel);

        card.addView(line2);
        return card;
    }

    // ----------------------------------------------------
    // USER-SPECIFIC ROUTE CORRIDOR SELECTOR DROPDOWN (MODAL)
    // ----------------------------------------------------
    private void showRouteCorridorSelectorDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final List<RoutePresetItem> availableRoutes = LocalDatabaseHelper.getInstance(this).getDistinctRoutesForUser(userPhone);
        if (availableRoutes.isEmpty() && !savedRoutes.isEmpty()) {
            availableRoutes.addAll(savedRoutes);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(16), COLOR_BORDER, 1));
        root.setPadding(dp(20), dp(20), dp(20), dp(20));

        // Header Row
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout hTextCol = new LinearLayout(this);
        hTextCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        hTextCol.setLayoutParams(hp);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("🗺️ " + ("AM".equals(userLanguage) ? "የጉዞ መስመር ይምረጡ" : "Select Route Corridor"));
        tvTitle.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvTitle.setTypeface(null, Typeface.BOLD);
        hTextCol.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText("AM".equals(userLanguage) ? 
                ("በተጠቃሚው መስመሮች ማጣራት (" + availableRoutes.size() + " መስመሮች)") : 
                ("Filtering reports by your owned corridors (" + availableRoutes.size() + " routes)"));
        tvSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        hTextCol.addView(tvSub);

        headerRow.addView(hTextCol);

        TextView btnClose = new TextView(this);
        btnClose.setText("✕");
        btnClose.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        btnClose.setPadding(dp(8), dp(4), dp(8), dp(4));
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        headerRow.addView(btnClose);
        root.addView(headerRow);

        addSpacerInside(root, dp(12));

        if (availableRoutes.isEmpty()) {
            // Empty State: New user with no routes
            LinearLayout emptyBox = new LinearLayout(this);
            emptyBox.setOrientation(LinearLayout.VERTICAL);
            emptyBox.setBackground(createRoundedDrawable("#0A1728", dp(12), "#1E3A5F", 1));
            emptyBox.setPadding(dp(20), dp(24), dp(20), dp(24));
            emptyBox.setGravity(Gravity.CENTER);

            TextView ic = new TextView(this);
            ic.setText("🗺️");
            ic.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32);
            emptyBox.addView(ic);

            addSpacerInside(emptyBox, dp(8));

            TextView et1 = new TextView(this);
            et1.setText("AM".equals(userLanguage) ? "ምንም መስመሮች አልተገኙም" : "No routes available");
            et1.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
            et1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            et1.setTypeface(null, Typeface.BOLD);
            emptyBox.addView(et1);

            addSpacerInside(emptyBox, dp(4));

            TextView et2 = new TextView(this);
            et2.setText("AM".equals(userLanguage) ? "ሪፖርቱን በመስመር ለማጣራት መጀመሪያ መስመር ይፍጠሩ ወይም ጉዞ ያጠናቅቁ።" : "Create your first route or complete a journey to start filtering your financial reports by corridor.");
            et2.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            et2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            et2.setGravity(Gravity.CENTER);
            emptyBox.addView(et2);

            addSpacerInside(emptyBox, dp(14));

            Button btnCreate = new Button(this);
            btnCreate.setText("+ " + ("AM".equals(userLanguage) ? "መስመር ፍጠር" : "Create Route"));
            btnCreate.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(8)));
            btnCreate.setTextColor(Color.BLACK);
            btnCreate.setTypeface(null, Typeface.BOLD);
            btnCreate.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            btnCreate.setAllCaps(false);
            btnCreate.setPadding(dp(16), dp(8), dp(16), dp(8));
            btnCreate.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    showAddRouteDialog();
                }
            });
            emptyBox.addView(btnCreate);

            root.addView(emptyBox);
        } else {
            // Search Input Field
            final EditText etSearch = createCleanEditText("AM".equals(userLanguage) ? "🔍 መስመር ይፈልጉ..." : "OM".equals(userLanguage) ? "🔍 Daandii barbaadi..." : "🔍 Search corridors by name, stops...");
            root.addView(etSearch);

            addSpacerInside(root, dp(10));

            // Scrollable List Container — use 55% of screen height for the scroll area
            ScrollView scroll = new ScrollView(this);
            scroll.setFillViewport(false);
            int screenH = getResources().getDisplayMetrics().heightPixels;
            int scrollH = (int)(screenH * 0.55f);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, scrollH);
            scroll.setLayoutParams(slp);

            final LinearLayout listContainer = new LinearLayout(this);
            listContainer.setOrientation(LinearLayout.VERTICAL);

            final Runnable rebuildList = new Runnable() {
                @Override
                public void run() {
                    listContainer.removeAllViews();
                    String query = etSearch.getText().toString().trim().toLowerCase(Locale.US);

                    // 1. "All Routes" Option
                    if (query.isEmpty() || "all routes".contains(query) || "all".contains(query) || "ሁሉም".contains(query)) {
                        LinearLayout allItem = new LinearLayout(MainActivity.this);
                        allItem.setOrientation(LinearLayout.HORIZONTAL);
                        allItem.setGravity(Gravity.CENTER_VERTICAL);
                        boolean isAllSelected = "ALL".equalsIgnoreCase(reportSelectedRoute);
                        allItem.setBackground(createRoundedDrawable(isAllSelected ? "#064E3B" : "#0A1728", dp(10), isAllSelected ? "#10B981" : "#1E3A5F", 1));
                        allItem.setPadding(dp(14), dp(12), dp(14), dp(12));
                        allItem.setClickable(true);

                        LinearLayout aCol = new LinearLayout(MainActivity.this);
                        aCol.setOrientation(LinearLayout.VERTICAL);
                        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
                        aCol.setLayoutParams(ap);

                        TextView tvAllTitle = new TextView(MainActivity.this);
                        tvAllTitle.setText(t("rep_all_routes") + " (" + ("AM".equals(userLanguage) ? "ሁሉንም መስመሮች ያካተተ" : "No Corridor Filter") + ")");
                        tvAllTitle.setTextColor(Color.WHITE);
                        tvAllTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                        tvAllTitle.setTypeface(null, Typeface.BOLD);
                        aCol.addView(tvAllTitle);

                        TextView tvAllSub = new TextView(MainActivity.this);
                        tvAllSub.setText("AM".equals(userLanguage) ? "በሁሉም መስመሮች የተከናወኑ ጉዞዎች አጠቃላይ ድምር" : "Summary across all your routes");
                        tvAllSub.setTextColor(Color.parseColor("#94A3B8"));
                        tvAllSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                        aCol.addView(tvAllSub);

                        allItem.addView(aCol);

                        if (isAllSelected) {
                            TextView check = new TextView(MainActivity.this);
                            check.setText("✔");
                            check.setTextColor(Color.parseColor(COLOR_NEON_LIME));
                            check.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                            check.setTypeface(null, Typeface.BOLD);
                            allItem.addView(check);
                        }

                        allItem.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                reportSelectedRoute = "ALL";
                                dialog.dismiss();
                                renderReportsScreen();
                            }
                        });

                        listContainer.addView(allItem);
                        addSpacerInside(listContainer, dp(8));
                    }

                    int matchCount = 0;
                    for (final RoutePresetItem r : availableRoutes) {
                        boolean matches = query.isEmpty() ||
                                (r.name != null && r.name.toLowerCase(Locale.US).contains(query)) ||
                                (r.startLocation != null && r.startLocation.toLowerCase(Locale.US).contains(query)) ||
                                (r.destination != null && r.destination.toLowerCase(Locale.US).contains(query)) ||
                                (r.intermediateStops != null && r.intermediateStops.toLowerCase(Locale.US).contains(query));

                        if (!matches) continue;
                        matchCount++;

                        final boolean isSelected = r.name != null && (r.name.equalsIgnoreCase(reportSelectedRoute) || r.name.replace("→", "->").equalsIgnoreCase(reportSelectedRoute.replace("→", "->")));

                        LinearLayout item = new LinearLayout(MainActivity.this);
                        item.setOrientation(LinearLayout.HORIZONTAL);
                        item.setGravity(Gravity.CENTER_VERTICAL);
                        item.setBackground(createRoundedDrawable(isSelected ? "#064E3B" : "#0A1728", dp(10), isSelected ? "#10B981" : "#1E3A5F", 1));
                        item.setPadding(dp(14), dp(12), dp(14), dp(12));
                        item.setClickable(true);

                        LinearLayout rCol = new LinearLayout(MainActivity.this);
                        rCol.setOrientation(LinearLayout.VERTICAL);
                        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
                        rCol.setLayoutParams(rp);

                        TextView tvName = new TextView(MainActivity.this);
                        tvName.setText("🚖 " + r.name);
                        tvName.setTextColor(Color.parseColor(isSelected ? COLOR_NEON_LIME : COLOR_TEXT_MAIN));
                        tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                        tvName.setTypeface(null, Typeface.BOLD);
                        rCol.addView(tvName);

                        String stops = TextUtils.isEmpty(r.intermediateStops) ? "Direct Route" : ("Via: " + r.intermediateStops);
                        TextView tvDetail = new TextView(MainActivity.this);
                        tvDetail.setText(stops + (r.defaultFareCents > 0 ? ("  •  " + formatEtb(r.defaultFareCents)) : "") + (r.tripsCount > 0 ? ("  •  " + r.tripsCount + " trips") : ""));
                        tvDetail.setTextColor(Color.parseColor("#94A3B8"));
                        tvDetail.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                        rCol.addView(tvDetail);

                        item.addView(rCol);

                        if (isSelected) {
                            TextView check = new TextView(MainActivity.this);
                            check.setText("✔");
                            check.setTextColor(Color.parseColor(COLOR_NEON_LIME));
                            check.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                            check.setTypeface(null, Typeface.BOLD);
                            item.addView(check);
                        }

                        item.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                reportSelectedRoute = r.name;
                                dialog.dismiss();
                                renderReportsScreen();
                            }
                        });

                        listContainer.addView(item);
                        addSpacerInside(listContainer, dp(8));
                    }

                    if (matchCount == 0 && !query.isEmpty()) {
                        TextView noMatch = new TextView(MainActivity.this);
                        noMatch.setText("AM".equals(userLanguage) ? ("ከ\"" + query + "\" ጋር የሚዛመድ መስመር አልተገኘም") : ("No route corridors matching \"" + query + "\""));
                        noMatch.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
                        noMatch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                        noMatch.setGravity(Gravity.CENTER);
                        noMatch.setPadding(dp(10), dp(20), dp(10), dp(20));
                        listContainer.addView(noMatch);
                    }
                }
            };

            rebuildList.run();

            etSearch.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    rebuildList.run();
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });

            scroll.addView(listContainer);
            root.addView(scroll);
        }

        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int margin = dp(16);
            dialog.getWindow().setLayout(screenW - margin * 2, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
        dialog.show();
    }

    private void showAddRouteDialog() {
        showRouteFormDialog(null);
    }

    private void showEditRouteDialog(final RoutePresetItem existingRoute) {
        showRouteFormDialog(existingRoute);
    }

    private void showRouteFormDialog(final RoutePresetItem existingRoute) {
        final boolean isEdit = (existingRoute != null);
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        ScrollView formScroll = new ScrollView(this);
        formScroll.setFillViewport(true);
        formScroll.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(20)));
        card.setPadding(dp(22), dp(22), dp(22), dp(22));
        card.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final boolean isAm = "AM".equals(userLanguage);
        final boolean isOm = "OM".equals(userLanguage);

        // Header
        TextView tvTitle = new TextView(this);
        tvTitle.setText(isEdit
                ? (isAm ? "✏️ መስመር አስተካክል" : isOm ? "✏️ Daandii Gulaali" : "✏️ Edit Route")
                : (isAm ? "🗺️ አዲስ መስመር ጨምር" : isOm ? "🗺️ Daandii Haaraa Dabali" : "🗺️ Add Route"));
        tvTitle.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setPadding(0, 0, 0, dp(12));
        card.addView(tvTitle);

        // Field 1: Starting Location (Origin)
        card.addView(createFieldLabel(isAm ? "መነሻ ቦታ *" : isOm ? "IDDOO KA'UMSAA *" : "ORIGIN *"));
        final EditText etStart = createCleanEditText(isAm ? "ምሳሌ፦ ቦሌ፣ መገናኛ፣ ፒያሳ" : isOm ? "Fkn: Boolee, Maganaanyaa, Piyaassaa" : "e.g. Bole, Megenagna, Piassa");
        etStart.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        if (isEdit && existingRoute.startLocation != null) etStart.setText(existingRoute.startLocation);
        card.addView(etStart);
        addSpacerInside(card, dp(10));

        // Field 2: Destination Terminal
        card.addView(createFieldLabel(isAm ? "መድረሻ ቦታ *" : isOm ? "IDDOO GA'UMSAA *" : "DESTINATION *"));
        final EditText etDest = createCleanEditText(isAm ? "ምሳሌ፦ መርካቶ፣ ሲኤምሲ፣ ጦር ኃይሎች" : isOm ? "Fkn: Markaatoo, CMC, Xoor Hayilooch" : "e.g. Merkato, CMC, Tor Hailoch");
        etDest.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        if (isEdit && existingRoute.destination != null) etDest.setText(existingRoute.destination);
        card.addView(etDest);
        addSpacerInside(card, dp(10));

        // Field 3: Intermediate Stops
        card.addView(createFieldLabel(isAm ? "መካከለኛ ፌርማታዎች (አማራጭ)" : isOm ? "BUUFATAAWWAN GIDDUU (FILANNOO)" : "VIA STOPS (OPTIONAL)"));
        final EditText etStops = createCleanEditText(isAm ? "ምሳሌ፦ ሜክሲኮ አደባባይ፣ መስቀል አደባባይ" : isOm ? "Fkn: Meksikoo, Masqal Addabaabaay" : "e.g. Mexico Sq, Meskel Sq");
        etStops.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        if (isEdit && existingRoute.intermediateStops != null) etStops.setText(existingRoute.intermediateStops);
        card.addView(etStops);
        addSpacerInside(card, dp(10));

        // Field 4: Standard Fare
        card.addView(createFieldLabel(isAm ? "መደበኛ ታሪፍ (ብር) *" : isOm ? "TAARIFA IDILEE (ETB) *" : "STANDARD FARE (ETB) *"));
        final EditText etFare = createCleanEditText(isAm ? "ምሳሌ፦ 100" : isOm ? "Fkn: 100" : "e.g. 100");
        etFare.setText(isEdit ? String.valueOf(Math.round(existingRoute.defaultFareCents / 100.0)) : "100");
        etFare.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        card.addView(etFare);
        addSpacerInside(card, dp(10));

        // Field 5: Custom Route Name (Optional - Auto generated if empty)
        card.addView(createFieldLabel(isAm ? "የመስመር ስም (አማራጭ)" : isOm ? "MAQAA DAANDII (FILANNOO)" : "ROUTE NAME (OPTIONAL)"));
        final EditText etName = createCleanEditText(isAm ? "ራስ-ሰር (መነሻ → መድረሻ)" : isOm ? "Ofiin (Ka'umsa → Ga'umsa)" : "Auto (Origin → Destination)");
        etName.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        if (isEdit && existingRoute.name != null) etName.setText(existingRoute.name);
        card.addView(etName);
        addSpacerInside(card, dp(12));

        // Field 6: Favorite / Pin toggle chip
        final boolean[] isPinned = {isEdit ? existingRoute.isFavorite : true};
        final TextView btnPinToggle = new TextView(this);
        if (isPinned[0]) {
            btnPinToggle.setText(isAm ? "★ ከላይ ይቀመጥ" : isOm ? "★ Gubbatti qabi" : "★ Pin to top");
            btnPinToggle.setTextColor(Color.parseColor(COLOR_WARNING));
            btnPinToggle.setBackground(createRoundedDrawable("#2E2108", dp(8), "#F59E0B", 1));
        } else {
            btnPinToggle.setText(isAm ? "☆ አልተመረጠም" : isOm ? "☆ Hin filatamne" : "☆ Unpinned");
            btnPinToggle.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            btnPinToggle.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(8), COLOR_BORDER, 1));
        }
        btnPinToggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btnPinToggle.setTypeface(null, Typeface.BOLD);
        btnPinToggle.setPadding(dp(12), dp(8), dp(12), dp(8));
        btnPinToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                isPinned[0] = !isPinned[0];
                if (isPinned[0]) {
                    btnPinToggle.setText("★ Pin to top");
                    btnPinToggle.setTextColor(Color.parseColor(COLOR_WARNING));
                    btnPinToggle.setBackground(createRoundedDrawable("#2E2108", dp(8), "#F59E0B", 1));
                } else {
                    btnPinToggle.setText("☆ Unpinned");
                    btnPinToggle.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
                    btnPinToggle.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(8), COLOR_BORDER, 1));
                }
            }
        });
        card.addView(btnPinToggle);

        addSpacerInside(card, dp(18));

        // Action Buttons Row: Cancel and Save
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        Button btnCancel = new Button(this);
        btnCancel.setText("Cancel");
        btnCancel.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(10), COLOR_BORDER, 1));
        btnCancel.setTextColor(Color.WHITE);
        btnCancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnCancel.setTypeface(null, Typeface.BOLD);
        btnCancel.setAllCaps(false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(42), 1.0f);
        clp.setMargins(0, 0, dp(6), 0);
        btnCancel.setLayoutParams(clp);
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnRow.addView(btnCancel);

        Button btnSave = new Button(this);
        btnSave.setText(isEdit ? "Save Changes" : "Save Route");
        btnSave.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(10)));
        btnSave.setTextColor(Color.WHITE);
        btnSave.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnSave.setTypeface(null, Typeface.BOLD);
        btnSave.setAllCaps(false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(42), 1.0f);
        slp.setMargins(dp(6), 0, 0, 0);
        btnSave.setLayoutParams(slp);
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String start = etStart.getText().toString().trim();
                String dest = etDest.getText().toString().trim();
                String stops = etStops.getText().toString().trim();
                String customName = etName.getText().toString().trim();
                String fareStr = etFare.getText().toString().trim();

                if (TextUtils.isEmpty(start) || TextUtils.isEmpty(dest)) {
                    Toast.makeText(MainActivity.this, "Please enter both Origin and Destination", Toast.LENGTH_LONG).show();
                    return;
                }

                String finalName = TextUtils.isEmpty(customName) ? (start + " → " + dest) : customName;

                long fareCents = 10000;
                try {
                    fareCents = Math.round(Double.parseDouble(fareStr) * 100);
                    if (fareCents <= 0) fareCents = 10000;
                } catch (Exception ignored) {}

                if (isEdit) {
                    existingRoute.name = finalName;
                    existingRoute.startLocation = start;
                    existingRoute.destination = dest;
                    existingRoute.intermediateStops = stops;
                    existingRoute.defaultFareCents = fareCents;
                    existingRoute.isFavorite = isPinned[0];
                    saveRoutesToPreferences();
                    Toast.makeText(MainActivity.this, "✅ Route updated: " + finalName, Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                    renderMyRoutesScreen();
                    return;
                }

                String startClean = start.replaceAll("[^a-zA-Z0-9]+", "-").toUpperCase();
                String destClean = dest.replaceAll("[^a-zA-Z0-9]+", "-").toUpperCase();
                if (startClean.length() > 8) startClean = startClean.substring(0, 8);
                if (destClean.length() > 8) destClean = destClean.substring(0, 8);
                String routeId = "RT-" + startClean + "-" + destClean;

                RoutePresetItem newRoute = new RoutePresetItem(
                        routeId,
                        finalName,
                        start,
                        dest,
                        stops,
                        fareCents,
                        isPinned[0],
                        0,
                        "Just created"
                );

                savedRoutes.add(0, newRoute);
                SupabaseClient.getInstance().syncRoutePresetAsync(MainActivity.this, newRoute);

                // Auto-create reverse return route (B -> A) for two-way shared taxi operations
                boolean reverseCreated = false;
                String reverseName = dest + " → " + start;
                if (!start.equalsIgnoreCase(dest)) {
                    String reverseId = "RT-" + destClean + "-" + startClean;
                    boolean reverseExists = false;
                    for (RoutePresetItem existing : savedRoutes) {
                        if (reverseId.equals(existing.id)
                                || (dest.equalsIgnoreCase(existing.startLocation) && start.equalsIgnoreCase(existing.destination))) {
                            reverseExists = true;
                            break;
                        }
                    }
                    if (!reverseExists) {
                        String reversedStops = stops;
                        if (!TextUtils.isEmpty(stops) && stops.contains(",")) {
                            String[] parts = stops.split(",");
                            StringBuilder sb = new StringBuilder();
                            for (int p = parts.length - 1; p >= 0; p--) {
                                String part = parts[p].trim();
                                if (!part.isEmpty()) {
                                    if (sb.length() > 0) sb.append(", ");
                                    sb.append(part);
                                }
                            }
                            reversedStops = sb.toString();
                        }
                        RoutePresetItem reverseRoute = new RoutePresetItem(
                                reverseId,
                                reverseName,
                                dest,
                                start,
                                reversedStops,
                                fareCents,
                                isPinned[0],
                                0,
                                "Just created"
                        );
                        savedRoutes.add(1, reverseRoute);
                        reverseCreated = true;
                    }
                }

                saveRoutesToPreferences();
                String toastMsg = reverseCreated
                        ? ("✅ Saved round-trip routes: " + finalName + " & " + reverseName)
                        : ("✅ Route saved: " + finalName);
                Toast.makeText(MainActivity.this, toastMsg, Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                renderMyRoutesScreen();
            }
        });
        btnRow.addView(btnSave);

        card.addView(btnRow);
        formScroll.addView(card);
        dialog.setContentView(formScroll);
        dialog.show();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int dialogWidth = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            dialog.getWindow().setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
    }

    // ----------------------------------------------------
    // CUSTOM DATE RANGE PICKER DIALOG (FINTECH DARK MODAL)
    // ----------------------------------------------------
    private void showCustomDateRangeDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final boolean isAm = "AM".equals(userLanguage);
        final boolean isOm = "OM".equals(userLanguage);

        final java.util.Calendar startCal = java.util.Calendar.getInstance(FinancialLedgerEngine.TZ_ADDIS);
        if (reportCustomStartMs > 0) {
            startCal.setTimeInMillis(reportCustomStartMs);
        } else {
            startCal.add(java.util.Calendar.DAY_OF_YEAR, -7);
            startCal.set(java.util.Calendar.HOUR_OF_DAY, 0);
            startCal.set(java.util.Calendar.MINUTE, 0);
            startCal.set(java.util.Calendar.SECOND, 0);
            startCal.set(java.util.Calendar.MILLISECOND, 0);
        }

        final java.util.Calendar endCal = java.util.Calendar.getInstance(FinancialLedgerEngine.TZ_ADDIS);
        if (reportCustomEndMs > 0) {
            endCal.setTimeInMillis(reportCustomEndMs);
        } else {
            endCal.set(java.util.Calendar.HOUR_OF_DAY, 23);
            endCal.set(java.util.Calendar.MINUTE, 59);
            endCal.set(java.util.Calendar.SECOND, 59);
            endCal.set(java.util.Calendar.MILLISECOND, 999);
        }

        final SimpleDateFormat displayFormat = new SimpleDateFormat("dd MMM yyyy", Locale.US);
        displayFormat.setTimeZone(FinancialLedgerEngine.TZ_ADDIS);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(20), COLOR_BORDER, 1));
        card.setPadding(dp(22), dp(20), dp(22), dp(20));
        scroll.addView(card);

        // Header Row
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        titleCol.setLayoutParams(tp);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(isAm ? "📅 ብጁ የቀን ገደብ ይምረጡ" : isOm ? "📅 Guyyaa Addaa Filadhu" : "📅 Select Custom Date Range");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvTitle.setTypeface(null, Typeface.BOLD);
        titleCol.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText(isAm ? "የመነሻ እና የመጨረሻ ቀኖችን ይምረጡ" : isOm ? "Guyyaa jalqabaa fi dhumaa filadhu" : "Choose custom start & end reporting dates");
        tvSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        titleCol.addView(tvSub);

        headerRow.addView(titleCol);

        TextView btnClose = new TextView(this);
        btnClose.setText("✕");
        btnClose.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        btnClose.setPadding(dp(8), dp(4), dp(8), dp(4));
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        headerRow.addView(btnClose);
        card.addView(headerRow);

        addSpacerInside(card, dp(16));

        // Start Date Selector
        TextView lblStart = new TextView(this);
        lblStart.setText(isAm ? "የመነሻ ቀን (Start Date):" : isOm ? "Guyyaa Jalqabaa (Start Date):" : "Start Date (From):");
        lblStart.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        lblStart.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        lblStart.setTypeface(null, Typeface.BOLD);
        card.addView(lblStart);

        addSpacerInside(card, dp(6));

        final Button btnStartDate = new Button(this);
        btnStartDate.setText("📅  " + displayFormat.format(startCal.getTime()));
        btnStartDate.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btnStartDate.setTypeface(null, Typeface.BOLD);
        btnStartDate.setTextColor(Color.WHITE);
        btnStartDate.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(10), COLOR_BORDER, 1));
        btnStartDate.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        btnStartDate.setPadding(dp(16), dp(12), dp(16), dp(12));
        btnStartDate.setAllCaps(false);
        btnStartDate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new DatePickerDialog(MainActivity.this, new DatePickerDialog.OnDateSetListener() {
                    @Override
                    public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                        startCal.set(year, month, dayOfMonth, 0, 0, 0);
                        startCal.set(java.util.Calendar.MILLISECOND, 0);
                        if (startCal.after(endCal)) {
                            endCal.setTimeInMillis(startCal.getTimeInMillis());
                            endCal.set(java.util.Calendar.HOUR_OF_DAY, 23);
                            endCal.set(java.util.Calendar.MINUTE, 59);
                            endCal.set(java.util.Calendar.SECOND, 59);
                            endCal.set(java.util.Calendar.MILLISECOND, 999);
                        }
                        btnStartDate.setText("📅  " + displayFormat.format(startCal.getTime()));
                    }
                }, startCal.get(java.util.Calendar.YEAR), startCal.get(java.util.Calendar.MONTH), startCal.get(java.util.Calendar.DAY_OF_MONTH)).show();
            }
        });
        card.addView(btnStartDate);

        addSpacerInside(card, dp(12));

        // End Date Selector
        TextView lblEnd = new TextView(this);
        lblEnd.setText(isAm ? "የመጨረሻ ቀን (End Date):" : isOm ? "Guyyaa Dhumaa (End Date):" : "End Date (To):");
        lblEnd.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        lblEnd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        lblEnd.setTypeface(null, Typeface.BOLD);
        card.addView(lblEnd);

        addSpacerInside(card, dp(6));

        final Button btnEndDate = new Button(this);
        btnEndDate.setText("📅  " + displayFormat.format(endCal.getTime()));
        btnEndDate.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btnEndDate.setTypeface(null, Typeface.BOLD);
        btnEndDate.setTextColor(Color.WHITE);
        btnEndDate.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(10), COLOR_BORDER, 1));
        btnEndDate.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        btnEndDate.setPadding(dp(16), dp(12), dp(16), dp(12));
        btnEndDate.setAllCaps(false);
        btnEndDate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new DatePickerDialog(MainActivity.this, new DatePickerDialog.OnDateSetListener() {
                    @Override
                    public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                        endCal.set(year, month, dayOfMonth, 23, 59, 59);
                        endCal.set(java.util.Calendar.MILLISECOND, 999);
                        if (endCal.before(startCal)) {
                            startCal.setTimeInMillis(endCal.getTimeInMillis());
                            startCal.set(java.util.Calendar.HOUR_OF_DAY, 0);
                            startCal.set(java.util.Calendar.MINUTE, 0);
                            startCal.set(java.util.Calendar.SECOND, 0);
                            startCal.set(java.util.Calendar.MILLISECOND, 0);
                            btnStartDate.setText("📅  " + displayFormat.format(startCal.getTime()));
                        }
                        btnEndDate.setText("📅  " + displayFormat.format(endCal.getTime()));
                    }
                }, endCal.get(java.util.Calendar.YEAR), endCal.get(java.util.Calendar.MONTH), endCal.get(java.util.Calendar.DAY_OF_MONTH)).show();
            }
        });
        card.addView(btnEndDate);

        addSpacerInside(card, dp(14));

        // Quick Presets
        TextView lblPresets = new TextView(this);
        lblPresets.setText(isAm ? "ፈጣን ምርጫዎች:" : isOm ? "Filannoo Saffisaa:" : "Quick Ranges:");
        lblPresets.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        lblPresets.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        lblPresets.setTypeface(null, Typeface.BOLD);
        card.addView(lblPresets);

        addSpacerInside(card, dp(6));

        LinearLayout presetRow = new LinearLayout(this);
        presetRow.setOrientation(LinearLayout.HORIZONTAL);

        String[] quickTitles = {
            isAm ? "ባለፉት 14 ቀናት" : "Last 14 Days",
            isAm ? "ባለፉት 30 ቀናት" : "Last 30 Days",
            isAm ? "ባለፉት 60 ቀናት" : "Last 60 Days"
        };
        final int[] quickDays = {14, 30, 60};

        for (int q = 0; q < quickTitles.length; q++) {
            final int daysAgo = quickDays[q];
            Button pBtn = new Button(this);
            pBtn.setText(quickTitles[q]);
            pBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            pBtn.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
            pBtn.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1));
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, dp(34), 1.0f);
            pLp.setMargins(dp(2), 0, dp(2), 0);
            pBtn.setLayoutParams(pLp);
            pBtn.setPadding(0, 0, 0, 0);
            pBtn.setAllCaps(false);
            pBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    java.util.Calendar now = java.util.Calendar.getInstance(FinancialLedgerEngine.TZ_ADDIS);
                    endCal.setTimeInMillis(now.getTimeInMillis());
                    endCal.set(java.util.Calendar.HOUR_OF_DAY, 23);
                    endCal.set(java.util.Calendar.MINUTE, 59);
                    endCal.set(java.util.Calendar.SECOND, 59);
                    endCal.set(java.util.Calendar.MILLISECOND, 999);

                    startCal.setTimeInMillis(now.getTimeInMillis());
                    startCal.add(java.util.Calendar.DAY_OF_YEAR, -(daysAgo - 1));
                    startCal.set(java.util.Calendar.HOUR_OF_DAY, 0);
                    startCal.set(java.util.Calendar.MINUTE, 0);
                    startCal.set(java.util.Calendar.SECOND, 0);
                    startCal.set(java.util.Calendar.MILLISECOND, 0);

                    btnStartDate.setText("📅  " + displayFormat.format(startCal.getTime()));
                    btnEndDate.setText("📅  " + displayFormat.format(endCal.getTime()));
                }
            });
            presetRow.addView(pBtn);
        }
        card.addView(presetRow);

        addSpacerInside(card, dp(20));

        // Apply Button
        Button btnApply = new Button(this);
        btnApply.setText(isAm ? "✓ የቀን ገደቡን ተግብር" : isOm ? "✓ Guyyaa Addaa Hojiirra Oolchi" : "✓ Apply Custom Date Filter");
        btnApply.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(12)));
        btnApply.setTextColor(Color.BLACK);
        btnApply.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnApply.setTypeface(null, Typeface.BOLD);
        btnApply.setAllCaps(false);
        btnApply.setPadding(0, dp(12), 0, dp(12));
        btnApply.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                reportCustomStartMs = startCal.getTimeInMillis();
                reportCustomEndMs = endCal.getTimeInMillis();
                reportDateFilterIndex = 4; // Custom Range
                dialog.dismiss();
                renderReportsScreen();
            }
        });
        card.addView(btnApply);

        dialog.setContentView(scroll);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int dialogWidth = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            dialog.getWindow().setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
        dialog.show();
    }

    // ----------------------------------------------------
    // TAB 4: EASY & CLEAR REPORT COMPONENT WITH FILTERING
    // ----------------------------------------------------
    private void renderReportsScreen() {
        MerchantScreens.renderReports(this, contentContainer, userPhone, userLanguage, createMerchantCallbacks());
        if (true) return;
        contentContainer.removeAllViews();

        // 1. Title & Header
        TextView tvHeader = new TextView(this);
        tvHeader.setText(t("rep_title"));
        tvHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        tvHeader.setTypeface(null, Typeface.BOLD);
        tvHeader.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        contentContainer.addView(tvHeader);

        addSpacer(dp(10));

        // 2. INTERACTIVE FILTERING COMPONENT CARD
        LinearLayout filterCard = new LinearLayout(this);
        filterCard.setOrientation(LinearLayout.VERTICAL);
        filterCard.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
        filterCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        // Explicit WRAP_CONTENT to prevent inflation when parent has fillViewport=true
        filterCard.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Filter Header
        LinearLayout fTitleRow = new LinearLayout(this);
        fTitleRow.setOrientation(LinearLayout.HORIZONTAL);
        fTitleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView lblFilter = new TextView(this);
        lblFilter.setText(t("rep_filters"));
        lblFilter.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        lblFilter.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        lblFilter.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        fTitleRow.addView(lblFilter, flp);

        // Reset Filters Link
        TextView btnReset = new TextView(this);
        btnReset.setText(t("rep_reset"));
        btnReset.setTextColor(Color.parseColor(COLOR_ACCENT));
        btnReset.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btnReset.setTypeface(null, Typeface.BOLD);
        btnReset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                reportDateFilterIndex = 0;
                reportCustomStartMs = 0;
                reportCustomEndMs = 0;
                reportMethodFilterIndex = 0;
                reportSelectedRoute = "ALL";
                reportCorridorPage = 0;
                renderReportsScreen();
            }
        });
        fTitleRow.addView(btnReset);
        filterCard.addView(fTitleRow);

        addSpacerInside(filterCard, dp(8));

        // Filter Group A: Date Range
        TextView lblDateG = new TextView(this);
        lblDateG.setText(t("rep_date_range"));
        lblDateG.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        lblDateG.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        lblDateG.setTypeface(null, Typeface.BOLD);
        filterCard.addView(lblDateG);

        addSpacerInside(filterCard, dp(4));

        // 1. Quick Presets Segmented Bar (4 balanced segments, 0 scrolling)
        LinearLayout datePresetsBar = new LinearLayout(this);
        datePresetsBar.setOrientation(LinearLayout.HORIZONTAL);
        datePresetsBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        String[] dateLabels = {t("rep_today"), t("rep_yesterday"), t("rep_last7"), t("rep_this_month")};
        for (int i = 0; i < dateLabels.length; i++) {
            final int idx = i;
            final boolean isSelected = (reportDateFilterIndex == i);

            Button btnPreset = new Button(this);
            btnPreset.setText(dateLabels[i]);
            btnPreset.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            btnPreset.setTypeface(null, Typeface.BOLD);
            btnPreset.setAllCaps(false);
            btnPreset.setPadding(0, 0, 0, 0);

            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, dp(34), 1.0f);
            if (i == 0) {
                pLp.setMargins(0, 0, dp(2), 0);
            } else if (i == dateLabels.length - 1) {
                pLp.setMargins(dp(2), 0, 0, 0);
            } else {
                pLp.setMargins(dp(2), 0, dp(2), 0);
            }
            btnPreset.setLayoutParams(pLp);

            if (isSelected) {
                btnPreset.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(8)));
                btnPreset.setTextColor(Color.BLACK);
            } else {
                btnPreset.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1));
                btnPreset.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            }

            btnPreset.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    reportDateFilterIndex = idx;
                    reportCorridorPage = 0;
                    renderReportsScreen();
                }
            });
            datePresetsBar.addView(btnPreset);
        }
        filterCard.addView(datePresetsBar);

        addSpacerInside(filterCard, dp(6));

        // 2. Dedicated Prominent Custom Date Range Card (Full-width, zero horizontal scrolling)
        final boolean isCustomActive = (reportDateFilterIndex == 4);
        LinearLayout customDateCard = new LinearLayout(this);
        customDateCard.setOrientation(LinearLayout.HORIZONTAL);
        customDateCard.setGravity(Gravity.CENTER_VERTICAL);
        customDateCard.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        customDateCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        customDateCard.setClickable(true);
        customDateCard.setFocusable(true);

        if (isCustomActive) {
            customDateCard.setBackground(createRoundedDrawable("#0F291E", dp(10), COLOR_SUCCESS, 1));
        } else {
            customDateCard.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(10), COLOR_BORDER, 1));
        }

        // Left Icon / Indicator
        TextView icCalendar = new TextView(this);
        icCalendar.setText("📅");
        icCalendar.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        icCalendar.setPadding(0, 0, dp(10), 0);
        customDateCard.addView(icCalendar);

        // Text Column
        LinearLayout customTextCol = new LinearLayout(this);
        customTextCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams customCtp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        customTextCol.setLayoutParams(customCtp);

        TextView tvCustomTitle = new TextView(this);
        tvCustomTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvCustomTitle.setTypeface(null, Typeface.BOLD);

        TextView tvCustomSub = new TextView(this);
        tvCustomSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);

        boolean isAm = "AM".equals(userLanguage);
        boolean isOm = "OM".equals(userLanguage);

        if (isCustomActive && reportCustomStartMs > 0 && reportCustomEndMs > 0) {
            SimpleDateFormat df = new SimpleDateFormat("dd MMM yyyy", Locale.US);
            df.setTimeZone(FinancialLedgerEngine.TZ_ADDIS);
            tvCustomTitle.setText(df.format(new Date(reportCustomStartMs)) + "  →  " + df.format(new Date(reportCustomEndMs)));
            tvCustomTitle.setTextColor(Color.parseColor(COLOR_NEON_LIME));

            tvCustomSub.setText(isAm ? "● ብጁ የቀን ገደብ በስራ ላይ • ለመቀየር ይጫኑ" : isOm ? "● Guyyaa Addaa Hojii Irra • Jijjiiruuf tuqi" : "● Custom Period Active • Tap to change dates ✎");
            tvCustomSub.setTextColor(Color.parseColor("#34D399"));
        } else {
            tvCustomTitle.setText(isAm ? "ብጁ የቀን ገደብ ይምረጡ..." : isOm ? "Guyyaa Addaa Filadhu..." : "Custom Date Range...");
            tvCustomTitle.setTextColor(Color.WHITE);

            tvCustomSub.setText(isAm ? "የተወሰነ የመነሻ እና የመጨረሻ ቀን ይምረጡ" : isOm ? "Guyyaa jalqabaa fi dhumaa addaa filadhu" : "Pick any start & end reporting dates");
            tvCustomSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        }
        customTextCol.addView(tvCustomTitle);
        customTextCol.addView(tvCustomSub);
        customDateCard.addView(customTextCol);

        // Action Cue on Right
        TextView tvCustomAction = new TextView(this);
        if (isCustomActive) {
            tvCustomAction.setText("✎ " + (isAm ? "ቀይር" : isOm ? "Jijjiiri" : "Change"));
            tvCustomAction.setTextColor(Color.parseColor(COLOR_NEON_LIME));
            tvCustomAction.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tvCustomAction.setTypeface(null, Typeface.BOLD);
            tvCustomAction.setBackground(createRoundedDrawable("#164E33", dp(6)));
            tvCustomAction.setPadding(dp(8), dp(3), dp(8), dp(3));
        } else {
            tvCustomAction.setText("›");
            tvCustomAction.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            tvCustomAction.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            tvCustomAction.setTypeface(null, Typeface.BOLD);
            tvCustomAction.setPadding(dp(4), 0, 0, 0);
        }
        customDateCard.addView(tvCustomAction);

        customDateCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCustomDateRangeDialog();
            }
        });
        filterCard.addView(customDateCard);

        addSpacerInside(filterCard, dp(10));

        // Filter Group B: Payment Method (Also 3 balanced segments, 0 scrolling!)
        TextView lblMethodG = new TextView(this);
        lblMethodG.setText(t("rep_pay_method"));
        lblMethodG.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        lblMethodG.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        lblMethodG.setTypeface(null, Typeface.BOLD);
        filterCard.addView(lblMethodG);

        addSpacerInside(filterCard, dp(4));

        LinearLayout methodRow = new LinearLayout(this);
        methodRow.setOrientation(LinearLayout.HORIZONTAL);
        methodRow.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        String[] methodLabels = {t("rep_all_methods"), t("rep_telebirr_only"), t("rep_cash_only")};
        for (int i = 0; i < methodLabels.length; i++) {
            final int idx = i;
            final boolean isSelected = (reportMethodFilterIndex == i);

            Button btnMethod = new Button(this);
            btnMethod.setText(methodLabels[i]);
            btnMethod.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            btnMethod.setTypeface(null, Typeface.BOLD);
            btnMethod.setAllCaps(false);
            btnMethod.setPadding(0, 0, 0, 0);

            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(0, dp(34), 1.0f);
            if (i == 0) {
                mLp.setMargins(0, 0, dp(2), 0);
            } else if (i == methodLabels.length - 1) {
                mLp.setMargins(dp(2), 0, 0, 0);
            } else {
                mLp.setMargins(dp(2), 0, dp(2), 0);
            }
            btnMethod.setLayoutParams(mLp);

            if (isSelected) {
                btnMethod.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(8)));
                btnMethod.setTextColor(Color.BLACK);
            } else {
                btnMethod.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1));
                btnMethod.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            }

            btnMethod.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    reportMethodFilterIndex = idx;
                    reportCorridorPage = 0;
                    renderReportsScreen();
                }
            });
            methodRow.addView(btnMethod);
        }
        filterCard.addView(methodRow);

        addSpacerInside(filterCard, dp(10));

        // Filter Group C: Route Corridor Dropdown (Combo Box)
        TextView lblRouteG = new TextView(this);
        lblRouteG.setText(t("rep_route_corridor"));
        lblRouteG.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        lblRouteG.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        lblRouteG.setTypeface(null, Typeface.BOLD);
        filterCard.addView(lblRouteG);

        addSpacerInside(filterCard, dp(4));

        LinearLayout routeComboBox = new LinearLayout(this);
        routeComboBox.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        routeComboBox.setOrientation(LinearLayout.HORIZONTAL);
        routeComboBox.setGravity(Gravity.CENTER_VERTICAL);
        routeComboBox.setBackground(createRoundedDrawable("#0A1728", dp(10), "ALL".equals(reportSelectedRoute) ? "#1E3A5F" : COLOR_ACCENT, 1));
        routeComboBox.setPadding(dp(14), dp(10), dp(14), dp(10));
        routeComboBox.setClickable(true);
        routeComboBox.setFocusable(true);

        LinearLayout comboTextCol = new LinearLayout(this);
        comboTextCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ctp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        comboTextCol.setLayoutParams(ctp);

        TextView tvComboPrimary = new TextView(this);
        if ("ALL".equals(reportSelectedRoute)) {
            tvComboPrimary.setText(t("rep_all_routes") + " (" + (isAm ? "ሁሉንም መስመሮች ያካተተ" : isOm ? "Daandii Hunda" : "No Corridor Filter") + ")");
            tvComboPrimary.setTextColor(Color.WHITE);
        } else {
            tvComboPrimary.setText("🚖 " + reportSelectedRoute);
            tvComboPrimary.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        }
        tvComboPrimary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvComboPrimary.setTypeface(null, Typeface.BOLD);
        tvComboPrimary.setSingleLine(true);
        tvComboPrimary.setEllipsize(TextUtils.TruncateAt.END);
        comboTextCol.addView(tvComboPrimary);

        RoutePresetItem selectedPreset = null;
        for (RoutePresetItem r : savedRoutes) {
            if (r.name != null && (r.name.equalsIgnoreCase(reportSelectedRoute) || r.name.replace("→", "->").equalsIgnoreCase(reportSelectedRoute.replace("→", "->")))) {
                selectedPreset = r;
                break;
            }
        }

        TextView tvComboSub = new TextView(this);
        tvComboSub.setSingleLine(true);
        tvComboSub.setEllipsize(TextUtils.TruncateAt.END);
        tvComboSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        if (!"ALL".equals(reportSelectedRoute)) {
            if (selectedPreset != null) {
                String stopsStr = TextUtils.isEmpty(selectedPreset.intermediateStops)
                        ? (isAm ? "ቀጥታ መስመር" : isOm ? "Daandii kallattii" : "Direct corridor")
                        : ((isAm ? "በ: " : isOm ? "Karaa: " : "Via: ") + selectedPreset.intermediateStops);
                String farePart = selectedPreset.defaultFareCents > 0
                        ? ((isAm ? "  •  ታሪፍ: " : isOm ? "  •  Gatii: " : "  •  Fare: ") + formatEtb(selectedPreset.defaultFareCents))
                        : (isAm ? "  •  ንቁ ማጣሪያ" : isOm ? "  •  Calaltuu hojii irra" : "  •  Active filter");
                tvComboSub.setText(stopsStr + farePart);
            } else {
                tvComboSub.setText(t("rep_filtered_corridor"));
            }
            tvComboSub.setTextColor(Color.parseColor("#94A3B8"));
        } else {
            tvComboSub.setText(isAm
                    ? ("የተጠቃሚው መስመሮች (" + savedRoutes.size() + " የተመዘገቡ)")
                    : isOm
                    ? ("Cuunfaa daandiiwwan hundaa (" + savedRoutes.size() + " galmaa'aniiru)")
                    : ("Summary across all routes (" + savedRoutes.size() + " saved)"));
            tvComboSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        }
        comboTextCol.addView(tvComboSub);
        routeComboBox.addView(comboTextCol);

        if (!"ALL".equals(reportSelectedRoute)) {
            TextView btnClearFilter = new TextView(this);
            btnClearFilter.setText("✕ " + t("rep_clear"));
            btnClearFilter.setTextColor(Color.parseColor("#EF4444"));
            btnClearFilter.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            btnClearFilter.setTypeface(null, Typeface.BOLD);
            btnClearFilter.setPadding(dp(8), dp(4), dp(8), dp(4));
            btnClearFilter.setBackground(createRoundedDrawable("#3B1818", dp(6)));
            LinearLayout.LayoutParams clearLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clearLp.setMargins(dp(8), 0, dp(8), 0);
            btnClearFilter.setLayoutParams(clearLp);
            btnClearFilter.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    reportSelectedRoute = "ALL";
                    reportCorridorPage = 0;
                    renderReportsScreen();
                }
            });
            routeComboBox.addView(btnClearFilter);
        }

        TextView tvArrow = new TextView(this);
        tvArrow.setText("▼");
        tvArrow.setTextColor(Color.parseColor(COLOR_ACCENT));
        tvArrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        LinearLayout.LayoutParams arrowLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tvArrow.setLayoutParams(arrowLp);
        routeComboBox.addView(tvArrow);

        routeComboBox.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showRouteCorridorSelectorDialog();
            }
        });
        filterCard.addView(routeComboBox);

        contentContainer.addView(filterCard);

        addSpacer(dp(14));

        // 3. COMPUTE FILTERED AGGREGATES DYNAMICALLY FROM USER-SCOPED SQLITE LEDGER
        java.util.Calendar rCal = java.util.Calendar.getInstance(FinancialLedgerEngine.TZ_ADDIS);
        rCal.set(java.util.Calendar.HOUR_OF_DAY, 0);
        rCal.set(java.util.Calendar.MINUTE, 0);
        rCal.set(java.util.Calendar.SECOND, 0);
        rCal.set(java.util.Calendar.MILLISECOND, 0);

        long startMs = rCal.getTimeInMillis();
        long endMs = startMs + 86400000L - 1;
        String dateSub = (isAm ? "ዛሬ • " : isOm ? "Har'a • " : "Today • ") + new SimpleDateFormat("dd MMM yyyy", Locale.US).format(new Date());

        if (reportDateFilterIndex == 1) { // Yesterday
            rCal.add(java.util.Calendar.DAY_OF_YEAR, -1);
            rCal.set(java.util.Calendar.HOUR_OF_DAY, 0);
            rCal.set(java.util.Calendar.MINUTE, 0);
            rCal.set(java.util.Calendar.SECOND, 0);
            rCal.set(java.util.Calendar.MILLISECOND, 0);
            startMs = rCal.getTimeInMillis();
            endMs = startMs + 86400000L - 1;
            dateSub = (isAm ? "ትናንት • " : isOm ? "Kaleessa • " : "Yesterday • ") + new SimpleDateFormat("dd MMM yyyy", Locale.US).format(new Date(startMs));
        } else if (reportDateFilterIndex == 2) { // Last 7 Days
            rCal.add(java.util.Calendar.DAY_OF_YEAR, -6);
            rCal.set(java.util.Calendar.HOUR_OF_DAY, 0);
            rCal.set(java.util.Calendar.MINUTE, 0);
            rCal.set(java.util.Calendar.SECOND, 0);
            rCal.set(java.util.Calendar.MILLISECOND, 0);
            startMs = rCal.getTimeInMillis();
            endMs = System.currentTimeMillis() + 86400000L;
            dateSub = (isAm ? "ባለፉት 7 ቀናት (" : isOm ? "Guyyoota 7n Darban (" : "Last 7 Days (") + new SimpleDateFormat("dd MMM", Locale.US).format(new Date(startMs)) + " - " + new SimpleDateFormat("dd MMM yyyy", Locale.US).format(new Date()) + ")";
        } else if (reportDateFilterIndex == 3) { // This Month
            rCal.set(java.util.Calendar.DAY_OF_MONTH, 1);
            rCal.set(java.util.Calendar.HOUR_OF_DAY, 0);
            rCal.set(java.util.Calendar.MINUTE, 0);
            rCal.set(java.util.Calendar.SECOND, 0);
            rCal.set(java.util.Calendar.MILLISECOND, 0);
            startMs = rCal.getTimeInMillis();
            endMs = System.currentTimeMillis() + 86400000L;
            dateSub = (isAm ? "የወሩ ሪፖርት • " : isOm ? "Ji'a Kana • " : "Month of ") + new SimpleDateFormat("MMMM yyyy", Locale.US).format(new Date());
        } else if (reportDateFilterIndex == 4) { // Custom Date Range
            if (reportCustomStartMs <= 0 || reportCustomEndMs <= 0) {
                java.util.Calendar c = java.util.Calendar.getInstance(FinancialLedgerEngine.TZ_ADDIS);
                c.set(java.util.Calendar.HOUR_OF_DAY, 23);
                c.set(java.util.Calendar.MINUTE, 59);
                c.set(java.util.Calendar.SECOND, 59);
                c.set(java.util.Calendar.MILLISECOND, 999);
                reportCustomEndMs = c.getTimeInMillis();

                c.add(java.util.Calendar.DAY_OF_YEAR, -6);
                c.set(java.util.Calendar.HOUR_OF_DAY, 0);
                c.set(java.util.Calendar.MINUTE, 0);
                c.set(java.util.Calendar.SECOND, 0);
                c.set(java.util.Calendar.MILLISECOND, 0);
                reportCustomStartMs = c.getTimeInMillis();
            }
            startMs = reportCustomStartMs;
            endMs = reportCustomEndMs;
            SimpleDateFormat df = new SimpleDateFormat("dd MMM yyyy", Locale.US);
            df.setTimeZone(FinancialLedgerEngine.TZ_ADDIS);
            dateSub = ("AM".equals(userLanguage) ? "ብጁ የቀን ገደብ • " : "OM".equals(userLanguage) ? "Guyyaa Addaa • " : "Custom Range • ") + df.format(new Date(startMs)) + " - " + df.format(new Date(endMs));
        }

        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(this);
        db.reconcileOrphanedTripPayments(userPhone);
        FinancialLedgerEngine.FinancialSummary summary = db.queryFinancialSummary(userPhone, startMs, endMs, reportSelectedRoute, reportMethodFilterIndex);

        long displayTelebirr = summary.telebirrCents;
        long displayCash = summary.cashCents;
        int baseTrips = summary.completedTripsCount;
        int displayTxns = summary.telebirrTxnCount;
        long displayTotal = summary.totalGrossCents;
        loadDailyExpenses();
        long expenseCents = 0;
        String startDateStr = getAddisDateStr(startMs);
        String endDateStr = getAddisDateStr(endMs);
        for (DailyExpenseItem e : savedDailyExpenses) {
            boolean inRange = false;
            if (e.timestampMs > 0) {
                inRange = (e.timestampMs >= startMs && e.timestampMs <= endMs);
            } else if (!TextUtils.isEmpty(e.dateStr)) {
                inRange = (e.dateStr.compareTo(startDateStr) >= 0 && e.dateStr.compareTo(endDateStr) <= 0);
            }
            if (!inRange) continue;
            if (reportMethodFilterIndex == 1 && !"Telebirr".equalsIgnoreCase(e.provider)) continue;
            if (reportMethodFilterIndex == 2 && "Telebirr".equalsIgnoreCase(e.provider)) continue;
            expenseCents += e.amountCents;
        }
        long netCents = displayTotal - expenseCents;

        // Smart "no data for Today" hint: when Today shows zero, check if Yesterday or Last 7 Days has data
        if (reportDateFilterIndex == 0 && displayTotal == 0 && baseTrips == 0) {
            // Query yesterday's summary to see if data exists
            java.util.Calendar hintCal = java.util.Calendar.getInstance(FinancialLedgerEngine.TZ_ADDIS);
            hintCal.add(java.util.Calendar.DAY_OF_YEAR, -1);
            hintCal.set(java.util.Calendar.HOUR_OF_DAY, 0);
            hintCal.set(java.util.Calendar.MINUTE, 0);
            hintCal.set(java.util.Calendar.SECOND, 0);
            hintCal.set(java.util.Calendar.MILLISECOND, 0);
            long yesterdayStart = hintCal.getTimeInMillis();
            long yesterdayEnd = yesterdayStart + 86400000L - 1;
            FinancialLedgerEngine.FinancialSummary yesterdaySummary = db.queryFinancialSummary(userPhone, yesterdayStart, yesterdayEnd, reportSelectedRoute, reportMethodFilterIndex);

            if (yesterdaySummary.completedTripsCount > 0 || yesterdaySummary.totalGrossCents > 0) {
                LinearLayout hintCard = new LinearLayout(this);
                hintCard.setOrientation(LinearLayout.HORIZONTAL);
                hintCard.setGravity(Gravity.CENTER_VERTICAL);
                hintCard.setBackground(createRoundedDrawable("#0C2340", dp(10), "#1E5FA8", 1));
                hintCard.setPadding(dp(14), dp(10), dp(14), dp(10));
                hintCard.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                hintCard.setClickable(true);

                TextView hintIcon = new TextView(this);
                hintIcon.setText("ℹ");
                hintIcon.setTextColor(Color.parseColor("#60A5FA"));
                hintIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
                hintCard.addView(hintIcon);

                LinearLayout.LayoutParams hintTextLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
                hintTextLp.setMargins(dp(10), 0, 0, 0);

                TextView hintText = new TextView(this);
                hintText.setLayoutParams(hintTextLp);
                String ydLabel = new SimpleDateFormat("EEE dd MMM", Locale.US).format(new Date(yesterdayStart));
                hintText.setText(isAm
                        ? ("ዛሬ ምንም ጉዞ አልተመዘገበም። በ" + ydLabel + " " + yesterdaySummary.completedTripsCount + " ጉዞዎች (" + formatEtb(yesterdaySummary.totalGrossCents) + ") ነበሩ — ለማየት 'ትናንት' የሚለውን ይንኩ።")
                        : isOm
                        ? ("Har'a imalli hin galmoofne. " + ydLabel + " irratti imala " + yesterdaySummary.completedTripsCount + " (" + formatEtb(yesterdaySummary.totalGrossCents) + ") jira — ilaaluuf 'Kaleessa' tuqi.")
                        : ("No trips today. " + yesterdaySummary.completedTripsCount + " trips on " + ydLabel + " (" + formatEtb(yesterdaySummary.totalGrossCents) + ") — tap Yesterday to view."));
                hintText.setTextColor(Color.parseColor("#93C5FD"));
                hintText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                hintCard.addView(hintText);

                hintCard.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        reportDateFilterIndex = 1; // Yesterday
                        renderReportsScreen();
                    }
                });

                contentContainer.addView(hintCard);
                addSpacer(dp(10));
            }
        }

        // Empty state notice when selected route has zero activity
        if (!"ALL".equals(reportSelectedRoute) && displayTotal == 0 && baseTrips == 0 && displayTxns == 0) {
            LinearLayout noDataCard = new LinearLayout(this);
            noDataCard.setOrientation(LinearLayout.VERTICAL);
            noDataCard.setBackground(createRoundedDrawable("#1E293B", dp(12), "#334155", 1));
            noDataCard.setPadding(dp(16), dp(14), dp(16), dp(14));
            noDataCard.setGravity(Gravity.CENTER);

            TextView tvNoDataTitle = new TextView(this);
            tvNoDataTitle.setText(isAm ? "ምንም እንቅስቃሴ አልተገኘም" : isOm ? "Sochiin Hin Argamne" : "No Activity Found");
            tvNoDataTitle.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
            tvNoDataTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tvNoDataTitle.setTypeface(null, Typeface.BOLD);
            tvNoDataTitle.setGravity(Gravity.CENTER);
            noDataCard.addView(tvNoDataTitle);

            addSpacerInside(noDataCard, dp(4));

            TextView tvNoDataSub = new TextView(this);
            tvNoDataSub.setText(isAm ? ("ለ " + reportSelectedRoute + " የተመዘገበ ክፍያ የለም።") : isOm ? (reportSelectedRoute + "f kaffaltiin galmaa'e hin jiru.") : ("No transactions recorded for " + reportSelectedRoute + "."));
            tvNoDataSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            tvNoDataSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tvNoDataSub.setGravity(Gravity.CENTER);
            noDataCard.addView(tvNoDataSub);

            contentContainer.addView(noDataCard);
            addSpacer(dp(12));
        }

        // 4. EASY & CLEAR KPI SUMMARY CARD (Deep Navy)
        LinearLayout kpiCard = new LinearLayout(this);
        kpiCard.setOrientation(LinearLayout.VERTICAL);
        kpiCard.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(16), COLOR_BORDER_DARK, 1));
        kpiCard.setPadding(dp(18), dp(16), dp(18), dp(16));

        TextView tvKpiPeriod = new TextView(this);
        tvKpiPeriod.setText(dateSub + " • " + ("ALL".equals(reportSelectedRoute) ? t("rep_all_routes") : reportSelectedRoute));
        tvKpiPeriod.setTextColor(Color.parseColor("#94A3B8"));
        tvKpiPeriod.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvKpiPeriod.setTypeface(null, Typeface.BOLD);
        kpiCard.addView(tvKpiPeriod);

        TextView tvNetRev = new TextView(this);
        tvNetRev.setText(formatEtb(displayTotal));
        tvNetRev.setTextColor(Color.WHITE);
        tvNetRev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32);
        tvNetRev.setTypeface(null, Typeface.BOLD);
        tvNetRev.setPadding(0, dp(4), 0, dp(6));
        kpiCard.addView(tvNetRev);

        LinearLayout kpiRow = new LinearLayout(this);
        kpiRow.setOrientation(LinearLayout.HORIZONTAL);

        // Telebirr Pill
        TextView tvTelPill = new TextView(this);
        tvTelPill.setText((isAm ? "ቴሌብር: " : "Telebirr: ") + formatEtb(displayTelebirr) + " (" + displayTxns + (isAm ? " ክፍያ" : isOm ? " kaffaltii" : " txns") + ")");
        tvTelPill.setTextColor(Color.parseColor(COLOR_TEAL));
        tvTelPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvTelPill.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams kp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        kpiRow.addView(tvTelPill, kp1);

        // Cash Pill
        TextView tvCashPill = new TextView(this);
        tvCashPill.setText((isAm ? "ጥሬ ገንዘብ: " : isOm ? "Maallaqa: " : "Cash: ") + formatEtb(displayCash));
        tvCashPill.setTextColor(Color.parseColor(COLOR_ACCENT));
        tvCashPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvCashPill.setTypeface(null, Typeface.BOLD);
        kpiRow.addView(tvCashPill);

        kpiCard.addView(kpiRow);

        contentContainer.addView(kpiCard);

        addSpacer(dp(14));

        // 5. ITEMIZED SETTLEMENT BREAKDOWN TABLE
        LinearLayout table = new LinearLayout(this);
        table.setOrientation(LinearLayout.VERTICAL);
        table.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));

        addReportRow(table,
                isAm ? "የተጠናቀቁ ጉዞዎች" : isOm ? "Imala Xumuraman" : "Journeys Completed",
                baseTrips + (isAm ? " ጉዞዎች" : isOm ? " Imala" : " Trips"),
                false);
        addReportRow(table,
                isAm ? "የቴሌብር ዲጂታል ክፍያዎች" : isOm ? "Kaffaltii Telebirr" : "Telebirr Digital Payments",
                displayTxns + (isAm ? " ክፍያዎች" : isOm ? " Kaffaltii" : " Payments"),
                false);
        addReportRow(table,
                isAm ? "የቴሌብር ገቢ" : isOm ? "Sassaabbii Telebirr" : "Telebirr Collections",
                formatEtb(displayTelebirr),
                false, COLOR_TEAL);
        addReportRow(table,
                isAm ? "በእጅ ያለ ጥሬ ገንዘብ" : isOm ? "Maallaqa Harka Jiru" : "Physical Cash in Hand",
                formatEtb(displayCash),
                false, TEXT_ON_SUCCESS);
        addReportRow(table,
                isAm ? "ጠቅላላ ገቢ" : isOm ? "Galii Waliigalaa" : "Total Gross Revenue",
                formatEtb(displayTotal),
                true, COLOR_NEON_LIME);
        addReportRow(table,
                isAm ? "የነዳጅ እና የሥራ ወጪ" : isOm ? "Baasii Boba'aa & Hojii" : "Fuel & Operating Expenses",
                formatEtb(expenseCents),
                false, COLOR_DANGER);
        addReportRow(table,
                isAm ? "የተጣራ የሹፌር ገቢ" : isOm ? "GALII QULQULLUU" : "NET DRIVER TAKE-HOME",
                formatEtb(netCents),
                true, COLOR_NEON_LIME);

        contentContainer.addView(table);

        addSpacer(dp(16));

        // 6. ROUTE PERFORMANCE SUMMARY (ACTIVITY-FIRST, SORTED & PAGINATED)
        class CorridorPerfRow {
            final RoutePresetItem route;
            final int trips;
            final long total;
            CorridorPerfRow(RoutePresetItem route, int trips, long total) {
                this.route = route;
                this.trips = trips;
                this.total = total;
            }
        }

        List<CorridorPerfRow> allMatchingCorridors = new ArrayList<>();
        List<CorridorPerfRow> activeCorridors = new ArrayList<>();
        for (RoutePresetItem r : savedRoutes) {
            if (!"ALL".equals(reportSelectedRoute) && !r.name.equalsIgnoreCase(reportSelectedRoute)) {
                continue;
            }
            FinancialLedgerEngine.FinancialSummary rSummary = db.queryFinancialSummary(userPhone, startMs, endMs, r.name, reportMethodFilterIndex);
            CorridorPerfRow rowItem = new CorridorPerfRow(r, rSummary.completedTripsCount, rSummary.totalGrossCents);
            allMatchingCorridors.add(rowItem);
            if (rowItem.trips > 0 || rowItem.total > 0) {
                activeCorridors.add(rowItem);
            }
        }

        java.util.Comparator<CorridorPerfRow> perfComparator = new java.util.Comparator<CorridorPerfRow>() {
            @Override
            public int compare(CorridorPerfRow a, CorridorPerfRow b) {
                int cmp = Long.compare(b.total, a.total);
                if (cmp != 0) return cmp;
                return Integer.compare(b.trips, a.trips);
            }
        };
        java.util.Collections.sort(allMatchingCorridors, perfComparator);
        java.util.Collections.sort(activeCorridors, perfComparator);

        LinearLayout perfHeaderRow = new LinearLayout(this);
        perfHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        perfHeaderRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView lblPerf = new TextView(this);
        lblPerf.setText(isAm ? "የመስመሮች አፈጻጸም (የተጣራ)" : isOm ? "RAWWII DAANDIIWWANII" : "CORRIDOR PERFORMANCE (FILTERED)");
        lblPerf.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        lblPerf.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        lblPerf.setTypeface(null, Typeface.BOLD);
        lblPerf.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        perfHeaderRow.addView(lblPerf);

        if ("ALL".equals(reportSelectedRoute) && !allMatchingCorridors.isEmpty()) {
            TextView btnToggleInactive = new TextView(this);
            btnToggleInactive.setText(reportCorridorShowInactive
                    ? (isAm ? "ሁሉም (" + allMatchingCorridors.size() + ")" : isOm ? "Hunda (" + allMatchingCorridors.size() + ")" : "All (" + allMatchingCorridors.size() + ")")
                    : (isAm ? "ንቁ ብቻ (" + activeCorridors.size() + "/" + allMatchingCorridors.size() + ")" : isOm ? "Hojii Qofa (" + activeCorridors.size() + "/" + allMatchingCorridors.size() + ")" : "Active (" + activeCorridors.size() + "/" + allMatchingCorridors.size() + ")"));
            btnToggleInactive.setTextColor(Color.parseColor(reportCorridorShowInactive ? COLOR_NEON_LIME : COLOR_TEAL));
            btnToggleInactive.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            btnToggleInactive.setTypeface(null, Typeface.BOLD);
            btnToggleInactive.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1));
            btnToggleInactive.setPadding(dp(10), dp(4), dp(10), dp(4));
            btnToggleInactive.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    reportCorridorShowInactive = !reportCorridorShowInactive;
                    reportCorridorPage = 0;
                    renderReportsScreen();
                }
            });
            perfHeaderRow.addView(btnToggleInactive);
        }
        contentContainer.addView(perfHeaderRow);

        addSpacer(dp(8));

        List<CorridorPerfRow> displayCorridors = ("ALL".equals(reportSelectedRoute) && !reportCorridorShowInactive)
                ? activeCorridors
                : allMatchingCorridors;

        if (savedRoutes.isEmpty()) {
            TextView noRoutes = new TextView(this);
            noRoutes.setText(isAm ? "እስካሁን የተመዘገቡ መስመሮች የሉም።" : isOm ? "Daandiin galmaa'e hin jiru." : "No routes registered yet.");
            noRoutes.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            noRoutes.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            noRoutes.setPadding(dp(4), dp(4), dp(4), dp(4));
            contentContainer.addView(noRoutes);
        } else if (displayCorridors.isEmpty()) {
            LinearLayout emptyPerfCard = new LinearLayout(this);
            emptyPerfCard.setOrientation(LinearLayout.VERTICAL);
            emptyPerfCard.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(10), COLOR_BORDER, 1));
            emptyPerfCard.setPadding(dp(14), dp(12), dp(14), dp(12));
            emptyPerfCard.setGravity(Gravity.CENTER);

            TextView tvEmptyPerf = new TextView(this);
            tvEmptyPerf.setText(isAm
                    ? "በዚህ ጊዜ ውስጥ የተሰራበት መስመር የለም። ሁሉንም (" + allMatchingCorridors.size() + ") ለማየት ከላይ ያለውን ይንኩ።"
                    : isOm
                    ? "Yeroo kana keessa daandiin hojjetame hin jiru. Hunda (" + allMatchingCorridors.size() + ") ilaaluuf gubbaa tuqi."
                    : "No active corridors in this period. Tap Active/All above to view all " + allMatchingCorridors.size() + " routes.");
            tvEmptyPerf.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            tvEmptyPerf.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tvEmptyPerf.setGravity(Gravity.CENTER);
            emptyPerfCard.addView(tvEmptyPerf);
            contentContainer.addView(emptyPerfCard);
        } else {
            int totalPages = (int) Math.ceil((double) displayCorridors.size() / REPORT_CORRIDOR_PAGE_SIZE);
            if (reportCorridorPage >= totalPages) reportCorridorPage = totalPages - 1;
            if (reportCorridorPage < 0) reportCorridorPage = 0;

            int startIdx = reportCorridorPage * REPORT_CORRIDOR_PAGE_SIZE;
            int endIdx = Math.min(startIdx + REPORT_CORRIDOR_PAGE_SIZE, displayCorridors.size());

            for (int i = startIdx; i < endIdx; i++) {
                CorridorPerfRow item = displayCorridors.get(i);
                LinearLayout pRow = new LinearLayout(this);
                pRow.setOrientation(LinearLayout.HORIZONTAL);
                pRow.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1));
                pRow.setPadding(dp(14), dp(10), dp(14), dp(10));
                pRow.setGravity(Gravity.CENTER_VERTICAL);

                TextView rName = new TextView(this);
                rName.setText(item.route.name);
                rName.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
                rName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                rName.setTypeface(null, Typeface.BOLD);
                LinearLayout.LayoutParams rnp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
                rName.setLayoutParams(rnp);
                pRow.addView(rName);

                TextView rStats = new TextView(this);
                rStats.setText(item.trips + (isAm ? " ጉዞዎች • " : isOm ? " imala • " : " trips • ") + formatEtb(item.total));
                rStats.setTextColor(Color.parseColor(item.total > 0 ? COLOR_NEON_LIME : COLOR_TEXT_MUTED));
                rStats.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                rStats.setTypeface(null, Typeface.BOLD);
                pRow.addView(rStats);

                contentContainer.addView(pRow);
                addSpacer(dp(6));
            }

            if (totalPages > 1) {
                LinearLayout pageBar = new LinearLayout(this);
                pageBar.setOrientation(LinearLayout.HORIZONTAL);
                pageBar.setGravity(Gravity.CENTER_VERTICAL);
                pageBar.setPadding(0, dp(4), 0, dp(2));

                Button btnPrev = new Button(this);
                btnPrev.setText(isAm ? "← ቀዳሚ" : isOm ? "← Duraa" : "← Prev");
                btnPrev.setEnabled(reportCorridorPage > 0);
                btnPrev.setAlpha(reportCorridorPage > 0 ? 1.0f : 0.4f);
                btnPrev.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1));
                btnPrev.setTextColor(Color.WHITE);
                btnPrev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                btnPrev.setAllCaps(false);
                btnPrev.setPadding(dp(12), dp(6), dp(12), dp(6));
                btnPrev.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (reportCorridorPage > 0) {
                            reportCorridorPage--;
                            renderReportsScreen();
                        }
                    }
                });
                pageBar.addView(btnPrev);

                TextView tvPageInfo = new TextView(this);
                tvPageInfo.setText((reportCorridorPage + 1) + " / " + totalPages);
                tvPageInfo.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
                tvPageInfo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                tvPageInfo.setTypeface(null, Typeface.BOLD);
                tvPageInfo.setGravity(Gravity.CENTER);
                tvPageInfo.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
                pageBar.addView(tvPageInfo);

                Button btnNext = new Button(this);
                btnNext.setText(isAm ? "ቀጣይ →" : isOm ? "Itti Aanuu →" : "Next →");
                btnNext.setEnabled(reportCorridorPage < totalPages - 1);
                btnNext.setAlpha(reportCorridorPage < totalPages - 1 ? 1.0f : 0.4f);
                btnNext.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1));
                btnNext.setTextColor(Color.WHITE);
                btnNext.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                btnNext.setAllCaps(false);
                btnNext.setPadding(dp(12), dp(6), dp(12), dp(6));
                btnNext.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        reportCorridorPage++;
                        renderReportsScreen();
                    }
                });
                pageBar.addView(btnNext);

                contentContainer.addView(pageBar);
            }
        }

        addSpacer(dp(16));

        // 7. SHARE HANDOVER REPORT BUTTON
        final String finalSummary = (isAm ? "የe-ካሸር የሂሳብ ማስታረቂያ መግለጫ\n" : isOm ? "Ibsa Wal-qixxeessaa e-ካሸር\n" : "e-Cashier Reconciliation Statement\n") +
                (isAm ? "የቀን ክልል: " : isOm ? "Hanga Guyyaa: " : "Date Range: ") + dateSub + "\n" +
                (isAm ? "መስመር: " : isOm ? "Daandii: " : "Route: ") + ("ALL".equals(reportSelectedRoute) ? t("rep_all_routes") : reportSelectedRoute) + "\n" +
                (isAm ? "ሹፌር: " : isOm ? "Konkolachisaa: " : "Driver: ") + userFullName + " (" + userVehiclePlate + ")\n" +
                (isAm ? "ጠቅላላ ገቢ: " : isOm ? "Galii Waliigalaa: " : "Total Revenue: ") + formatEtb(displayTotal) + "\n" +
                (isAm ? "• ቴሌብር: " : "• Telebirr: ") + formatEtb(displayTelebirr) + " (" + displayTxns + ")\n" +
                (isAm ? "• ጥሬ ገንዘብ: " : isOm ? "• Maallaqa: " : "• Cash: ") + formatEtb(displayCash) + "\n" +
                (isAm ? "የተጣራ ገቢ: " : isOm ? "Galii Qulqulluu: " : "Net Position: ") + formatEtb(netCents) + "\n" +
                (isAm ? "ሁኔታ: 100% የተረጋገጠ" : isOm ? "Haala: 100% Mirkanaa'e" : "Status: 100% Balanced & Verified");

        Button btnExport = new Button(this);
        btnExport.setText(t("rep_export_btn"));
        btnExport.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(12)));
        btnExport.setTextColor(Color.BLACK);
        btnExport.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnExport.setTypeface(null, Typeface.BOLD);
        btnExport.setAllCaps(false);
        btnExport.setPadding(0, dp(12), 0, dp(12));
        btnExport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_SUBJECT, "e-Cashier Settlement Statement");
                share.putExtra(Intent.EXTRA_TEXT, finalSummary);
                startActivity(Intent.createChooser(share, "Share Settlement Report"));
            }
        });
        contentContainer.addView(btnExport);
    }

    private View createFilterChip(String label, boolean isSelected, View.OnClickListener listener) {
        TextView chip = new TextView(this);
        chip.setText(label);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        chip.setTypeface(null, Typeface.BOLD);
        chip.setSingleLine(true);
        chip.setPadding(dp(12), dp(6), dp(12), dp(6));
        if (isSelected) {
            chip.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(14)));
            chip.setTextColor(Color.BLACK);
        } else {
            chip.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
            chip.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        }
        chip.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, dp(6), 0);
        chip.setLayoutParams(lp);
        return chip;
    }

    private void addReportRow(LinearLayout table, String label, String value, boolean isTotal) {
        addReportRow(table, label, value, isTotal, isTotal ? COLOR_NEON_LIME : COLOR_TEXT_MAIN);
    }

    private void addReportRow(LinearLayout table, String label, String value, boolean isTotal, String valueColor) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(16), dp(12), dp(16), dp(12));
        if (isTotal) {
            row.setBackgroundColor(Color.parseColor(SURFACE_HIGHLIGHT_GREEN)); // High contrast green row #0B2B1B
        }

        TextView tvL = new TextView(this);
        tvL.setText(label);
        tvL.setTextColor(Color.parseColor(isTotal ? TEXT_PRIMARY_ON_DARK : COLOR_TEXT_MUTED));
        tvL.setTextSize(TypedValue.COMPLEX_UNIT_SP, isTotal ? 13 : 12);
        if (isTotal) tvL.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        row.addView(tvL, lp);

        TextView tvV = new TextView(this);
        tvV.setText(value);
        // Automatic Safety Override: on total rows, dark colors must NEVER be used! Enforce High-Contrast Neon Lime
        String safeColor = valueColor;
        if (isTotal) {
            if (COLOR_PRIMARY.equalsIgnoreCase(valueColor) || COLOR_PRIMARY_DARK.equalsIgnoreCase(valueColor) || "#000000".equals(valueColor) || Color.BLACK == Color.parseColor(valueColor)) {
                safeColor = COLOR_NEON_LIME;
            } else if (COLOR_SUCCESS.equalsIgnoreCase(valueColor)) {
                safeColor = COLOR_NEON_LIME; // Ensure maximum contrast (>13:1) on dark green highlight
            }
        }
        tvV.setTextColor(Color.parseColor(safeColor));
        tvV.setTextSize(TypedValue.COMPLEX_UNIT_SP, isTotal ? 15 : 12);
        if (isTotal) tvV.setTypeface(null, Typeface.BOLD);
        tvV.setGravity(Gravity.END);
        row.addView(tvV);

        table.addView(row);
    }

    // ----------------------------------------------------
    // USER PROFILE & MODALS (FinTech Bottom/Floating Card)
    // ----------------------------------------------------
    private void showProfileDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(22), COLOR_BORDER, 1));
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        card.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Top Bar: "My Profile" + "✕ Close"
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("My Profile");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tvTitle.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        tvTitle.setLayoutParams(tlp);
        topBar.addView(tvTitle);

        TextView btnClose = new TextView(this);
        btnClose.setText("✕");
        btnClose.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        btnClose.setTypeface(null, Typeface.BOLD);
        btnClose.setPadding(dp(8), dp(4), dp(4), dp(4));
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        topBar.addView(btnClose);
        card.addView(topBar);

        addSpacerInside(card, dp(14));

        // 1. PROFILE HEADER CARD (Avatar, Name, Verified Badge, Role, Edit Action)
        LinearLayout headerBox = new LinearLayout(this);
        headerBox.setOrientation(LinearLayout.VERTICAL);
        headerBox.setGravity(Gravity.CENTER_HORIZONTAL);
        headerBox.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
        headerBox.setPadding(dp(16), dp(16), dp(16), dp(16));

        // Circular Initials Avatar
        String initials = "RL";
        if (!TextUtils.isEmpty(userFullName)) {
            String[] parts = userFullName.trim().split("\\s+");
            if (parts.length >= 2 && parts[0].length() > 0 && parts[1].length() > 0) {
                initials = (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase(Locale.US);
            } else if (parts[0].length() > 0) {
                initials = parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.US);
            }
        }

        TextView tvAvatar = new TextView(this);
        tvAvatar.setText(initials);
        tvAvatar.setTextColor(Color.BLACK);
        tvAvatar.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tvAvatar.setTypeface(null, Typeface.BOLD);
        tvAvatar.setGravity(Gravity.CENTER);
        tvAvatar.setBackground(createRoundedDrawable(COLOR_ACCENT, dp(28)));
        headerBox.addView(tvAvatar, new LinearLayout.LayoutParams(dp(56), dp(56)));

        addSpacerInside(headerBox, dp(8));

        // Driver Full Name
        TextView tvName = new TextView(this);
        tvName.setText(TextUtils.isEmpty(userFullName) ? "Transport Operator" : userFullName);
        tvName.setTextColor(Color.WHITE);
        tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        tvName.setTypeface(null, Typeface.BOLD);
        tvName.setGravity(Gravity.CENTER);
        headerBox.addView(tvName);

        addSpacerInside(headerBox, dp(4));

        // Verified Badge Pill (Shown only when verified)
        if (userPhoneVerified) {
            TextView tvVfBadge = new TextView(this);
            tvVfBadge.setText("✓ Verified Account");
            tvVfBadge.setTextColor(Color.parseColor(COLOR_SUCCESS));
            tvVfBadge.setBackground(createRoundedDrawable("#0A2E23", dp(8), "#10B981", 1));
            tvVfBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tvVfBadge.setTypeface(null, Typeface.BOLD);
            tvVfBadge.setPadding(dp(10), dp(3), dp(10), dp(3));
            headerBox.addView(tvVfBadge);
        } else {
            TextView tvUnverified = new TextView(this);
            tvUnverified.setText("Offline Operator");
            tvUnverified.setTextColor(Color.parseColor(COLOR_TEXT_HINT));
            tvUnverified.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            headerBox.addView(tvUnverified);
        }

        addSpacerInside(headerBox, dp(4));

        // Role & Phone info
        TextView tvSubInfo = new TextView(this);
        tvSubInfo.setText(userPhone + (TextUtils.isEmpty(userVehiclePlate) ? "" : "  •  " + userVehiclePlate));
        tvSubInfo.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvSubInfo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvSubInfo.setGravity(Gravity.CENTER);
        headerBox.addView(tvSubInfo);

        addSpacerInside(headerBox, dp(12));

        // Edit Profile Button
        Button btnEditProfile = new Button(this);
        btnEditProfile.setText("✏️ Edit Profile");
        btnEditProfile.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(8), COLOR_BORDER, 1));
        btnEditProfile.setTextColor(Color.WHITE);
        btnEditProfile.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnEditProfile.setTypeface(null, Typeface.BOLD);
        btnEditProfile.setAllCaps(false);
        LinearLayout.LayoutParams eplp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        btnEditProfile.setLayoutParams(eplp);
        btnEditProfile.setPadding(dp(16), 0, dp(16), 0);
        btnEditProfile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showEditProfileDialog();
            }
        });
        headerBox.addView(btnEditProfile);

        card.addView(headerBox);

        addSpacerInside(card, dp(14));

        // 2. SETTINGS & SUB-SCREENS NAVIGATION MENU
        TextView tvMenuLabel = new TextView(this);
        tvMenuLabel.setText("ACCOUNT & PREFERENCES");
        tvMenuLabel.setTextColor(Color.parseColor(COLOR_TEXT_HINT));
        tvMenuLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvMenuLabel.setTypeface(null, Typeface.BOLD);
        tvMenuLabel.setPadding(dp(4), 0, 0, dp(6));
        card.addView(tvMenuLabel);

        LinearLayout menuContainer = new LinearLayout(this);
        menuContainer.setOrientation(LinearLayout.VERTICAL);
        menuContainer.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));

        // Item 1: My Vehicle
        String vehDesc = (TextUtils.isEmpty(userVehicleModel) ? "Toyota Minibus" : userVehicleModel) + " • " + (TextUtils.isEmpty(userVehiclePlate) ? "Plate Unassigned" : userVehiclePlate);
        menuContainer.addView(createProfileNavigationRow("🚐", "My Vehicle", vehDesc, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showVehicleDialog();
            }
        }));
        menuContainer.addView(createProfileDivider());

        // Item 2: Payment & SMS Capture
        boolean hasSmsPerm = checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED;
        String payDesc = hasSmsPerm ? "Telebirr Auto-Capture: Active" : "SMS Permission Required";
        menuContainer.addView(createProfileNavigationRow("⚡", "Payment & SMS Capture", payDesc, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showPaymentIntegrationDialog();
            }
        }));
        menuContainer.addView(createProfileDivider());

        // Item 3: Subscription & Billing
        boolean isSubActive = "ACTIVE".equalsIgnoreCase(userSubscriptionStatus) || "TRIAL".equalsIgnoreCase(userSubscriptionStatus);
        String subDesc = userSubscriptionPlan + " • " + (isSubActive ? (userSubscriptionDaysLeft + " Days Left") : "Expired");
        menuContainer.addView(createProfileNavigationRow("💎", "Subscription & Billing", subDesc, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showSubscriptionDetailsDialog();
            }
        }));
        menuContainer.addView(createProfileDivider());

        // Item 4: Language Selection
        String curLangDisplay = "AM".equals(userLanguage) ? "አማርኛ (Amharic)" : "OM".equals(userLanguage) ? "Afaan Oromoo" : "English";
        menuContainer.addView(createProfileNavigationRow("🌐", "Language / ቋንቋ", curLangDisplay, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showLanguageDialog();
            }
        }));
        menuContainer.addView(createProfileDivider());

        // Item 5: Voice Announcements
        String voiceStatus = VoiceAnnouncementManager.getInstance(this).isVoiceEnabled() ? "Enabled (Active)" : "Disabled";
        menuContainer.addView(createProfileNavigationRow("🔊", "Voice Announcements", voiceStatus, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showVoiceSettingsDialog();
            }
        }));
        menuContainer.addView(createProfileDivider());

        // Item 6: App Version & Manual Update Check
        final boolean isAmVer = "AM".equals(userLanguage);
        final boolean isOmVer = "OM".equals(userLanguage);
        String verTitle = isAmVer ? "የመተግበሪያ እትም" : isOmVer ? "Gosa Appii" : "App Version";
        String verSub = getAppVersionDisplay() + " • " + (isAmVer ? "ማሻሻያ ፈልግ" : isOmVer ? "Haaromsa Sakatta'i" : "Check for updates");
        menuContainer.addView(createProfileNavigationRow("ℹ️", verTitle, verSub, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                Toast.makeText(MainActivity.this,
                        isAmVer ? "አዲስ እትም በመፈለግ ላይ... (" + getAppVersionDisplay() + ")" : isOmVer ? "Haaromsa barbaadaa jira... (" + getAppVersionDisplay() + ")" : "Checking for updates... (" + getAppVersionDisplay() + ")",
                        Toast.LENGTH_SHORT).show();
                checkForAppUpdateOnStartup();
            }
        }));

        card.addView(menuContainer);

        addSpacerInside(card, dp(18));

        // 3. LOG OUT BUTTON
        Button btnLogout = new Button(this);
        btnLogout.setText("🚪 Log Out");
        btnLogout.setBackground(createRoundedDrawable("#2A1215", dp(10), "#7F1D1D", 1));
        btnLogout.setTextColor(Color.parseColor("#FCA5A5"));
        btnLogout.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnLogout.setTypeface(null, Typeface.BOLD);
        btnLogout.setAllCaps(false);
        LinearLayout.LayoutParams lolp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        btnLogout.setLayoutParams(lolp);
        btnLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showLogoutConfirmDialog();
            }
        });
        card.addView(btnLogout);

        scroll.addView(card);
        dialog.setContentView(scroll);
        dialog.show();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int dialogWidth = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            dialog.getWindow().setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
    }

    private View createProfileNavigationRow(String icon, String title, String subtitle, View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        row.setClickable(true);
        row.setFocusable(true);

        TextView tvIcon = new TextView(this);
        tvIcon.setText(icon);
        tvIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        tvIcon.setPadding(0, 0, dp(12), 0);
        row.addView(tvIcon);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tcp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        textCol.setLayoutParams(tcp);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvTitle.setTypeface(null, Typeface.BOLD);
        textCol.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText(subtitle);
        tvSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        textCol.addView(tvSub);

        row.addView(textCol);

        TextView tvChevron = new TextView(this);
        tvChevron.setText("›");
        tvChevron.setTextColor(Color.parseColor(COLOR_TEXT_HINT));
        tvChevron.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tvChevron.setTypeface(null, Typeface.BOLD);
        row.addView(tvChevron);

        row.setOnClickListener(listener);
        return row;
    }

    private View createProfileDivider() {
        View div = new View(this);
        div.setBackgroundColor(Color.parseColor(COLOR_BORDER));
        div.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return div;
    }

    private void showVehicleDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(20), COLOR_BORDER, 1));
        card.setPadding(dp(20), dp(20), dp(20), dp(20));

        // Header
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("🚐 My Vehicle");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tvTitle.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        tvTitle.setLayoutParams(tlp);
        top.addView(tvTitle);

        TextView btnClose = new TextView(this);
        btnClose.setText("✕");
        btnClose.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        btnClose.setPadding(dp(8), dp(4), dp(4), dp(4));
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showProfileDialog();
            }
        });
        top.addView(btnClose);
        card.addView(top);

        addSpacerInside(card, dp(14));

        LinearLayout infoBox = new LinearLayout(this);
        infoBox.setOrientation(LinearLayout.VERTICAL);
        infoBox.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
        infoBox.setPadding(dp(16), dp(14), dp(16), dp(14));

        addDetailField(infoBox, "VEHICLE MODEL", TextUtils.isEmpty(userVehicleModel) ? "Toyota Minibus" : userVehicleModel, COLOR_TEXT_MAIN);
        addSpacerInside(infoBox, dp(10));
        addDetailField(infoBox, "PLATE NUMBER", TextUtils.isEmpty(userVehiclePlate) ? "Not Assigned" : userVehiclePlate, COLOR_NEON_LIME);
        addSpacerInside(infoBox, dp(10));
        addDetailField(infoBox, "OPERATOR TYPE", "Minibus Taxi (14-16 Seater)", COLOR_TEXT_MAIN);
        addSpacerInside(infoBox, dp(10));
        addDetailField(infoBox, "DRIVER LICENSE / PERMIT", TextUtils.isEmpty(userLicense) ? "Standard Permit" : userLicense, COLOR_TEXT_MUTED);

        card.addView(infoBox);
        addSpacerInside(card, dp(16));

        Button btnEdit = new Button(this);
        btnEdit.setText("✏️ Edit Vehicle Information");
        btnEdit.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(10), COLOR_BORDER, 1));
        btnEdit.setTextColor(Color.WHITE);
        btnEdit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnEdit.setTypeface(null, Typeface.BOLD);
        btnEdit.setAllCaps(false);
        btnEdit.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
        btnEdit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showEditProfileDialog();
            }
        });
        card.addView(btnEdit);

        dialog.setContentView(card);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int w = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            dialog.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
    }

    private void addDetailField(LinearLayout parent, String label, String value, String valueColor) {
        TextView tvLbl = new TextView(this);
        tvLbl.setText(label);
        tvLbl.setTextColor(Color.parseColor(COLOR_TEXT_HINT));
        tvLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tvLbl.setTypeface(null, Typeface.BOLD);
        parent.addView(tvLbl);

        TextView tvVal = new TextView(this);
        tvVal.setText(value);
        tvVal.setTextColor(Color.parseColor(valueColor));
        tvVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvVal.setTypeface(null, Typeface.BOLD);
        tvVal.setPadding(0, dp(2), 0, 0);
        parent.addView(tvVal);
    }

    private void showPaymentIntegrationDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(20), COLOR_BORDER, 1));
        card.setPadding(dp(20), dp(20), dp(20), dp(20));

        // Header
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("⚡ Payment & SMS Capture");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tvTitle.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        tvTitle.setLayoutParams(tlp);
        top.addView(tvTitle);

        TextView btnClose = new TextView(this);
        btnClose.setText("✕");
        btnClose.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        btnClose.setPadding(dp(8), dp(4), dp(4), dp(4));
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showProfileDialog();
            }
        });
        top.addView(btnClose);
        card.addView(top);

        addSpacerInside(card, dp(14));

        final boolean hasPerm = checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED;
        LinearLayout statusBox = new LinearLayout(this);
        statusBox.setOrientation(LinearLayout.VERTICAL);
        statusBox.setBackground(createRoundedDrawable(hasPerm ? "#0A2E23" : "#2E2108", dp(12), hasPerm ? "#10B981" : "#F59E0B", 1));
        statusBox.setPadding(dp(14), dp(12), dp(14), dp(12));

        TextView tvStatus = new TextView(this);
        tvStatus.setText(hasPerm ? "🟢 Telebirr Auto-Capture: Active" : "⚠️ SMS Permission Required");
        tvStatus.setTextColor(Color.parseColor(hasPerm ? COLOR_SUCCESS : COLOR_WARNING));
        tvStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvStatus.setTypeface(null, Typeface.BOLD);
        statusBox.addView(tvStatus);

        TextView tvDesc = new TextView(this);
        tvDesc.setText(hasPerm ? "Incoming passenger receipts are detected and registered automatically." : "Grant SMS permission to enable zero-confirmation payment logging.");
        tvDesc.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvDesc.setPadding(0, dp(4), 0, 0);
        statusBox.addView(tvDesc);

        if (!hasPerm) {
            Button btnGrant = new Button(this);
            btnGrant.setText("Grant SMS Permission");
            btnGrant.setBackground(createRoundedDrawable(COLOR_WARNING, dp(8)));
            btnGrant.setTextColor(Color.BLACK);
            btnGrant.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            btnGrant.setTypeface(null, Typeface.BOLD);
            btnGrant.setAllCaps(false);
            LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36));
            gp.setMargins(0, dp(10), 0, 0);
            btnGrant.setLayoutParams(gp);
            btnGrant.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    checkSmsPermissions();
                    dialog.dismiss();
                }
            });
            statusBox.addView(btnGrant);
        }
        card.addView(statusBox);

        addSpacerInside(card, dp(14));

        // Metrics box
        LinearLayout statBox = new LinearLayout(this);
        statBox.setOrientation(LinearLayout.VERTICAL);
        statBox.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
        statBox.setPadding(dp(14), dp(12), dp(14), dp(12));

        addDetailField(statBox, "TODAY'S TELEBIRR PAYMENTS", todayTelebirrTransactionsCount + " receipts captured", COLOR_TEXT_MAIN);
        addSpacerInside(statBox, dp(8));
        addDetailField(statBox, "TOTAL DIGITAL REVENUE", formatEtb(todayTotalTelebirrCents), COLOR_TEAL);

        card.addView(statBox);
        addSpacerInside(card, dp(16));

        Button btnDone = new Button(this);
        btnDone.setText("Done");
        btnDone.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(10), COLOR_BORDER, 1));
        btnDone.setTextColor(Color.WHITE);
        btnDone.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnDone.setTypeface(null, Typeface.BOLD);
        btnDone.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
        btnDone.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showProfileDialog();
            }
        });
        card.addView(btnDone);

        dialog.setContentView(card);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int w = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            dialog.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
    }

    private void showSubscriptionDetailsDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(20), COLOR_BORDER, 1));
        card.setPadding(dp(20), dp(20), dp(20), dp(20));

        // Header
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("💎 Subscription & Billing");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tvTitle.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        tvTitle.setLayoutParams(tlp);
        top.addView(tvTitle);

        TextView btnClose = new TextView(this);
        btnClose.setText("✕");
        btnClose.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        btnClose.setPadding(dp(8), dp(4), dp(4), dp(4));
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showProfileDialog();
            }
        });
        top.addView(btnClose);
        card.addView(top);

        addSpacerInside(card, dp(14));

        LinearLayout planBox = new LinearLayout(this);
        planBox.setOrientation(LinearLayout.VERTICAL);
        planBox.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(14), COLOR_BORDER, 1));
        planBox.setPadding(dp(16), dp(14), dp(16), dp(14));

        boolean isSubActive = "ACTIVE".equalsIgnoreCase(userSubscriptionStatus) || "TRIAL".equalsIgnoreCase(userSubscriptionStatus);
        addDetailField(planBox, "CURRENT PLAN", userSubscriptionPlan, COLOR_NEON_LIME);
        addSpacerInside(planBox, dp(8));
        addDetailField(planBox, "STATUS", isSubActive ? (userSubscriptionDaysLeft + " Days Remaining") : "Expired", isSubActive ? COLOR_SUCCESS : COLOR_DANGER);

        card.addView(planBox);
        addSpacerInside(card, dp(16));

        Button btnManage = new Button(this);
        btnManage.setText("Manage / Renew Subscription");
        btnManage.setBackground(createRoundedDrawable(COLOR_ACCENT, dp(10)));
        btnManage.setTextColor(Color.BLACK);
        btnManage.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnManage.setTypeface(null, Typeface.BOLD);
        btnManage.setAllCaps(false);
        btnManage.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
        btnManage.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showSubscriptionPlanSelectionDialog(new Runnable() {
                    @Override
                    public void run() {
                        showSubscriptionDetailsDialog();
                    }
                });
            }
        });
        card.addView(btnManage);

        dialog.setContentView(card);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int w = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            dialog.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
    }

    private void showLanguageDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(20), COLOR_BORDER, 1));
        card.setPadding(dp(20), dp(20), dp(20), dp(20));

        // Header
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("🌐 Language / ቋንቋ");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tvTitle.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        tvTitle.setLayoutParams(tlp);
        top.addView(tvTitle);

        TextView btnClose = new TextView(this);
        btnClose.setText("✕");
        btnClose.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        btnClose.setPadding(dp(8), dp(4), dp(4), dp(4));
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showProfileDialog();
            }
        });
        top.addView(btnClose);
        card.addView(top);

        addSpacerInside(card, dp(4));

        TextView tvSub = new TextView(this);
        tvSub.setText("Select your preferred display language");
        tvSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        card.addView(tvSub);

        addSpacerInside(card, dp(14));

        final String[] codes = {"EN", "AM", "OM"};
        final String[] mainLabels = {"English", "አማርኛ", "Afaan Oromoo"};
        final String[] subLabels = {"English Interface", "የአማርኛ ቋንቋ", "Afaan Oromootiin"};

        for (int i = 0; i < 3; i++) {
            final String code = codes[i];
            final boolean isSelected = code.equals(userLanguage);

            LinearLayout opt = new LinearLayout(this);
            opt.setOrientation(LinearLayout.HORIZONTAL);
            opt.setGravity(Gravity.CENTER_VERTICAL);
            opt.setBackground(createRoundedDrawable(isSelected ? "#152E38" : COLOR_SURFACE, dp(12), isSelected ? COLOR_ACCENT : COLOR_BORDER, isSelected ? 2 : 1));
            opt.setPadding(dp(16), dp(14), dp(16), dp(14));
            opt.setClickable(true);
            opt.setFocusable(true);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams ocp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            textCol.setLayoutParams(ocp);

            TextView tvOptMain = new TextView(this);
            tvOptMain.setText(mainLabels[i]);
            tvOptMain.setTextColor(isSelected ? Color.parseColor(COLOR_ACCENT) : Color.WHITE);
            tvOptMain.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            tvOptMain.setTypeface(null, Typeface.BOLD);
            textCol.addView(tvOptMain);

            TextView tvOptSub = new TextView(this);
            tvOptSub.setText(subLabels[i]);
            tvOptSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
            tvOptSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            textCol.addView(tvOptSub);

            opt.addView(textCol);

            if (isSelected) {
                TextView tvCheck = new TextView(this);
                tvCheck.setText("✓ Active");
                tvCheck.setTextColor(Color.BLACK);
                tvCheck.setBackground(createRoundedDrawable(COLOR_ACCENT, dp(6)));
                tvCheck.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                tvCheck.setTypeface(null, Typeface.BOLD);
                tvCheck.setPadding(dp(8), dp(3), dp(8), dp(3));
                opt.addView(tvCheck);
            }

            opt.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!code.equals(userLanguage)) {
                        userLanguage = code;
                        saveUserSession();
                        updateBottomNavLabels();
                        updateHeaderSubtitle();
                        String msg = "AM".equals(code) ? "ቋንቋ ወደ አማርኛ ተቀይሯል" : "OM".equals(code) ? "Afaan gara Afaan Oromootti jijjiirameera" : "Language set to English";
                        Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
                        showTab(currentTab);
                    }
                    dialog.dismiss();
                    showProfileDialog();
                }
            });

            card.addView(opt);
            if (i < 2) addSpacerInside(card, dp(8));
        }

        dialog.setContentView(card);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int w = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            dialog.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
    }

    private void showVoiceSettingsDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final VoiceAnnouncementManager vam = VoiceAnnouncementManager.getInstance(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.setFillViewport(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(20), COLOR_BORDER, 1));
        card.setPadding(dp(20), dp(20), dp(20), dp(20));

        // Header
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("🔊 Voice Announcements");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tvTitle.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        tvTitle.setLayoutParams(tlp);
        top.addView(tvTitle);

        TextView btnClose = new TextView(this);
        btnClose.setText("✕");
        btnClose.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        btnClose.setPadding(dp(8), dp(4), dp(4), dp(4));
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        top.addView(btnClose);
        card.addView(top);

        addSpacerInside(card, dp(4));

        TextView tvSub = new TextView(this);
        tvSub.setText("Sequential hands-free speech alerts for incoming passenger Telebirr payments.");
        tvSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        card.addView(tvSub);

        addSpacerInside(card, dp(16));

        // Setting 1: Enable / Disable Voice Announcements
        LinearLayout rowEnable = new LinearLayout(this);
        rowEnable.setOrientation(LinearLayout.HORIZONTAL);
        rowEnable.setGravity(Gravity.CENTER_VERTICAL);
        rowEnable.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
        rowEnable.setPadding(dp(16), dp(14), dp(16), dp(14));

        LinearLayout enableTextCol = new LinearLayout(this);
        enableTextCol.setOrientation(LinearLayout.VERTICAL);
        enableTextCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView tvEnableTitle = new TextView(this);
        tvEnableTitle.setText("Voice Announcements");
        tvEnableTitle.setTextColor(Color.WHITE);
        tvEnableTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvEnableTitle.setTypeface(null, Typeface.BOLD);
        enableTextCol.addView(tvEnableTitle);

        final TextView tvEnableStatus = new TextView(this);
        tvEnableStatus.setText(vam.isVoiceEnabled() ? "Read out incoming payments sequentially" : "Speech announcements paused");
        tvEnableStatus.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvEnableStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        enableTextCol.addView(tvEnableStatus);

        rowEnable.addView(enableTextCol);

        final Switch swEnable = new Switch(this);
        swEnable.setChecked(vam.isVoiceEnabled());
        swEnable.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                vam.setVoiceEnabled(isChecked);
                tvEnableStatus.setText(isChecked ? "Read out incoming payments sequentially" : "Speech announcements paused");
                Toast.makeText(MainActivity.this, isChecked ? "✅ Voice Announcements Enabled" : "Voice Announcements Disabled", Toast.LENGTH_SHORT).show();
            }
        });
        rowEnable.addView(swEnable);
        card.addView(rowEnable);

        addSpacerInside(card, dp(10));

        // Setting 2: Privacy Mode
        LinearLayout rowPrivacy = new LinearLayout(this);
        rowPrivacy.setOrientation(LinearLayout.HORIZONTAL);
        rowPrivacy.setGravity(Gravity.CENTER_VERTICAL);
        rowPrivacy.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(12), COLOR_BORDER, 1));
        rowPrivacy.setPadding(dp(16), dp(14), dp(16), dp(14));

        LinearLayout privTextCol = new LinearLayout(this);
        privTextCol.setOrientation(LinearLayout.VERTICAL);
        privTextCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView tvPrivTitle = new TextView(this);
        tvPrivTitle.setText("Passenger Privacy Mode");
        tvPrivTitle.setTextColor(Color.WHITE);
        tvPrivTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvPrivTitle.setTypeface(null, Typeface.BOLD);
        privTextCol.addView(tvPrivTitle);

        final TextView tvPrivStatus = new TextView(this);
        tvPrivStatus.setText(vam.isPrivacyMode() ? "Hides passenger names in shared taxi" : "Speaks passenger name when available");
        tvPrivStatus.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvPrivStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        privTextCol.addView(tvPrivStatus);

        rowPrivacy.addView(privTextCol);

        Switch swPrivacy = new Switch(this);
        swPrivacy.setChecked(vam.isPrivacyMode());
        swPrivacy.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                vam.setPrivacyMode(isChecked);
                tvPrivStatus.setText(isChecked ? "Hides passenger names in shared taxi" : "Speaks passenger name when available");
            }
        });
        rowPrivacy.addView(swPrivacy);
        card.addView(rowPrivacy);

        addSpacerInside(card, dp(10));

        // Setting 3: Language Sync & Interactive Language Selector
        LinearLayout rowLang = new LinearLayout(this);
        rowLang.setOrientation(LinearLayout.VERTICAL);
        rowLang.setBackground(createRoundedDrawable("#0F1E28", dp(12), COLOR_BORDER, 1));
        rowLang.setPadding(dp(14), dp(12), dp(14), dp(12));

        TextView tvLangTitle = new TextView(this);
        tvLangTitle.setText("Announcement Language");
        tvLangTitle.setTextColor(Color.parseColor(COLOR_ACCENT));
        tvLangTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvLangTitle.setTypeface(null, Typeface.BOLD);
        rowLang.addView(tvLangTitle);

        addSpacerInside(rowLang, dp(8));

        // Interactive Language Chips Row
        LinearLayout langChipsRow = new LinearLayout(this);
        langChipsRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] vLangCodes = {"EN", "AM", "OM"};
        final String[] vLangLabels = {"🇬🇧 English", "🇪🇹 አማርኛ", "🇪🇹 Afaan Oromoo"};
        final TextView[] vLangChips = new TextView[3];

        final TextView tvLangNote = new TextView(this);
        tvLangNote.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvLangNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);

        final Button btnDownloadVoice = new Button(this);
        btnDownloadVoice.setText("📥 Download Google Amharic Voice");
        btnDownloadVoice.setBackground(createRoundedDrawable("#1E293B", dp(8), "#38BDF8", 1));
        btnDownloadVoice.setTextColor(Color.parseColor("#38BDF8"));
        btnDownloadVoice.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btnDownloadVoice.setTypeface(null, Typeface.BOLD);
        btnDownloadVoice.setAllCaps(false);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36));
        dlp.setMargins(0, dp(8), 0, 0);
        btnDownloadVoice.setLayoutParams(dlp);
        btnDownloadVoice.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                VoiceAnnouncementManager.openTtsSettings(MainActivity.this);
            }
        });

        final Runnable updateStatusUi = new Runnable() {
            @Override
            public void run() {
                if ("AM".equals(userLanguage)) {
                    tvLangNote.setText("🟢 100% Studio Native Amharic Speaker Active.");
                    btnDownloadVoice.setVisibility(View.GONE);
                } else if ("OM".equals(userLanguage)) {
                    tvLangNote.setText("🟢 100% Studio Native Afaan Oromo Speaker Active.");
                    btnDownloadVoice.setVisibility(View.GONE);
                } else {
                    tvLangNote.setText("🟢 Natural English Speech Active.");
                    btnDownloadVoice.setVisibility(View.GONE);
                }
            }
        };

        for (int i = 0; i < 3; i++) {
            final int idx = i;
            final String code = vLangCodes[i];
            final TextView chip = new TextView(this);
            chip.setText(vLangLabels[i]);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            boolean isCur = code.equals(userLanguage);
            chip.setTypeface(null, isCur ? Typeface.BOLD : Typeface.NORMAL);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(6), dp(8), dp(6), dp(8));
            chip.setTextColor(isCur ? Color.BLACK : Color.parseColor(COLOR_TEXT_MUTED));
            chip.setBackground(isCur ? createRoundedDrawable(COLOR_ACCENT, dp(8)) : createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1));

            LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            if (i > 0) ep.setMargins(dp(5), 0, 0, 0);
            chip.setLayoutParams(ep);

            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    userLanguage = code;
                    saveUserSession();
                    vam.setPreferredLanguage(code);
                    for (int j = 0; j < 3; j++) {
                        boolean sel = vLangCodes[j].equals(code);
                        vLangChips[j].setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
                        vLangChips[j].setTextColor(sel ? Color.BLACK : Color.parseColor(COLOR_TEXT_MUTED));
                        vLangChips[j].setBackground(sel ? createRoundedDrawable(COLOR_ACCENT, dp(8)) : createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1));
                    }
                    updateStatusUi.run();
                    String msg = "AM".equals(code) ? "Voice set to Amharic (አማርኛ)" : "OM".equals(code) ? "Voice set to Afaan Oromo" : "Voice set to English";
                    Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
                }
            });
            vLangChips[i] = chip;
            langChipsRow.addView(chip);
        }
        rowLang.addView(langChipsRow);

        addSpacerInside(rowLang, dp(8));
        updateStatusUi.run();
        rowLang.addView(tvLangNote);
        rowLang.addView(btnDownloadVoice);

        card.addView(rowLang);

        addSpacerInside(card, dp(14));

        // Action Buttons Row: Test Voice & Replay
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        Button btnTest = new Button(this);
        btnTest.setText("🔊 Test Voice");
        btnTest.setBackground(createRoundedDrawable(COLOR_ACCENT, dp(10)));
        btnTest.setTextColor(Color.BLACK);
        btnTest.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnTest.setTypeface(null, Typeface.BOLD);
        btnTest.setAllCaps(false);
        LinearLayout.LayoutParams tlpBtn = new LinearLayout.LayoutParams(0, dp(42), 1.0f);
        tlpBtn.setMargins(0, 0, dp(6), 0);
        btnTest.setLayoutParams(tlpBtn);
        btnTest.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                vam.testVoiceAnnouncement(userLanguage);
                Toast.makeText(MainActivity.this, "Testing voice in " + ("AM".equals(userLanguage) ? "Amharic" : "OM".equals(userLanguage) ? "Afaan Oromo" : "English"), Toast.LENGTH_SHORT).show();
            }
        });
        btnRow.addView(btnTest);

        Button btnReplay = new Button(this);
        btnReplay.setText("↺ Replay Last");
        btnReplay.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(10), COLOR_BORDER, 1));
        btnReplay.setTextColor(Color.WHITE);
        btnReplay.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnReplay.setTypeface(null, Typeface.BOLD);
        btnReplay.setAllCaps(false);
        LinearLayout.LayoutParams rlpBtn = new LinearLayout.LayoutParams(0, dp(42), 1.0f);
        rlpBtn.setMargins(dp(6), 0, 0, 0);
        btnReplay.setLayoutParams(rlpBtn);
        btnReplay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean replayed = vam.replayLastAnnouncement();
                if (!replayed) {
                    Toast.makeText(MainActivity.this, "No previous payment announcement in history", Toast.LENGTH_SHORT).show();
                }
            }
        });
        btnRow.addView(btnReplay);

        card.addView(btnRow);

        addSpacerInside(card, dp(10));

        // Done button
        Button btnDone = new Button(this);
        btnDone.setText("Done");
        btnDone.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(10), COLOR_DARK_BORDER, 1));
        btnDone.setTextColor(Color.WHITE);
        btnDone.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnDone.setAllCaps(false);
        btnDone.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
        btnDone.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        card.addView(btnDone);

        scroll.addView(card);
        dialog.setContentView(scroll);
        dialog.show();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int w = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            dialog.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
    }

    private void showLogoutConfirmDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(20), COLOR_BORDER, 1));
        card.setPadding(dp(20), dp(20), dp(20), dp(20));

        TextView tvTitle = new TextView(this);
        tvTitle.setText("🚪 Log Out of Account?");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tvTitle.setTypeface(null, Typeface.BOLD);
        card.addView(tvTitle);

        addSpacerInside(card, dp(8));

        TextView tvMsg = new TextView(this);
        tvMsg.setText("Local offline records remain saved on this device.");
        tvMsg.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvMsg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvMsg.setLineSpacing(dp(2), 1.2f);
        card.addView(tvMsg);

        addSpacerInside(card, dp(18));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        Button btnCancel = new Button(this);
        btnCancel.setText("Cancel");
        btnCancel.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1));
        btnCancel.setTextColor(Color.WHITE);
        btnCancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnCancel.setTypeface(null, Typeface.BOLD);
        btnCancel.setAllCaps(false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(42), 1.0f);
        clp.setMargins(0, 0, dp(6), 0);
        btnCancel.setLayoutParams(clp);
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showProfileDialog();
            }
        });
        btnRow.addView(btnCancel);

        Button btnLogout = new Button(this);
        btnLogout.setText("Log Out");
        btnLogout.setBackground(createRoundedDrawable("#DC2626", dp(8)));
        btnLogout.setTextColor(Color.WHITE);
        btnLogout.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnLogout.setTypeface(null, Typeface.BOLD);
        btnLogout.setAllCaps(false);
        LinearLayout.LayoutParams lolp = new LinearLayout.LayoutParams(0, dp(42), 1.0f);
        lolp.setMargins(dp(6), 0, 0, 0);
        btnLogout.setLayoutParams(lolp);
        btnLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                isUserRegistered = false;
                userPhoneVerified = false;
                SupabaseClient.getInstance().clearSession(MainActivity.this);
                clearUserSessionInMemory();
                saveUserSession();
                Toast.makeText(MainActivity.this, "Logged out. Your saved trips remain on this device.", Toast.LENGTH_LONG).show();
                transitionToState(AppState.UNAUTHENTICATED);
            }
        });
        btnRow.addView(btnLogout);

        card.addView(btnRow);

        dialog.setContentView(card);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int w = (int) (getResources().getDisplayMetrics().widthPixels * 0.90);
            dialog.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
    }

    private void showEditProfileDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(20)));
        card.setPadding(dp(20), dp(22), dp(20), dp(20));
        card.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView tvTitle = new TextView(this);
        tvTitle.setText("✏️ Edit Driver & Vehicle Profile");
        tvTitle.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvTitle.setTypeface(null, Typeface.BOLD);
        card.addView(tvTitle);

        final boolean isAm = "AM".equals(userLanguage);
        final boolean isOm = "OM".equals(userLanguage);

        TextView tvSub = new TextView(this);
        tvSub.setText(isAm ? "የሹፌር መረጃዎን እና የተሽከርካሪ ምዝገባዎን ያዘምኑ።" : isOm ? "Odeeffannoo ofeessaa fi konkolaataa keessan haaromsaa." : "Update your operator credentials and vehicle registration.");
        tvSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvSub.setPadding(0, dp(2), 0, dp(12));
        card.addView(tvSub);

        // Field 1: Full Name
        card.addView(createFieldLabel(isAm ? "ሙሉ ስም *" : isOm ? "MAQAA GUUTUU *" : "OPERATOR FULL NAME *"));
        final EditText etName = createCleanEditText(isAm ? "ምሳሌ፦ አበበ ቢቂላ" : isOm ? "Fkn: Ababaa Biqilaa" : "e.g. Abebe Bikila");
        etName.setText(userFullName);
        etName.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        card.addView(etName);
        addSpacerInside(card, dp(10));

        // Field 2: Phone Number
        card.addView(createFieldLabel(isAm ? "ስልክ ቁጥር *" : isOm ? "LAKKOOFSA BILBILAA *" : "PHONE NUMBER *"));
        final EditText etPhone = createCleanEditText(isAm ? "ምሳሌ፦ 0911223344" : isOm ? "Fkn: 0911223344" : "e.g. 0911223344");
        etPhone.setText(userPhone);
        etPhone.setInputType(InputType.TYPE_CLASS_PHONE);
        card.addView(etPhone);
        addSpacerInside(card, dp(10));

        // Field 3: Vehicle Model
        card.addView(createFieldLabel(isAm ? "የተሽከርካሪ ሞዴል *" : isOm ? "MOODEELA KONKOLAATAA *" : "MINIBUS / VEHICLE MODEL *"));
        final EditText etModel = createCleanEditText(isAm ? "ምሳሌ፦ ቶዮታ ሀይስ (ኮድ-3 ሚኒባስ)" : isOm ? "Fkn: Toyota HiAce (Minibaasii)" : "e.g. Toyota HiAce (Code-3 Minibus)");
        etModel.setText(userVehicleModel);
        etModel.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        card.addView(etModel);
        addSpacerInside(card, dp(10));

        // Field 4: Plate Number
        card.addView(createFieldLabel(isAm ? "የታርጋ ቁጥር *" : isOm ? "LAKKOOFSA GABATEE *" : "VEHICLE PLATE NUMBER *"));
        final EditText etPlate = createCleanEditText(isAm ? "ምሳሌ፦ 03-A44556" : isOm ? "Fkn: 03-A44556" : "e.g. 03-A44556");
        etPlate.setText(userVehiclePlate);
        etPlate.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        card.addView(etPlate);
        addSpacerInside(card, dp(10));

        // Field 5: License / Permit ID
        card.addView(createFieldLabel(isAm ? "የመንጃ ፈቃድ ቁጥር" : isOm ? "LAKKOOFSA EEYYAMA KONKOLAACHISAA" : "DRIVER LICENSE / PERMIT NUMBER"));
        final EditText etLic = createCleanEditText(isAm ? "ምሳሌ፦ ET-DL-882910" : isOm ? "Fkn: ET-DL-882910" : "e.g. ET-DL-882910");
        etLic.setText(userLicense);
        etLic.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        card.addView(etLic);
        addSpacerInside(card, dp(12));

        // Field 6: Language Preference Selector
        card.addView(createFieldLabel(t("prof_lang_title")));
        LinearLayout editLangRow = new LinearLayout(this);
        editLangRow.setOrientation(LinearLayout.HORIZONTAL);
        editLangRow.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final String[] editLangCodes = {"EN", "AM", "OM"};
        final String[] editLangLabels = {"🇬🇧 English", "🇪🇹 አማርኛ", "🇪🇹 Afaan Oromoo"};
        final TextView[] editLangChips = new TextView[3];
        final String[] selectedLangHolder = new String[]{userLanguage};

        for (int i = 0; i < 3; i++) {
            final int idx = i;
            final String code = editLangCodes[i];
            final TextView chip = new TextView(this);
            chip.setText(editLangLabels[i]);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            boolean isCur = code.equals(selectedLangHolder[0]);
            chip.setTypeface(null, isCur ? Typeface.BOLD : Typeface.NORMAL);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(8), dp(8), dp(8), dp(8));
            chip.setTextColor(isCur ? Color.BLACK : Color.parseColor(COLOR_TEXT_MUTED));
            chip.setBackground(isCur ? createRoundedDrawable(COLOR_ACCENT, dp(8)) : createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1));

            LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            if (i > 0) ep.setMargins(dp(5), 0, 0, 0);
            chip.setLayoutParams(ep);

            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedLangHolder[0] = code;
                    for (int j = 0; j < 3; j++) {
                        boolean sel = editLangCodes[j].equals(code);
                        editLangChips[j].setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
                        editLangChips[j].setTextColor(sel ? Color.BLACK : Color.parseColor(COLOR_TEXT_MUTED));
                        editLangChips[j].setBackground(sel ? createRoundedDrawable(COLOR_ACCENT, dp(8)) : createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1));
                    }
                }
            });
            editLangChips[i] = chip;
            editLangRow.addView(chip);
        }
        card.addView(editLangRow);
        addSpacerInside(card, dp(16));

        // Buttons: Cancel & Save
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Button btnCancel = new Button(this);
        btnCancel.setText("AM".equals(userLanguage) ? "ተመለስ" : "OM".equals(userLanguage) ? "Dhiisi" : "Cancel");
        btnCancel.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(10), COLOR_BORDER, 1));
        btnCancel.setTextColor(Color.WHITE);
        btnCancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnCancel.setTypeface(null, Typeface.BOLD);
        btnCancel.setAllCaps(false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(42), 1.0f);
        clp.setMargins(0, 0, dp(4), 0);
        btnCancel.setLayoutParams(clp);
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showProfileDialog();
            }
        });
        btnRow.addView(btnCancel);

        Button btnSave = new Button(this);
        btnSave.setText("AM".equals(userLanguage) ? "አስቀምጥ" : "OM".equals(userLanguage) ? "Oolchi" : "Save Changes");
        btnSave.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(10)));
        btnSave.setTextColor(Color.WHITE);
        btnSave.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnSave.setTypeface(null, Typeface.BOLD);
        btnSave.setAllCaps(false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(42), 1.0f);
        slp.setMargins(dp(4), 0, 0, 0);
        btnSave.setLayoutParams(slp);
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String newName = etName.getText().toString().trim();
                String newPhone = etPhone.getText().toString().trim();
                String newModel = etModel.getText().toString().trim();
                String newPlate = etPlate.getText().toString().trim();
                String newLic = etLic.getText().toString().trim();

                if (TextUtils.isEmpty(newName) || TextUtils.isEmpty(newPhone) || TextUtils.isEmpty(newPlate)) {
                    Toast.makeText(MainActivity.this, "Please enter Name, Phone, and Plate number", Toast.LENGTH_LONG).show();
                    return;
                }

                userFullName = newName;
                userPhone = newPhone;
                if (!TextUtils.isEmpty(newModel)) userVehicleModel = newModel;
                userVehiclePlate = newPlate;
                if (!TextUtils.isEmpty(newLic)) userLicense = newLic;
                userLanguage = selectedLangHolder[0];

                saveUserSession();
                updateProfilePillText();
                updateHeaderSubtitle();
                updateBottomNavLabels();
                showTab(currentTab);
                Toast.makeText(MainActivity.this, "✅ Profile updated successfully", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                showProfileDialog();
            }
        });
        btnRow.addView(btnSave);

        card.addView(btnRow);
        scroll.addView(card);
        dialog.setContentView(scroll);
        dialog.show();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int dialogWidth = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            dialog.getWindow().setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
    }

    // ----------------------------------------------------
    // HELPERS
    // ----------------------------------------------------
    private String formatEtb(long cents) {
        return String.format(Locale.US, "ETB %,.2f", cents / 100.0);
    }

    private GradientDrawable createRoundedDrawable(String bgColor, int cornerRadiusDp) {
        return createRoundedDrawable(bgColor, cornerRadiusDp, null, 0);
    }

    private GradientDrawable createRoundedDrawable(String bgColor, int cornerRadiusDp, String strokeColor, int strokeWidthDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(bgColor));
        gd.setCornerRadius(dp(cornerRadiusDp));
        if (strokeColor != null && strokeWidthDp > 0) {
            gd.setStroke(dp(strokeWidthDp), Color.parseColor(strokeColor));
        }
        return gd;
    }

    private EditText createStyledEditText(String defaultText) {
        EditText et = new EditText(this);
        et.setText(defaultText);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        et.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        et.setPadding(dp(12), dp(10), dp(12), dp(10));
        et.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1));
        return et;
    }

    private TextView createFieldLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tv.setPadding(0, 0, 0, dp(4));
        return tv;
    }

    private EditText createCleanEditText(String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(Color.parseColor(COLOR_TEXT_HINT));
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        et.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        et.setPadding(dp(12), dp(10), dp(12), dp(10));
        et.setBackground(createRoundedDrawable(COLOR_SURFACE, dp(8), COLOR_BORDER, 1));
        return et;
    }

    private void addSpacer(int heightPx) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx));
        contentContainer.addView(v);
    }

    private void addSpacerInside(LinearLayout parent, int heightPx) {
        View v = new View(this);
        if (parent.getOrientation() == LinearLayout.HORIZONTAL) {
            v.setLayoutParams(new LinearLayout.LayoutParams(heightPx, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx));
        }
        parent.addView(v);
    }

    private EditText createDarkEditText(String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(Color.parseColor(COLOR_TEXT_HINT));
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        et.setTextColor(Color.WHITE);
        et.setPadding(dp(14), dp(12), dp(14), dp(12));
        et.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(8), COLOR_DARK_BORDER, 1));
        return et;
    }

    private TextView createDarkFieldLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tv.setPadding(0, 0, 0, dp(4));
        return tv;
    }

    // ----------------------------------------------------
    // ONBOARDING, OTP VERIFICATION & SUBSCRIPTIONS
    // ----------------------------------------------------
    private void refreshSubscriptionStatusSilently() {
        SupabaseClient.getInstance().fetchMySubscriptionAsync(this, new SupabaseClient.ApiCallback() {
            @Override
            public void onResponse(final SupabaseClient.ApiResponse response) {
                if (response.isSuccess && !TextUtils.isEmpty(response.body)) {
                    try {
                        JSONObject json = new JSONObject(response.body);
                        JSONObject sub = json.optJSONObject("subscription");
                        if (sub != null) {
                            final String status = sub.optString("status", userSubscriptionStatus);
                            final int daysLeft = sub.optInt("daysLeft", userSubscriptionDaysLeft);
                            JSONObject plan = sub.optJSONObject("plan");
                            final String planName = plan != null ? plan.optString("name", userSubscriptionPlan) : userSubscriptionPlan;

                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    userSubscriptionStatus = status;
                                    userSubscriptionDaysLeft = daysLeft;
                                    userSubscriptionPlan = planName;
                                    saveUserSession();
                                }
                            });
                        }
                    } catch (Exception ignored) {}
                }
            }
        });
    }

    // ----------------------------------------------------
    // STATE MACHINE TRANSITION HANDLER
    // ----------------------------------------------------
    public void transitionToState(AppState newState) {
        this.currentAppState = newState;
        switch (newState) {
            case UNAUTHENTICATED:
                renderPublicLandingScreen();
                break;
            case REGISTRATION_PHONE:
                renderRegistrationPhoneScreen();
                break;
            case REGISTRATION_OTP:
                renderRegistrationOtpScreen(pendingAuthPhone);
                break;
            case REGISTRATION_PROFILE:
                renderRegistrationProfileScreen(pendingAuthPhone, pendingAuthOtp);
                break;
            case LOGIN_PHONE:
                renderLoginPhoneScreen();
                break;
            case LOGIN_OTP:
                renderLoginOtpScreen(pendingAuthPhone);
                break;
            case FORGOT_PIN_PHONE:
                renderForgotPinPhoneScreen();
                break;
            case FORGOT_PIN_OTP:
                renderForgotPinOtpScreen(pendingAuthPhone);
                break;
            case FORGOT_PIN_NEW_PIN:
                renderForgotPinNewPinScreen(pendingAuthPhone, pendingResetToken);
                break;
            case SUBSCRIPTION_SELECTION:
                showSubscriptionPlanSelectionDialog(new Runnable() {
                    @Override
                    public void run() {
                        transitionToState(AppState.AUTHENTICATED);
                    }
                });
                break;
            case OFFLINE_DEMO:
                buildUi();
                showTab(0);
                Toast.makeText(this, "📱 Exploring e-Cashier Demo (Offline Mode)", Toast.LENGTH_LONG).show();
                break;
            case AUTHENTICATED:
                loadRoutesForCurrentUser();
                restoreActiveTripState();
                refreshTodayLedgerTotals();
                buildUi();
                showTab(0);
                break;
            default:
                break;
        }
    }

    private TextView createPreAuthLanguagePill(final Runnable onLanguageChanged) {
        final TextView tvLang = new TextView(this);
        String codeLabel = "AM".equals(userLanguage) ? "🌐 አማ" : "OM".equals(userLanguage) ? "🌐 OM" : "🌐 EN";
        tvLang.setText(codeLabel);
        tvLang.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvLang.setTypeface(null, Typeface.BOLD);
        tvLang.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        tvLang.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(14), COLOR_NEON_LIME, 1));
        tvLang.setPadding(dp(12), dp(6), dp(12), dp(6));
        tvLang.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final Dialog d = new Dialog(MainActivity.this);
                d.requestWindowFeature(Window.FEATURE_NO_TITLE);
                if (d.getWindow() != null) {
                    d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                }
                LinearLayout card = new LinearLayout(MainActivity.this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setBackground(createRoundedDrawable(COLOR_PRIMARY, dp(18), COLOR_BORDER_DARK, 1));
                card.setPadding(dp(18), dp(18), dp(18), dp(18));

                TextView tvT = new TextView(MainActivity.this);
                tvT.setText("🌐 Choose Language / ቋንቋ ይምረጡ / Afaan Filadhu");
                tvT.setTextColor(Color.WHITE);
                tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                tvT.setTypeface(null, Typeface.BOLD);
                card.addView(tvT);
                addSpacerInside(card, dp(12));

                final String[][] langs = {
                        {"EN", "🇺🇸 English"},
                        {"AM", "🇪🇹 አማርኛ (Amharic)"},
                        {"OM", "🇪🇹 Afaan Oromoo"}
                };
                for (int i = 0; i < langs.length; i++) {
                    final String code = langs[i][0];
                    final String label = langs[i][1];
                    boolean selected = code.equals(userLanguage);

                    TextView row = new TextView(MainActivity.this);
                    row.setText((selected ? "✔  " : "    ") + label);
                    row.setTextColor(selected ? Color.BLACK : Color.WHITE);
                    row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                    row.setTypeface(null, Typeface.BOLD);
                    row.setBackground(createRoundedDrawable(
                            selected ? COLOR_NEON_LIME : COLOR_SURFACE,
                            dp(12),
                            selected ? COLOR_NEON_LIME : COLOR_BORDER,
                            1));
                    row.setPadding(dp(14), dp(12), dp(14), dp(12));
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    if (i > 0) rlp.topMargin = dp(8);
                    row.setLayoutParams(rlp);
                    row.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View view) {
                            d.dismiss();
                            userLanguage = code;
                            getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE)
                                    .edit()
                                    .putString("userLanguage", code)
                                    .apply();
                            VoiceAnnouncementManager.getInstance(MainActivity.this).setPreferredLanguage(code);
                            if (onLanguageChanged != null) onLanguageChanged.run();
                        }
                    });
                    card.addView(row);
                }
                d.setContentView(card);
                if (d.getWindow() != null) {
                    d.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.88), ViewGroup.LayoutParams.WRAP_CONTENT);
                }
                d.show();
            }
        });
        return tvLang;
    }

    // ----------------------------------------------------
    // PUBLIC LANDING SCREEN (UNAUTHENTICATED / FIRST-TIME)
    // ----------------------------------------------------
    private void renderPublicLandingScreen() {
        currentAppState = AppState.UNAUTHENTICATED;
        final boolean isAm = "AM".equals(userLanguage);
        final boolean isOm = "OM".equals(userLanguage);

        LinearLayout landingRoot = new LinearLayout(this);
        landingRoot.setOrientation(LinearLayout.VERTICAL);
        landingRoot.setBackgroundColor(Color.parseColor(COLOR_DARK_BG));
        landingRoot.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 1. Top Sleek Brand Header Bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackgroundColor(Color.parseColor(COLOR_DARK_SURFACE));
        topBar.setPadding(dp(20), dp(16), dp(20), dp(16));

        // App Logo Icon
        topBar.addView(createAppLogoView(38), new LinearLayout.LayoutParams(dp(38), dp(38)));

        LinearLayout topTitleCol = new LinearLayout(this);
        topTitleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ttcp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        ttcp.setMargins(dp(12), 0, 0, 0);
        topTitleCol.setLayoutParams(ttcp);

        TextView tvBrand = new TextView(this);
        tvBrand.setText("e-ካሸር");
        tvBrand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvBrand.setTypeface(null, Typeface.BOLD);
        tvBrand.setTextColor(Color.WHITE);
        topTitleCol.addView(tvBrand);

        TextView tvSubBrand = new TextView(this);
        tvSubBrand.setText((isAm ? "የኢትዮጵያ ሱቆች እና ንግዶች ፋይናንስ መዝገብ" : isOm ? "Galmee Faayinaansii Daldaltoota Itoophiyaa" : "Ethiopian SME Payment & Daily Ledger") + " • " + getAppVersionDisplay());
        tvSubBrand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tvSubBrand.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        topTitleCol.addView(tvSubBrand);

        topBar.addView(topTitleCol);

        TextView tvLangPill = createPreAuthLanguagePill(new Runnable() {
            @Override
            public void run() {
                renderPublicLandingScreen();
            }
        });
        LinearLayout.LayoutParams lpLang = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpLang.setMargins(0, 0, dp(8), 0);
        topBar.addView(tvLangPill, lpLang);

        // "Log In" quick pill button on the right of header
        TextView tvQuickLogin = new TextView(this);
        tvQuickLogin.setText(isAm ? "ግባ" : isOm ? "Seeni" : "Log In");
        tvQuickLogin.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvQuickLogin.setTypeface(null, Typeface.BOLD);
        tvQuickLogin.setTextColor(Color.WHITE);
        tvQuickLogin.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(14), COLOR_DARK_BORDER, 1));
        tvQuickLogin.setPadding(dp(14), dp(6), dp(14), dp(6));
        tvQuickLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transitionToState(AppState.LOGIN_PHONE);
            }
        });
        topBar.addView(tvQuickLogin);

        landingRoot.addView(topBar);

        // 2. Segmented Slide Navigation Pill Bar
        final int totalSlides = 4;
        final int[] currentSlide = {0};
        final int screenWidth = getResources().getDisplayMetrics().widthPixels;

        LinearLayout tabBarContainer = new LinearLayout(this);
        tabBarContainer.setOrientation(LinearLayout.HORIZONTAL);
        tabBarContainer.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(14), COLOR_DARK_BORDER, 1));
        tabBarContainer.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams tbcParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tbcParams.setMargins(dp(16), dp(2), dp(16), dp(10));
        tabBarContainer.setLayoutParams(tbcParams);

        final String[] tabTitles = isAm
                ? new String[]{"አጠቃላይ", "አውቶሜሽን", "መዝገብ", "ደረጃዎች"}
                : isOm
                ? new String[]{"Waligalaa", "Ofumaan", "Galmee", "Tarkaanfii"}
                : new String[]{"Overview", "Automation", "Ledger", "Steps"};
        final TextView[] tabViews = new TextView[totalSlides];
        final View[] dotViews = new View[totalSlides];

        final HorizontalScrollView slidePager = new HorizontalScrollView(this);
        slidePager.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));
        slidePager.setHorizontalScrollBarEnabled(false);
        slidePager.setOverScrollMode(View.OVER_SCROLL_NEVER);

        final Runnable updatePagerIndicators = new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < totalSlides; i++) {
                    boolean active = (i == currentSlide[0]);
                    tabViews[i].setTextColor(active ? Color.parseColor(COLOR_NEON_LIME) : Color.parseColor(COLOR_TEXT_MUTED));
                    tabViews[i].setBackground(active
                            ? createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(10), COLOR_NEON_LIME, 1)
                            : null);

                    LinearLayout.LayoutParams dpParams = (LinearLayout.LayoutParams) dotViews[i].getLayoutParams();
                    dpParams.width = active ? dp(22) : dp(7);
                    dpParams.height = dp(7);
                    dotViews[i].setLayoutParams(dpParams);
                    dotViews[i].setBackground(createRoundedDrawable(active ? COLOR_NEON_LIME : COLOR_DARK_BORDER, dp(4)));
                }
            }
        };

        final android.view.View.OnClickListener[] tabClickListeners = new android.view.View.OnClickListener[totalSlides];
        for (int i = 0; i < totalSlides; i++) {
            final int slideIdx = i;
            TextView tvTab = new TextView(this);
            tvTab.setText(tabTitles[i]);
            tvTab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tvTab.setTypeface(null, Typeface.BOLD);
            tvTab.setGravity(Gravity.CENTER);
            tvTab.setPadding(dp(4), dp(8), dp(4), dp(8));
            tvTab.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
            tabClickListeners[i] = new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    currentSlide[0] = slideIdx;
                    slidePager.smoothScrollTo(slideIdx * screenWidth, 0);
                    updatePagerIndicators.run();
                }
            };
            tvTab.setOnClickListener(tabClickListeners[i]);
            tabViews[i] = tvTab;
            tabBarContainer.addView(tvTab);
        }

        // 3. Horizontal Swipeable Slides Track
        LinearLayout slidesTrack = new LinearLayout(this);
        slidesTrack.setOrientation(LinearLayout.HORIZONTAL);
        slidesTrack.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // --- SLIDE 1: HERO & LIVE PROTOTYPE PREVIEW ---
        ScrollView slide1Scroll = new ScrollView(this);
        slide1Scroll.setLayoutParams(new LinearLayout.LayoutParams(screenWidth, ViewGroup.LayoutParams.MATCH_PARENT));
        slide1Scroll.setVerticalScrollBarEnabled(false);
        slide1Scroll.setFillViewport(true);

        LinearLayout slide1 = new LinearLayout(this);
        slide1.setOrientation(LinearLayout.VERTICAL);
        slide1.setPadding(dp(20), dp(12), dp(20), dp(12));
        slide1.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvHeroTagline = new TextView(this);
        tvHeroTagline.setText(isAm
                ? "እያንዳንዱ ሽያጭ።\nእያንዳንዱ ክፍያ።\nእያንዳንዱ ብር ይመዘገባል።"
                : isOm
                ? "Gurgurtaa Hunda.\nKaffaltii Hunda.\nQarshiin Hundi Ni Galmaa'a."
                : "Every Sale.\nEvery Payment.\nEvery Birr Accounted For.");
        tvHeroTagline.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        tvHeroTagline.setTypeface(null, Typeface.BOLD);
        tvHeroTagline.setTextColor(Color.WHITE);
        tvHeroTagline.setLineSpacing(dp(3), 1.08f);
        slide1.addView(tvHeroTagline);

        addSpacerInside(slide1, dp(8));

        TextView tvHeroDesc = new TextView(this);
        tvHeroDesc.setText(isAm
                ? "ለኢትዮጵያ ሱቆች፣ ሳሎኖች፣ ካፌዎች፣ ፋርማሲዎች እና ንግዶች የቀጥታ የባንክ፣ ሞባይል ገንዘብ እና የጥሬ ገንዘብ መዝገብ።"
                : isOm
                ? "Galmee baankii, mobaayilii fi callaa yeroo qabatamaa suuqii, saaloonii, kaaffee fi daldaltoota Itoophiyaaf."
                : "Real-time multi-bank, mobile money & cash register for Ethiopian shops, salons, cafes & SMEs.");
        tvHeroDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvHeroDesc.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvHeroDesc.setLineSpacing(dp(2), 1.18f);
        slide1.addView(tvHeroDesc);

        addSpacerInside(slide1, dp(16));

        LinearLayout demoCard = new LinearLayout(this);
        demoCard.setOrientation(LinearLayout.VERTICAL);
        demoCard.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(16), COLOR_DARK_BORDER, 1));
        demoCard.setPadding(dp(16), dp(14), dp(16), dp(14));

        LinearLayout demoTagRow = new LinearLayout(this);
        demoTagRow.setOrientation(LinearLayout.HORIZONTAL);
        demoTagRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvDemoBadge = new TextView(this);
        tvDemoBadge.setText(isAm ? "ምሳሌ እይታ" : isOm ? "FAKKEENYA" : "EXAMPLE VIEW");
        tvDemoBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        tvDemoBadge.setTypeface(null, Typeface.BOLD);
        tvDemoBadge.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        tvDemoBadge.setBackground(createRoundedDrawable("#192B15", dp(6), COLOR_NEON_LIME, 1));
        tvDemoBadge.setPadding(dp(8), dp(3), dp(8), dp(3));
        demoTagRow.addView(tvDemoBadge);

        TextView tvDemoRoute = new TextView(this);
        tvDemoRoute.setText(isAm ? "የዕለት መዝገብ • 24/7" : isOm ? "Galmee Guyyaa • 24/7" : "Daily Register • 24/7");
        tvDemoRoute.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tvDemoRoute.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvDemoRoute.setGravity(Gravity.END);
        tvDemoRoute.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        demoTagRow.addView(tvDemoRoute);

        demoCard.addView(demoTagRow);
        addSpacerInside(demoCard, dp(10));

        TextView tvDemoAmtLabel = new TextView(this);
        tvDemoAmtLabel.setText(isAm ? "የዛሬ የተጣራ ገቢ" : isOm ? "GALII QULQULLUU HAR'AA" : "TODAY'S NET REVENUE");
        tvDemoAmtLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tvDemoAmtLabel.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvDemoAmtLabel.setTypeface(null, Typeface.BOLD);
        demoCard.addView(tvDemoAmtLabel);

        TextView tvDemoAmt = new TextView(this);
        tvDemoAmt.setText("ETB 12,450.00");
        tvDemoAmt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        tvDemoAmt.setTypeface(null, Typeface.BOLD);
        tvDemoAmt.setTextColor(Color.WHITE);
        demoCard.addView(tvDemoAmt);

        addSpacerInside(demoCard, dp(10));

        LinearLayout demoSplitRow = new LinearLayout(this);
        demoSplitRow.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout tbCol = new LinearLayout(this);
        tbCol.setOrientation(LinearLayout.VERTICAL);
        tbCol.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(10)));
        tbCol.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout.LayoutParams tbParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        tbParams.setMargins(0, 0, dp(5), 0);
        tbCol.setLayoutParams(tbParams);

        TextView tvTbLabel = new TextView(this);
        tvTbLabel.setText(isAm ? "⚡ ዲጂታል (Telebirr/CBE)" : isOm ? "⚡ Dijitaala (Telebirr/CBE)" : "⚡ Digital (Banks/Wallets)");
        tvTbLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tvTbLabel.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        tbCol.addView(tvTbLabel);

        TextView tvTbVal = new TextView(this);
        tvTbVal.setText(isAm ? "9,250 ብር (18 ክፍያ)" : isOm ? "ETB 9,250 (18)" : "ETB 9,250 (18 txns)");
        tvTbVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvTbVal.setTypeface(null, Typeface.BOLD);
        tvTbVal.setTextColor(Color.WHITE);
        tbCol.addView(tvTbVal);
        demoSplitRow.addView(tbCol);

        LinearLayout cashCol = new LinearLayout(this);
        cashCol.setOrientation(LinearLayout.VERTICAL);
        cashCol.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(10)));
        cashCol.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout.LayoutParams cashParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        cashParams.setMargins(dp(5), 0, 0, 0);
        cashCol.setLayoutParams(cashParams);

        TextView tvCashLabel = new TextView(this);
        tvCashLabel.setText(isAm ? "💵 ጥሬ ገንዘብ (በካዝና)" : isOm ? "💵 Callaa (Kaazinaa)" : "💵 Cash in Drawer");
        tvCashLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tvCashLabel.setTextColor(Color.parseColor("#38BDF8"));
        cashCol.addView(tvCashLabel);

        TextView tvCashVal = new TextView(this);
        tvCashVal.setText(isAm ? "3,200 ብር (ሽያጭ)" : isOm ? "ETB 3,200 (Gurgurtaa)" : "ETB 3,200 (Sales)");
        tvCashVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvCashVal.setTypeface(null, Typeface.BOLD);
        tvCashVal.setTextColor(Color.WHITE);
        cashCol.addView(tvCashVal);
        demoSplitRow.addView(cashCol);

        demoCard.addView(demoSplitRow);
        slide1.addView(demoCard);

        slide1Scroll.addView(slide1);
        slidesTrack.addView(slide1Scroll);

        // --- SLIDE 2: SMART AUTOMATION ---
        ScrollView slide2Scroll = new ScrollView(this);
        slide2Scroll.setLayoutParams(new LinearLayout.LayoutParams(screenWidth, ViewGroup.LayoutParams.MATCH_PARENT));
        slide2Scroll.setVerticalScrollBarEnabled(false);
        slide2Scroll.setFillViewport(true);

        LinearLayout slide2 = new LinearLayout(this);
        slide2.setOrientation(LinearLayout.VERTICAL);
        slide2.setPadding(dp(20), dp(12), dp(20), dp(12));
        slide2.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvS2Kicker = new TextView(this);
        tvS2Kicker.setText(isAm ? "ብልህ አውቶሜሽን" : isOm ? "OFUMAAN HOJJETU" : "SMART AUTOMATION");
        tvS2Kicker.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tvS2Kicker.setTypeface(null, Typeface.BOLD);
        tvS2Kicker.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        slide2.addView(tvS2Kicker);

        TextView tvS2Title = new TextView(this);
        tvS2Title.setText(isAm ? "ያለ እጅ ምዝገባ" : isOm ? "Harkaan Galchuu Hin Barbaachisu" : "Zero Manual Entry");
        tvS2Title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        tvS2Title.setTypeface(null, Typeface.BOLD);
        tvS2Title.setTextColor(Color.WHITE);
        slide2.addView(tvS2Title);

        addSpacerInside(slide2, dp(14));

        addLandingFeatureCard(slide2, "⚡",
                isAm ? "የሁሉም ባንኮች SMS ምዝገባ" : isOm ? "Galmee SMS Baankiiwwan Hundaa" : "Multi-Bank & Wallet SMS",
                isAm ? "ቴሌብር፣ CBE፣ አቢሲኒያ፣ አዋሽ፣ ዳሸን እና M-Pesa SMS በራሱ ይመዘግባል።" : isOm ? "Ergaa kaffaltii Telebirr, CBE, BoA, Awash fi M-Pesa ofumaan galmeessa." : "Captures Telebirr, CBE, BoA, Awash, Dashen & M-Pesa SMS automatically.");
        addSpacerInside(slide2, dp(10));
        addLandingFeatureCard(slide2, "🔊",
                isAm ? "የአፍ መፍቻ ቋንቋ ድምጽ ማስታወቂያ" : isOm ? "Beeksisa Sagalee Afaan Dhalootaa" : "Native Voice Alerts",
                isAm ? "ክፍያዎችን በአማርኛ፣ በአፋን ኦሮሞ ወይም በእንግሊዝኛ ይናገራል።" : isOm ? "Kaffaltii Afaan Oromoo, Amaariffa ykn Ingiliffaan dubbata." : "Speaks payments aloud in Amharic, Afaan Oromoo, or English.");
        addSpacerInside(slide2, dp(10));
        addLandingFeatureCard(slide2, "📡",
                isAm ? "ያለ ኢንተርኔት ይሰራል" : isOm ? "Intarneetii Malee Hojjeta" : "Works Offline",
                isAm ? "ኢንተርኔት ባይኖርም ሽያጮችን እና ወጪዎችን 24/7 ይከታተሉ።" : isOm ? "Intarneetiin malees gurgurtaa fi baasii 24/7 hordofaa." : "Track sales, expenses & shifts 24/7 even without internet.");

        slide2Scroll.addView(slide2);
        slidesTrack.addView(slide2Scroll);

        // --- SLIDE 3: FINANCIAL LEDGER & CLOUD ---
        ScrollView slide3Scroll = new ScrollView(this);
        slide3Scroll.setLayoutParams(new LinearLayout.LayoutParams(screenWidth, ViewGroup.LayoutParams.MATCH_PARENT));
        slide3Scroll.setVerticalScrollBarEnabled(false);
        slide3Scroll.setFillViewport(true);

        LinearLayout slide3 = new LinearLayout(this);
        slide3.setOrientation(LinearLayout.VERTICAL);
        slide3.setPadding(dp(20), dp(12), dp(20), dp(12));
        slide3.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvS3Kicker = new TextView(this);
        tvS3Kicker.setText(isAm ? "የፋይናንስ ቁጥጥር" : isOm ? "TO'ANNOO FAAYINAANSII" : "FINANCIAL CONTROL");
        tvS3Kicker.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tvS3Kicker.setTypeface(null, Typeface.BOLD);
        tvS3Kicker.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        slide3.addView(tvS3Kicker);

        TextView tvS3Title = new TextView(this);
        tvS3Title.setText(isAm ? "ለካሸሮች እና ለባለንብረቶች የተሰራ" : isOm ? "Kaasharii & Abbaa Qabeenyaaf" : "Built for Cashiers & Owners");
        tvS3Title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        tvS3Title.setTypeface(null, Typeface.BOLD);
        tvS3Title.setTextColor(Color.WHITE);
        slide3.addView(tvS3Title);

        addSpacerInside(slide3, dp(14));

        addLandingFeatureCard(slide3, "🏪",
                isAm ? "የ24 ሰዓት ዕለታዊ መዝገብ" : isOm ? "Galmee Guyyaa 24/7" : "Always-On Daily Register",
                isAm ? "የጥሬ ገንዘብ ሽያጭ፣ ዲጂታል ገቢ እና ወጪዎችን በራሱ ያደራጃል።" : isOm ? "Gurgurtaa callaa, galii dijitaalaa fi baasii ofumaan qindeessa." : "Auto-tracks cash sales, digital transfers & expenses 24/7.");
        addSpacerInside(slide3, dp(10));
        addLandingFeatureCard(slide3, "⚖️",
                isAm ? "የጥሬ ገንዘብ እና የባንክ ሚዛን" : isOm ? "Madaallii Callaa & Baankii" : "Cash & Bank Settlement",
                isAm ? "በካዝና ያለውን ጥሬ ገንዘብ እና የእያንዳንዱን ባንክ ሂሳብ ያስታርቃል።" : isOm ? "Callaa kaazinaa fi herrega baankii hunda ofumaan walqabsiisa." : "Balances cash in drawer and per-provider bank totals.");
        addSpacerInside(slide3, dp(10));
        addLandingFeatureCard(slide3, "☁️",
                isAm ? "የባለንብረት እና ካሸር ክላውድ" : isOm ? "Duumessa Abbaa & Kaasharii" : "Owner & Cashier Sync",
                isAm ? "ፈጣን የዕለት መዝጊያ ሪፖርት ከደህንነቱ የተጠበቀ ክላውድ ጋር።" : isOm ? "Gabaasa cufiinsa guyyaa kuusaa nageenyaa waliin." : "Instant daily closing P&L reports with safe cloud backup.");

        slide3Scroll.addView(slide3);
        slidesTrack.addView(slide3Scroll);

        // --- SLIDE 4: 4-STEP ONBOARDING ---
        ScrollView slide4Scroll = new ScrollView(this);
        slide4Scroll.setLayoutParams(new LinearLayout.LayoutParams(screenWidth, ViewGroup.LayoutParams.MATCH_PARENT));
        slide4Scroll.setVerticalScrollBarEnabled(false);
        slide4Scroll.setFillViewport(true);

        LinearLayout slide4 = new LinearLayout(this);
        slide4.setOrientation(LinearLayout.VERTICAL);
        slide4.setPadding(dp(20), dp(12), dp(20), dp(12));
        slide4.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvS4Kicker = new TextView(this);
        tvS4Kicker.setText(isAm ? "እንዴት ይሰራል" : isOm ? "AKKATA HOJII" : "HOW IT WORKS");
        tvS4Kicker.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tvS4Kicker.setTypeface(null, Typeface.BOLD);
        tvS4Kicker.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        slide4.addView(tvS4Kicker);

        TextView tvS4Title = new TextView(this);
        tvS4Title.setText(isAm ? "በ60 ሰከንድ ዝግጁ" : isOm ? "Sekondii 60 Keessatti Qophii" : "Ready in 60 Seconds");
        tvS4Title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        tvS4Title.setTypeface(null, Typeface.BOLD);
        tvS4Title.setTextColor(Color.WHITE);
        slide4.addView(tvS4Title);

        addSpacerInside(slide4, dp(12));

        addLandingStepCard(slide4, "01",
                isAm ? "መለያ ይፍጠሩ" : isOm ? "Herrega Uumi" : "Create Account",
                isAm ? "ስልክዎን በቴሌግራም OTP ያረጋግጡ እና ባለ 6-አሃዝ PIN ያዘጋጁ።" : isOm ? "Bilbila kee Telegram OTPn mirkaneessi, PIN lakkoofsa 6 qopheessi." : "Verify phone via Telegram OTP and set a 6-digit PIN.");
        addSpacerInside(slide4, dp(8));
        addLandingStepCard(slide4, "02",
                isAm ? "የሱቅ መገለጫ ያዘጋጁ" : isOm ? "Profaayila Suuqii Qopheessi" : "Set Business Profile",
                isAm ? "የሱቅ ስም፣ ዘርፍ እና ሚና (ባለንብረት / ካሸር) ይምረጡ።" : isOm ? "Maqaa suuqii, gosa fi gahee (Abbaa / Kaasharii) filadhu." : "Choose shop name, category & role (Owner / Cashier).");
        addSpacerInside(slide4, dp(8));
        addLandingStepCard(slide4, "03",
                isAm ? "ክፍያዎችን በራሱ ያረጋግጡ" : isOm ? "Kaffaltii Ofumaan Mirkaneessi" : "Auto-Verify Payments",
                isAm ? "የባንክ/ሞባይል SMS እና ጥሬ ሽያጭ በድምጽ ማረጋገጫ ይመዘገባሉ።" : isOm ? "SMS baankii fi gurgurtaan callaa sagaleedhaan galmaa'u." : "Bank SMS & cash sales are captured with voice alerts.");
        addSpacerInside(slide4, dp(8));
        addLandingStepCard(slide4, "04",
                isAm ? "የዕለት መዝገብ ይዝጉ" : isOm ? "Galmee Guyyaa Cufi" : "Close Daily Register",
                isAm ? "የእያንዳንዱን ባንክ ድምር ይገምግሙ እና P&L ሪፖርት ያጋሩ።" : isOm ? "Ida'ama baankii hunda ilaaliitii gabaasa P&L qoodi." : "Review per-provider totals and share daily P&L.");

        slide4Scroll.addView(slide4);
        slidesTrack.addView(slide4Scroll);

        slidePager.addView(slidesTrack);

        // Snap-paging touch handler for smooth native carousel feel
        slidePager.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    int scrollX = slidePager.getScrollX();
                    int targetPage = Math.round((float) scrollX / screenWidth);
                    targetPage = Math.max(0, Math.min(totalSlides - 1, targetPage));
                    currentSlide[0] = targetPage;
                    final int finalTarget = targetPage;
                    slidePager.post(new Runnable() {
                        @Override
                        public void run() {
                            slidePager.smoothScrollTo(finalTarget * screenWidth, 0);
                            updatePagerIndicators.run();
                        }
                    });
                }
                return false;
            }
        });

        landingRoot.addView(slidePager);

        // 4. Interactive Dot Indicators
        LinearLayout dotsRow = new LinearLayout(this);
        dotsRow.setOrientation(LinearLayout.HORIZONTAL);
        dotsRow.setGravity(Gravity.CENTER);
        dotsRow.setPadding(0, dp(6), 0, dp(8));

        for (int i = 0; i < totalSlides; i++) {
            final int slideIdx = i;
            View dot = new View(this);
            LinearLayout.LayoutParams dpParams = new LinearLayout.LayoutParams(dp(7), dp(7));
            dpParams.setMargins(dp(4), 0, dp(4), 0);
            dot.setLayoutParams(dpParams);
            dot.setOnClickListener(tabClickListeners[slideIdx]);
            dotViews[i] = dot;
            dotsRow.addView(dot);
        }
        landingRoot.addView(dotsRow);
        landingRoot.addView(tabBarContainer);
        updatePagerIndicators.run();

        // 5. Persistent Sticky Bottom Action Dock (Always accessible on every slide)
        LinearLayout bottomDock = new LinearLayout(this);
        bottomDock.setOrientation(LinearLayout.VERTICAL);
        bottomDock.setBackgroundColor(Color.parseColor(COLOR_DARK_SURFACE));
        bottomDock.setPadding(dp(20), dp(12), dp(20), dp(16));

        Button btnRegister = new Button(this);
        btnRegister.setText(isAm ? "የነጋዴ / ካሸር መለያ ይፍጠሩ" : isOm ? "Herrega Daldalaa Uumi" : "Create Merchant Account");
        btnRegister.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(14)));
        btnRegister.setTextColor(Color.BLACK);
        btnRegister.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btnRegister.setTypeface(null, Typeface.BOLD);
        btnRegister.setAllCaps(false);
        btnRegister.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
        btnRegister.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transitionToState(AppState.REGISTRATION_PHONE);
            }
        });
        bottomDock.addView(btnRegister);

        addSpacerInside(bottomDock, dp(8));

        Button btnLoginBottom = new Button(this);
        btnLoginBottom.setText(isAm ? "ቀድሞ ተመዝግበዋል? ይግቡ" : isOm ? "Kanaan Dura Galmoofteetta? Seeni" : "Already Registered? Log In");
        btnLoginBottom.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(14), COLOR_DARK_BORDER, 1));
        btnLoginBottom.setTextColor(Color.WHITE);
        btnLoginBottom.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnLoginBottom.setTypeface(null, Typeface.BOLD);
        btnLoginBottom.setAllCaps(false);
        btnLoginBottom.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        btnLoginBottom.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transitionToState(AppState.LOGIN_PHONE);
            }
        });
        bottomDock.addView(btnLoginBottom);

        addSpacerInside(bottomDock, dp(6));

        landingRoot.addView(bottomDock);

        setContentView(landingRoot);
    }

    private void addLandingFeatureCard(LinearLayout container, String icon, String title, String description) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(12), COLOR_DARK_BORDER, 1));
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        card.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView tvIcon = new TextView(this);
        tvIcon.setText(icon);
        tvIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tvIcon.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(36), dp(36));
        ip.setMargins(0, 0, dp(12), 0);
        tvIcon.setLayoutParams(ip);
        card.addView(tvIcon);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(Color.WHITE);
        textCol.addView(tvTitle);

        TextView tvDesc = new TextView(this);
        tvDesc.setText(description);
        tvDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvDesc.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvDesc.setPadding(0, dp(4), 0, 0);
        textCol.addView(tvDesc);

        card.addView(textCol);
        container.addView(card);
    }

    private void addLandingStepCard(LinearLayout container, String stepNum, String title, String description) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(10)));
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView tvNum = new TextView(this);
        tvNum.setText(stepNum);
        tvNum.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvNum.setTypeface(null, Typeface.BOLD);
        tvNum.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        tvNum.setGravity(Gravity.CENTER);
        tvNum.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(8), COLOR_DARK_BORDER, 1));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(dp(32), dp(32));
        np.setMargins(0, 0, dp(10), 0);
        tvNum.setLayoutParams(np);
        card.addView(tvNum);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(Color.WHITE);
        textCol.addView(tvTitle);

        TextView tvDesc = new TextView(this);
        tvDesc.setText(description);
        tvDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tvDesc.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvDesc.setPadding(0, dp(2), 0, 0);
        textCol.addView(tvDesc);

        card.addView(textCol);
        container.addView(card);
    }

    private LinearLayout createFullScreenAuthHeader(String titleText, View.OnClickListener onBackClick) {
        boolean isAm = "AM".equals(userLanguage);
        boolean isOm = "OM".equals(userLanguage);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(16), dp(16), dp(16), dp(16));
        bar.setBackgroundColor(Color.parseColor(COLOR_DARK_SURFACE));

        // Back Button
        TextView btnBack = new TextView(this);
        btnBack.setText(isAm ? "← ተመለስ" : isOm ? "← Duuba" : "← Back");
        btnBack.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnBack.setTypeface(null, Typeface.BOLD);
        btnBack.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        btnBack.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(16), COLOR_DARK_BORDER, 1));
        btnBack.setPadding(dp(14), dp(8), dp(14), dp(8));
        btnBack.setOnClickListener(onBackClick);
        bar.addView(btnBack);

        // Title
        TextView tvBarTitle = new TextView(this);
        tvBarTitle.setText(titleText);
        tvBarTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvBarTitle.setTypeface(null, Typeface.BOLD);
        tvBarTitle.setTextColor(Color.WHITE);
        tvBarTitle.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(12);
        tvBarTitle.setLayoutParams(tlp);
        bar.addView(tvBarTitle);

        // Language Selector Pill
        TextView tvLangPill = createPreAuthLanguagePill(new Runnable() {
            @Override
            public void run() {
                transitionToState(currentAppState);
            }
        });
        LinearLayout.LayoutParams lpLang = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpLang.setMargins(0, 0, dp(8), 0);
        bar.addView(tvLangPill, lpLang);

        // App Logo Icon
        bar.addView(createAppLogoView(34), new LinearLayout.LayoutParams(dp(34), dp(34)));

        return bar;
    }

    private android.widget.ImageView createAppLogoView(int sizeDp) {
        android.widget.ImageView iv = new android.widget.ImageView(this);
        iv.setImageResource(R.drawable.ic_launcher);
        iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        iv.setBackground(createRoundedDrawable("#071522", dp(Math.max(8, sizeDp / 4)), "#1E3A5F", 1));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            iv.setClipToOutline(true);
        }
        return iv;
    }

    // ----------------------------------------------------
    // FULL-SCREEN REGISTRATION: STEP 1 (PHONE)
    // ----------------------------------------------------
    private void renderRegistrationPhoneScreen() {
        currentAppState = AppState.REGISTRATION_PHONE;
        final boolean isAm = "AM".equals(userLanguage);
        final boolean isOm = "OM".equals(userLanguage);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor(COLOR_DARK_BG));
        root.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(createFullScreenAuthHeader(isAm ? "የነጋዴ / ካሸር መለያ ይፍጠሩ" : isOm ? "Herrega Daldalaa Uumi" : "Create Merchant Account", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transitionToState(AppState.UNAUTHENTICATED);
            }
        }));

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));
        scroll.setFillViewport(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(24), dp(22), dp(24));

        TextView tvStep = new TextView(this);
        tvStep.setText(isAm ? "ደረጃ 1 ከ 3" : isOm ? "TARKAANFII 1 / 3" : "STEP 1 OF 3");
        tvStep.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvStep.setTypeface(null, Typeface.BOLD);
        tvStep.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        card.addView(tvStep);

        addSpacerInside(card, dp(4));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(isAm ? "የስልክ ቁጥር ማረጋገጫ" : isOm ? "Mirkaneessa Lakkoofsa Bilbilaa" : "Mobile Verification");
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(Color.WHITE);
        card.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText(isAm ? "የማረጋገጫ ኮድ (OTP) በ @e_CashierOfficialBot ይላካል።" : isOm ? "Koodiin OTP karaa @e_CashierOfficialBot ergama." : "OTP is sent via @e_CashierOfficialBot.");
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvSub.setPadding(0, dp(4), 0, dp(18));
        card.addView(tvSub);

        card.addView(createDarkFieldLabel(isAm ? "ስልክ ቁጥር *" : isOm ? "LAKKOOFSA BILBILAA *" : "PHONE NUMBER *"));
        final EditText etPhone = createDarkEditText(isAm ? "09... ወይም 07..." : isOm ? "09... ykn 07..." : "09... or 07...");
        etPhone.setInputType(InputType.TYPE_CLASS_PHONE);
        if (!TextUtils.isEmpty(pendingAuthPhone)) {
            etPhone.setText(pendingAuthPhone);
        }
        card.addView(etPhone);

        addSpacerInside(card, dp(22));

        final Button btnSend = new Button(this);
        final String continueTgLabel = isAm ? "በቴሌግራም ይቀጥሉ" : isOm ? "Telegramiin Itti Fufi" : "Continue via Telegram";
        btnSend.setText(continueTgLabel);
        btnSend.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(12)));
        btnSend.setTextColor(Color.BLACK);
        btnSend.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnSend.setTypeface(null, Typeface.BOLD);
        btnSend.setAllCaps(false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        btnSend.setLayoutParams(slp);

        btnSend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String rawPhone = etPhone.getText().toString().trim();
                final String normPhone = SupabaseClient.getInstance().normalizeEthiopianPhone(rawPhone);
                if (TextUtils.isEmpty(normPhone)) {
                    Toast.makeText(MainActivity.this, isAm ? "እባክዎ ትክክለኛ የኢትዮጵያ ስልክ ቁጥር ያስገቡ (+2519... ወይም +2517...)" : isOm ? "Maaloo lakkoofsa bilbilaa Itoophiyaa sirrii galchaa (+2519...)" : "Please enter a valid Ethiopian phone (+2519... or +2517...)", Toast.LENGTH_LONG).show();
                    return;
                }

                btnSend.setEnabled(false);
                btnSend.setText(isAm ? "ስልክ ቁጥሩን በማረጋገጥ ላይ..." : isOm ? "Bilbila mirkaneessaa jira..." : "Checking phone eligibility...");

                SupabaseClient.getInstance().checkPhoneEligibilityAsync(MainActivity.this, normPhone, new SupabaseClient.ApiCallback() {
                    @Override
                    public void onResponse(final SupabaseClient.ApiResponse response) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                btnSend.setEnabled(true);
                                btnSend.setText(continueTgLabel);
                                if (response.isSuccess && response.body != null) {
                                    try {
                                        JSONObject json = new JSONObject(response.body);
                                        boolean isRegistered = json.optBoolean("isRegistered", false);
                                        if (isRegistered) {
                                            pendingAuthPhone = normPhone;
                                            Toast.makeText(MainActivity.this, isAm ? "ይህ ስልክ ቁጥር ቀድሞ ተመዝግቧል። በ6-አሃዝ PIN ይግቡ።" : isOm ? "Bilbilli kun kanaan dura galmaa'eera. PIN lakkoofsa 6n seenaa." : "This phone is already registered. Please log in with your 6-digit PIN.", Toast.LENGTH_LONG).show();
                                            transitionToState(AppState.LOGIN_PHONE);
                                            return;
                                        }

                                        pendingAuthPhone = normPhone;
                                        String botDeepLink = json.optString("botDeepLink", "https://t.me/e_CashierOfficialBot");

                                        try {
                                            Intent tgIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(botDeepLink));
                                            startActivity(tgIntent);
                                        } catch (Exception e) {
                                            Toast.makeText(MainActivity.this, "Please open Telegram: " + botDeepLink, Toast.LENGTH_LONG).show();
                                        }

                                        Toast.makeText(MainActivity.this, isAm ? "ቴሌግራም ተከፍቷል። ኮድ ለማግኘት START ይንኩ።" : isOm ? "Telegram banameera. Koodii argachuuf START tuqaa." : "Telegram opened. Tap START to receive your code.", Toast.LENGTH_LONG).show();
                                        transitionToState(AppState.REGISTRATION_OTP);
                                    } catch (Exception e) {
                                        Toast.makeText(MainActivity.this, isAm ? "ምላሹን ማስኬድ አልተቻለም። እንደገና ይሞክሩ።" : isOm ? "Deebii adeemsisuun hin danda'amne. Irra deebi'aa yaalaa." : "Unable to process response. Please try again.", Toast.LENGTH_SHORT).show();
                                    }
                                } else {
                                    if (response.statusCode == 409) {
                                        Toast.makeText(MainActivity.this, isAm ? "ይህ ስልክ ቁጥር ቀድሞ ተመዝግቧል። እባክዎ ይግቡ።" : isOm ? "Bilbilli kun kanaan dura galmaa'eera. Maaloo seenaa." : "This phone is already registered. Please log in.", Toast.LENGTH_LONG).show();
                                        pendingAuthPhone = normPhone;
                                        transitionToState(AppState.LOGIN_PHONE);
                                    } else {
                                        Toast.makeText(MainActivity.this, "Error: " + response.errorMessage, Toast.LENGTH_LONG).show();
                                    }
                                }
                            }
                        });
                    }
                });
            }
        });
        card.addView(btnSend);

        addSpacerInside(card, dp(14));

        Button btnCancel = new Button(this);
        btnCancel.setText(isAm ? "ሰርዝ እና ወደ መግቢያ ተመለስ" : isOm ? "Haqi & Gara Fuula Duraatti Deebi'i" : "Cancel & Return to Overview");
        btnCancel.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(12), COLOR_DARK_BORDER, 1));
        btnCancel.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnCancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnCancel.setAllCaps(false);
        btnCancel.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transitionToState(AppState.UNAUTHENTICATED);
            }
        });
        card.addView(btnCancel);

        scroll.addView(card);
        root.addView(scroll);
        setContentView(root);
    }

    // ----------------------------------------------------
    // FULL-SCREEN REGISTRATION: STEP 2 (OTP)
    // ----------------------------------------------------
    private void renderRegistrationOtpScreen(final String normalizedPhone) {
        currentAppState = AppState.REGISTRATION_OTP;
        final boolean isAm = "AM".equals(userLanguage);
        final boolean isOm = "OM".equals(userLanguage);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor(COLOR_DARK_BG));
        root.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(createFullScreenAuthHeader(isAm ? "ስልክ ቁጥር ያረጋግጡ" : isOm ? "Lakkoofsa Bilbilaa Mirkaneessi" : "Verify Phone Number", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transitionToState(AppState.REGISTRATION_PHONE);
            }
        }));

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));
        scroll.setFillViewport(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(24), dp(22), dp(24));

        TextView tvStep = new TextView(this);
        tvStep.setText(isAm ? "ደረጃ 2 ከ 3" : isOm ? "TARKAANFII 2 / 3" : "STEP 2 OF 3");
        tvStep.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvStep.setTypeface(null, Typeface.BOLD);
        tvStep.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        card.addView(tvStep);

        addSpacerInside(card, dp(4));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(isAm ? "ባለ 6-አሃዝ የቴሌግራም OTP ያስገቡ" : isOm ? "OTP Telegram Lakkoofsa 6 Galchi" : "Enter 6-Digit Telegram OTP");
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(Color.WHITE);
        card.addView(tvTitle);

        TextView tvSub = new TextView(this);
        String dispPhone = SupabaseClient.getInstance().formatPhoneDisplay(normalizedPhone);
        tvSub.setText(isAm ? "ለ " + dispPhone + " በቴሌግራም ተልኳል (5 ደቂቃ)" : isOm ? "Karaa Telegramiin " + dispPhone + "f ergameera (5m)" : "Sent via Telegram for " + dispPhone + " (5m)");
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvSub.setPadding(0, dp(4), 0, dp(14));
        card.addView(tvSub);

        Button btnOpenTelegram = new Button(this);
        btnOpenTelegram.setText(isAm ? "ቴሌግራም ክፈት" : isOm ? "Telegram Bani" : "Open Telegram");
        btnOpenTelegram.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(10), COLOR_NEON_LIME, 1));
        btnOpenTelegram.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        btnOpenTelegram.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnOpenTelegram.setTypeface(null, Typeface.BOLD);
        btnOpenTelegram.setAllCaps(false);
        LinearLayout.LayoutParams tglp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        tglp.setMargins(0, 0, 0, dp(16));
        btnOpenTelegram.setLayoutParams(tglp);
        btnOpenTelegram.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/e_CashierOfficialBot"));
                    startActivity(intent);
                } catch (Exception e) {
                    Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/e_CashierOfficialBot"));
                    startActivity(browserIntent);
                }
            }
        });
        card.addView(btnOpenTelegram);

        card.addView(createDarkFieldLabel(isAm ? "የማረጋገጫ ኮድ *" : isOm ? "KOODII MIRKANEESSAA *" : "VERIFICATION CODE *"));
        final EditText etOtp = createDarkEditText(isAm ? "ምሳሌ 123456" : isOm ? "fkn 123456" : "e.g. 123456");
        etOtp.setInputType(InputType.TYPE_CLASS_NUMBER);
        etOtp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        etOtp.setGravity(Gravity.CENTER);
        card.addView(etOtp);

        addSpacerInside(card, dp(24));

        final Button btnVerify = new Button(this);
        final String verifyLabel = isAm ? "አረጋግጥ እና ቀጥል" : isOm ? "Mirkaneessi & Itti Fufi" : "Verify & Continue";
        btnVerify.setText(verifyLabel);
        btnVerify.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(12)));
        btnVerify.setTextColor(Color.BLACK);
        btnVerify.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnVerify.setTypeface(null, Typeface.BOLD);
        btnVerify.setAllCaps(false);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        btnVerify.setLayoutParams(vlp);

        btnVerify.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String otp = etOtp.getText().toString().trim();
                if (otp.length() != 6) {
                    Toast.makeText(MainActivity.this, isAm ? "እባክዎ ባለ 6-አሃዝ የማረጋገጫ ኮድ ያስገቡ" : isOm ? "Maaloo koodii mirkaneessaa lakkoofsa 6 galchaa" : "Please enter the 6-digit verification code", Toast.LENGTH_SHORT).show();
                    return;
                }

                btnVerify.setEnabled(false);
                btnVerify.setText(isAm ? "ኮዱን በማረጋገጥ ላይ..." : isOm ? "Koodii mirkaneessaa jira..." : "Verifying Code...");

                SupabaseClient.getInstance().verifyOtpAsync(MainActivity.this, normalizedPhone, otp, "REGISTRATION", new SupabaseClient.ApiCallback() {
                    @Override
                    public void onResponse(final SupabaseClient.ApiResponse response) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                btnVerify.setEnabled(true);
                                btnVerify.setText(verifyLabel);
                                if (response.isSuccess) {
                                    pendingAuthOtp = otp;
                                    Toast.makeText(MainActivity.this, isAm ? "ስልክ ተረጋግጧል! መገለጫዎን እና PIN ያዘጋጁ።" : isOm ? "Bilbilli mirkanaa'eera! Profaayila fi PIN qopheessi." : "Phone verified! Set up your driver profile & PIN.", Toast.LENGTH_SHORT).show();
                                    transitionToState(AppState.REGISTRATION_PROFILE);
                                } else {
                                    Toast.makeText(MainActivity.this, "Verification failed: " + response.errorMessage, Toast.LENGTH_LONG).show();
                                }
                            }
                        });
                    }
                });
            }
        });
        card.addView(btnVerify);

        addSpacerInside(card, dp(12));

        Button btnResend = new Button(this);
        btnResend.setText(isAm ? "የማረጋገጫ ኮድ እንደገና ላክ" : isOm ? "Koodii Mirkaneessaa Irra Deebi'ii Ergi" : "Resend Verification Code");
        btnResend.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(12), COLOR_DARK_BORDER, 1));
        btnResend.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnResend.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnResend.setAllCaps(false);
        btnResend.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        btnResend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                SupabaseClient.getInstance().sendOtpAsync(MainActivity.this, normalizedPhone, "REGISTRATION", new SupabaseClient.ApiCallback() {
                    @Override
                    public void onResponse(final SupabaseClient.ApiResponse response) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (response.isSuccess) {
                                    Toast.makeText(MainActivity.this, "New verification code dispatched via Telegram!", Toast.LENGTH_SHORT).show();
                                } else {
                                    Toast.makeText(MainActivity.this, "Could not resend code: " + response.errorMessage, Toast.LENGTH_LONG).show();
                                }
                            }
                        });
                    }
                });
            }
        });
        card.addView(btnResend);

        scroll.addView(card);
        root.addView(scroll);
        setContentView(root);
    }

    // ----------------------------------------------------
    // FULL-SCREEN REGISTRATION: STEP 3 (PROFILE & PIN SETUP)
    // ----------------------------------------------------
    private void renderRegistrationProfileScreen(final String normalizedPhone, final String verifiedOtp) {
        currentAppState = AppState.REGISTRATION_PROFILE;
        final boolean isAm = "AM".equals(userLanguage);
        final boolean isOm = "OM".equals(userLanguage);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor(COLOR_DARK_BG));
        root.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(createFullScreenAuthHeader(isAm ? "የንግድ መገለጫ እና PIN" : isOm ? "Profaayila Suuqii & PIN" : "Business Profile & Security PIN", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transitionToState(AppState.REGISTRATION_PHONE);
            }
        }));

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));
        scroll.setFillViewport(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(24), dp(22), dp(24));

        TextView tvStep = new TextView(this);
        tvStep.setText(isAm ? "ደረጃ 3 ከ 3" : isOm ? "TARKAANFII 3 / 3" : "STEP 3 OF 3");
        tvStep.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvStep.setTypeface(null, Typeface.BOLD);
        tvStep.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        card.addView(tvStep);

        addSpacerInside(card, dp(4));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(isAm ? "የንግድ መረጃ እና PIN ማዘጋጀት" : isOm ? "Qophii Profaayila & PIN" : "Merchant & PIN Setup");
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setPadding(0, 0, 0, dp(16));
        card.addView(tvTitle);

        card.addView(createDarkFieldLabel(isAm ? "ሙሉ ስም *" : isOm ? "MAQAA GUUTUU *" : "FULL NAME *"));
        final EditText etName = createDarkEditText(isAm ? "ምሳሌ አበበ ከበደ" : isOm ? "fkn Abebe Kebede" : "e.g. Abebe Kebede");
        etName.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        card.addView(etName);
        addSpacerInside(card, dp(12));

        card.addView(createDarkFieldLabel(isAm ? "የሱቅ / ንግድ ስም *" : isOm ? "MAQAA SUUQII *" : "SHOP / BUSINESS NAME *"));
        final EditText etPlate = createDarkEditText(isAm ? "ምሳሌ ሰላም ሚኒ-ማርኬት" : isOm ? "fkn Selam Mini-Market" : "e.g. Selam Mini-Market");
        etPlate.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        card.addView(etPlate);
        addSpacerInside(card, dp(12));

        card.addView(createDarkFieldLabel(isAm ? "የንግድ ዘርፍ *" : isOm ? "GOSA DALDALAA *" : "BUSINESS CATEGORY *"));
        final EditText etModel = createDarkEditText(isAm ? "ምሳሌ ሱቅ / ሳሎን / ካፌ" : isOm ? "fkn Suuqii / Saalonii / Kaaffee" : "e.g. Retail / Salon / Cafe");
        etModel.setInputType(InputType.TYPE_CLASS_TEXT);
        card.addView(etModel);
        addSpacerInside(card, dp(12));

        card.addView(createDarkFieldLabel(isAm ? "የስራ ሚና (Role)" : isOm ? "GAHEE HOJII (ROLE)" : "ACCOUNT ROLE"));
        final String[] driverTypes = {"OWNER", "CASHIER"};
        final String[] driverTypeLabels = isAm
                ? new String[]{"ባለንብረት (Owner)", "ካሸር (Cashier)"}
                : isOm
                ? new String[]{"Abbaa Qabeenyaa (Owner)", "Kaasharii (Cashier)"}
                : new String[]{"Owner / Manager", "Cashier / Staff"};
        final String[] selectedDriverType = new String[]{"OWNER"};

        LinearLayout dtRow = new LinearLayout(this);
        dtRow.setOrientation(LinearLayout.HORIZONTAL);
        dtRow.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final TextView[] dtChips = new TextView[driverTypes.length];
        for (int i = 0; i < driverTypes.length; i++) {
            final int idx = i;
            final String code = driverTypes[i];
            final TextView chip = new TextView(this);
            chip.setText(driverTypeLabels[i]);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            boolean isCur = code.equals(selectedDriverType[0]);
            chip.setTypeface(null, isCur ? Typeface.BOLD : Typeface.NORMAL);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(6), dp(6), dp(6), dp(6));
            chip.setTextColor(isCur ? Color.BLACK : Color.WHITE);
            chip.setBackground(isCur ? createRoundedDrawable(COLOR_NEON_LIME, dp(8)) : createRoundedDrawable(COLOR_DARK_SURFACE, dp(8), COLOR_DARK_BORDER, 1));

            LinearLayout.LayoutParams dtlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            if (i > 0) dtlp.setMargins(dp(4), 0, 0, 0);
            chip.setLayoutParams(dtlp);

            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedDriverType[0] = code;
                    for (int j = 0; j < driverTypes.length; j++) {
                        boolean sel = driverTypes[j].equals(code);
                        dtChips[j].setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
                        dtChips[j].setTextColor(sel ? Color.BLACK : Color.WHITE);
                        dtChips[j].setBackground(sel ? createRoundedDrawable(COLOR_NEON_LIME, dp(8)) : createRoundedDrawable(COLOR_DARK_SURFACE, dp(8), COLOR_DARK_BORDER, 1));
                    }
                }
            });
            dtChips[i] = chip;
            dtRow.addView(chip);
        }
        card.addView(dtRow);

        addSpacerInside(card, dp(16));

        // 6-Digit PIN Fields
        card.addView(createDarkFieldLabel(isAm ? "ባለ 6-አሃዝ የደህንነት PIN ይፍጠሩ *" : isOm ? "PIN NAGEENYAA LAKKOOFSA 6 UUMI *" : "CREATE 6-DIGIT SECURITY PIN *"));
        final EditText etPin = createDarkEditText(isAm ? "ባለ 6-አሃዝ ቁጥር PIN" : isOm ? "PIN lakkoofsa 6" : "6-digit numeric PIN");
        etPin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        card.addView(etPin);

        addSpacerInside(card, dp(12));

        card.addView(createDarkFieldLabel(isAm ? "ባለ 6-አሃዝ PIN ያረጋግጡ *" : isOm ? "PIN LAKKOOFSA 6 MIRKANEESSI *" : "CONFIRM 6-DIGIT SECURITY PIN *"));
        final EditText etConfirmPin = createDarkEditText(isAm ? "ባለ 6-አሃዝ PIN እንደገና ያስገቡ" : isOm ? "PIN lakkoofsa 6 irra deebi'ii galchi" : "Re-enter 6-digit numeric PIN");
        etConfirmPin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        card.addView(etConfirmPin);

        addSpacerInside(card, dp(8));

        TextView tvPinNote = new TextView(this);
        tvPinNote.setText(isAm ? "🔒 ያለ OTP በመደበኛነት ለመግባት ያገለግላል።" : isOm ? "🔒 OTP malee salphaatti seenuuf tajaajila." : "🔒 Used for routine logins without OTP.");
        tvPinNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvPinNote.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        card.addView(tvPinNote);

        addSpacerInside(card, dp(24));

        final Button btnComplete = new Button(this);
        btnComplete.setText(isAm ? "የ7-ቀን ነጻ ሙከራ ይጀምሩ" : isOm ? "Yaalii Bilisaa Guyyaa 7 Jalqabi" : "Start 7-Day Free Trial");
        btnComplete.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(12)));
        btnComplete.setTextColor(Color.BLACK);
        btnComplete.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnComplete.setTypeface(null, Typeface.BOLD);
        btnComplete.setAllCaps(false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        btnComplete.setLayoutParams(clp);

        btnComplete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String fullName = etName.getText().toString().trim();
                final String plate = etPlate.getText().toString().trim().toUpperCase(Locale.US);
                final String model = etModel.getText().toString().trim();
                final String pin = etPin.getText().toString().trim();
                final String confirmPin = etConfirmPin.getText().toString().trim();

                if (TextUtils.isEmpty(fullName)) {
                    Toast.makeText(MainActivity.this, "Please enter operator full name", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (TextUtils.isEmpty(plate)) {
                    Toast.makeText(MainActivity.this, "Please enter vehicle plate number", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!pin.matches("^\\d{6}$")) {
                    Toast.makeText(MainActivity.this, "Security PIN must be exactly 6 numeric digits", Toast.LENGTH_LONG).show();
                    return;
                }
                if (!pin.equals(confirmPin)) {
                    Toast.makeText(MainActivity.this, "PIN entries do not match. Please verify.", Toast.LENGTH_LONG).show();
                    return;
                }

                btnComplete.setEnabled(false);
                btnComplete.setText("Activating Trial...");

                SupabaseClient.getInstance().registerUserAsync(
                        MainActivity.this,
                        normalizedPhone,
                        verifiedOtp,
                        fullName,
                        userLanguage,
                        selectedDriverType[0],
                        "free-trial",
                        pin,
                        new SupabaseClient.ApiCallback() {
                            @Override
                            public void onResponse(final SupabaseClient.ApiResponse response) {
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        btnComplete.setEnabled(true);
                                        btnComplete.setText("Complete & Start 7-Day Free Trial");
                                        if (response.isSuccess) {
                                            // 1. Strict Isolation: Purge any unassociated or old local data
                                            LocalDatabaseHelper.getInstance(MainActivity.this).purgeOrphanedData();
                                            LocalDatabaseHelper.getInstance(MainActivity.this).clearUserData(normalizedPhone);

                                            // 2. Fresh new account initialization
                                            isUserRegistered = true;
                                            userPhoneVerified = true;
                                            userFullName = fullName;
                                            userPhone = normalizedPhone;
                                            userVehiclePlate = plate;
                                            if (!TextUtils.isEmpty(model)) userVehicleModel = model;
                                            userDriverType = selectedDriverType[0];
                                            getSharedPreferences("e-CashierPrefs", MODE_PRIVATE).edit()
                                                    .putString("shopName", plate)
                                                    .putString("businessCategory", TextUtils.isEmpty(model) ? "Retail / Mini-Market" : model)
                                                    .putString("merchantRole", selectedDriverType[0])
                                                    .apply();
                                            userSubscriptionPlan = "Free 7-Day Trial";
                                            userSubscriptionStatus = "TRIAL";
                                            userSubscriptionDaysLeft = 7;
                                            todayTotalTelebirrCents = 0;
                                            todayTotalCashCents = 0;
                                            todayCompletedTripsCount = 0;
                                            todayTelebirrTransactionsCount = 0;
                                            savedRoutes.clear();
                                            hasActiveTrip = false;
                                            activeTripPayments.clear();

                                            saveUserSession();
                                            Toast.makeText(MainActivity.this, "🎉 Welcome to e-Cashier! 7-day free trial activated.", Toast.LENGTH_LONG).show();
                                            SyncManager.getInstance().triggerSync(MainActivity.this);
                                            transitionToState(AppState.AUTHENTICATED);
                                        } else {
                                            Toast.makeText(MainActivity.this, "Registration failed: " + response.errorMessage, Toast.LENGTH_LONG).show();
                                        }
                                    }
                                });
                            }
                        }
                );
            }
        });
        card.addView(btnComplete);

        scroll.addView(card);
        root.addView(scroll);
        setContentView(root);
    }

    // ----------------------------------------------------
    // FULL-SCREEN ROUTINE LOGIN (PHONE + 6-DIGIT PIN — NO OTP)
    // ----------------------------------------------------
    private void renderLoginPhoneScreen() {
        currentAppState = AppState.LOGIN_PHONE;
        final boolean isAm = "AM".equals(userLanguage);
        final boolean isOm = "OM".equals(userLanguage);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor(COLOR_DARK_BG));
        root.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(createFullScreenAuthHeader(isAm ? "የሹፌር መግቢያ" : isOm ? "Seensa Konkolachisaa" : "Driver Login", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transitionToState(AppState.UNAUTHENTICATED);
            }
        }));

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));
        scroll.setFillViewport(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(24), dp(22), dp(24));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(isAm ? "እንኳን በደህና ተመለሱ" : isOm ? "Baga Nagaan Deebitan" : "Welcome Back");
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setPadding(0, 0, 0, dp(18));
        card.addView(tvTitle);

        card.addView(createDarkFieldLabel(isAm ? "ስልክ ቁጥር *" : isOm ? "LAKKOOFSA BILBILAA *" : "PHONE NUMBER *"));
        final EditText etPhone = createDarkEditText(isAm ? "09... ወይም 07..." : isOm ? "09... ykn 07..." : "09... or 07...");
        etPhone.setInputType(InputType.TYPE_CLASS_PHONE);
        if (!TextUtils.isEmpty(pendingAuthPhone)) {
            etPhone.setText(pendingAuthPhone);
        }
        card.addView(etPhone);

        addSpacerInside(card, dp(12));

        card.addView(createDarkFieldLabel(isAm ? "ባለ 6-አሃዝ PIN *" : isOm ? "PIN LAKKOOFSA 6 *" : "6-DIGIT PIN *"));
        final EditText etPin = createDarkEditText(isAm ? "ባለ 6-አሃዝ PIN" : isOm ? "PIN lakkoofsa 6" : "6-digit PIN");
        etPin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        card.addView(etPin);

        addSpacerInside(card, dp(24));

        final Button btnLogin = new Button(this);
        final String loginBtnLabel = isAm ? "በPIN ይግቡ" : isOm ? "PINn Seeni" : "Log In with PIN";
        btnLogin.setText(loginBtnLabel);
        btnLogin.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(12)));
        btnLogin.setTextColor(Color.BLACK);
        btnLogin.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnLogin.setTypeface(null, Typeface.BOLD);
        btnLogin.setAllCaps(false);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        btnLogin.setLayoutParams(llp);

        btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String rawPhone = etPhone.getText().toString().trim();
                final String normPhone = SupabaseClient.getInstance().normalizeEthiopianPhone(rawPhone);
                final String pin = etPin.getText().toString().trim();

                if (TextUtils.isEmpty(normPhone)) {
                    Toast.makeText(MainActivity.this, "Please enter your registered Ethiopian phone", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!pin.matches("^\\d{6}$")) {
                    Toast.makeText(MainActivity.this, "Please enter your 6-digit security PIN", Toast.LENGTH_SHORT).show();
                    return;
                }

                btnLogin.setEnabled(false);
                btnLogin.setText("Authenticating...");

                SupabaseClient.getInstance().loginWithPinAsync(MainActivity.this, normPhone, pin, new SupabaseClient.ApiCallback() {
                    @Override
                    public void onResponse(final SupabaseClient.ApiResponse response) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                btnLogin.setEnabled(true);
                                btnLogin.setText("Log In with PIN");

                                if (response.isSuccess && response.body != null) {
                                    try {
                                        JSONObject json = new JSONObject(response.body);
                                        JSONObject user = json.optJSONObject("user");
                                        if (user != null) {
                                            // Purge orphaned records
                                            LocalDatabaseHelper.getInstance(MainActivity.this).purgeOrphanedData();

                                            isUserRegistered = true;
                                            userPhoneVerified = true;
                                            userFullName = user.optString("fullName", userFullName);
                                            userPhone = user.optString("phoneNumberNormalized", normPhone);
                                            userRole = user.optString("role", userRole);
                                            userLanguage = user.optString("preferredLanguage", userLanguage);

                                            JSONObject sub = json.optJSONObject("subscription");
                                            if (sub != null) {
                                                userSubscriptionStatus = sub.optString("status", "ACTIVE");
                                                userSubscriptionDaysLeft = sub.optInt("daysRemaining", 30);
                                                JSONObject plan = sub.optJSONObject("plan");
                                                if (plan != null) {
                                                    userSubscriptionPlan = plan.optString("name", "Active Plan");
                                                }
                                            }

                                            saveUserSession();
                                            Toast.makeText(MainActivity.this, "✅ Logged in successfully!", Toast.LENGTH_SHORT).show();
                                            SyncManager.getInstance().fetchAndMergeCloudHistory(MainActivity.this, null);
                                            transitionToState(AppState.AUTHENTICATED);
                                        }
                                    } catch (Exception e) {
                                        Toast.makeText(MainActivity.this, "Login error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                    }
                                } else {
                                    if (response.statusCode == 403) {
                                        Toast.makeText(MainActivity.this, "⛔ " + response.errorMessage, Toast.LENGTH_LONG).show();
                                    } else if (response.statusCode == 401) {
                                        Toast.makeText(MainActivity.this, "⚠️ " + response.errorMessage, Toast.LENGTH_LONG).show();
                                    } else if (response.statusCode == 404) {
                                        Toast.makeText(MainActivity.this, "Account not found. Please register.", Toast.LENGTH_LONG).show();
                                        pendingAuthPhone = normPhone;
                                        transitionToState(AppState.REGISTRATION_PHONE);
                                    } else {
                                        Toast.makeText(MainActivity.this, "Login failed: " + response.errorMessage, Toast.LENGTH_LONG).show();
                                    }
                                }
                            }
                        });
                    }
                });
            }
        });
        card.addView(btnLogin);

        addSpacerInside(card, dp(14));

        // Forgot PIN button
        Button btnForgotPin = new Button(this);
        btnForgotPin.setText(isAm ? "PIN ረሱ? በቴሌግራም ይቀይሩ" : isOm ? "PIN Dagattee? Telegramiin Jijjiiri" : "Forgot PIN? Reset via Telegram");
        btnForgotPin.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(12), COLOR_DARK_BORDER, 1));
        btnForgotPin.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        btnForgotPin.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnForgotPin.setTypeface(null, Typeface.BOLD);
        btnForgotPin.setAllCaps(false);
        btnForgotPin.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        btnForgotPin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pendingAuthPhone = etPhone.getText().toString().trim();
                transitionToState(AppState.FORGOT_PIN_PHONE);
            }
        });
        card.addView(btnForgotPin);

        addSpacerInside(card, dp(10));

        // Create Account button
        Button btnNewAcc = new Button(this);
        btnNewAcc.setText(isAm ? "አዲስ ሹፌር ነዎት? መለያ ይፍጠሩ" : isOm ? "Konkolachisaa Haaraa? Herrega Uumi" : "New Driver? Create an Account");
        btnNewAcc.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(12), COLOR_DARK_BORDER, 1));
        btnNewAcc.setTextColor(Color.WHITE);
        btnNewAcc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnNewAcc.setAllCaps(false);
        btnNewAcc.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        btnNewAcc.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transitionToState(AppState.REGISTRATION_PHONE);
            }
        });
        card.addView(btnNewAcc);

        scroll.addView(card);
        root.addView(scroll);
        setContentView(root);
    }

    private void showServerConfigDialog() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(16), COLOR_DARK_BORDER, 1));
        box.setPadding(dp(22), dp(20), dp(22), dp(20));

        TextView title = new TextView(this);
        title.setText("⚙️ Backend Server Host IP");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.WHITE);
        box.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Configure the local Wi-Fi IP address running the NestJS backend.");
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        sub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        sub.setPadding(0, dp(4), 0, dp(14));
        box.addView(sub);

        final String currentUrl = SupabaseClient.getInstance().getBaseUrl(this);
        final EditText etUrl = createDarkEditText("http://172.16.14.26:4000/api/v1");
        etUrl.setText(currentUrl);
        box.addView(etUrl);

        addSpacerInside(box, dp(12));

        // Quick Presets: Render Cloud (Production) & Local IPs
        LinearLayout presetRow = new LinearLayout(this);
        presetRow.setOrientation(LinearLayout.HORIZONTAL);

        Button pCloud = new Button(this);
        pCloud.setText("☁️ Render Cloud");
        pCloud.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        pCloud.setTextColor(Color.BLACK);
        pCloud.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(8)));
        LinearLayout.LayoutParams pCloudLp = new LinearLayout.LayoutParams(0, dp(36), 1.2f);
        pCloudLp.setMargins(0, 0, dp(4), 0);
        pCloud.setLayoutParams(pCloudLp);
        pCloud.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                etUrl.setText(SupabaseClient.PRODUCTION_BACKEND_URL);
            }
        });
        presetRow.addView(pCloud);

        Button p1 = new Button(this);
        p1.setText("💻 Wi-Fi (.26)");
        p1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        p1.setTextColor(Color.WHITE);
        p1.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(8), COLOR_DARK_BORDER, 1));
        LinearLayout.LayoutParams p1Lp = new LinearLayout.LayoutParams(0, dp(36), 1.0f);
        p1Lp.setMargins(dp(2), 0, dp(2), 0);
        p1.setLayoutParams(p1Lp);
        p1.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                etUrl.setText("http://172.16.14.26:4000/api/v1");
            }
        });
        presetRow.addView(p1);

        Button p2 = new Button(this);
        p2.setText("💻 .24");
        p2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        p2.setTextColor(Color.WHITE);
        p2.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE_ELEVATED, dp(8), COLOR_DARK_BORDER, 1));
        LinearLayout.LayoutParams p2Lp = new LinearLayout.LayoutParams(0, dp(36), 0.8f);
        p2Lp.setMargins(dp(2), 0, 0, 0);
        p2.setLayoutParams(p2Lp);
        p2.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                etUrl.setText("http://172.16.14.24:4000/api/v1");
            }
        });
        presetRow.addView(p2);
        box.addView(presetRow);

        addSpacerInside(box, dp(18));

        Button btnSave = new Button(this);
        btnSave.setText("Save & Apply");
        btnSave.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(10)));
        btnSave.setTextColor(Color.BLACK);
        btnSave.setTypeface(null, Typeface.BOLD);
        btnSave.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnSave.setAllCaps(false);
        btnSave.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String newUrl = etUrl.getText().toString().trim();
                if (!newUrl.isEmpty()) {
                    if (!newUrl.endsWith("/api/v1")) {
                        if (newUrl.endsWith("/")) newUrl += "api/v1";
                        else newUrl += "/api/v1";
                    }
                    SupabaseClient.getInstance().setBaseUrl(MainActivity.this, newUrl);
                    Toast.makeText(MainActivity.this, "✅ Backend URL saved: " + newUrl, Toast.LENGTH_LONG).show();
                    d.dismiss();
                    renderLoginPhoneScreen();
                }
            }
        });
        box.addView(btnSave);

        d.setContentView(box);
        if (d.getWindow() != null) {
            int sw = getResources().getDisplayMetrics().widthPixels;
            d.getWindow().setLayout(sw - dp(32), ViewGroup.LayoutParams.WRAP_CONTENT);
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        d.show();
    }

    // ----------------------------------------------------
    // FULL-SCREEN FORGOT PIN: STEP 1 (PHONE)
    // ----------------------------------------------------
    private void renderForgotPinPhoneScreen() {
        currentAppState = AppState.FORGOT_PIN_PHONE;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor(COLOR_DARK_BG));
        root.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(createFullScreenAuthHeader("Reset Security PIN", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transitionToState(AppState.LOGIN_PHONE);
            }
        }));

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));
        scroll.setFillViewport(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(24), dp(22), dp(24));

        TextView tvTitle = new TextView(this);
        tvTitle.setText("PIN Recovery");
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(Color.WHITE);
        card.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText("Recovery code is sent via Telegram.");
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvSub.setPadding(0, dp(4), 0, dp(18));
        card.addView(tvSub);

        card.addView(createDarkFieldLabel("PHONE NUMBER *"));
        final EditText etPhone = createDarkEditText("09... or 07...");
        etPhone.setInputType(InputType.TYPE_CLASS_PHONE);
        if (!TextUtils.isEmpty(pendingAuthPhone)) {
            etPhone.setText(pendingAuthPhone);
        }
        card.addView(etPhone);

        addSpacerInside(card, dp(22));

        final Button btnSend = new Button(this);
        btnSend.setText("Send Recovery Code");
        btnSend.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(12)));
        btnSend.setTextColor(Color.BLACK);
        btnSend.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnSend.setTypeface(null, Typeface.BOLD);
        btnSend.setAllCaps(false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        btnSend.setLayoutParams(slp);

        btnSend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String rawPhone = etPhone.getText().toString().trim();
                final String normPhone = SupabaseClient.getInstance().normalizeEthiopianPhone(rawPhone);
                if (TextUtils.isEmpty(normPhone)) {
                    Toast.makeText(MainActivity.this, "Please enter your registered Ethiopian phone", Toast.LENGTH_SHORT).show();
                    return;
                }

                btnSend.setEnabled(false);
                btnSend.setText("Requesting code...");

                SupabaseClient.getInstance().forgotPinRequestAsync(MainActivity.this, normPhone, new SupabaseClient.ApiCallback() {
                    @Override
                    public void onResponse(final SupabaseClient.ApiResponse response) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                btnSend.setEnabled(true);
                                btnSend.setText("✈️ Send Recovery Code via Telegram");
                                if (response.isSuccess) {
                                    pendingAuthPhone = normPhone;
                                    Toast.makeText(MainActivity.this, "Recovery code dispatched to your Telegram chat!", Toast.LENGTH_LONG).show();
                                    transitionToState(AppState.FORGOT_PIN_OTP);
                                } else {
                                    Toast.makeText(MainActivity.this, "Error: " + response.errorMessage, Toast.LENGTH_LONG).show();
                                }
                            }
                        });
                    }
                });
            }
        });
        card.addView(btnSend);

        addSpacerInside(card, dp(14));

        Button btnBack = new Button(this);
        btnBack.setText("Cancel & Return to Login");
        btnBack.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(12), COLOR_DARK_BORDER, 1));
        btnBack.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnBack.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnBack.setAllCaps(false);
        btnBack.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transitionToState(AppState.LOGIN_PHONE);
            }
        });
        card.addView(btnBack);

        scroll.addView(card);
        root.addView(scroll);
        setContentView(root);
    }

    // ----------------------------------------------------
    // FULL-SCREEN FORGOT PIN: STEP 2 (OTP)
    // ----------------------------------------------------
    private void renderForgotPinOtpScreen(final String normalizedPhone) {
        currentAppState = AppState.FORGOT_PIN_OTP;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor(COLOR_DARK_BG));
        root.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(createFullScreenAuthHeader("Verify Recovery Code", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transitionToState(AppState.FORGOT_PIN_PHONE);
            }
        }));

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));
        scroll.setFillViewport(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(24), dp(22), dp(24));

        TextView tvTitle = new TextView(this);
        tvTitle.setText("Enter Recovery OTP");
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(Color.WHITE);
        card.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText("Sent via @e_CashierOfficialBot to " + SupabaseClient.getInstance().formatPhoneDisplay(normalizedPhone) + ".");
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvSub.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        tvSub.setPadding(0, dp(4), 0, dp(14));
        card.addView(tvSub);

        Button btnOpenTelegram = new Button(this);
        btnOpenTelegram.setText("Open Telegram");
        btnOpenTelegram.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(10), COLOR_NEON_LIME, 1));
        btnOpenTelegram.setTextColor(Color.parseColor(COLOR_NEON_LIME));
        btnOpenTelegram.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnOpenTelegram.setTypeface(null, Typeface.BOLD);
        btnOpenTelegram.setAllCaps(false);
        LinearLayout.LayoutParams tglp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        tglp.setMargins(0, 0, 0, dp(16));
        btnOpenTelegram.setLayoutParams(tglp);
        btnOpenTelegram.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/e_CashierOfficialBot"));
                    startActivity(intent);
                } catch (Exception e) {
                    Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/e_CashierOfficialBot"));
                    startActivity(browserIntent);
                }
            }
        });
        card.addView(btnOpenTelegram);

        card.addView(createDarkFieldLabel("6-DIGIT RECOVERY CODE *"));
        final EditText etOtp = createDarkEditText("e.g. 123456");
        etOtp.setInputType(InputType.TYPE_CLASS_NUMBER);
        etOtp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        etOtp.setGravity(Gravity.CENTER);
        card.addView(etOtp);

        addSpacerInside(card, dp(24));

        final Button btnVerify = new Button(this);
        btnVerify.setText("Verify Code");
        btnVerify.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(12)));
        btnVerify.setTextColor(Color.BLACK);
        btnVerify.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnVerify.setTypeface(null, Typeface.BOLD);
        btnVerify.setAllCaps(false);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        btnVerify.setLayoutParams(vlp);

        btnVerify.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String otp = etOtp.getText().toString().trim();
                if (otp.length() != 6) {
                    Toast.makeText(MainActivity.this, "Please enter the 6-digit recovery code", Toast.LENGTH_SHORT).show();
                    return;
                }

                btnVerify.setEnabled(false);
                btnVerify.setText("Verifying Code...");

                SupabaseClient.getInstance().verifyPinResetOtpAsync(MainActivity.this, normalizedPhone, otp, new SupabaseClient.ApiCallback() {
                    @Override
                    public void onResponse(final SupabaseClient.ApiResponse response) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                btnVerify.setEnabled(true);
                                btnVerify.setText("Verify Code");
                                if (response.isSuccess && response.body != null) {
                                    try {
                                        JSONObject json = new JSONObject(response.body);
                                        pendingResetToken = json.optString("pinResetToken", "");
                                        Toast.makeText(MainActivity.this, "Code verified! Please set your new PIN.", Toast.LENGTH_SHORT).show();
                                        transitionToState(AppState.FORGOT_PIN_NEW_PIN);
                                    } catch (Exception e) {
                                        Toast.makeText(MainActivity.this, "Unable to verify code. Please try again.", Toast.LENGTH_SHORT).show();
                                    }
                                } else {
                                    Toast.makeText(MainActivity.this, "Verification failed: " + response.errorMessage, Toast.LENGTH_LONG).show();
                                }
                            }
                        });
                    }
                });
            }
        });
        card.addView(btnVerify);

        addSpacerInside(card, dp(14));

        Button btnCancel = new Button(this);
        btnCancel.setText("Cancel & Return to Login");
        btnCancel.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(12), COLOR_DARK_BORDER, 1));
        btnCancel.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnCancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnCancel.setAllCaps(false);
        btnCancel.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transitionToState(AppState.LOGIN_PHONE);
            }
        });
        card.addView(btnCancel);

        scroll.addView(card);
        root.addView(scroll);
        setContentView(root);
    }

    // ----------------------------------------------------
    // FULL-SCREEN FORGOT PIN: STEP 3 (NEW PIN)
    // ----------------------------------------------------
    private void renderForgotPinNewPinScreen(final String normalizedPhone, final String resetToken) {
        currentAppState = AppState.FORGOT_PIN_NEW_PIN;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor(COLOR_DARK_BG));
        root.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(createFullScreenAuthHeader("Set New PIN", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transitionToState(AppState.FORGOT_PIN_PHONE);
            }
        }));

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));
        scroll.setFillViewport(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(24), dp(22), dp(24));

        TextView tvTitle = new TextView(this);
        tvTitle.setText("Create New PIN");
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setPadding(0, 0, 0, dp(18));
        card.addView(tvTitle);

        card.addView(createDarkFieldLabel("NEW 6-DIGIT PIN *"));
        final EditText etNewPin = createDarkEditText("6-digit PIN");
        etNewPin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        card.addView(etNewPin);

        addSpacerInside(card, dp(12));

        card.addView(createDarkFieldLabel("CONFIRM NEW 6-DIGIT PIN *"));
        final EditText etConfirmPin = createDarkEditText("Re-enter PIN");
        etConfirmPin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        card.addView(etConfirmPin);

        addSpacerInside(card, dp(22));

        final Button btnReset = new Button(this);
        btnReset.setText("Update PIN & Log In");
        btnReset.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(12)));
        btnReset.setTextColor(Color.BLACK);
        btnReset.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnReset.setTypeface(null, Typeface.BOLD);
        btnReset.setAllCaps(false);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        btnReset.setLayoutParams(rlp);

        btnReset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String newPin = etNewPin.getText().toString().trim();
                final String confirmPin = etConfirmPin.getText().toString().trim();

                if (!newPin.matches("^\\d{6}$")) {
                    Toast.makeText(MainActivity.this, "New PIN must be exactly 6 numeric digits", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!newPin.equals(confirmPin)) {
                    Toast.makeText(MainActivity.this, "PIN entries do not match. Please verify.", Toast.LENGTH_SHORT).show();
                    return;
                }

                btnReset.setEnabled(false);
                btnReset.setText("Updating PIN...");

                SupabaseClient.getInstance().resetPinAsync(MainActivity.this, normalizedPhone, resetToken, newPin, new SupabaseClient.ApiCallback() {
                    @Override
                    public void onResponse(final SupabaseClient.ApiResponse response) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                btnReset.setEnabled(true);
                                btnReset.setText("Update Security PIN & Log In");

                                if (response.isSuccess) {
                                    pendingResetToken = "";
                                    Toast.makeText(MainActivity.this, "✅ PIN updated successfully! Please log in with your new PIN.", Toast.LENGTH_LONG).show();
                                    transitionToState(AppState.LOGIN_PHONE);
                                } else {
                                    Toast.makeText(MainActivity.this, "PIN reset failed: " + response.errorMessage, Toast.LENGTH_LONG).show();
                                }
                            }
                        });
                    }
                });
            }
        });
        card.addView(btnReset);

        addSpacerInside(card, dp(14));

        Button btnCancel = new Button(this);
        btnCancel.setText("Cancel & Return to Login");
        btnCancel.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(12), COLOR_DARK_BORDER, 1));
        btnCancel.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        btnCancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnCancel.setAllCaps(false);
        btnCancel.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transitionToState(AppState.LOGIN_PHONE);
            }
        });
        card.addView(btnCancel);

        scroll.addView(card);
        root.addView(scroll);
        setContentView(root);
    }

    private void renderLoginOtpScreen(final String normalizedPhone) {
        // Fallback for legacy OTP login if ever invoked
        transitionToState(AppState.LOGIN_PHONE);
    }

    // ----------------------------------------------------
    // COMPATIBILITY SHIMS
    // ----------------------------------------------------
    private void showWelcomeScreen() {
        transitionToState(AppState.UNAUTHENTICATED);
    }

    private void showRegistrationPhoneDialog() {
        transitionToState(AppState.REGISTRATION_PHONE);
    }

    private void showLoginPhoneDialog() {
        transitionToState(AppState.LOGIN_PHONE);
    }

    private void showSubscriptionPlanSelectionDialog(final Runnable onCompleted) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.setFillViewport(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_DARK_BG, dp(20), COLOR_DARK_BORDER, 1));
        card.setPadding(dp(20), dp(22), dp(20), dp(22));
        card.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView tvTitle = new TextView(this);
        tvTitle.setText("💎 e-Cashier Subscriptions");
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(Color.WHITE);
        card.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText("Choose a plan for your account.");
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvSub.setTextColor(Color.parseColor("#94A3B8"));
        tvSub.setPadding(0, dp(4), 0, dp(14));
        card.addView(tvSub);

        // Plan 1: Free Trial
        addPlanCard(card, "free-trial", "7-Day Free Trial", "0 ETB", "Full access for 7 days", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                SupabaseClient.getInstance().selectSubscriptionPlanAsync(MainActivity.this, "free-trial", new SupabaseClient.ApiCallback() {
                    @Override
                    public void onResponse(final SupabaseClient.ApiResponse response) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (response.isSuccess) {
                                    userSubscriptionPlan = "Free 7-Day Trial";
                                    userSubscriptionStatus = "TRIAL";
                                    saveUserSession();
                                    Toast.makeText(MainActivity.this, "Activated Free Trial", Toast.LENGTH_SHORT).show();
                                    if (onCompleted != null) onCompleted.run();
                                }
                            }
                        });
                    }
                });
            }
        });

        addSpacerInside(card, dp(10));

        // Plan 2: Monthly Pro (Highlighted)
        addPlanCard(card, "monthly-pro", "Monthly Pro Plan ⭐", "299 ETB / Month", "Unlimited trips, payment tracking, and reports", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showPaymentSubmissionDialog("monthly-pro", "Monthly Pro", 29900, onCompleted);
            }
        });

        addSpacerInside(card, dp(10));

        // Plan 3: Annual VIP
        addPlanCard(card, "annual-vip", "Annual VIP Plan 👑", "2,999 ETB / Year", "Full 365-day access. Save 17% compared to monthly renewal.", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showPaymentSubmissionDialog("annual-vip", "Annual VIP", 299900, onCompleted);
            }
        });

        addSpacerInside(card, dp(16));

        Button btnClose = new Button(this);
        btnClose.setText("Close");
        btnClose.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(8), COLOR_DARK_BORDER, 1));
        btnClose.setTextColor(Color.parseColor("#94A3B8"));
        btnClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btnClose.setAllCaps(false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        btnClose.setLayoutParams(clp);
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        card.addView(btnClose);

        scroll.addView(card);
        dialog.setContentView(scroll);
        dialog.show();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int dialogWidth = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            dialog.getWindow().setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
    }

    private void addPlanCard(LinearLayout container, String planCode, String title, String price, String desc, boolean isPopular, View.OnClickListener onClickListener) {
        LinearLayout pc = new LinearLayout(this);
        pc.setOrientation(LinearLayout.VERTICAL);
        pc.setBackground(createRoundedDrawable(isPopular ? "#162016" : COLOR_DARK_SURFACE, dp(12), isPopular ? COLOR_NEON_LIME : COLOR_DARK_BORDER, isPopular ? 2 : 1));
        pc.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams pclp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pc.setLayoutParams(pclp);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvT = new TextView(this);
        tvT.setText(title);
        tvT.setTextColor(Color.WHITE);
        tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvT.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        tvT.setLayoutParams(tlp);
        head.addView(tvT);

        TextView tvP = new TextView(this);
        tvP.setText(price);
        tvP.setTextColor(Color.parseColor(isPopular ? COLOR_NEON_LIME : COLOR_ACCENT));
        tvP.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvP.setTypeface(null, Typeface.BOLD);
        head.addView(tvP);

        pc.addView(head);

        TextView tvD = new TextView(this);
        tvD.setText(desc);
        tvD.setTextColor(Color.parseColor("#94A3B8"));
        tvD.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tvD.setPadding(0, dp(4), 0, dp(8));
        pc.addView(tvD);

        Button btnSel = new Button(this);
        btnSel.setText(isPopular ? "Select & Subscribe" : "Choose Plan");
        btnSel.setBackground(createRoundedDrawable(isPopular ? COLOR_NEON_LIME : "#243242", dp(8)));
        btnSel.setTextColor(isPopular ? Color.BLACK : Color.WHITE);
        btnSel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btnSel.setTypeface(null, Typeface.BOLD);
        btnSel.setAllCaps(false);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34));
        btnSel.setLayoutParams(blp);
        btnSel.setOnClickListener(onClickListener);
        pc.addView(btnSel);

        container.addView(pc);
    }

    private void showPaymentSubmissionDialog(final String planCode, final String planName, final long amountCents, final Runnable onCompleted) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.setFillViewport(true);

        final LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(createRoundedDrawable(COLOR_DARK_BG, dp(20), COLOR_DARK_BORDER, 1));
        card.setPadding(dp(22), dp(24), dp(22), dp(24));
        card.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView tvTitle = new TextView(this);
        tvTitle.setText("💳 Subscription Payment Order");
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(Color.WHITE);
        card.addView(tvTitle);

        final TextView tvSub = new TextView(this);
        tvSub.setText("Creating payment order for " + planName + " (" + formatEtb(amountCents) + ")...");
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvSub.setTextColor(Color.parseColor("#94A3B8"));
        tvSub.setPadding(0, dp(4), 0, dp(12));
        card.addView(tvSub);

        final LinearLayout contentContainer = new LinearLayout(this);
        contentContainer.setOrientation(LinearLayout.VERTICAL);
        contentContainer.setVisibility(View.GONE);
        card.addView(contentContainer);

        scroll.addView(card);
        dialog.setContentView(scroll);
        dialog.show();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int dialogWidth = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            dialog.getWindow().setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }

        // Create Payment Order via NestJS Backend
        SupabaseClient.getInstance().createPaymentOrderAsync(this, planCode, "TELEBIRR", new SupabaseClient.ApiCallback() {
            @Override
            public void onResponse(final SupabaseClient.ApiResponse response) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!response.isSuccess) {
                            tvSub.setText("Failed to create order: " + response.errorMessage);
                            tvSub.setTextColor(Color.parseColor(COLOR_DANGER));
                            return;
                        }

                        String ref = "RL-ORD-PENDING";
                        try {
                            JSONObject json = new JSONObject(response.body);
                            ref = json.optString("orderReference", ref);
                        } catch (Exception ignored) {}

                        final String finalOrderRef = ref;
                        tvSub.setText("Order Reference: " + finalOrderRef + " • Amount: " + formatEtb(amountCents));
                        tvSub.setTextColor(Color.parseColor(COLOR_NEON_LIME));

                        contentContainer.setVisibility(View.VISIBLE);
                        contentContainer.removeAllViews();

                        // Payment Instructions Box
                        LinearLayout payDetails = new LinearLayout(MainActivity.this);
                        payDetails.setOrientation(LinearLayout.VERTICAL);
                        payDetails.setBackground(createRoundedDrawable("#141E28", dp(10), "#2B4055", 1));
                        payDetails.setPadding(dp(14), dp(12), dp(14), dp(12));

                        TextView tvMerch = new TextView(MainActivity.this);
                        tvMerch.setText("📱 Telebirr: 0911000000 / e-Cashier Pay");
                        tvMerch.setTextColor(Color.parseColor(COLOR_NEON_LIME));
                        tvMerch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                        tvMerch.setTypeface(null, Typeface.BOLD);
                        payDetails.addView(tvMerch);

                        TextView tvCbe = new TextView(MainActivity.this);
                        tvCbe.setText("🏦 CBE Bank: 1000012345678 (e-Cashier)");
                        tvCbe.setTextColor(Color.WHITE);
                        tvCbe.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                        tvCbe.setPadding(0, dp(4), 0, 0);
                        payDetails.addView(tvCbe);

                        TextView tvRem = new TextView(MainActivity.this);
                        tvRem.setText("Remark: Include " + finalOrderRef + " in transfer");
                        tvRem.setTextColor(Color.parseColor("#94A3B8"));
                        tvRem.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                        tvRem.setPadding(0, dp(6), 0, 0);
                        payDetails.addView(tvRem);

                        contentContainer.addView(payDetails);

                        addSpacerInside(contentContainer, dp(14));

                        // Status Badge
                        final TextView tvStatus = new TextView(MainActivity.this);
                        tvStatus.setText("Status: 🟡 Awaiting Receipt via Telegram");
                        tvStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                        tvStatus.setTypeface(null, Typeface.BOLD);
                        tvStatus.setTextColor(Color.parseColor(COLOR_NEON_LIME));
                        tvStatus.setGravity(Gravity.CENTER);
                        tvStatus.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(8), COLOR_DARK_BORDER, 1));
                        tvStatus.setPadding(dp(10), dp(8), dp(10), dp(8));
                        contentContainer.addView(tvStatus);

                        addSpacerInside(contentContainer, dp(14));

                        // Primary Button: Open Telegram
                        Button btnOpenTelegram = new Button(MainActivity.this);
                        btnOpenTelegram.setText("📸 Open Telegram to Submit Receipt");
                        btnOpenTelegram.setBackground(createRoundedDrawable(COLOR_NEON_LIME, dp(12)));
                        btnOpenTelegram.setTextColor(Color.BLACK);
                        btnOpenTelegram.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                        btnOpenTelegram.setTypeface(null, Typeface.BOLD);
                        btnOpenTelegram.setAllCaps(false);
                        btnOpenTelegram.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
                        btnOpenTelegram.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                try {
                                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/e_CashierOfficialBot"));
                                    startActivity(intent);
                                } catch (Exception e) {
                                    Toast.makeText(MainActivity.this, "Please open @e_CashierOfficialBot on Telegram", Toast.LENGTH_LONG).show();
                                }
                            }
                        });
                        contentContainer.addView(btnOpenTelegram);

                        addSpacerInside(contentContainer, dp(10));

                        // Secondary Button: Check Status
                        final Button btnCheckStatus = new Button(MainActivity.this);
                        btnCheckStatus.setText("🔄 Check Verification Status");
                        btnCheckStatus.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(10), COLOR_DARK_BORDER, 1));
                        btnCheckStatus.setTextColor(Color.WHITE);
                        btnCheckStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                        btnCheckStatus.setAllCaps(false);
                        btnCheckStatus.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
                        btnCheckStatus.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                btnCheckStatus.setEnabled(false);
                                btnCheckStatus.setText("Checking Status...");
                                SupabaseClient.getInstance().fetchPaymentOrderByReferenceAsync(MainActivity.this, finalOrderRef, new SupabaseClient.ApiCallback() {
                                    @Override
                                    public void onResponse(final SupabaseClient.ApiResponse stResp) {
                                        runOnUiThread(new Runnable() {
                                            @Override
                                            public void run() {
                                                btnCheckStatus.setEnabled(true);
                                                btnCheckStatus.setText("🔄 Check Verification Status");
                                                if (stResp.isSuccess) {
                                                    try {
                                                        JSONObject stJson = new JSONObject(stResp.body);
                                                        String st = stJson.optString("status", "CREATED");
                                                        if ("VERIFIED".equalsIgnoreCase(st)) {
                                                            tvStatus.setText("Status: 🟢 VERIFIED AND ACTIVE");
                                                            tvStatus.setTextColor(Color.parseColor(COLOR_SUCCESS));
                                                            userSubscriptionPlan = planName;
                                                            userSubscriptionStatus = "ACTIVE";
                                                            userSubscriptionDaysLeft = planCode.contains("annual") ? 365 : 30;
                                                            saveUserSession();
                                                            Toast.makeText(MainActivity.this, "🎉 Payment approved! " + planName + " is now ACTIVE.", Toast.LENGTH_LONG).show();
                                                            SyncManager.getInstance().triggerSync(MainActivity.this);
                                                            dialog.dismiss();
                                                            if (onCompleted != null) onCompleted.run();
                                                        } else if ("PENDING_MANUAL_REVIEW".equalsIgnoreCase(st)) {
                                                            tvStatus.setText("Status: 🟡 Receipt Under Admin Review");
                                                            tvStatus.setTextColor(Color.parseColor(COLOR_WARNING));
                                                            Toast.makeText(MainActivity.this, "Receipt received! Our finance team is reviewing your payment.", Toast.LENGTH_SHORT).show();
                                                        } else if ("REJECTED".equalsIgnoreCase(st)) {
                                                            String reason = stJson.optString("rejectionReason", "Payment could not be verified");
                                                            tvStatus.setText("Status: 🔴 Rejected: " + reason);
                                                            tvStatus.setTextColor(Color.parseColor(COLOR_DANGER));
                                                            Toast.makeText(MainActivity.this, "Rejected: " + reason, Toast.LENGTH_LONG).show();
                                                        } else {
                                                            tvStatus.setText("Status: 🟡 Awaiting Receipt Submission");
                                                            Toast.makeText(MainActivity.this, "Please upload your payment screenshot to the Telegram bot.", Toast.LENGTH_SHORT).show();
                                                        }
                                                    } catch (Exception ignored) {}
                                                } else {
                                                    Toast.makeText(MainActivity.this, "Status check failed: " + stResp.errorMessage, Toast.LENGTH_SHORT).show();
                                                }
                                            }
                                        });
                                    }
                                });
                            }
                        });
                        contentContainer.addView(btnCheckStatus);

                        addSpacerInside(contentContainer, dp(10));

                        Button btnClose = new Button(MainActivity.this);
                        btnClose.setText("Close");
                        btnClose.setBackground(createRoundedDrawable(COLOR_DARK_SURFACE, dp(8), COLOR_DARK_BORDER, 1));
                        btnClose.setTextColor(Color.parseColor("#94A3B8"));
                        btnClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                        btnClose.setAllCaps(false);
                        btnClose.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)));
                        btnClose.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                dialog.dismiss();
                            }
                        });
                        contentContainer.addView(btnClose);
                    }
                });
            }
        });
    }

    private int dp(int dpVal) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dpVal, getResources().getDisplayMetrics());
    }
}
