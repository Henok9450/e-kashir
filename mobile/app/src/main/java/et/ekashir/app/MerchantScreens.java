package et.ekashir.app;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Modular Merchant UI Screens for e-ካሸር (e-Cashier).
 * Provides:
 * - Tab 0: Always-On Daily Register Overview (Net Revenue, Gross Sales, Expenses, Cash vs Digital by Provider)
 * - Tab 1: Activity / Ledger (Date range, Provider, Credit/Debit filters, Search)
 * - Tab 2: Quick Entry (+ Cash Sale, + Expense/Supplier Payout, Paste SMS)
 * - Tab 3: Reports (Daily & Period P&L, Per-Provider Settlement, Shareable Closing Summary)
 * - Tab 4: Settings & Custom SMS Rules (Business Profile, Voice Alerts, Rule Builder/Tester)
 */
public class MerchantScreens {

    public interface Callbacks {
        void onRefreshUi();
        void onSwitchTab(int tabIndex);
        void onLanguageChanged(String newLang);
        void onProfileUpdated();
    }

    public static class ActivityFilterState {
        public String datePreset = "TODAY"; // TODAY, YESTERDAY, WEEK, MONTH, CUSTOM
        public long customStartMs = 0L;
        public long customEndMs = 0L;
        public String providerFilter = "ALL";
        public String directionFilter = "ALL"; // ALL, CREDIT, DEBIT
        public String searchQuery = "";
    }

    private static final String C_PRIMARY = "#0B192C";
    private static final String C_SURFACE = "#13263E";
    private static final String C_CARD = "#1A324F";
    private static final String C_BORDER = "#294668";
    private static final String C_ACCENT = "#00E676";
    private static final String C_LIME = "#A3E635";
    private static final String C_RED = "#FF5252";
    private static final String C_AMBER = "#FFB300";
    private static final String C_TEXT = "#F8FAFC";
    private static final String C_MUTED = "#94A3B8";

    private static int dp(Context ctx, int dp) {
        return (int) (dp * ctx.getResources().getDisplayMetrics().density);
    }

    private static GradientDrawable roundedBg(Context ctx, String hexBg, int radiusDp, String hexBorder, int borderDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(hexBg));
        gd.setCornerRadius(dp(ctx, radiusDp));
        if (hexBorder != null && borderDp > 0) {
            gd.setStroke(dp(ctx, borderDp), Color.parseColor(hexBorder));
        }
        return gd;
    }

    private static TextView makeText(Context ctx, String text, int sp, String colorHex, boolean bold) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(Color.parseColor(colorHex));
        if (bold) tv.setTypeface(null, Typeface.BOLD);
        return tv;
    }

    private static Button makeBtn(Context ctx, String text, String bgHex, String textHex) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.parseColor(textHex));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setTypeface(null, Typeface.BOLD);
        b.setBackground(roundedBg(ctx, bgHex, 12, null, 0));
        b.setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 10));
        return b;
    }

    // =========================================================================
    // TAB 0: OVERVIEW (ALWAYS-ON DAILY REGISTER)
    // =========================================================================
    public static void renderOverview(final Context ctx, LinearLayout container,
                                      final String userPhone, final String lang, final Callbacks cb) {
        container.removeAllViews();
        boolean isAm = "AM".equals(lang);
        boolean isOm = "OM".equals(lang);

        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(ctx);
        FinancialLedgerEngine.DateRange today = FinancialLedgerEngine.getDayRange(System.currentTimeMillis());
        FinancialLedgerEngine.MerchantSummary summary = db.getMerchantSummary(userPhone, today.startMs, today.endMs);
        LocalDatabaseHelper.ShiftRecord activeShift = db.getActiveShift(userPhone);

        // 1. Always-On Register / Shift Status Pill
        LinearLayout shiftBar = new LinearLayout(ctx);
        shiftBar.setOrientation(LinearLayout.HORIZONTAL);
        shiftBar.setGravity(Gravity.CENTER_VERTICAL);
        shiftBar.setBackground(roundedBg(ctx, C_SURFACE, 12, C_BORDER, 1));
        shiftBar.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));

        String shiftLabel = activeShift != null
                ? (isAm ? "● ንቁ ሽፍት: " : isOm ? "● Shiftii Banaa: " : "● Shift Open: ") + activeShift.cashierName
                : (isAm ? "● ዕለታዊ መዝገብ (00:00–23:59)" : isOm ? "● Galmee Guyyaa (24h)" : "● Always-On Daily Register • " + today.label);
        TextView tvShift = makeText(ctx, shiftLabel, 12, activeShift != null ? C_ACCENT : C_LIME, true);
        tvShift.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        shiftBar.addView(tvShift);

        Button btnShift = makeBtn(ctx,
                activeShift != null ? (isAm ? "ዝጋ" : "Close Shift") : (isAm ? "ሽፍት ክፈት" : "Open Shift"),
                C_CARD, C_TEXT);
        btnShift.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btnShift.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6));
        btnShift.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showShiftDialog(ctx, userPhone, lang, cb);
            }
        });
        shiftBar.addView(btnShift);
        container.addView(shiftBar);

        // 2. Hero Net Revenue Card
        LinearLayout hero = new LinearLayout(ctx);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackground(roundedBg(ctx, C_CARD, 16, C_BORDER, 1));
        hero.setPadding(dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), dp(ctx, 16));
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        heroLp.setMargins(0, dp(ctx, 12), 0, dp(ctx, 12));
        hero.setLayoutParams(heroLp);

        hero.addView(makeText(ctx, isAm ? "የዛሬ የተጣራ ገቢ" : isOm ? "Galii Qulqulluu Har'aa" : "TODAY'S NET REVENUE", 11, C_MUTED, true));
        TextView tvNet = makeText(ctx, FinancialLedgerEngine.formatEtb(summary.netRevenueCents), 28, summary.netRevenueCents < 0 ? C_RED : C_ACCENT, true);
        tvNet.setPadding(0, dp(ctx, 4), 0, dp(ctx, 10));
        hero.addView(tvNet);

        LinearLayout subRow = new LinearLayout(ctx);
        subRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout grossCol = new LinearLayout(ctx);
        grossCol.setOrientation(LinearLayout.VERTICAL);
        grossCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        grossCol.addView(makeText(ctx, isAm ? "ጠቅላላ ሽያጭ" : "Gross Sales (" + summary.creditCount + ")", 11, C_MUTED, false));
        grossCol.addView(makeText(ctx, FinancialLedgerEngine.formatEtb(summary.grossSalesCents), 15, C_TEXT, true));
        subRow.addView(grossCol);

        LinearLayout expCol = new LinearLayout(ctx);
        expCol.setOrientation(LinearLayout.VERTICAL);
        expCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        expCol.addView(makeText(ctx, isAm ? "ወጪዎች" : "Expenses Out (" + summary.debitCount + ")", 11, C_MUTED, false));
        expCol.addView(makeText(ctx, FinancialLedgerEngine.formatEtb(summary.expensesOutCents), 15, C_RED, true));
        subRow.addView(expCol);
        hero.addView(subRow);
        container.addView(hero);

        // 3. Quick Actions Row (+ Cash Sale, + Expense, Paste SMS)
        LinearLayout actions = new LinearLayout(ctx);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actLp.setMargins(0, 0, 0, dp(ctx, 14));
        actions.setLayoutParams(actLp);

        Button btnCashSale = makeBtn(ctx, isAm ? "+ የጥሬ ሽያጭ" : "+ Cash Sale", C_ACCENT, C_PRIMARY);
        LinearLayout.LayoutParams b1p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b1p.setMargins(0, 0, dp(ctx, 6), 0);
        btnCashSale.setLayoutParams(b1p);
        btnCashSale.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCashSaleDialog(ctx, userPhone, lang, cb);
            }
        });
        actions.addView(btnCashSale);

        Button btnExpense = makeBtn(ctx, isAm ? "+ ወጪ" : "+ Expense", C_RED, "#FFFFFF");
        LinearLayout.LayoutParams b2p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b2p.setMargins(dp(ctx, 3), 0, dp(ctx, 3), 0);
        btnExpense.setLayoutParams(b2p);
        btnExpense.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showExpenseDialog(ctx, userPhone, lang, cb);
            }
        });
        actions.addView(btnExpense);

        Button btnPaste = makeBtn(ctx, "📩 SMS", C_SURFACE, C_TEXT);
        LinearLayout.LayoutParams b3p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        b3p.setMargins(dp(ctx, 6), 0, 0, 0);
        btnPaste.setLayoutParams(b3p);
        btnPaste.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPasteSmsDialog(ctx, lang, cb);
            }
        });
        actions.addView(btnPaste);
        container.addView(actions);

        // 4. Cash in Drawer vs Digital (Auto-grouped by discovered provider)
        container.addView(makeText(ctx, isAm ? "በመክፈያ ዘዴ (ዛሬ)" : "BREAKDOWN BY CHANNEL", 11, C_MUTED, true));
        LinearLayout channelCard = new LinearLayout(ctx);
        channelCard.setOrientation(LinearLayout.VERTICAL);
        channelCard.setBackground(roundedBg(ctx, C_SURFACE, 14, C_BORDER, 1));
        channelCard.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
        LinearLayout.LayoutParams ccLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ccLp.setMargins(0, dp(ctx, 6), 0, dp(ctx, 14));
        channelCard.setLayoutParams(ccLp);

        addKeyValueRow(ctx, channelCard, "💵 Cash in Drawer", FinancialLedgerEngine.formatEtb(summary.cashInDrawerCents), summary.cashInDrawerCents < 0 ? C_RED : C_LIME);
        addKeyValueRow(ctx, channelCard, "📱 Total Digital", FinancialLedgerEngine.formatEtb(summary.digitalTotalCents), C_ACCENT);

        if (summary.providerTotalsCents.isEmpty()) {
            TextView emptyP = makeText(ctx, "No digital payments received yet today.", 12, C_MUTED, false);
            emptyP.setPadding(0, dp(ctx, 6), 0, 0);
            channelCard.addView(emptyP);
        } else {
            for (Map.Entry<String, Long> entry : summary.providerTotalsCents.entrySet()) {
                String prov = entry.getKey();
                int cnt = summary.providerTxnCounts.containsKey(prov) ? summary.providerTxnCounts.get(prov) : 0;
                addKeyValueRow(ctx, channelCard, "   • " + prov + " (" + cnt + ")", FinancialLedgerEngine.formatEtb(entry.getValue()), C_TEXT);
            }
        }
        container.addView(channelCard);

        // 5. Recent Live Transactions
        LinearLayout recHdr = new LinearLayout(ctx);
        recHdr.setOrientation(LinearLayout.HORIZONTAL);
        recHdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView tvRec = makeText(ctx, isAm ? "የቅርብ ግብይቶች" : "RECENT TRANSACTIONS", 11, C_MUTED, true);
        tvRec.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        recHdr.addView(tvRec);
        TextView tvViewAll = makeText(ctx, "See All →", 12, C_LIME, true);
        tvViewAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cb.onSwitchTab(1);
            }
        });
        recHdr.addView(tvViewAll);
        container.addView(recHdr);

        List<LocalDatabaseHelper.MerchantTransactionItem> recent = db.getMerchantTransactions(
                userPhone, today.startMs, today.endMs, "ALL", "ALL", null, 15);
        if (recent.isEmpty()) {
            LinearLayout emptyBox = new LinearLayout(ctx);
            emptyBox.setBackground(roundedBg(ctx, C_SURFACE, 12, C_BORDER, 1));
            emptyBox.setPadding(dp(ctx, 16), dp(ctx, 18), dp(ctx, 16), dp(ctx, 18));
            LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            eLp.setMargins(0, dp(ctx, 8), 0, 0);
            emptyBox.setLayoutParams(eLp);
            emptyBox.addView(makeText(ctx, "No transactions yet today. Incoming bank/mobile money SMS will appear here automatically.", 12, C_MUTED, false));
            container.addView(emptyBox);
        } else {
            for (LocalDatabaseHelper.MerchantTransactionItem item : recent) {
                container.addView(buildTransactionCard(ctx, item));
            }
        }
    }

    // =========================================================================
    // TAB 1: ACTIVITY / LEDGER
    // =========================================================================
    public static void renderActivity(final Context ctx, LinearLayout container,
                                      final String userPhone, final String lang,
                                      final ActivityFilterState filter, final Callbacks cb) {
        container.removeAllViews();
        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(ctx);

        container.addView(makeText(ctx, "LEDGER & ACTIVITY", 13, C_TEXT, true));

        // Search Box
        final EditText etSearch = new EditText(ctx);
        etSearch.setHint("Search customer, reference ID, or provider...");
        etSearch.setText(filter.searchQuery);
        etSearch.setTextColor(Color.parseColor(C_TEXT));
        etSearch.setHintTextColor(Color.parseColor(C_MUTED));
        etSearch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        etSearch.setBackground(roundedBg(ctx, C_SURFACE, 10, C_BORDER, 1));
        etSearch.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.setMargins(0, dp(ctx, 8), 0, dp(ctx, 8));
        etSearch.setLayoutParams(sLp);
        container.addView(etSearch);

        // Date Preset Chips
        HorizontalScrollView dateScroll = new HorizontalScrollView(ctx);
        dateScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout dateRow = new LinearLayout(ctx);
        dateRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] dateKeys = {"TODAY", "YESTERDAY", "WEEK", "MONTH"};
        String[] dateLabels = {"Today", "Yesterday", "7 Days", "Month"};
        for (int i = 0; i < dateKeys.length; i++) {
            final String dk = dateKeys[i];
            Button chip = makeChip(ctx, dateLabels[i], dk.equals(filter.datePreset));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    filter.datePreset = dk;
                    cb.onRefreshUi();
                }
            });
            dateRow.addView(chip);
        }
        dateScroll.addView(dateRow);
        container.addView(dateScroll);

        // Direction + Discovered Provider Chips
        HorizontalScrollView provScroll = new HorizontalScrollView(ctx);
        provScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams psLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        psLp.setMargins(0, dp(ctx, 6), 0, dp(ctx, 10));
        provScroll.setLayoutParams(psLp);
        LinearLayout provRow = new LinearLayout(ctx);
        provRow.setOrientation(LinearLayout.HORIZONTAL);

        String[] dirs = {"ALL", "CREDIT", "DEBIT"};
        String[] dirLabels = {"All Types", "Sales (+)", "Expenses (-)"};
        for (int i = 0; i < dirs.length; i++) {
            final String d = dirs[i];
            Button chip = makeChip(ctx, dirLabels[i], d.equals(filter.directionFilter));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    filter.directionFilter = d;
                    cb.onRefreshUi();
                }
            });
            provRow.addView(chip);
        }

        List<String> discovered = db.getDiscoveredProviders(userPhone);
        Button allProvChip = makeChip(ctx, "All Providers", "ALL".equals(filter.providerFilter));
        allProvChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                filter.providerFilter = "ALL";
                cb.onRefreshUi();
            }
        });
        provRow.addView(allProvChip);
        for (final String p : discovered) {
            Button chip = makeChip(ctx, p, p.equalsIgnoreCase(filter.providerFilter));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    filter.providerFilter = p;
                    cb.onRefreshUi();
                }
            });
            provRow.addView(chip);
        }
        provScroll.addView(provRow);
        container.addView(provScroll);

        final LinearLayout listContainer = new LinearLayout(ctx);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        container.addView(listContainer);

        final FinancialLedgerEngine.DateRange range = resolveDateRange(filter);
        populateActivityList(ctx, listContainer, db, userPhone, range, filter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                filter.searchQuery = s != null ? s.toString() : "";
                populateActivityList(ctx, listContainer, db, userPhone, range, filter);
            }
        });
    }

    private static void populateActivityList(Context ctx, LinearLayout listContainer, LocalDatabaseHelper db,
                                             String userPhone, FinancialLedgerEngine.DateRange range, ActivityFilterState filter) {
        listContainer.removeAllViews();
        List<LocalDatabaseHelper.MerchantTransactionItem> items = db.getMerchantTransactions(
                userPhone, range.startMs, range.endMs,
                filter.providerFilter, filter.directionFilter, filter.searchQuery, 200);
        listContainer.addView(makeText(ctx, range.label + " • " + items.size() + " transactions", 11, C_MUTED, false));
        if (items.isEmpty()) {
            TextView tv = makeText(ctx, "No matching transactions found.", 12, C_MUTED, false);
            tv.setPadding(0, dp(ctx, 16), 0, 0);
            listContainer.addView(tv);
            return;
        }
        for (LocalDatabaseHelper.MerchantTransactionItem item : items) {
            listContainer.addView(buildTransactionCard(ctx, item));
        }
    }

    // =========================================================================
    // TAB 2: QUICK ENTRY (+ CASH SALE, + EXPENSE, PASTE SMS)
    // =========================================================================
    public static void renderQuickEntry(final Context ctx, LinearLayout container,
                                        final String userPhone, final String lang, final Callbacks cb) {
        container.removeAllViews();
        container.addView(makeText(ctx, "QUICK REGISTER ACTIONS", 14, C_TEXT, true));
        TextView sub = makeText(ctx, "Digital bank & mobile money SMS are captured automatically 24/7. Use these buttons for cash sales, payouts, or manual SMS paste.", 12, C_MUTED, false);
        sub.setPadding(0, dp(ctx, 4), 0, dp(ctx, 14));
        container.addView(sub);

        Button bCash = makeBtn(ctx, "💵  + Record Cash Sale", C_ACCENT, C_PRIMARY);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(ctx, 10));
        bCash.setLayoutParams(lp);
        bCash.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showCashSaleDialog(ctx, userPhone, lang, cb); }
        });
        container.addView(bCash);

        Button bExp = makeBtn(ctx, "📤  + Record Expense / Supplier Payout", C_RED, "#FFFFFF");
        bExp.setLayoutParams(lp);
        bExp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showExpenseDialog(ctx, userPhone, lang, cb); }
        });
        container.addView(bExp);

        Button bSms = makeBtn(ctx, "📩  Paste / Import Financial SMS", C_CARD, C_TEXT);
        bSms.setLayoutParams(lp);
        bSms.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showPasteSmsDialog(ctx, lang, cb); }
        });
        container.addView(bSms);

        Button bShift = makeBtn(ctx, "🕒  Manage Cashier Shift (Open / Close)", C_SURFACE, C_LIME);
        bShift.setLayoutParams(lp);
        bShift.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showShiftDialog(ctx, userPhone, lang, cb); }
        });
        container.addView(bShift);
    }

    // =========================================================================
    // TAB 3: REPORTS (P&L + PER-PROVIDER SETTLEMENT + EXPORT)
    // =========================================================================
    public static void renderReports(final Context ctx, LinearLayout container,
                                     final String userPhone, final String lang, final Callbacks cb) {
        container.removeAllViews();
        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(ctx);
        SharedPreferences sp = ctx.getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);
        final String shopName = sp.getString("shopName", "e-Cashier Business");

        final FinancialLedgerEngine.DateRange today = FinancialLedgerEngine.getDayRange(System.currentTimeMillis());
        final FinancialLedgerEngine.DateRange week = FinancialLedgerEngine.getLastNDaysRange(System.currentTimeMillis(), 7);
        final FinancialLedgerEngine.DateRange month = FinancialLedgerEngine.getMonthRange(System.currentTimeMillis());

        final FinancialLedgerEngine.MerchantSummary daySum = db.getMerchantSummary(userPhone, today.startMs, today.endMs);
        final FinancialLedgerEngine.MerchantSummary weekSum = db.getMerchantSummary(userPhone, week.startMs, week.endMs);
        final FinancialLedgerEngine.MerchantSummary monthSum = db.getMerchantSummary(userPhone, month.startMs, month.endMs);

        container.addView(makeText(ctx, "DAILY & PERIOD P&L REPORTS", 14, C_TEXT, true));

        addPeriodReportCard(ctx, container, "Today (" + today.label + ")", daySum);
        addPeriodReportCard(ctx, container, "Last 7 Days (" + week.label + ")", weekSum);
        addPeriodReportCard(ctx, container, "This Month (" + month.label + ")", monthSum);

        // Per-Provider Settlement Card for Today
        LinearLayout settleCard = new LinearLayout(ctx);
        settleCard.setOrientation(LinearLayout.VERTICAL);
        settleCard.setBackground(roundedBg(ctx, C_CARD, 14, C_BORDER, 1));
        settleCard.setPadding(dp(ctx, 14), dp(ctx, 14), dp(ctx, 14), dp(ctx, 14));
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scLp.setMargins(0, dp(ctx, 6), 0, dp(ctx, 14));
        settleCard.setLayoutParams(scLp);

        settleCard.addView(makeText(ctx, "CLOSING SETTLEMENT BY PROVIDER (TODAY)", 11, C_LIME, true));
        addKeyValueRow(ctx, settleCard, "Cash in Drawer", FinancialLedgerEngine.formatEtb(daySum.cashInDrawerCents), C_TEXT);
        for (Map.Entry<String, Long> entry : daySum.providerTotalsCents.entrySet()) {
            String prov = entry.getKey();
            long deb = daySum.providerDebitsCents.containsKey(prov) ? daySum.providerDebitsCents.get(prov) : 0L;
            long netProv = entry.getValue() - deb;
            addKeyValueRow(ctx, settleCard, prov + " (In - Out)", FinancialLedgerEngine.formatEtb(netProv), C_ACCENT);
        }
        if (daySum.totalFeesCents > 0 || daySum.totalVatCents > 0) {
            addKeyValueRow(ctx, settleCard, "Total Fees & VAT", FinancialLedgerEngine.formatEtb(daySum.totalFeesCents + daySum.totalVatCents), C_AMBER);
        }
        container.addView(settleCard);

        Button btnShare = makeBtn(ctx, "📤 Share Daily Closing Summary", C_ACCENT, C_PRIMARY);
        btnShare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                StringBuilder sb = new StringBuilder();
                sb.append("e-ካሸር (e-Cashier) Daily Closing Summary\n");
                sb.append("Business: ").append(shopName).append("\n");
                sb.append("Date: ").append(today.label).append("\n");
                sb.append("----------------------------------\n");
                sb.append("Gross Sales: ").append(FinancialLedgerEngine.formatEtb(daySum.grossSalesCents)).append(" (").append(daySum.creditCount).append(")\n");
                sb.append("Expenses Out: ").append(FinancialLedgerEngine.formatEtb(daySum.expensesOutCents)).append(" (").append(daySum.debitCount).append(")\n");
                sb.append("Net Revenue: ").append(FinancialLedgerEngine.formatEtb(daySum.netRevenueCents)).append("\n");
                sb.append("Cash in Drawer: ").append(FinancialLedgerEngine.formatEtb(daySum.cashInDrawerCents)).append("\n");
                for (Map.Entry<String, Long> e : daySum.providerTotalsCents.entrySet()) {
                    sb.append(e.getKey()).append(": ").append(FinancialLedgerEngine.formatEtb(e.getValue())).append("\n");
                }
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_SUBJECT, "e-Cashier Daily Closing - " + today.label);
                share.putExtra(Intent.EXTRA_TEXT, sb.toString());
                ctx.startActivity(Intent.createChooser(share, "Share Daily Summary"));
            }
        });
        container.addView(btnShare);
    }

    // =========================================================================
    // TAB 4: SETTINGS, BUSINESS PROFILE, VOICE & CUSTOM SMS RULES
    // =========================================================================
    public static void renderSettingsAndRules(final Context ctx, LinearLayout container,
                                              final String userPhone, final String lang, final Callbacks cb) {
        container.removeAllViews();
        final SharedPreferences sp = ctx.getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);

        container.addView(makeText(ctx, "BUSINESS PROFILE & SETTINGS", 14, C_TEXT, true));

        // Business Profile Card
        LinearLayout profCard = new LinearLayout(ctx);
        profCard.setOrientation(LinearLayout.VERTICAL);
        profCard.setBackground(roundedBg(ctx, C_SURFACE, 14, C_BORDER, 1));
        profCard.setPadding(dp(ctx, 14), dp(ctx, 14), dp(ctx, 14), dp(ctx, 14));
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pLp.setMargins(0, dp(ctx, 8), 0, dp(ctx, 12));
        profCard.setLayoutParams(pLp);

        final EditText etShop = new EditText(ctx);
        etShop.setHint("Shop / Business Name");
        etShop.setText(sp.getString("shopName", ""));
        etShop.setTextColor(Color.parseColor(C_TEXT));
        etShop.setHintTextColor(Color.parseColor(C_MUTED));
        profCard.addView(makeText(ctx, "Shop Name", 11, C_MUTED, true));
        profCard.addView(etShop);

        profCard.addView(makeText(ctx, "Business Category", 11, C_MUTED, true));
        final Spinner spCat = new Spinner(ctx);
        final String[] cats = {"Retail / Mini-Market", "Barbershop / Salon", "Cafe / Restaurant", "Pharmacy / Clinic", "Services / Other"};
        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, cats);
        spCat.setAdapter(catAdapter);
        String savedCat = sp.getString("businessCategory", cats[0]);
        for (int i = 0; i < cats.length; i++) if (cats[i].equals(savedCat)) spCat.setSelection(i);
        profCard.addView(spCat);

        profCard.addView(makeText(ctx, "Device Role", 11, C_MUTED, true));
        final Spinner spRole = new Spinner(ctx);
        final String[] roles = {"OWNER", "CASHIER"};
        spRole.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, roles));
        String savedRole = sp.getString("merchantRole", "OWNER");
        spRole.setSelection("CASHIER".equals(savedRole) ? 1 : 0);
        profCard.addView(spRole);

        profCard.addView(makeText(ctx, "Voice & UI Language", 11, C_MUTED, true));
        final Spinner spLang = new Spinner(ctx);
        final String[] langLabels = {"Amharic (አማርኛ)", "Afaan Oromo", "English"};
        final String[] langCodes = {"AM", "OM", "EN"};
        spLang.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, langLabels));
        for (int i = 0; i < langCodes.length; i++) if (langCodes[i].equals(lang)) spLang.setSelection(i);
        profCard.addView(spLang);

        final Switch swVoice = new Switch(ctx);
        swVoice.setText("Instant Voice Payment Confirmation");
        swVoice.setTextColor(Color.parseColor(C_TEXT));
        swVoice.setChecked(VoiceAnnouncementManager.getInstance(ctx).isVoiceEnabled());
        swVoice.setPadding(0, dp(ctx, 8), 0, dp(ctx, 8));
        profCard.addView(swVoice);

        Button btnSaveProfile = makeBtn(ctx, "Save Business Settings", C_ACCENT, C_PRIMARY);
        btnSaveProfile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String newLang = langCodes[spLang.getSelectedItemPosition()];
                sp.edit()
                        .putString("shopName", etShop.getText().toString().trim())
                        .putString("businessCategory", cats[spCat.getSelectedItemPosition()])
                        .putString("merchantRole", roles[spRole.getSelectedItemPosition()])
                        .putString("userLanguage", newLang)
                        .apply();
                VoiceAnnouncementManager.getInstance(ctx).setVoiceEnabled(swVoice.isChecked());
                VoiceAnnouncementManager.getInstance(ctx).setPreferredLanguage(newLang);
                Toast.makeText(ctx, "Business profile saved", Toast.LENGTH_SHORT).show();
                cb.onLanguageChanged(newLang);
                cb.onProfileUpdated();
            }
        });
        profCard.addView(btnSaveProfile);
        container.addView(profCard);

        // Custom SMS Rule Builder Section
        container.addView(makeText(ctx, "DYNAMIC SMS PARSING RULES", 13, C_TEXT, true));
        Button btnAddRule = makeBtn(ctx, "+ Add & Test Custom SMS Rule", C_CARD, C_LIME);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rLp.setMargins(0, dp(ctx, 8), 0, dp(ctx, 10));
        btnAddRule.setLayoutParams(rLp);
        btnAddRule.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCustomRuleDialog(ctx, cb);
            }
        });
        container.addView(btnAddRule);

        List<DynamicSmsParserEngine.SmsRule> rules = DynamicSmsParserEngine.getActiveRules(ctx);
        container.addView(makeText(ctx, "Active Rules (" + rules.size() + " loaded from JSON Registry + Custom)", 11, C_MUTED, false));
        for (DynamicSmsParserEngine.SmsRule r : rules) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setBackground(roundedBg(ctx, C_SURFACE, 10, C_BORDER, 1));
            row.setPadding(dp(ctx, 12), dp(ctx, 8), dp(ctx, 12), dp(ctx, 8));
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rl.setMargins(0, dp(ctx, 6), 0, 0);
            row.setLayoutParams(rl);
            TextView tv = makeText(ctx, r.provider + " [" + r.direction + "]" + (r.isCustom ? " ★ Custom" : ""), 12, C_TEXT, true);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(tv);
            row.addView(makeText(ctx, "P" + r.priority, 11, C_MUTED, false));
            container.addView(row);
        }
    }

    // =========================================================================
    // DIALOGS
    // =========================================================================
    public static void showCashSaleDialog(final Context ctx, final String userPhone, String lang, final Callbacks cb) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(ctx, 18), dp(ctx, 12), dp(ctx, 18), dp(ctx, 8));

        final EditText etAmt = new EditText(ctx);
        etAmt.setHint("Amount in ETB (e.g. 250)");
        etAmt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        box.addView(etAmt);

        final EditText etNote = new EditText(ctx);
        etNote.setHint("Customer or item note (optional)");
        box.addView(etNote);

        new AlertDialog.Builder(ctx)
                .setTitle("Record Cash Sale")
                .setView(box)
                .setPositiveButton("Save Sale", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        long cents = FinancialLedgerEngine.parseDecimalToCents(etAmt.getText().toString().trim());
                        if (cents <= 0) {
                            Toast.makeText(ctx, "Enter a valid amount", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        long now = System.currentTimeMillis();
                        String timeStr = new SimpleDateFormat("hh:mm a", Locale.US).format(new Date(now));
                        String ref = "CASH-" + now;
                        String note = etNote.getText().toString().trim();
                        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(ctx);
                        LocalDatabaseHelper.ShiftRecord sh = db.getActiveShift(userPhone);
                        db.insertMerchantTransaction(userPhone, "TXN-" + now, "Cash", "CREDIT",
                                cents, 0, 0, -1, ref, now, now, timeStr,
                                note.isEmpty() ? "Walk-in Customer" : note, "", "Cash Sale",
                                sh != null ? sh.shiftId : "", "", false, "CONFIRMED");
                        SyncManager.getInstance().triggerSync(ctx);
                        Toast.makeText(ctx, "Cash sale recorded: " + FinancialLedgerEngine.formatEtb(cents), Toast.LENGTH_SHORT).show();
                        cb.onRefreshUi();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static void showExpenseDialog(final Context ctx, final String userPhone, String lang, final Callbacks cb) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(ctx, 18), dp(ctx, 12), dp(ctx, 18), dp(ctx, 8));

        final EditText etAmt = new EditText(ctx);
        etAmt.setHint("Expense Amount in ETB");
        etAmt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        box.addView(etAmt);

        final EditText etCat = new EditText(ctx);
        etCat.setHint("Category (e.g. Supplier, Rent, Utilities)");
        box.addView(etCat);

        final EditText etParty = new EditText(ctx);
        etParty.setHint("Paid to (Supplier / Recipient)");
        box.addView(etParty);

        new AlertDialog.Builder(ctx)
                .setTitle("Record Expense / Payout")
                .setView(box)
                .setPositiveButton("Save Expense", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        long cents = FinancialLedgerEngine.parseDecimalToCents(etAmt.getText().toString().trim());
                        if (cents <= 0) {
                            Toast.makeText(ctx, "Enter a valid amount", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        long now = System.currentTimeMillis();
                        String timeStr = new SimpleDateFormat("hh:mm a", Locale.US).format(new Date(now));
                        String cat = etCat.getText().toString().trim();
                        String party = etParty.getText().toString().trim();
                        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(ctx);
                        LocalDatabaseHelper.ShiftRecord sh = db.getActiveShift(userPhone);
                        db.insertMerchantTransaction(userPhone, "EXP-" + now, "Cash", "DEBIT",
                                cents, 0, 0, -1, "EXP-" + now, now, now, timeStr,
                                party.isEmpty() ? "Supplier / Expense" : party, "",
                                cat.isEmpty() ? "Expense" : cat,
                                sh != null ? sh.shiftId : "", "", false, "CONFIRMED");
                        SyncManager.getInstance().triggerSync(ctx);
                        Toast.makeText(ctx, "Expense recorded: " + FinancialLedgerEngine.formatEtb(cents), Toast.LENGTH_SHORT).show();
                        cb.onRefreshUi();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static void showPasteSmsDialog(final Context ctx, String lang, final Callbacks cb) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(ctx, 18), dp(ctx, 12), dp(ctx, 18), dp(ctx, 8));

        final EditText etSender = new EditText(ctx);
        etSender.setHint("Sender ID (optional, e.g. 127, CBE, BOA)");
        box.addView(etSender);

        final EditText etBody = new EditText(ctx);
        etBody.setHint("Paste bank or mobile money SMS here...");
        etBody.setMinLines(4);
        box.addView(etBody);

        new AlertDialog.Builder(ctx)
                .setTitle("Import Financial SMS")
                .setView(box)
                .setPositiveButton("Process SMS", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String body = etBody.getText().toString().trim();
                        String sender = etSender.getText().toString().trim();
                        if (body.isEmpty()) return;
                        DynamicSmsParserEngine.ProcessResult res = DynamicSmsParserEngine.processSms(
                                ctx, sender, body, System.currentTimeMillis());
                        if (res.type == DynamicSmsParserEngine.ResultType.INCOMING_CREDIT
                                || res.type == DynamicSmsParserEngine.ResultType.OUTGOING_DEBIT) {
                            Toast.makeText(ctx, res.provider + " " + res.direction + ": "
                                    + FinancialLedgerEngine.formatEtb(res.amountCents), Toast.LENGTH_LONG).show();
                            cb.onRefreshUi();
                        } else if (res.type == DynamicSmsParserEngine.ResultType.DUPLICATE_TRANSACTION) {
                            Toast.makeText(ctx, "Duplicate reference: " + res.reference, Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(ctx, "Could not recognize financial SMS. Try adding a Custom Rule in Settings.", Toast.LENGTH_LONG).show();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static void showCustomRuleDialog(final Context ctx, final Callbacks cb) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(ctx, 18), dp(ctx, 10), dp(ctx, 18), dp(ctx, 6));

        final EditText etProvider = new EditText(ctx);
        etProvider.setHint("Provider Name (e.g. Zemen Bank, Nib)");
        box.addView(etProvider);

        final Spinner spDir = new Spinner(ctx);
        spDir.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, new String[]{"CREDIT", "DEBIT"}));
        box.addView(spDir);

        final EditText etSender = new EditText(ctx);
        etSender.setHint("Sender Keyword (e.g. Zemen)");
        box.addView(etSender);

        final EditText etMust = new EditText(ctx);
        etMust.setHint("Body Keyword (e.g. credited)");
        box.addView(etMust);

        final EditText etSample = new EditText(ctx);
        etSample.setHint("Sample SMS to test (optional)");
        etSample.setMinLines(3);
        box.addView(etSample);

        new AlertDialog.Builder(ctx)
                .setTitle("Add & Test Custom SMS Rule")
                .setView(box)
                .setPositiveButton("Save Rule", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String prov = etProvider.getText().toString().trim();
                        String must = etMust.getText().toString().trim();
                        if (prov.isEmpty() || must.isEmpty()) {
                            Toast.makeText(ctx, "Provider name and body keyword are required", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        DynamicSmsParserEngine.SmsRule rule = new DynamicSmsParserEngine.SmsRule();
                        rule.id = "custom_" + System.currentTimeMillis();
                        rule.provider = prov;
                        rule.direction = spDir.getSelectedItem().toString();
                        rule.priority = 110;
                        if (!etSender.getText().toString().trim().isEmpty()) {
                            rule.senderPatterns.add(etSender.getText().toString().trim());
                        }
                        rule.bodyMustContain.add(must);
                        DynamicSmsParserEngine.saveCustomRule(ctx, rule);

                        String sample = etSample.getText().toString().trim();
                        if (!sample.isEmpty()) {
                            DynamicSmsParserEngine.ProcessResult testRes = DynamicSmsParserEngine.parseOnly(
                                    ctx, etSender.getText().toString().trim(), sample, System.currentTimeMillis());
                            Toast.makeText(ctx, "Saved! Test match: " + testRes.provider + " " + FinancialLedgerEngine.formatEtb(testRes.amountCents), Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(ctx, "Custom rule saved for " + prov, Toast.LENGTH_SHORT).show();
                        }
                        cb.onRefreshUi();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static void showShiftDialog(final Context ctx, final String userPhone, String lang, final Callbacks cb) {
        final LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(ctx);
        final LocalDatabaseHelper.ShiftRecord active = db.getActiveShift(userPhone);
        SharedPreferences sp = ctx.getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);
        final String userName = sp.getString("userFullName", "Cashier");

        final EditText etCash = new EditText(ctx);
        etCash.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etCash.setHint(active == null ? "Opening Cash in Drawer (ETB)" : "Counted Closing Cash (ETB)");

        new AlertDialog.Builder(ctx)
                .setTitle(active == null ? "Open Cashier Shift" : "Close Cashier Shift")
                .setMessage(active == null
                        ? "Start a tracked shift for " + userName + "."
                        : "Closing shift opened at " + new SimpleDateFormat("hh:mm a", Locale.US).format(new Date(active.openedAtMs)))
                .setView(etCash)
                .setPositiveButton(active == null ? "Open Shift" : "Close Shift", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        long cents = FinancialLedgerEngine.parseDecimalToCents(etCash.getText().toString().trim());
                        if (active == null) {
                            db.openShift(userPhone, userName, cents);
                            Toast.makeText(ctx, "Shift opened", Toast.LENGTH_SHORT).show();
                        } else {
                            db.closeShift(userPhone, active.shiftId, cents, "");
                            Toast.makeText(ctx, "Shift closed", Toast.LENGTH_SHORT).show();
                        }
                        cb.onRefreshUi();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // =========================================================================
    // UI HELPERS
    // =========================================================================
    private static View buildTransactionCard(final Context ctx, final LocalDatabaseHelper.MerchantTransactionItem item) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(roundedBg(ctx, C_SURFACE, 12, C_BORDER, 1));
        card.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(ctx, 6), 0, 0);
        card.setLayoutParams(lp);

        LinearLayout left = new LinearLayout(ctx);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        left.addView(makeText(ctx, item.counterparty + "  [" + item.provider + "]", 13, C_TEXT, true));
        left.addView(makeText(ctx, item.timeStr + " • Ref: " + item.reference, 11, C_MUTED, false));
        card.addView(left);

        boolean isDebit = "DEBIT".equalsIgnoreCase(item.direction);
        String amtText = isDebit
                ? FinancialLedgerEngine.formatEtb(-Math.abs(item.amountCents))
                : ("+" + FinancialLedgerEngine.formatEtb(item.amountCents));
        String amtColor = isDebit ? C_RED : C_ACCENT;
        card.addView(makeText(ctx, amtText, 13, amtColor, true));

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String details = "Provider: " + item.provider
                        + "\nDirection: " + item.direction
                        + "\nAmount: " + FinancialLedgerEngine.formatEtb(item.amountCents)
                        + "\nParty: " + item.counterparty
                        + "\nReference: " + item.reference
                        + (item.feeCents > 0 ? "\nFee: " + FinancialLedgerEngine.formatEtb(item.feeCents) : "")
                        + (item.vatCents > 0 ? "\nVAT: " + FinancialLedgerEngine.formatEtb(item.vatCents) : "")
                        + (item.balanceAfterCents >= 0 ? "\nBalance After: " + FinancialLedgerEngine.formatEtb(item.balanceAfterCents) : "")
                        + (TextUtils.isEmpty(item.rawSms) ? "" : "\n\nSMS:\n" + item.rawSms);
                new AlertDialog.Builder(ctx)
                        .setTitle("Transaction Details")
                        .setMessage(details)
                        .setPositiveButton("Close", null)
                        .show();
            }
        });
        return card;
    }

    private static void addKeyValueRow(Context ctx, LinearLayout parent, String label, String val, String valColor) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(ctx, 4), 0, dp(ctx, 4));
        TextView tvL = makeText(ctx, label, 12, C_MUTED, false);
        tvL.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tvL);
        row.addView(makeText(ctx, val, 12, valColor, true));
        parent.addView(row);
    }

    private static void addPeriodReportCard(Context ctx, LinearLayout container, String title, FinancialLedgerEngine.MerchantSummary s) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundedBg(ctx, C_SURFACE, 14, C_BORDER, 1));
        card.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(ctx, 8), 0, dp(ctx, 6));
        card.setLayoutParams(lp);
        card.addView(makeText(ctx, title, 12, C_LIME, true));
        addKeyValueRow(ctx, card, "Gross Sales (" + s.creditCount + ")", FinancialLedgerEngine.formatEtb(s.grossSalesCents), C_TEXT);
        addKeyValueRow(ctx, card, "Expenses Out (" + s.debitCount + ")", FinancialLedgerEngine.formatEtb(s.expensesOutCents), C_RED);
        addKeyValueRow(ctx, card, "Net Revenue", FinancialLedgerEngine.formatEtb(s.netRevenueCents), s.netRevenueCents < 0 ? C_RED : C_ACCENT);
        container.addView(card);
    }

    private static Button makeChip(Context ctx, String label, boolean active) {
        Button b = makeBtn(ctx, label, active ? C_ACCENT : C_SURFACE, active ? C_PRIMARY : C_TEXT);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        b.setPadding(dp(ctx, 12), dp(ctx, 6), dp(ctx, 12), dp(ctx, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, dp(ctx, 6), 0);
        b.setLayoutParams(lp);
        return b;
    }

    private static FinancialLedgerEngine.DateRange resolveDateRange(ActivityFilterState f) {
        long now = System.currentTimeMillis();
        if ("YESTERDAY".equals(f.datePreset)) return FinancialLedgerEngine.getYesterdayRange(now);
        if ("WEEK".equals(f.datePreset)) return FinancialLedgerEngine.getLastNDaysRange(now, 7);
        if ("MONTH".equals(f.datePreset)) return FinancialLedgerEngine.getMonthRange(now);
        if ("CUSTOM".equals(f.datePreset) && f.customStartMs > 0 && f.customEndMs >= f.customStartMs) {
            return new FinancialLedgerEngine.DateRange(f.customStartMs, f.customEndMs, "Custom Range");
        }
        return FinancialLedgerEngine.getDayRange(now);
    }
}
