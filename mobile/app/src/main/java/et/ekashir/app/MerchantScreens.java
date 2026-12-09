package et.ekashir.app;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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

        // 1b. Owner-to-Cashier Real-Time Relay Status / Toggle Bar
        final SharedPreferences relayPrefs = ctx.getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);
        final String relayRole = relayPrefs.getString("merchantRole", "OWNER");
        final RelayManager relayMgr = RelayManager.getInstance();
        if ("OWNER".equalsIgnoreCase(relayRole)) {
            LinearLayout relayBar = new LinearLayout(ctx);
            relayBar.setOrientation(LinearLayout.HORIZONTAL);
            relayBar.setGravity(Gravity.CENTER_VERTICAL);
            relayBar.setBackground(roundedBg(ctx, C_CARD, 14, C_BORDER, 1));
            relayBar.setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 10));
            LinearLayout.LayoutParams rbp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rbp.setMargins(0, 0, 0, dp(ctx, 10));
            relayBar.setLayoutParams(rbp);

            boolean relayOn = relayMgr.isShopRelayEnabled(ctx);
            String ownerCode = relayMgr.getOwnerShopCode(ctx);

            LinearLayout relayInfo = new LinearLayout(ctx);
            relayInfo.setOrientation(LinearLayout.VERTICAL);
            relayInfo.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView tvRelayTitle = makeText(ctx,
                relayOn ? "● Shop Relay: ON" : "⏸ Shop Relay: PAUSED",
                13, relayOn ? C_ACCENT : C_AMBER, true);
            String subTxt = ownerCode.isEmpty()
                ? "Pair a Cashier in Settings to relay payments live"
                : "Shop Code: " + ownerCode + (relayOn ? " · Live to Cashiers" : " · Paused (private)");
            TextView tvRelaySub = makeText(ctx, subTxt, 11, C_MUTED, false);
            relayInfo.addView(tvRelayTitle);
            relayInfo.addView(tvRelaySub);
            relayBar.addView(relayInfo);

            Button btnToggleRelay = makeBtn(ctx,
                relayOn ? "Pause" : "Resume",
                relayOn ? "#3B1822" : "#0E3A2F",
                relayOn ? C_RED : C_ACCENT);
            btnToggleRelay.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            btnToggleRelay.setPadding(dp(ctx, 14), dp(ctx, 6), dp(ctx, 14), dp(ctx, 6));
            btnToggleRelay.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean next = !relayMgr.isShopRelayEnabled(ctx);
                    relayMgr.setShopRelayEnabled(ctx, next);
                    Toast.makeText(ctx,
                        next ? "Shop Relay resumed — payments will relay to Cashiers" : "Shop Relay paused — payments stay private",
                        Toast.LENGTH_SHORT).show();
                    cb.onRefreshUi();
                }
            });
            relayBar.addView(btnToggleRelay);
            container.addView(relayBar);
        } else {
            String pairedShop = relayMgr.getPairedShopName(ctx);
            if (!pairedShop.isEmpty()) {
                LinearLayout relayBar = new LinearLayout(ctx);
                relayBar.setOrientation(LinearLayout.HORIZONTAL);
                relayBar.setGravity(Gravity.CENTER_VERTICAL);
                relayBar.setBackground(roundedBg(ctx, C_CARD, 14, C_BORDER, 1));
                relayBar.setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 10));
                LinearLayout.LayoutParams rbp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rbp.setMargins(0, 0, 0, dp(ctx, 10));
                relayBar.setLayoutParams(rbp);
                TextView tvLive = makeText(ctx,
                    "● Live Relay Active · " + pairedShop,
                    12, C_ACCENT, true);
                relayBar.addView(tvLive);
                container.addView(relayBar);

                // Expecting Payment Bar (Multi-Cashier Smart Auto-Routing)
                LinearLayout expectCard = new LinearLayout(ctx);
                expectCard.setOrientation(LinearLayout.VERTICAL);
                expectCard.setBackground(roundedBg(ctx, C_CARD, 14, C_BORDER, 1));
                expectCard.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
                LinearLayout.LayoutParams expLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                expLp.setMargins(0, 0, 0, dp(ctx, 10));
                expectCard.setLayoutParams(expLp);

                long expectingCents = relayMgr.getExpectingAmountCents();
                if (expectingCents > 0) {
                    expectCard.addView(makeText(ctx,
                        "⏳ Expecting " + FinancialLedgerEngine.formatEtb(expectingCents) + " — next matching payment routes directly to you",
                        12, C_AMBER, true));
                } else {
                    expectCard.addView(makeText(ctx, "Expecting Customer Payment (Optional)", 12, C_TEXT, true));
                }

                LinearLayout expectRow = new LinearLayout(ctx);
                expectRow.setOrientation(LinearLayout.HORIZONTAL);
                expectRow.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams erp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                erp.setMargins(0, dp(ctx, 8), 0, 0);
                expectRow.setLayoutParams(erp);

                final EditText etExpect = new EditText(ctx);
                etExpect.setHint("Amount (ETB)");
                etExpect.setHintTextColor(Color.parseColor(C_MUTED));
                etExpect.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
                etExpect.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                etExpect.setTextColor(Color.parseColor(C_TEXT));
                etExpect.setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8));
                etExpect.setBackground(roundedBg(ctx, C_SURFACE, 8, C_BORDER, 1));
                LinearLayout.LayoutParams etp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                etp.setMargins(0, 0, dp(ctx, 8), 0);
                etExpect.setLayoutParams(etp);
                expectRow.addView(etExpect);

                final Button btnExpect = makeBtn(ctx, "Expect", C_ACCENT, C_PRIMARY);
                btnExpect.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                btnExpect.setPadding(dp(ctx, 14), dp(ctx, 8), dp(ctx, 14), dp(ctx, 8));
                btnExpect.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String raw = etExpect.getText().toString().trim();
                        double val = 0;
                        try { val = Double.parseDouble(raw); } catch (Exception ignored) {}
                        if (val <= 0) {
                            Toast.makeText(ctx, "Enter amount in ETB", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        long cents = Math.round(val * 100.0);
                        btnExpect.setEnabled(false);
                        btnExpect.setText("...");
                        relayMgr.expectPaymentAsync(ctx, cents, new RelayManager.ActionCallback() {
                            @Override public void onResult(boolean ok, String message) {
                                btnExpect.setEnabled(true);
                                btnExpect.setText("Expect");
                                Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show();
                                if (ok) cb.onRefreshUi();
                            }
                        });
                    }
                });
                expectRow.addView(btnExpect);
                expectCard.addView(expectRow);
                container.addView(expectCard);

                // Shared Unclaimed Shop Payments Queue (1-Tap Atomic Claim)
                java.util.List<RelayManager.UnclaimedPayment> unclaimed = relayMgr.getUnclaimedPayments();
                if (!unclaimed.isEmpty()) {
                    LinearLayout unclaimedCard = new LinearLayout(ctx);
                    unclaimedCard.setOrientation(LinearLayout.VERTICAL);
                    unclaimedCard.setBackground(roundedBg(ctx, "#1E293B", 14, C_AMBER, 1));
                    unclaimedCard.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
                    LinearLayout.LayoutParams ucp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    ucp.setMargins(0, 0, 0, dp(ctx, 10));
                    unclaimedCard.setLayoutParams(ucp);

                    unclaimedCard.addView(makeText(ctx,
                        "Unclaimed Shop Payments (" + unclaimed.size() + ")",
                        13, C_AMBER, true));
                    unclaimedCard.addView(makeText(ctx,
                        "Tap Claim on your customer's transfer so it's added to your shift only.",
                        11, C_MUTED, false));

                    for (final RelayManager.UnclaimedPayment item : unclaimed) {
                        LinearLayout row = new LinearLayout(ctx);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setBackground(roundedBg(ctx, C_SURFACE, 10, C_BORDER, 1));
                        row.setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8));
                        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        rp.setMargins(0, dp(ctx, 8), 0, 0);
                        row.setLayoutParams(rp);

                        LinearLayout info = new LinearLayout(ctx);
                        info.setOrientation(LinearLayout.VERTICAL);
                        info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                        info.addView(makeText(ctx,
                            FinancialLedgerEngine.formatEtb(item.amountCents) + " · " + item.counterparty,
                            13, C_TEXT, true));
                        info.addView(makeText(ctx,
                            item.provider + " · Ref: " + item.reference,
                            11, C_MUTED, false));
                        row.addView(info);

                        final Button btnClaim = makeBtn(ctx, "Claim", C_ACCENT, C_PRIMARY);
                        btnClaim.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                        btnClaim.setPadding(dp(ctx, 12), dp(ctx, 6), dp(ctx, 12), dp(ctx, 6));
                        btnClaim.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                btnClaim.setEnabled(false);
                                btnClaim.setText("...");
                                relayMgr.claimPaymentAsync(ctx, item.id, new RelayManager.ActionCallback() {
                                    @Override public void onResult(boolean ok, String message) {
                                        Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show();
                                        cb.onRefreshUi();
                                    }
                                });
                            }
                        });
                        row.addView(btnClaim);
                        unclaimedCard.addView(row);
                    }
                    container.addView(unclaimedCard);
                }
            }
        }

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

        // 5. Recent Live Transactions (Separated into Credits & Debits)
        LinearLayout recHdr = new LinearLayout(ctx);
        recHdr.setOrientation(LinearLayout.HORIZONTAL);
        recHdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView tvRec = makeText(ctx, isAm ? "የቅርብ ግብይቶች (ዛሬ)" : isOm ? "SOCHII HAR'AA" : "RECENT TRANSACTIONS (TODAY)", 11, C_MUTED, true);
        tvRec.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        recHdr.addView(tvRec);
        TextView tvViewAll = makeText(ctx, isAm ? "ሁሉንም ይዩ →" : "See All →", 12, C_LIME, true);
        tvViewAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cb.onSwitchTab(1);
            }
        });
        recHdr.addView(tvViewAll);
        container.addView(recHdr);

        List<LocalDatabaseHelper.MerchantTransactionItem> credits = db.getMerchantTransactions(
                userPhone, today.startMs, today.endMs, "ALL", "CREDIT", null, 5);
        List<LocalDatabaseHelper.MerchantTransactionItem> debits = db.getMerchantTransactions(
                userPhone, today.startMs, today.endMs, "ALL", "DEBIT", null, 5);

        renderTransactionGroupSection(
                ctx, container,
                isAm ? "ገቢ ክፍያዎች / ሽያጮች" : isOm ? "GALII / GURGURTAA" : "CREDITS / SALES IN",
                "+ IN", C_ACCENT, "#0D2A24", "#1B5E43",
                summary.creditCount, summary.grossSalesCents,
                credits,
                isAm ? "ዛሬ የተመዘገበ ገቢ የለም" : "No incoming sales or credits today."
        );

        renderTransactionGroupSection(
                ctx, container,
                isAm ? "ወጪዎች / የተላለፉ" : isOm ? "BAASII / DABARSA" : "DEBITS / EXPENSES OUT",
                "- OUT", C_RED, "#2A151B", "#6E2B37",
                summary.debitCount, -Math.abs(summary.expensesOutCents),
                debits,
                isAm ? "ዛሬ የተመዘገበ ወጪ የለም" : "No expenses or outgoing transfers today."
        );
    }

    private static void renderTransactionGroupSection(
            Context ctx, LinearLayout container,
            String title, String badgeText, String accentColor, String headerBg, String borderHex,
            int totalCount, long totalCents,
            List<LocalDatabaseHelper.MerchantTransactionItem> items, String emptyMsg
    ) {
        LinearLayout section = new LinearLayout(ctx);
        section.setOrientation(LinearLayout.VERTICAL);
        section.setBackground(roundedBg(ctx, C_SURFACE, 14, borderHex, 1));
        section.setPadding(dp(ctx, 12), dp(ctx, 12), dp(ctx, 12), dp(ctx, 12));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(0, dp(ctx, 8), 0, dp(ctx, 6));
        section.setLayoutParams(slp);

        // Styled Section Header Bar
        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setBackground(roundedBg(ctx, headerBg, 10, null, 0));
        hdr.setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8));

        TextView tvBadge = makeText(ctx, badgeText, 10, C_PRIMARY, true);
        tvBadge.setBackground(roundedBg(ctx, accentColor, 6, null, 0));
        tvBadge.setPadding(dp(ctx, 7), dp(ctx, 2), dp(ctx, 7), dp(ctx, 2));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.setMargins(0, 0, dp(ctx, 8), 0);
        tvBadge.setLayoutParams(bp);
        hdr.addView(tvBadge);

        TextView tvTitle = makeText(ctx, title + " (" + totalCount + ")", 11, C_TEXT, true);
        tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(tvTitle);

        hdr.addView(makeText(ctx, FinancialLedgerEngine.formatEtb(totalCents), 12, accentColor, true));
        section.addView(hdr);

        if (items.isEmpty()) {
            TextView tvEmpty = makeText(ctx, emptyMsg, 11, C_MUTED, false);
            tvEmpty.setPadding(dp(ctx, 4), dp(ctx, 10), dp(ctx, 4), dp(ctx, 4));
            section.addView(tvEmpty);
        } else {
            for (LocalDatabaseHelper.MerchantTransactionItem item : items) {
                section.addView(buildTransactionCard(ctx, item));
            }
        }
        container.addView(section);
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
    // =========================================================================
    // TAB 3: REPORTS (DATE-FILTERED P&L, PROVIDER SETTLEMENT, FULL DETAILS)
    // =========================================================================
    private static final ActivityFilterState reportFilter = new ActivityFilterState();

    public static void renderReports(final Context ctx, LinearLayout container,
                                     final String userPhone, final String lang, final Callbacks cb) {
        container.removeAllViews();
        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(ctx);
        SharedPreferences sp = ctx.getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);
        final String shopName = sp.getString("shopName", "e-Cashier Business");

        container.addView(makeText(ctx, "PERIOD REPORTS & SETTLEMENT", 14, C_TEXT, true));

        // Always-Visible 2-Row Date Selector (No hidden horizontal scroll)
        LinearLayout dateRow = new LinearLayout(ctx);
        dateRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams dslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dslp.setMargins(0, dp(ctx, 8), 0, dp(ctx, 8));
        dateRow.setLayoutParams(dslp);

        String[] dateKeys = {"TODAY", "YESTERDAY", "WEEK", "MONTH"};
        String[] dateLabels = {"Today", "Yesterday", "7 Days", "Month"};
        for (int i = 0; i < dateKeys.length; i++) {
            final String dk = dateKeys[i];
            boolean active = dk.equals(reportFilter.datePreset);
            Button chip = makeBtn(ctx, dateLabels[i], active ? C_ACCENT : C_SURFACE, active ? C_PRIMARY : C_TEXT);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            chip.setPadding(dp(ctx, 4), dp(ctx, 8), dp(ctx, 4), dp(ctx, 8));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            clp.setMargins(0, 0, i < dateKeys.length - 1 ? dp(ctx, 6) : 0, 0);
            chip.setLayoutParams(clp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    reportFilter.datePreset = dk;
                    cb.onRefreshUi();
                }
            });
            dateRow.addView(chip);
        }
        container.addView(dateRow);

        boolean isCustom = "CUSTOM".equals(reportFilter.datePreset);
        Button btnCustomRange = makeBtn(ctx,
                isCustom ? "📅 Custom Date Range (Selected)" : "📅 Custom Date Range",
                isCustom ? C_ACCENT : C_CARD,
                isCustom ? C_PRIMARY : C_TEXT);
        btnCustomRange.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnCustomRange.setPadding(dp(ctx, 12), dp(ctx, 9), dp(ctx, 12), dp(ctx, 9));
        LinearLayout.LayoutParams cblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cblp.setMargins(0, 0, 0, dp(ctx, 8));
        btnCustomRange.setLayoutParams(cblp);
        btnCustomRange.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                reportFilter.datePreset = "CUSTOM";
                if (reportFilter.customStartMs <= 0L) {
                    FinancialLedgerEngine.DateRange todayDef = FinancialLedgerEngine.getDayRange(System.currentTimeMillis());
                    reportFilter.customStartMs = todayDef.startMs;
                    reportFilter.customEndMs = todayDef.endMs;
                }
                cb.onRefreshUi();
            }
        });
        container.addView(btnCustomRange);

        // Custom From / To Date Picker Row
        if ("CUSTOM".equals(reportFilter.datePreset)) {
            final SimpleDateFormat df = new SimpleDateFormat("dd MMM yyyy", Locale.US);
            LinearLayout customCard = new LinearLayout(ctx);
            customCard.setOrientation(LinearLayout.HORIZONTAL);
            customCard.setBackground(roundedBg(ctx, C_SURFACE, 12, C_BORDER, 1));
            customCard.setPadding(dp(ctx, 10), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMargins(0, 0, 0, dp(ctx, 10));
            customCard.setLayoutParams(clp);

            long sMs = reportFilter.customStartMs > 0 ? reportFilter.customStartMs : System.currentTimeMillis();
            long eMs = reportFilter.customEndMs > 0 ? reportFilter.customEndMs : System.currentTimeMillis();

            Button btnFrom = makeBtn(ctx, "From: " + df.format(new Date(sMs)), C_CARD, C_TEXT);
            btnFrom.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            flp.setMargins(0, 0, dp(ctx, 6), 0);
            btnFrom.setLayoutParams(flp);
            btnFrom.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    showDatePicker(ctx, reportFilter.customStartMs, false, new DatePickedCallback() {
                        @Override public void onPicked(long startOfDayMs) {
                            reportFilter.customStartMs = startOfDayMs;
                            if (reportFilter.customEndMs < startOfDayMs) {
                                reportFilter.customEndMs = startOfDayMs + (24L * 60L * 60L * 1000L) - 1L;
                            }
                            cb.onRefreshUi();
                        }
                    });
                }
            });

            Button btnTo = makeBtn(ctx, "To: " + df.format(new Date(eMs)), C_CARD, C_TEXT);
            btnTo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            btnTo.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            btnTo.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    showDatePicker(ctx, reportFilter.customEndMs, true, new DatePickedCallback() {
                        @Override public void onPicked(long endOfDayMs) {
                            reportFilter.customEndMs = endOfDayMs;
                            if (reportFilter.customStartMs <= 0 || reportFilter.customStartMs > endOfDayMs) {
                                reportFilter.customStartMs = endOfDayMs - (24L * 60L * 60L * 1000L) + 1L;
                            }
                            cb.onRefreshUi();
                        }
                    });
                }
            });

            customCard.addView(btnFrom);
            customCard.addView(btnTo);
            container.addView(customCard);
        }

        final FinancialLedgerEngine.DateRange range = resolveDateRange(reportFilter);
        final FinancialLedgerEngine.MerchantSummary sum = db.getMerchantSummary(userPhone, range.startMs, range.endMs);

        addPeriodReportCard(ctx, container, "Report Period: " + range.label, sum);

        // Per-Provider Settlement Card for Selected Period
        LinearLayout settleCard = new LinearLayout(ctx);
        settleCard.setOrientation(LinearLayout.VERTICAL);
        settleCard.setBackground(roundedBg(ctx, C_CARD, 14, C_BORDER, 1));
        settleCard.setPadding(dp(ctx, 14), dp(ctx, 14), dp(ctx, 14), dp(ctx, 14));
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scLp.setMargins(0, dp(ctx, 6), 0, dp(ctx, 12));
        settleCard.setLayoutParams(scLp);

        settleCard.addView(makeText(ctx, "SETTLEMENT BY PROVIDER (" + range.label.toUpperCase(Locale.US) + ")", 11, C_LIME, true));
        addKeyValueRow(ctx, settleCard, "Cash in Drawer", FinancialLedgerEngine.formatEtb(sum.cashInDrawerCents), C_TEXT);

        java.util.LinkedHashSet<String> allProviders = new java.util.LinkedHashSet<>();
        allProviders.addAll(sum.providerTotalsCents.keySet());
        allProviders.addAll(sum.providerDebitsCents.keySet());
        for (String prov : allProviders) {
            long cred = sum.providerTotalsCents.containsKey(prov) ? sum.providerTotalsCents.get(prov) : 0L;
            long deb = sum.providerDebitsCents.containsKey(prov) ? sum.providerDebitsCents.get(prov) : 0L;
            long netProv = cred - deb;

            LinearLayout provBox = new LinearLayout(ctx);
            provBox.setOrientation(LinearLayout.VERTICAL);
            provBox.setBackground(roundedBg(ctx, C_SURFACE, 10, C_BORDER, 1));
            provBox.setPadding(dp(ctx, 12), dp(ctx, 9), dp(ctx, 12), dp(ctx, 9));
            LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pblp.setMargins(0, dp(ctx, 6), 0, 0);
            provBox.setLayoutParams(pblp);

            LinearLayout topRow = new LinearLayout(ctx);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView tvProv = makeText(ctx, prov, 13, C_TEXT, true);
            tvProv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView tvNet = makeText(ctx, "Net " + FinancialLedgerEngine.formatEtb(netProv), 13,
                    netProv >= 0 ? C_ACCENT : C_RED, true);
            topRow.addView(tvProv);
            topRow.addView(tvNet);
            provBox.addView(topRow);

            String subLine = "In: " + FinancialLedgerEngine.formatEtb(cred)
                    + "   •   Out: " + FinancialLedgerEngine.formatEtb(deb);
            TextView tvSub = makeText(ctx, subLine, 11, C_MUTED, false);
            tvSub.setPadding(0, dp(ctx, 3), 0, 0);
            provBox.addView(tvSub);

            settleCard.addView(provBox);
        }
        if (sum.totalFeesCents > 0 || sum.totalVatCents > 0) {
            View div = new View(ctx);
            div.setBackgroundColor(Color.parseColor(C_BORDER));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 1));
            dlp.setMargins(0, dp(ctx, 10), 0, dp(ctx, 6));
            div.setLayoutParams(dlp);
            settleCard.addView(div);
            addKeyValueRow(ctx, settleCard, "Total Fees & VAT", FinancialLedgerEngine.formatEtb(sum.totalFeesCents + sum.totalVatCents), C_AMBER);
        }
        container.addView(settleCard);

        final List<LocalDatabaseHelper.MerchantTransactionItem> periodItems = db.getMerchantTransactions(
                userPhone, range.startMs, range.endMs, "ALL", "ALL", "", 500);

        Button btnShare = makeBtn(ctx, "📤 Share Report (" + range.label + ")", C_ACCENT, C_PRIMARY);
        LinearLayout.LayoutParams shLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        shLp.setMargins(0, 0, 0, dp(ctx, 16));
        btnShare.setLayoutParams(shLp);
        btnShare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                StringBuilder sb = new StringBuilder();
                sb.append("e-ካሸር (e-Cashier) Period Report\n");
                sb.append("Business: ").append(shopName).append("\n");
                sb.append("Period: ").append(range.label).append("\n");
                sb.append("----------------------------------\n");
                sb.append("Gross Sales: ").append(FinancialLedgerEngine.formatEtb(sum.grossSalesCents)).append(" (").append(sum.creditCount).append(")\n");
                sb.append("Expenses Out: ").append(FinancialLedgerEngine.formatEtb(sum.expensesOutCents)).append(" (").append(sum.debitCount).append(")\n");
                sb.append("Net Revenue: ").append(FinancialLedgerEngine.formatEtb(sum.netRevenueCents)).append("\n");
                sb.append("Cash in Drawer: ").append(FinancialLedgerEngine.formatEtb(sum.cashInDrawerCents)).append("\n");
                for (Map.Entry<String, Long> e : sum.providerTotalsCents.entrySet()) {
                    long d = sum.providerDebitsCents.containsKey(e.getKey()) ? sum.providerDebitsCents.get(e.getKey()) : 0L;
                    sb.append(e.getKey()).append(": In ").append(FinancialLedgerEngine.formatEtb(e.getValue()))
                      .append(" / Out ").append(FinancialLedgerEngine.formatEtb(d)).append("\n");
                }
                sb.append("Transactions: ").append(periodItems.size()).append("\n");
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_SUBJECT, "e-Cashier Report - " + range.label);
                share.putExtra(Intent.EXTRA_TEXT, sb.toString());
                ctx.startActivity(Intent.createChooser(share, "Share Period Report"));
            }
        });
        container.addView(btnShare);

        // Full Transaction Details for Selected Period
        container.addView(makeText(ctx, "TRANSACTIONS IN PERIOD (" + periodItems.size() + ")", 12, C_TEXT, true));
        TextView tvHint = makeText(ctx, "Tap any transaction to view full reference, fee, balance & source SMS.", 11, C_MUTED, false);
        tvHint.setPadding(0, dp(ctx, 2), 0, dp(ctx, 8));
        container.addView(tvHint);

        if (periodItems.isEmpty()) {
            container.addView(makeText(ctx, "No transactions recorded in this period.", 12, C_MUTED, false));
        } else {
            for (LocalDatabaseHelper.MerchantTransactionItem item : periodItems) {
                container.addView(buildTransactionCard(ctx, item));
            }
        }
    }

    private interface DatePickedCallback {
        void onPicked(long millis);
    }

    private static void showDatePicker(Context ctx, long initialMs, final boolean endOfDay, final DatePickedCallback cb) {
        final java.util.Calendar cal = java.util.Calendar.getInstance();
        if (initialMs > 0) cal.setTimeInMillis(initialMs);
        new android.app.DatePickerDialog(
                ctx,
                new android.app.DatePickerDialog.OnDateSetListener() {
                    @Override
                    public void onDateSet(android.widget.DatePicker view, int year, int month, int dayOfMonth) {
                        java.util.Calendar picked = java.util.Calendar.getInstance();
                        picked.set(year, month, dayOfMonth, endOfDay ? 23 : 0, endOfDay ? 59 : 0, endOfDay ? 59 : 0);
                        picked.set(java.util.Calendar.MILLISECOND, endOfDay ? 999 : 0);
                        cb.onPicked(picked.getTimeInMillis());
                    }
                },
                cal.get(java.util.Calendar.YEAR),
                cal.get(java.util.Calendar.MONTH),
                cal.get(java.util.Calendar.DAY_OF_MONTH)
        ).show();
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

        profCard.addView(makeText(ctx, "Shop Name", 11, C_MUTED, true));
        final EditText etShop = makeDarkInput(ctx, "Shop / Business Name", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        etShop.setText(sp.getString("shopName", ""));
        profCard.addView(etShop);

        profCard.addView(makeText(ctx, "Business Category", 11, C_MUTED, true));
        final String[] cats = {"Retail / Mini-Market", "Barbershop / Salon", "Cafe / Restaurant", "Pharmacy / Clinic", "Services / Other"};
        final Spinner spCat = makeDarkSpinner(ctx, cats);
        String savedCat = sp.getString("businessCategory", cats[0]);
        for (int i = 0; i < cats.length; i++) if (cats[i].equals(savedCat)) spCat.setSelection(i);
        profCard.addView(spCat);

        profCard.addView(makeText(ctx, "Device Role", 11, C_MUTED, true));
        final String[] roles = {"OWNER", "CASHIER"};
        final Spinner spRole = makeDarkSpinner(ctx, roles);
        String savedRole = sp.getString("merchantRole", "OWNER");
        spRole.setSelection("CASHIER".equals(savedRole) ? 1 : 0);
        profCard.addView(spRole);

        profCard.addView(makeText(ctx, "Voice & UI Language", 11, C_MUTED, true));
        final String[] langLabels = {"Amharic (አማርኛ)", "Afaan Oromo", "English"};
        final String[] langCodes = {"AM", "OM", "EN"};
        final Spinner spLang = makeDarkSpinner(ctx, langLabels);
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

        // Shop Relay & Cashier Pairing Card
        final SharedPreferences spRelay = ctx.getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);
        final String currentRole = spRelay.getString("merchantRole", "OWNER");
        final RelayManager rm = RelayManager.getInstance();
        LinearLayout relayCard = new LinearLayout(ctx);
        relayCard.setOrientation(LinearLayout.VERTICAL);
        relayCard.setBackground(roundedBg(ctx, C_CARD, 14, C_BORDER, 1));
        relayCard.setPadding(dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), dp(ctx, 16));
        LinearLayout.LayoutParams rcp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rcp.setMargins(0, 0, 0, dp(ctx, 14));
        relayCard.setLayoutParams(rcp);

        relayCard.addView(makeText(ctx, "Shop Relay & Cashier Pairing", 16, C_TEXT, true));
        TextView tvRelayDesc = makeText(ctx,
            "OWNER".equalsIgnoreCase(currentRole)
                ? "Share your 6-digit Shop Code with Cashiers so incoming shop payments appear live on their phone (without your balance or personal SMS)."
                : "Enter the Owner's 6-digit Shop Code to receive verified shop payment confirmations in real time.",
            12, C_MUTED, false);
        LinearLayout.LayoutParams rdp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rdp.setMargins(0, dp(ctx, 4), 0, dp(ctx, 12));
        tvRelayDesc.setLayoutParams(rdp);
        relayCard.addView(tvRelayDesc);

        if ("OWNER".equalsIgnoreCase(currentRole)) {
            String savedCode = rm.getOwnerShopCode(ctx);
            final TextView tvShopCode = makeText(ctx,
                savedCode.isEmpty() ? "Shop Code: Not generated yet" : "Shop Code: " + savedCode,
                16, C_ACCENT, true);
            LinearLayout.LayoutParams scp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            scp.setMargins(0, 0, 0, dp(ctx, 10));
            tvShopCode.setLayoutParams(scp);
            relayCard.addView(tvShopCode);

            final Button btnGenCode = makeBtn(ctx,
                savedCode.isEmpty() ? "Generate 6-Digit Shop Code" : "Refresh / View Shop Code",
                C_ACCENT, C_PRIMARY);
            LinearLayout.LayoutParams gbp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            gbp.setMargins(0, 0, 0, dp(ctx, 12));
            btnGenCode.setLayoutParams(gbp);
            btnGenCode.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    btnGenCode.setEnabled(false);
                    btnGenCode.setText("Generating...");
                    final String shopName = spRelay.getString("shopName", "My Shop");
                    new Thread(new Runnable() {
                        @Override public void run() {
                            final SupabaseClient.ApiResponse res = SupabaseClient.getInstance().generateShopCode(ctx, shopName);
                            new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                                @Override public void run() {
                                    btnGenCode.setEnabled(true);
                                    btnGenCode.setText("Refresh / View Shop Code");
                                    if (res.isSuccess && res.body != null) {
                                        try {
                                            org.json.JSONObject obj = new org.json.JSONObject(res.body);
                                            String code = obj.optString("shopCode", "");
                                            if (!code.isEmpty()) {
                                                rm.setOwnerShopCode(ctx, code);
                                                tvShopCode.setText("Shop Code: " + code);
                                                Toast.makeText(ctx, "Shop Code ready: " + code, Toast.LENGTH_SHORT).show();
                                                cb.onProfileUpdated();
                                            }
                                        } catch (Exception e) {
                                            Toast.makeText(ctx, "Could not parse Shop Code", Toast.LENGTH_SHORT).show();
                                        }
                                    } else {
                                        Toast.makeText(ctx, res.errorMessage != null ? res.errorMessage : "Failed to generate code", Toast.LENGTH_SHORT).show();
                                    }
                                }
                            });
                        }
                    }).start();
                }
            });
            relayCard.addView(btnGenCode);

            relayCard.addView(makeText(ctx, "Allowed Shop Providers (comma-separated, blank = all)", 12, C_TEXT, true));
            final EditText etProviders = new EditText(ctx);
            etProviders.setText(rm.getAllowedProvidersCsv(ctx));
            etProviders.setHint("e.g. TELEBIRR, CBE, CBE_BIRR, BOA");
            etProviders.setHintTextColor(Color.parseColor(C_MUTED));
            etProviders.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            etProviders.setTextColor(Color.parseColor(C_TEXT));
            etProviders.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
            etProviders.setBackground(roundedBg(ctx, C_SURFACE, 8, C_BORDER, 1));
            LinearLayout.LayoutParams epp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            epp.setMargins(0, dp(ctx, 6), 0, dp(ctx, 10));
            etProviders.setLayoutParams(epp);
            relayCard.addView(etProviders);

            Button btnSaveProviders = makeBtn(ctx, "Save Relay Filter", C_SURFACE, C_ACCENT);
            btnSaveProviders.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            btnSaveProviders.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    rm.setAllowedProvidersCsv(ctx, etProviders.getText().toString().trim());
                    Toast.makeText(ctx, "Allowed shop providers saved", Toast.LENGTH_SHORT).show();
                }
            });
            relayCard.addView(btnSaveProviders);

            // Joined Cashiers Management Section
            LinearLayout cashiersHeader = new LinearLayout(ctx);
            cashiersHeader.setOrientation(LinearLayout.HORIZONTAL);
            cashiersHeader.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams chp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chp.setMargins(0, dp(ctx, 16), 0, dp(ctx, 8));
            cashiersHeader.setLayoutParams(chp);
            TextView tvCashiersTitle = makeText(ctx, "Joined Cashiers", 14, C_TEXT, true);
            tvCashiersTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            cashiersHeader.addView(tvCashiersTitle);

            final Button btnRefreshCashiers = makeBtn(ctx, "Refresh", C_SURFACE, C_ACCENT);
            btnRefreshCashiers.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            btnRefreshCashiers.setPadding(dp(ctx, 12), dp(ctx, 5), dp(ctx, 12), dp(ctx, 5));
            cashiersHeader.addView(btnRefreshCashiers);
            relayCard.addView(cashiersHeader);

            final LinearLayout cashiersContainer = new LinearLayout(ctx);
            cashiersContainer.setOrientation(LinearLayout.VERTICAL);
            relayCard.addView(cashiersContainer);

            final Runnable loadCashiers = new Runnable() {
                @Override public void run() {
                    cashiersContainer.removeAllViews();
                    cashiersContainer.addView(makeText(ctx, "Loading cashiers...", 12, C_MUTED, false));
                    rm.fetchCashiersAsync(ctx, new RelayManager.CashiersCallback() {
                        @Override public void onResult(boolean ok, java.util.List<RelayManager.ShopCashier> cashiers, String message) {
                            renderOwnerCashierRows(ctx, rm, cashiersContainer, cashiers, ok, message);
                        }
                    });
                }
            };
            btnRefreshCashiers.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { loadCashiers.run(); }
            });
            loadCashiers.run();
        } else {
            String paired = rm.getPairedShopName(ctx);
            final TextView tvPaired = makeText(ctx,
                paired.isEmpty() ? "Status: Not paired with an Owner yet" : "● Paired with: " + paired,
                14, paired.isEmpty() ? C_AMBER : C_ACCENT, true);
            LinearLayout.LayoutParams ptp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ptp.setMargins(0, 0, 0, dp(ctx, 10));
            tvPaired.setLayoutParams(ptp);
            relayCard.addView(tvPaired);

            final EditText etShopCode = new EditText(ctx);
            etShopCode.setHint("Enter 6-digit Shop Code");
            etShopCode.setHintTextColor(Color.parseColor(C_MUTED));
            etShopCode.setInputType(InputType.TYPE_CLASS_NUMBER);
            etShopCode.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            etShopCode.setTextColor(Color.parseColor(C_TEXT));
            etShopCode.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
            etShopCode.setBackground(roundedBg(ctx, C_SURFACE, 8, C_BORDER, 1));
            LinearLayout.LayoutParams scp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            scp.setMargins(0, 0, 0, dp(ctx, 10));
            etShopCode.setLayoutParams(scp);
            relayCard.addView(etShopCode);

            final Button btnJoinShop = makeBtn(ctx, "Join Shop", C_ACCENT, C_PRIMARY);
            btnJoinShop.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            btnJoinShop.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    final String code = etShopCode.getText().toString().trim();
                    if (code.length() < 4) {
                        Toast.makeText(ctx, "Enter the 6-digit Shop Code", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    btnJoinShop.setEnabled(false);
                    btnJoinShop.setText("Pairing...");
                    new Thread(new Runnable() {
                        @Override public void run() {
                            final SupabaseClient.ApiResponse res = SupabaseClient.getInstance().joinShopByCode(ctx, code);
                            new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                                @Override public void run() {
                                    btnJoinShop.setEnabled(true);
                                    btnJoinShop.setText("Join Shop");
                                    if (res.isSuccess && res.body != null) {
                                        try {
                                            org.json.JSONObject obj = new org.json.JSONObject(res.body);
                                            String shopName = obj.optString("shopName", "Shop");
                                            rm.setPairedShopName(ctx, shopName);
                                            tvPaired.setText("● Paired with: " + shopName);
                                            tvPaired.setTextColor(Color.parseColor(C_ACCENT));
                                            Toast.makeText(ctx, "Paired with " + shopName + "!", Toast.LENGTH_SHORT).show();
                                            cb.onProfileUpdated();
                                        } catch (Exception e) {
                                            Toast.makeText(ctx, "Paired, but response parse failed", Toast.LENGTH_SHORT).show();
                                        }
                                    } else {
                                        Toast.makeText(ctx, res.errorMessage != null ? res.errorMessage : "Invalid Shop Code", Toast.LENGTH_SHORT).show();
                                    }
                                }
                            });
                        }
                    }).start();
                }
            });
            relayCard.addView(btnJoinShop);
        }
        container.addView(relayCard);

        // Clean SME Auto-Detection Status Card (Zero-Config)
        LinearLayout autoCard = new LinearLayout(ctx);
        autoCard.setOrientation(LinearLayout.VERTICAL);
        autoCard.setBackground(roundedBg(ctx, C_SURFACE, 14, "#1B5E43", 1));
        autoCard.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
        LinearLayout.LayoutParams acLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        acLp.setMargins(0, dp(ctx, 4), 0, dp(ctx, 10));
        autoCard.setLayoutParams(acLp);
        autoCard.addView(makeText(ctx, "● Automatic Bank & Wallet Detection Active", 12, C_ACCENT, true));
        autoCard.addView(makeText(ctx, "Supports all Ethiopian banks & mobile wallets automatically. New bank formats are learned and shared safely without exposing your SMS.", 11, C_MUTED, false));
        container.addView(autoCard);

        // Collapsed Advanced Section (Hidden from everyday SMEs by default)
        final LinearLayout advBox = new LinearLayout(ctx);
        advBox.setOrientation(LinearLayout.VERTICAL);
        advBox.setVisibility(View.GONE);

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
        advBox.addView(btnAddRule);

        List<DynamicSmsParserEngine.SmsRule> rules = DynamicSmsParserEngine.getActiveRules(ctx);
        advBox.addView(makeText(ctx, "Active Rules (" + rules.size() + " loaded)", 11, C_MUTED, false));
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
            advBox.addView(row);
        }

        final Button btnAdv = makeBtn(ctx, "Advanced: SMS Rules & Custom Teach ▾", C_CARD, C_MUTED);
        btnAdv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnAdv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean show = advBox.getVisibility() != View.VISIBLE;
                advBox.setVisibility(show ? View.VISIBLE : View.GONE);
                btnAdv.setText(show ? "Hide Advanced SMS Rules ▴" : "Advanced: SMS Rules & Custom Teach ▾");
            }
        });
        container.addView(btnAdv);
        container.addView(advBox);
    }

    // =========================================================================
    // BRANDED DIALOGS & FORMS
    // =========================================================================
    private static class BrandedModal {
        final Dialog dialog;
        final LinearLayout body;
        final LinearLayout actions;

        BrandedModal(Dialog dialog, LinearLayout body, LinearLayout actions) {
            this.dialog = dialog;
            this.body = body;
            this.actions = actions;
        }
    }

    private static BrandedModal createBrandedModal(Context ctx, String badgeText, String badgeColor, String title, String subtitle) {
        final Dialog d = new Dialog(ctx);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(roundedBg(ctx, C_PRIMARY, 20, C_BORDER, 1));
        root.setPadding(dp(ctx, 18), dp(ctx, 18), dp(ctx, 18), dp(ctx, 16));

        // Branded Header
        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        if (!TextUtils.isEmpty(badgeText)) {
            TextView tvBadge = makeText(ctx, badgeText, 10, C_PRIMARY, true);
            tvBadge.setBackground(roundedBg(ctx, badgeColor, 8, null, 0));
            tvBadge.setPadding(dp(ctx, 8), dp(ctx, 3), dp(ctx, 8), dp(ctx, 3));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bp.setMargins(0, 0, dp(ctx, 8), 0);
            tvBadge.setLayoutParams(bp);
            hdr.addView(tvBadge);
        }
        TextView tvTitle = makeText(ctx, title, 16, C_TEXT, true);
        tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(tvTitle);
        root.addView(hdr);

        if (!TextUtils.isEmpty(subtitle)) {
            TextView tvSub = makeText(ctx, subtitle, 11, C_MUTED, false);
            tvSub.setPadding(0, dp(ctx, 4), 0, 0);
            root.addView(tvSub);
        }

        View div = new View(ctx);
        div.setBackgroundColor(Color.parseColor(C_BORDER));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 1));
        dlp.setMargins(0, dp(ctx, 12), 0, dp(ctx, 12));
        div.setLayoutParams(dlp);
        root.addView(div);

        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scroll.setLayoutParams(slp);

        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);
        root.addView(scroll);

        LinearLayout actions = new LinearLayout(ctx);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.setMargins(0, dp(ctx, 16), 0, 0);
        actions.setLayoutParams(alp);
        root.addView(actions);

        d.setContentView(root);
        if (d.getWindow() != null) {
            int w = (int) (ctx.getResources().getDisplayMetrics().widthPixels * 0.92);
            d.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return new BrandedModal(d, body, actions);
    }

    private static EditText makeDarkInput(Context ctx, String hint, int inputType) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setInputType(inputType);
        et.setTextColor(Color.parseColor(C_TEXT));
        et.setHintTextColor(Color.parseColor(C_MUTED));
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        et.setBackground(roundedBg(ctx, C_SURFACE, 10, C_BORDER, 1));
        et.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(ctx, 4), 0, dp(ctx, 10));
        et.setLayoutParams(lp);
        return et;
    }

    private static Spinner makeDarkSpinner(final Context ctx, final String[] items) {
        final Spinner sp = new Spinner(ctx, Spinner.MODE_DIALOG) {
            @Override
            public boolean performClick() {
                try {
                    if (ctx instanceof android.app.Activity) {
                        View focused = ((android.app.Activity) ctx).getCurrentFocus();
                        if (focused != null) {
                            focused.clearFocus();
                            android.view.inputmethod.InputMethodManager imm =
                                (android.view.inputmethod.InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
                            if (imm != null) imm.hideSoftInputFromWindow(focused.getWindowToken(), 0);
                        }
                    }
                } catch (Exception ignored) {}

                final BrandedModal m = createBrandedModal(ctx, "SELECT", C_ACCENT, "Choose an Option", "Tap an item below");
                final int currentIdx = getSelectedItemPosition();
                for (int i = 0; i < items.length; i++) {
                    final int idx = i;
                    boolean selected = (i == currentIdx);
                    Button optBtn = makeBtn(
                        ctx,
                        (selected ? "✓  " : "") + items[i],
                        selected ? "#0E3A2F" : C_SURFACE,
                        selected ? C_ACCENT : C_TEXT
                    );
                    LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    blp.setMargins(0, 0, 0, dp(ctx, 8));
                    optBtn.setLayoutParams(blp);
                    optBtn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                    optBtn.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
                    optBtn.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            setSelection(idx);
                            m.dialog.dismiss();
                        }
                    });
                    m.body.addView(optBtn);
                }

                Button btnCancel = makeBtn(ctx, "Cancel", C_CARD, C_MUTED);
                btnCancel.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                btnCancel.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { m.dialog.dismiss(); }
                });
                m.actions.addView(btnCancel);
                m.dialog.show();
                return true;
            }
        };
        sp.setBackground(roundedBg(ctx, C_SURFACE, 10, C_BORDER, 1));
        sp.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(ctx, 4), 0, dp(ctx, 10));
        sp.setLayoutParams(lp);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(ctx, android.R.layout.simple_spinner_item, items) {
            @Override
            public View getView(int pos, View convertView, ViewGroup parent) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                TextView tvLabel = makeText(ctx, items[pos], 13, C_TEXT, false);
                tvLabel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(tvLabel);
                row.addView(makeText(ctx, "▾", 14, C_LIME, true));
                return row;
            }

            @Override
            public View getDropDownView(int pos, View convertView, ViewGroup parent) {
                TextView tv = (TextView) super.getDropDownView(pos, convertView, parent);
                tv.setBackgroundColor(Color.parseColor(C_SURFACE));
                tv.setTextColor(Color.parseColor(C_TEXT));
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                tv.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
                return tv;
            }
        };
        sp.setAdapter(adapter);
        return sp;
    }

    private static void addModalButtons(final Dialog d, Context ctx, LinearLayout actions,
                                        String primaryText, String primaryBg, String primaryTextColor,
                                        View.OnClickListener onPrimary) {
        Button btnCancel = makeBtn(ctx, "Cancel", C_SURFACE, C_MUTED);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMargins(0, 0, dp(ctx, 8), 0);
        btnCancel.setLayoutParams(clp);
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        actions.addView(btnCancel);

        Button btnSave = makeBtn(ctx, primaryText, primaryBg, primaryTextColor);
        btnSave.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
        btnSave.setOnClickListener(onPrimary);
        actions.addView(btnSave);
    }

    public static void showCashSaleDialog(final Context ctx, final String userPhone, String lang, final Callbacks cb) {
        final BrandedModal m = createBrandedModal(ctx, "CASH IN", C_ACCENT, "Record Cash Sale", "Adds directly to Cash in Drawer & Today's Sales");
        m.body.addView(makeText(ctx, "AMOUNT (ETB) *", 11, C_MUTED, true));
        final EditText etAmt = makeDarkInput(ctx, "e.g. 250", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        m.body.addView(etAmt);

        m.body.addView(makeText(ctx, "CUSTOMER / ITEM NOTE", 11, C_MUTED, true));
        final EditText etNote = makeDarkInput(ctx, "Optional note (e.g. Haircut, Coffee)", InputType.TYPE_CLASS_TEXT);
        m.body.addView(etNote);

        addModalButtons(m.dialog, ctx, m.actions, "Save Sale", C_ACCENT, C_PRIMARY, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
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
                m.dialog.dismiss();
                cb.onRefreshUi();
            }
        });
        m.dialog.show();
    }

    public static void showExpenseDialog(final Context ctx, final String userPhone, String lang, final Callbacks cb) {
        final BrandedModal m = createBrandedModal(ctx, "DEBIT", C_RED, "Record Expense / Payout", "Deducted from Cash in Drawer & Net Revenue");
        m.body.addView(makeText(ctx, "AMOUNT (ETB) *", 11, C_MUTED, true));
        final EditText etAmt = makeDarkInput(ctx, "e.g. 500", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        m.body.addView(etAmt);

        m.body.addView(makeText(ctx, "CATEGORY", 11, C_MUTED, true));
        final EditText etCat = makeDarkInput(ctx, "e.g. Supplier, Rent, Utilities", InputType.TYPE_CLASS_TEXT);
        m.body.addView(etCat);

        m.body.addView(makeText(ctx, "PAID TO", 11, C_MUTED, true));
        final EditText etParty = makeDarkInput(ctx, "Supplier or recipient name", InputType.TYPE_CLASS_TEXT);
        m.body.addView(etParty);

        addModalButtons(m.dialog, ctx, m.actions, "Save Expense", C_RED, "#FFFFFF", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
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
                m.dialog.dismiss();
                cb.onRefreshUi();
            }
        });
        m.dialog.show();
    }

    public static void showPasteSmsDialog(final Context ctx, String lang, final Callbacks cb) {
        final BrandedModal m = createBrandedModal(ctx, "SMS", C_LIME, "Import Financial SMS", "Supports any bank or mobile wallet via Dynamic Rule Engine");
        m.body.addView(makeText(ctx, "SENDER ID (OPTIONAL)", 11, C_MUTED, true));
        final EditText etSender = makeDarkInput(ctx, "e.g. 127, CBE, Awash, Zemen", InputType.TYPE_CLASS_TEXT);
        m.body.addView(etSender);

        m.body.addView(makeText(ctx, "SMS MESSAGE BODY *", 11, C_MUTED, true));
        final EditText etBody = makeDarkInput(ctx, "Paste bank or mobile money SMS here...", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        etBody.setMinLines(4);
        etBody.setGravity(Gravity.TOP | Gravity.START);
        m.body.addView(etBody);

        addModalButtons(m.dialog, ctx, m.actions, "Process SMS", C_ACCENT, C_PRIMARY, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String body = etBody.getText().toString().trim();
                String sender = etSender.getText().toString().trim();
                if (body.isEmpty()) {
                    Toast.makeText(ctx, "Paste an SMS message first", Toast.LENGTH_SHORT).show();
                    return;
                }
                DynamicSmsParserEngine.ProcessResult res = DynamicSmsParserEngine.processSms(
                        ctx, sender, body, System.currentTimeMillis());
                if (res.type == DynamicSmsParserEngine.ResultType.INCOMING_CREDIT
                        || res.type == DynamicSmsParserEngine.ResultType.OUTGOING_DEBIT) {
                    Toast.makeText(ctx, res.provider + " " + res.direction + ": "
                            + FinancialLedgerEngine.formatEtb(res.amountCents), Toast.LENGTH_LONG).show();
                    m.dialog.dismiss();
                    cb.onRefreshUi();
                } else if (res.type == DynamicSmsParserEngine.ResultType.DUPLICATE_TRANSACTION) {
                    Toast.makeText(ctx, "Duplicate reference: " + res.reference, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(ctx, "Could not recognize financial SMS. Try adding a Custom Rule in Settings.", Toast.LENGTH_LONG).show();
                }
            }
        });
        m.dialog.show();
    }

    public static void showCustomRuleDialog(final Context ctx, final Callbacks cb) {
        final BrandedModal m = createBrandedModal(ctx, "RULE", C_LIME, "Add & Test Custom SMS Rule", "Extend e-Cashier for any new bank or wallet");
        m.body.addView(makeText(ctx, "PROVIDER NAME *", 11, C_MUTED, true));
        final EditText etProvider = makeDarkInput(ctx, "e.g. Nib Bank, Enat Bank", InputType.TYPE_CLASS_TEXT);
        m.body.addView(etProvider);

        m.body.addView(makeText(ctx, "DIRECTION *", 11, C_MUTED, true));
        final Spinner spDir = makeDarkSpinner(ctx, new String[]{"CREDIT", "DEBIT"});
        m.body.addView(spDir);

        m.body.addView(makeText(ctx, "SENDER KEYWORD", 11, C_MUTED, true));
        final EditText etSender = makeDarkInput(ctx, "e.g. NibBank", InputType.TYPE_CLASS_TEXT);
        m.body.addView(etSender);

        m.body.addView(makeText(ctx, "BODY KEYWORD *", 11, C_MUTED, true));
        final EditText etMust = makeDarkInput(ctx, "e.g. credited, transferred", InputType.TYPE_CLASS_TEXT);
        m.body.addView(etMust);

        m.body.addView(makeText(ctx, "SAMPLE SMS TO TEST (OPTIONAL)", 11, C_MUTED, true));
        final EditText etSample = makeDarkInput(ctx, "Paste a sample SMS to verify extraction...", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        etSample.setMinLines(3);
        etSample.setGravity(Gravity.TOP | Gravity.START);
        m.body.addView(etSample);

        addModalButtons(m.dialog, ctx, m.actions, "Save Rule", C_ACCENT, C_PRIMARY, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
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
                m.dialog.dismiss();
                cb.onRefreshUi();
            }
        });
        m.dialog.show();
    }

    public static void showShiftDialog(final Context ctx, final String userPhone, String lang, final Callbacks cb) {
        final LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(ctx);
        final LocalDatabaseHelper.ShiftRecord active = db.getActiveShift(userPhone);
        SharedPreferences sp = ctx.getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);
        final String userName = sp.getString("userFullName", "Cashier");

        String sub = active == null
                ? "Start a tracked shift for " + userName
                : "Opened at " + new SimpleDateFormat("hh:mm a", Locale.US).format(new Date(active.openedAtMs));
        final BrandedModal m = createBrandedModal(ctx, "SHIFT", C_LIME,
                active == null ? "Open Cashier Shift" : "Close Cashier Shift", sub);

        m.body.addView(makeText(ctx, active == null ? "OPENING CASH IN DRAWER (ETB)" : "COUNTED CLOSING CASH (ETB)", 11, C_MUTED, true));
        final EditText etCash = makeDarkInput(ctx, "e.g. 1000", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        m.body.addView(etCash);

        addModalButtons(m.dialog, ctx, m.actions, active == null ? "Open Shift" : "Close Shift", C_ACCENT, C_PRIMARY, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                long cents = FinancialLedgerEngine.parseDecimalToCents(etCash.getText().toString().trim());
                if (active == null) {
                    db.openShift(userPhone, userName, cents);
                    Toast.makeText(ctx, "Shift opened", Toast.LENGTH_SHORT).show();
                } else {
                    db.closeShift(userPhone, active.shiftId, cents, "");
                    Toast.makeText(ctx, "Shift closed", Toast.LENGTH_SHORT).show();
                }
                m.dialog.dismiss();
                cb.onRefreshUi();
            }
        });
        m.dialog.show();
    }

    // =========================================================================
    // UI HELPERS & TRANSACTION DETAILS MODAL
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
                showTransactionDetailsDialog(ctx, item);
            }
        });
        return card;
    }

    private static void renderOwnerCashierRows(final Context ctx, final RelayManager rm,
                                               final LinearLayout container,
                                               java.util.List<RelayManager.ShopCashier> cashiers,
                                               boolean ok, String message) {
        container.removeAllViews();
        if (!ok) {
            container.addView(makeText(ctx, message != null && !message.isEmpty() ? message : "Could not load cashiers", 12, C_RED, false));
            return;
        }
        if (cashiers == null || cashiers.isEmpty()) {
            container.addView(makeText(ctx, "No cashiers have joined yet. Share your 6-digit Shop Code above.", 12, C_MUTED, false));
            return;
        }
        for (final RelayManager.ShopCashier c : cashiers) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setBackground(roundedBg(ctx, C_SURFACE, 10, C_BORDER, 1));
            row.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.setMargins(0, 0, 0, dp(ctx, 8));
            row.setLayoutParams(rlp);

            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            LinearLayout info = new LinearLayout(ctx);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            info.addView(makeText(ctx, c.fullName, 13, C_TEXT, true));
            if (!TextUtils.isEmpty(c.phoneNumber)) {
                info.addView(makeText(ctx, c.phoneNumber, 11, C_MUTED, false));
            }
            top.addView(info);

            TextView badge = makeText(ctx, c.isActive ? "● ACTIVE" : "⏸ PAUSED", 11, c.isActive ? C_ACCENT : C_AMBER, true);
            top.addView(badge);
            row.addView(top);

            LinearLayout actions = new LinearLayout(ctx);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            alp.setMargins(0, dp(ctx, 8), 0, 0);
            actions.setLayoutParams(alp);

            Button btnRename = makeBtn(ctx, "Rename", C_CARD, C_TEXT);
            btnRename.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            btnRename.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6));
            LinearLayout.LayoutParams b1p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            b1p.setMargins(0, 0, dp(ctx, 6), 0);
            btnRename.setLayoutParams(b1p);
            btnRename.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    final BrandedModal m = createBrandedModal(ctx, "CASHIER", C_ACCENT, "Rename Cashier", c.phoneNumber);
                    final EditText etName = new EditText(ctx);
                    etName.setText(c.fullName);
                    etName.setHint("e.g. Counter 1 - Sara");
                    etName.setHintTextColor(Color.parseColor(C_MUTED));
                    etName.setTextColor(Color.parseColor(C_TEXT));
                    etName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                    etName.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
                    etName.setBackground(roundedBg(ctx, C_SURFACE, 8, C_BORDER, 1));
                    m.body.addView(etName);

                    Button btnSave = makeBtn(ctx, "Save Name", C_ACCENT, C_PRIMARY);
                    btnSave.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    btnSave.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v2) {
                            String newName = etName.getText().toString().trim();
                            if (newName.isEmpty()) return;
                            m.dialog.dismiss();
                            rm.updateCashierAsync(ctx, c.id, newName, null, new RelayManager.CashiersCallback() {
                                @Override public void onResult(boolean ok2, java.util.List<RelayManager.ShopCashier> list2, String msg2) {
                                    renderOwnerCashierRows(ctx, rm, container, list2, ok2, msg2);
                                }
                            });
                        }
                    });
                    m.actions.addView(btnSave);
                    m.dialog.show();
                }
            });
            actions.addView(btnRename);

            Button btnPause = makeBtn(ctx,
                c.isActive ? "Pause" : "Resume",
                c.isActive ? "#3A2E0E" : "#0E3A2F",
                c.isActive ? C_AMBER : C_ACCENT);
            btnPause.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            btnPause.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6));
            LinearLayout.LayoutParams b2p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            b2p.setMargins(0, 0, dp(ctx, 6), 0);
            btnPause.setLayoutParams(b2p);
            btnPause.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    rm.updateCashierAsync(ctx, c.id, null, !c.isActive, new RelayManager.CashiersCallback() {
                        @Override public void onResult(boolean ok2, java.util.List<RelayManager.ShopCashier> list2, String msg2) {
                            Toast.makeText(ctx, c.isActive ? "Cashier paused" : "Cashier resumed", Toast.LENGTH_SHORT).show();
                            renderOwnerCashierRows(ctx, rm, container, list2, ok2, msg2);
                        }
                    });
                }
            });
            actions.addView(btnPause);

            Button btnRemove = makeBtn(ctx, "Remove", "#3B1822", C_RED);
            btnRemove.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            btnRemove.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6));
            btnRemove.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            btnRemove.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    final BrandedModal m = createBrandedModal(ctx, "REMOVE", C_RED, "Remove Cashier?",
                        c.fullName + " will stop receiving live shop payment relays.");
                    Button btnConfirm = makeBtn(ctx, "Yes, Remove Cashier", "#3B1822", C_RED);
                    LinearLayout.LayoutParams rcp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rcp.setMargins(0, 0, 0, dp(ctx, 8));
                    btnConfirm.setLayoutParams(rcp);
                    btnConfirm.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v2) {
                            m.dialog.dismiss();
                            rm.removeCashierAsync(ctx, c.id, new RelayManager.CashiersCallback() {
                                @Override public void onResult(boolean ok2, java.util.List<RelayManager.ShopCashier> list2, String msg2) {
                                    Toast.makeText(ctx, "Cashier removed", Toast.LENGTH_SHORT).show();
                                    renderOwnerCashierRows(ctx, rm, container, list2, ok2, msg2);
                                }
                            });
                        }
                    });
                    Button btnCancel = makeBtn(ctx, "Cancel", C_CARD, C_TEXT);
                    btnCancel.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    btnCancel.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v2) { m.dialog.dismiss(); }
                    });
                    m.actions.addView(btnConfirm);
                    m.actions.addView(btnCancel);
                    m.dialog.show();
                }
            });
            actions.addView(btnRemove);

            row.addView(actions);
            container.addView(row);
        }
    }

    private static void showTransactionDetailsDialog(Context ctx, LocalDatabaseHelper.MerchantTransactionItem item) {
        boolean isDebit = "DEBIT".equalsIgnoreCase(item.direction);
        String dirBadge = isDebit ? "DEBIT" : "CREDIT";
        String dirColor = isDebit ? C_RED : C_ACCENT;

        final BrandedModal m = createBrandedModal(ctx, dirBadge, dirColor, item.provider, item.timeStr + " • " + item.status);

        // Hero Amount Card
        LinearLayout amtBox = new LinearLayout(ctx);
        amtBox.setOrientation(LinearLayout.VERTICAL);
        amtBox.setBackground(roundedBg(ctx, C_CARD, 14, C_BORDER, 1));
        amtBox.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
        LinearLayout.LayoutParams abp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        abp.setMargins(0, 0, 0, dp(ctx, 10));
        amtBox.setLayoutParams(abp);
        amtBox.addView(makeText(ctx, isDebit ? "AMOUNT PAID OUT" : "AMOUNT RECEIVED", 10, C_MUTED, true));
        String heroAmt = isDebit
                ? FinancialLedgerEngine.formatEtb(-Math.abs(item.amountCents))
                : FinancialLedgerEngine.formatEtb(item.amountCents);
        amtBox.addView(makeText(ctx, heroAmt, 24, dirColor, true));
        m.body.addView(amtBox);

        // Structured Key-Value Details Card
        LinearLayout infoCard = new LinearLayout(ctx);
        infoCard.setOrientation(LinearLayout.VERTICAL);
        infoCard.setBackground(roundedBg(ctx, C_SURFACE, 14, C_BORDER, 1));
        infoCard.setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 10));
        addKeyValueRow(ctx, infoCard, "Counterparty", item.counterparty, C_TEXT);
        addKeyValueRow(ctx, infoCard, "Reference ID", item.reference, C_LIME);
        addKeyValueRow(ctx, infoCard, "Category", item.category, C_TEXT);
        if (item.feeCents > 0) {
            addKeyValueRow(ctx, infoCard, "Service Fee", FinancialLedgerEngine.formatEtb(item.feeCents), C_AMBER);
        }
        if (item.vatCents > 0) {
            addKeyValueRow(ctx, infoCard, "VAT", FinancialLedgerEngine.formatEtb(item.vatCents), C_AMBER);
        }
        if (item.balanceAfterCents >= 0) {
            addKeyValueRow(ctx, infoCard, "Account Balance After", FinancialLedgerEngine.formatEtb(item.balanceAfterCents), C_ACCENT);
        }
        m.body.addView(infoCard);

        // Optional collapsible Source SMS toggle (hidden by default)
        if (!TextUtils.isEmpty(item.rawSms)) {
            final TextView tvRaw = makeText(ctx, item.rawSms, 11, C_MUTED, false);
            tvRaw.setBackground(roundedBg(ctx, C_SURFACE, 10, C_BORDER, 1));
            tvRaw.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
            tvRaw.setVisibility(View.GONE);

            final Button btnToggleSms = makeBtn(ctx, "View Source SMS ▾", C_CARD, C_MUTED);
            btnToggleSms.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.setMargins(0, dp(ctx, 10), 0, dp(ctx, 4));
            btnToggleSms.setLayoutParams(tlp);
            btnToggleSms.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    boolean show = tvRaw.getVisibility() != View.VISIBLE;
                    tvRaw.setVisibility(show ? View.VISIBLE : View.GONE);
                    btnToggleSms.setText(show ? "Hide Source SMS ▴" : "View Source SMS ▾");
                }
            });
            m.body.addView(btnToggleSms);
            m.body.addView(tvRaw);
        }

        SharedPreferences sp = ctx.getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);
        String role = sp.getString("merchantRole", "OWNER");
        if (!isDebit && "OWNER".equalsIgnoreCase(role)) {
            final String userPhone = sp.getString("userPhone", "");
            final Button btnPersonal = makeBtn(ctx, "🔒 Mark as Personal (Hide from Shop)", "#3B1822", C_RED);
            LinearLayout.LayoutParams pbp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pbp.setMargins(0, 0, 0, dp(ctx, 8));
            btnPersonal.setLayoutParams(pbp);
            btnPersonal.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    btnPersonal.setEnabled(false);
                    btnPersonal.setText("Hiding from Shop...");
                    RelayManager.getInstance().markAsPersonalAndRetractAsync(
                        ctx, userPhone, item.counterparty, item.reference,
                        new Runnable() {
                            @Override public void run() {
                                Toast.makeText(ctx, "Marked as personal & hidden from Cashier", Toast.LENGTH_SHORT).show();
                                m.dialog.dismiss();
                                if (ctx instanceof Callbacks) {
                                    ((Callbacks) ctx).onRefreshUi();
                                }
                            }
                        });
                }
            });
            m.actions.addView(btnPersonal);
        }

        Button btnClose = makeBtn(ctx, "Close", C_ACCENT, C_PRIMARY);
        btnClose.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { m.dialog.dismiss(); }
        });
        m.actions.addView(btnClose);
        m.dialog.show();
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
            SimpleDateFormat df = new SimpleDateFormat("dd MMM yyyy", Locale.US);
            String s = df.format(new Date(f.customStartMs));
            String e = df.format(new Date(f.customEndMs));
            String label = s.equals(e) ? s : (s + " – " + e);
            return new FinancialLedgerEngine.DateRange(f.customStartMs, f.customEndMs, label);
        }
        return FinancialLedgerEngine.getDayRange(now);
    }
}
