package et.ekashir.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Vibrator;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dynamic, provider-agnostic SMS Parsing Engine for e-Cashier.
 *
 * - Rule-driven via JSON Rule Registry cached in SQLite (seeded from assets/sms_rules_default.json).
 * - Zero hardcoded bank enums: supports any bank, MFI, or mobile wallet via registry rules,
 *   merchant-created custom rules, or Generic Financial Fallback (deriving provider from Sender ID).
 * - Always-On Daily Register: captures incoming CREDITs and outgoing DEBITs 24/7 without requiring
 *   an active trip/journey.
 */
public class DynamicSmsParserEngine {

    public enum ResultType {
        IGNORED,
        FILTERED_BALANCE,
        DUPLICATE_TRANSACTION,
        INCOMING_CREDIT,
        OUTGOING_DEBIT
    }

    public static class ProcessResult {
        public final ResultType type;
        public final String provider;
        public final String direction;
        public final long amountCents;
        public final long feeCents;
        public final long vatCents;
        public final long balanceAfterCents;
        public final String counterparty;
        public final String reference;
        public final String matchedRuleId;

        public ProcessResult(ResultType type, String provider, String direction,
                             long amountCents, long feeCents, long vatCents, long balanceAfterCents,
                             String counterparty, String reference, String matchedRuleId) {
            this.type = type;
            this.provider = provider != null ? provider : "";
            this.direction = direction != null ? direction : "";
            this.amountCents = amountCents;
            this.feeCents = feeCents;
            this.vatCents = vatCents;
            this.balanceAfterCents = balanceAfterCents;
            this.counterparty = counterparty != null ? counterparty : "";
            this.reference = reference != null ? reference : "";
            this.matchedRuleId = matchedRuleId != null ? matchedRuleId : "";
        }
    }

    public static class SmsRule {
        public String id;
        public String provider;
        public String direction; // CREDIT or DEBIT
        public int priority = 50;
        public List<String> senderPatterns = new ArrayList<>();
        public List<String> bodyMustContain = new ArrayList<>();
        public List<String> bodyMustNotContain = new ArrayList<>();
        public String amountRegex;
        public String referenceRegex;
        public String counterpartyRegex;
        public String feeRegex;
        public String vatRegex;
        public String balanceRegex;
        public boolean isCustom;
        public boolean enabled = true;

        public static SmsRule fromJson(JSONObject obj) {
            SmsRule r = new SmsRule();
            r.id = obj.optString("id", "rule_" + System.currentTimeMillis());
            r.provider = obj.optString("provider", "Unknown");
            r.direction = obj.optString("direction", "CREDIT").toUpperCase(Locale.US);
            r.priority = obj.optInt("priority", 50);
            r.amountRegex = obj.optString("amount_regex", "");
            r.referenceRegex = obj.optString("reference_regex", "");
            r.counterpartyRegex = obj.optString("counterparty_regex", "");
            r.feeRegex = obj.optString("fee_regex", "");
            r.vatRegex = obj.optString("vat_regex", "");
            r.balanceRegex = obj.optString("balance_regex", "");
            r.isCustom = obj.optBoolean("is_custom", false);
            r.enabled = obj.optBoolean("enabled", true);

            JSONArray sp = obj.optJSONArray("sender_patterns");
            if (sp != null) {
                for (int i = 0; i < sp.length(); i++) r.senderPatterns.add(sp.optString(i, ""));
            }
            JSONArray mc = obj.optJSONArray("body_must_contain");
            if (mc != null) {
                for (int i = 0; i < mc.length(); i++) r.bodyMustContain.add(mc.optString(i, ""));
            }
            JSONArray mnc = obj.optJSONArray("body_must_not_contain");
            if (mnc != null) {
                for (int i = 0; i < mnc.length(); i++) r.bodyMustNotContain.add(mnc.optString(i, ""));
            }
            return r;
        }

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("id", id);
                obj.put("provider", provider);
                obj.put("direction", direction);
                obj.put("priority", priority);
                obj.put("sender_patterns", new JSONArray(senderPatterns));
                obj.put("body_must_contain", new JSONArray(bodyMustContain));
                obj.put("body_must_not_contain", new JSONArray(bodyMustNotContain));
                obj.put("amount_regex", amountRegex != null ? amountRegex : "");
                obj.put("reference_regex", referenceRegex != null ? referenceRegex : "");
                obj.put("counterparty_regex", counterpartyRegex != null ? counterpartyRegex : "");
                obj.put("fee_regex", feeRegex != null ? feeRegex : "");
                obj.put("vat_regex", vatRegex != null ? vatRegex : "");
                obj.put("balance_regex", balanceRegex != null ? balanceRegex : "");
                obj.put("is_custom", isCustom);
                obj.put("enabled", enabled);
            } catch (Exception ignored) {}
            return obj;
        }
    }

    private static List<SmsRule> cachedRules = null;

    private static final int DEFAULT_RULES_SEED_VERSION = 4;

    public static synchronized void ensureRulesSeeded(Context context) {
        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(context);
        SharedPreferences sp = context.getApplicationContext().getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);
        int seededVer = sp.getInt("sms_rules_seed_ver", 0);
        if (db.getSmsRuleCount() == 0 || seededVer < DEFAULT_RULES_SEED_VERSION) {
            try (InputStream is = context.getAssets().open("sms_rules_default.json");
                 BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                JSONArray arr = new JSONArray(sb.toString());
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.getJSONObject(i);
                    SmsRule r = SmsRule.fromJson(obj);
                    db.saveSmsRule(r.id, r.provider, r.direction, r.priority, obj.toString(), r.isCustom, r.enabled);
                }
                sp.edit().putInt("sms_rules_seed_ver", DEFAULT_RULES_SEED_VERSION).apply();
            } catch (Exception ignored) {}
        }
        reloadRules(context);
    }

    public static synchronized void reloadRules(Context context) {
        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(context);
        List<String> jsons = db.getAllSmsRuleJsonStrings(true);
        List<SmsRule> loaded = new ArrayList<>();
        for (String j : jsons) {
            try {
                loaded.add(SmsRule.fromJson(new JSONObject(j)));
            } catch (Exception ignored) {}
        }
        cachedRules = loaded;
    }

    public static synchronized List<SmsRule> getActiveRules(Context context) {
        if (cachedRules == null || cachedRules.isEmpty()) {
            ensureRulesSeeded(context);
        }
        return cachedRules != null ? cachedRules : new ArrayList<SmsRule>();
    }

    public static synchronized void saveCustomRule(Context context, SmsRule rule) {
        if (rule == null) return;
        rule.isCustom = true;
        rule.enabled = true;
        if (TextUtils.isEmpty(rule.id)) {
            rule.id = "custom_" + System.currentTimeMillis();
        }
        LocalDatabaseHelper.getInstance(context).saveSmsRule(
                rule.id, rule.provider, rule.direction, rule.priority,
                rule.toJson().toString(), true, true
        );
        reloadRules(context);
    }

    public static synchronized void upsertRemoteRules(Context context, JSONArray rulesArray) {
        if (rulesArray == null || rulesArray.length() == 0) return;
        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(context);
        for (int i = 0; i < rulesArray.length(); i++) {
            JSONObject obj = rulesArray.optJSONObject(i);
            if (obj == null) continue;
            SmsRule r = SmsRule.fromJson(obj);
            db.saveSmsRule(r.id, r.provider, r.direction, r.priority, obj.toString(), false, r.enabled);
        }
        reloadRules(context);
    }

    public static void syncRemoteRulesAsync(final Context context, final boolean force) {
        final Context appCtx = context.getApplicationContext();
        final SharedPreferences sp = appCtx.getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        long lastCheck = sp.getLong("remote_sms_rules_last_check_ms", 0L);
        if (!force && (now - lastCheck) < 30 * 60 * 1000L) {
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    long sinceMs = sp.getLong("remote_sms_rules_since_ms", 0L);
                    SupabaseClient.ApiResponse res = SupabaseClient.getInstance().fetchGlobalSmsRules(appCtx, sinceMs);
                    if (res.isSuccess && res.body != null && !res.body.isEmpty()) {
                        JSONObject json = new JSONObject(res.body);
                        JSONArray rules = json.optJSONArray("rules");
                        if (rules != null && rules.length() > 0) {
                            upsertRemoteRules(appCtx, rules);
                            long maxUpdated = sinceMs;
                            for (int i = 0; i < rules.length(); i++) {
                                JSONObject r = rules.optJSONObject(i);
                                if (r != null) {
                                    long u = r.optLong("updated_at_ms", 0L);
                                    if (u > maxUpdated) maxUpdated = u;
                                }
                            }
                            sp.edit().putLong("remote_sms_rules_since_ms", maxUpdated).apply();
                        }
                        sp.edit().putLong("remote_sms_rules_last_check_ms", System.currentTimeMillis()).apply();
                    }
                } catch (Exception ignored) {}
            }
        }).start();
    }

    /**
     * Stateless dry-run parser: tests a message against active rules (or generic fallback)
     * without writing to SQLite or triggering voice/sync. Ideal for UI rule testing.
     */
    public static ProcessResult parseOnly(Context context, String sender, String rawText, long timestampMillis) {
        if (rawText == null || rawText.trim().isEmpty()) {
            return new ProcessResult(ResultType.IGNORED, "", "", 0, 0, 0, -1, "", "", "");
        }
        String lower = rawText.toLowerCase(Locale.US);

        // Filter OTP / non-financial / welcome messages
        if (lower.contains("otp") || lower.contains("verification code") || lower.contains("one-time password")
                || lower.contains("welcome to") || lower.contains("pin code")) {
            return new ProcessResult(ResultType.IGNORED, "", "", 0, 0, 0, -1, "", "", "");
        }

        // Filter balance-only alerts
        boolean hasCreditOrDebitVerb = lower.contains("received") || lower.contains("credited") || lower.contains("credit transaction")
                || lower.contains("deposited") || lower.contains("transferred") || lower.contains("transfer of")
                || lower.contains("debited") || lower.contains("debit transaction") || lower.contains("debit of")
                || lower.contains("deducted") || lower.contains("paid") || lower.contains("sent etb")
                || lower.contains("withdrawn") || lower.contains("withdrew")
                || rawText.contains("ደርሶዎታል") || rawText.contains("ገቢ") || rawText.contains("ልከዋል") || rawText.contains("ተቀንሷል");
        boolean isBalanceOnly = (lower.contains("balance is") || lower.contains("current balance") || rawText.contains("ቀሪ ሂሳብ"))
                && !hasCreditOrDebitVerb;
        if (isBalanceOnly) {
            return new ProcessResult(ResultType.FILTERED_BALANCE, "", "", 0, 0, 0, -1, "", "", "");
        }

        List<SmsRule> rules = getActiveRules(context);
        for (SmsRule rule : rules) {
            if (!rule.enabled) continue;
            if (matchesRule(rule, sender, rawText)) {
                ProcessResult res = extractWithRule(rule, sender, rawText, timestampMillis);
                if (res != null && res.amountCents > 0) {
                    return res;
                }
            }
        }

        // Generic Financial Fallback for any unrecognized bank / MFI / wallet SMS
        return parseGenericFallback(sender, rawText, timestampMillis);
    }

    /**
     * Full background-safe SMS processor: parses, deduplicates, saves to Always-On Daily Register,
     * queues cloud sync, vibrates, and announces incoming credits via VoiceAnnouncementManager.
     */
    public static synchronized ProcessResult processSms(Context context, String sender, String rawText, long timestampMillis) {
        if (context == null || rawText == null || rawText.trim().isEmpty()) {
            return new ProcessResult(ResultType.IGNORED, "", "", 0, 0, 0, -1, "", "", "");
        }
        Context appCtx = context.getApplicationContext();
        SharedPreferences sp = appCtx.getSharedPreferences("e-CashierPrefs", Context.MODE_PRIVATE);
        boolean isUserRegistered = sp.getBoolean("isUserRegistered", false);
        boolean userPhoneVerified = sp.getBoolean("userPhoneVerified", false);
        String userPhone = sp.getString("userPhone", "");
        String userLanguage = sp.getString("userLanguage", "AM");

        if (!isUserRegistered || !userPhoneVerified || TextUtils.isEmpty(userPhone)) {
            return new ProcessResult(ResultType.IGNORED, "", "", 0, 0, 0, -1, "", "", "");
        }

        if (timestampMillis <= 0) {
            timestampMillis = System.currentTimeMillis();
        }

        ProcessResult parsed = parseOnly(appCtx, sender, rawText, timestampMillis);
        if (parsed.type == ResultType.IGNORED || parsed.type == ResultType.FILTERED_BALANCE || parsed.amountCents <= 0) {
            return parsed;
        }

        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(appCtx);
        if (!TextUtils.isEmpty(parsed.reference)
                && db.isCompositeTransactionProcessed(parsed.reference, parsed.direction, parsed.amountCents)) {
            return new ProcessResult(ResultType.DUPLICATE_TRANSACTION, parsed.provider, parsed.direction,
                    parsed.amountCents, parsed.feeCents, parsed.vatCents, parsed.balanceAfterCents,
                    parsed.counterparty, parsed.reference, parsed.matchedRuleId);
        }

        String effectiveRef = !TextUtils.isEmpty(parsed.reference)
                ? db.resolveUniqueReference(parsed.reference)
                : "";
        boolean isSecondarySameRef = !TextUtils.isEmpty(parsed.reference) && !effectiveRef.equals(parsed.reference);

        Date eventDate = FinancialLedgerEngine.extractEventDate(rawText);
        long eventTs = eventDate != null ? eventDate.getTime() : timestampMillis;
        String timeStr = new SimpleDateFormat("hh:mm a", Locale.US).format(new Date(eventTs));

        LocalDatabaseHelper.ShiftRecord activeShift = db.getActiveShift(userPhone);
        String shiftId = activeShift != null ? activeShift.shiftId : ("REG-" + getAddisDateStr(eventTs));
        String category = "DEBIT".equals(parsed.direction) ? inferExpenseCategory(rawText) : "Sales";
        String party = parsed.counterparty;
        if (isSecondarySameRef && "DEBIT".equals(parsed.direction)) {
            category = "Bank Fee";
            if (TextUtils.isEmpty(party) || "Recipient".equalsIgnoreCase(party)) {
                party = parsed.provider + " Service Charge";
            }
        }
        String txnId = "TXN-" + System.currentTimeMillis() + "-" + (int) (Math.random() * 9000 + 1000);

        db.insertMerchantTransaction(
                userPhone,
                txnId,
                parsed.provider,
                parsed.direction,
                parsed.amountCents,
                parsed.feeCents,
                parsed.vatCents,
                parsed.balanceAfterCents,
                effectiveRef,
                timestampMillis,
                eventTs,
                timeStr,
                party,
                "",
                category,
                shiftId,
                rawText,
                true,
                "CONFIRMED"
        );

        if ("generic_fallback".equals(parsed.matchedRuleId)) {
            learnAndQueueSanitizedRule(appCtx, userPhone, sender, rawText, parsed);
        }

        SyncManager.getInstance().triggerSync(appCtx);

        if (parsed.type == ResultType.INCOMING_CREDIT) {
            try {
                Vibrator v = (Vibrator) appCtx.getSystemService(Context.VIBRATOR_SERVICE);
                if (v != null) v.vibrate(250);
            } catch (Exception ignored) {}

            VoiceAnnouncementManager.getInstance(appCtx).enqueuePaymentAnnouncement(
                    parsed.reference,
                    parsed.amountCents,
                    parsed.counterparty,
                    parsed.provider,
                    true,
                    userLanguage
            );

            RelayManager.getInstance().maybeRelayCreditAsync(
                    appCtx,
                    parsed.provider,
                    parsed.amountCents,
                    parsed.counterparty,
                    parsed.reference,
                    eventTs
            );
        }

        return parsed;
    }

    private static boolean matchesRule(SmsRule rule, String sender, String body) {
        String sLower = sender != null ? sender.trim().toLowerCase(Locale.US) : "";
        String bLower = body.toLowerCase(Locale.US);

        if (!rule.senderPatterns.isEmpty() && !sLower.isEmpty()) {
            boolean senderHit = false;
            for (String sp : rule.senderPatterns) {
                if (TextUtils.isEmpty(sp)) continue;
                if (sLower.contains(sp.toLowerCase(Locale.US))) {
                    senderHit = true;
                    break;
                }
            }
            // Also allow match if sender was empty/pasted manually and body names the provider
            if (!senderHit && !bLower.contains(rule.provider.toLowerCase(Locale.US))) {
                return false;
            }
        }

        for (String exc : rule.bodyMustNotContain) {
            if (TextUtils.isEmpty(exc)) continue;
            if (Pattern.compile(exc, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(body).find()) {
                return false;
            }
        }

        for (String req : rule.bodyMustContain) {
            if (TextUtils.isEmpty(req)) continue;
            if (!Pattern.compile(req, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(body).find()) {
                return false;
            }
        }
        return true;
    }

    private static ProcessResult extractWithRule(SmsRule rule, String sender, String body, long ts) {
        long amountCents = extractCentsByRegex(body, rule.amountRegex);
        if (amountCents <= 0) {
            amountCents = FinancialLedgerEngine.extractAmountInCents(body);
        }
        if (amountCents <= 0) return null;

        String ref = extractGroup(body, rule.referenceRegex);
        if (TextUtils.isEmpty(ref)) {
            ref = FinancialLedgerEngine.extractTransactionReference(body);
        }

        String party = extractGroup(body, rule.counterpartyRegex);
        if (TextUtils.isEmpty(party)) {
            party = "DEBIT".equals(rule.direction) ? "Recipient" : "Customer";
        }

        long feeCents = extractCentsByRegex(body, rule.feeRegex);
        long vatCents = extractCentsByRegex(body, rule.vatRegex);
        long balanceAfterCents = extractCentsByRegex(body, rule.balanceRegex);
        if (balanceAfterCents == 0) balanceAfterCents = -1L;

        ResultType type = "DEBIT".equals(rule.direction) ? ResultType.OUTGOING_DEBIT : ResultType.INCOMING_CREDIT;
        return new ProcessResult(type, rule.provider, rule.direction, amountCents, feeCents, vatCents,
                balanceAfterCents, party, ref, rule.id);
    }

    private static ProcessResult parseGenericFallback(String sender, String body, long ts) {
        String lower = body.toLowerCase(Locale.US);
        boolean hasCurrency = lower.contains("etb") || lower.contains("birr") || body.contains("ብር")
                || Pattern.compile("(?i)\\bbr\\.?\\s*[0-9]").matcher(body).find();
        if (!hasCurrency) {
            return new ProcessResult(ResultType.IGNORED, "", "", 0, 0, 0, -1, "", "", "");
        }

        boolean isDebit = lower.contains("debited") || lower.contains("debit transaction") || lower.contains("debit of")
                || lower.contains("debit alert") || lower.contains("transferred") || lower.contains("transfer of")
                || lower.contains("fund transfer") || lower.contains("sent etb") || lower.contains("sent to")
                || lower.contains("you paid") || lower.contains("paid etb") || lower.contains("paid to")
                || lower.contains("deducted") || lower.contains("withdrawn") || lower.contains("withdrew")
                || body.contains("ልከዋል") || body.contains("ተቀንሷል") || body.contains("ከፍለዋል");

        boolean isCredit = !isDebit && (lower.contains("received") || lower.contains("credited")
                || lower.contains("credit transaction") || lower.contains("credit of")
                || lower.contains("credit alert") || lower.contains("deposited")
                || body.contains("ደርሶዎታል") || body.contains("ገቢ ሆኗል") || body.contains("ተቀብለዋል"));

        if (!isDebit && !isCredit) {
            return new ProcessResult(ResultType.IGNORED, "", "", 0, 0, 0, -1, "", "", "");
        }

        long amountCents = FinancialLedgerEngine.extractAmountInCents(body);
        if (amountCents <= 0) {
            return new ProcessResult(ResultType.IGNORED, "", "", 0, 0, 0, -1, "", "", "");
        }

        String provider = deriveDynamicProvider(sender, body);
        String direction = isDebit ? "DEBIT" : "CREDIT";
        String ref = FinancialLedgerEngine.extractTransactionReference(body);
        String party = extractGroup(body, isDebit
                ? "(?i)(?:to|for|ለ|ወደ)\\s+([A-Za-z0-9\\u1200-\\u137F.\\s&-]+?)(?:\\s+(?:on|በ|at)|[.,;]|$)"
                : "(?i)(?:from|by|ከ)\\s+([A-Za-z0-9\\u1200-\\u137F.\\s&-]+?)(?:\\s+(?:on|በ|at)|[.,;]|$)");
        if (TextUtils.isEmpty(party)) {
            party = isDebit ? "Recipient" : "Customer";
        }

        long feeCents = extractCentsByRegex(body, "(?i)(?:service\\s*charge|charge|fee)\\s*(?:of|is|:)?\\s*(?:ETB|Birr|ብር)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)");
        long vatCents = extractCentsByRegex(body, "(?i)(?:VAT|tax)\\s*(?:of|is|:)?\\s*(?:ETB|Birr|ብር)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)");
        long balCents = extractCentsByRegex(body, "(?i)(?:current\\s+balance|balance\\s+is|remaining\\s+balance|ቀሪ\\s*ሂሳብ)\\s*(?:is|:)?\\s*(?:ETB|Birr|ብር)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)");
        if (balCents == 0) balCents = -1L;

        return new ProcessResult(
                isDebit ? ResultType.OUTGOING_DEBIT : ResultType.INCOMING_CREDIT,
                provider, direction, amountCents, feeCents, vatCents, balCents,
                party, ref, "generic_fallback"
        );
    }

    private static String deriveDynamicProvider(String sender, String body) {
        if (!TextUtils.isEmpty(sender)) {
            String clean = sender.trim();
            if (!clean.matches("^[+\\d\\s-]+$") || clean.length() <= 5) {
                return clean;
            }
        }
        // Try extracting bank/wallet signature from body (e.g., "XYZ Bank" or "Thank you for using XYZ")
        Matcher m = Pattern.compile("(?i)\\b([A-Z][A-Za-z]+(?:\\s+[A-Z][A-Za-z]+){0,2}\\s+(?:Bank|Microfinance|MFI|Wallet|Pay))\\b").matcher(body);
        if (m.find()) {
            return m.group(1).trim();
        }
        return !TextUtils.isEmpty(sender) ? sender.trim() : "Digital Bank";
    }

    private static String extractGroup(String text, String regex) {
        if (TextUtils.isEmpty(text) || TextUtils.isEmpty(regex)) return "";
        try {
            Matcher m = Pattern.compile(regex, Pattern.UNICODE_CASE).matcher(text);
            if (m.find()) {
                for (int g = 1; g <= m.groupCount(); g++) {
                    String val = m.group(g);
                    if (val != null && !val.trim().isEmpty()) {
                        return val.trim();
                    }
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    private static long extractCentsByRegex(String text, String regex) {
        String val = extractGroup(text, regex);
        if (TextUtils.isEmpty(val)) return 0L;
        return FinancialLedgerEngine.parseDecimalToCents(val.replace(",", ""));
    }

    private static String inferExpenseCategory(String rawText) {
        String lower = rawText.toLowerCase(Locale.US);
        if (lower.contains("stock") || lower.contains("wholesale") || lower.contains("supplier") || lower.contains("inventory")) {
            return "Supplier / Stock";
        }
        if (lower.contains("rent") || lower.contains("electric") || lower.contains("water") || lower.contains("wifi") || lower.contains("ethio telecom")) {
            return "Utilities & Rent";
        }
        if (lower.contains("salary") || lower.contains("wage") || lower.contains("staff") || lower.contains("commission")) {
            return "Staff & Wages";
        }
        return "Transfer Out";
    }

    private static void learnAndQueueSanitizedRule(Context ctx, String userPhone, String sender, String rawText, ProcessResult parsed) {
        if (TextUtils.isEmpty(parsed.provider) || "Digital Bank".equalsIgnoreCase(parsed.provider) || "Unknown".equalsIgnoreCase(parsed.provider)) {
            return;
        }
        String slug = parsed.provider.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", "_");
        String dirLower = parsed.direction.toLowerCase(Locale.US);

        SmsRule learned = new SmsRule();
        learned.id = "learned_" + slug + "_" + dirLower;
        learned.provider = parsed.provider;
        learned.direction = parsed.direction;
        learned.priority = 75;
        learned.isCustom = false;
        learned.enabled = true;

        if (!TextUtils.isEmpty(sender) && (!sender.trim().matches("^[+\\d\\s-]+$") || sender.trim().length() <= 5)) {
            learned.senderPatterns.add(sender.trim());
        }
        learned.bodyMustContain.add(parsed.provider.toLowerCase(Locale.US));
        learned.bodyMustContain.add("DEBIT".equals(parsed.direction)
                ? "debited|debit|transferred|transfer|paid|sent|withdrawn|deducted"
                : "credited|credit|received|deposited");
        learned.bodyMustNotContain.add("otp");

        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(ctx);
        String ruleJson = learned.toJson().toString();
        db.saveSmsRule(learned.id, learned.provider, learned.direction, learned.priority, ruleJson, false, true);
        reloadRules(ctx);
        // Share ONLY the sanitized structural rule template (never raw SMS or PII)
        db.enqueueSyncItem(userPhone, "SMS_RULE", learned.id, ruleJson);
    }

    private static String getAddisDateStr(long tsMs) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        sdf.setTimeZone(FinancialLedgerEngine.TZ_ADDIS);
        return sdf.format(new Date(tsMs));
    }
}
