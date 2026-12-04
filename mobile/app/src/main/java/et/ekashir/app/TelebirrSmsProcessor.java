package et.ekashir.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Vibrator;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Stateless, background-safe SMS processor for incoming Telebirr passenger payments
 * and outgoing Telebirr debit expenses.
 *
 * Runs directly from SmsReceiver.onReceive(...) even when MainActivity is minimized
 * or destroyed, persisting results to LocalDatabaseHelper / SharedPreferences and
 * triggering voice announcements & cloud sync.
 */
public class TelebirrSmsProcessor {

    public enum ResultType {
        IGNORED,
        FILTERED_BALANCE,
        DUPLICATE_PAYMENT,
        DUPLICATE_DEBIT,
        INCOMING_TRIP_PAYMENT,
        INCOMING_UNALLOCATED_PAYMENT,
        OUTGOING_DEBIT
    }

    public static class ProcessResult {
        public final ResultType type;
        public final long amountCents;
        public final String partyName;
        public final String reference;

        public ProcessResult(ResultType type, long amountCents, String partyName, String reference) {
            this.type = type;
            this.amountCents = amountCents;
            this.partyName = partyName;
            this.reference = reference;
        }
    }

    private static String getAddisDateStr(long tsMs) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        sdf.setTimeZone(FinancialLedgerEngine.TZ_ADDIS);
        return sdf.format(new Date(tsMs));
    }

    public static boolean isTelebirrSenderOrBody(String sender, String rawText) {
        String sLower = sender != null ? sender.trim().toLowerCase(Locale.US) : "";
        String bLower = rawText != null ? rawText.toLowerCase(Locale.US) : "";

        if (!sLower.isEmpty()) {
            if (!(sLower.contains("telebirr") || sLower.equals("127") || sLower.contains("127"))) {
                return false;
            }
        } else {
            if (!(bLower.contains("telebirr") || (rawText != null && rawText.contains("\u1274\u120c\u1265\u122d")))) {
                return false;
            }
        }

        String[] bankKeywords = {
                "commercial bank", "cbe birr", "cbe ", "awash", "dashen", "abyssinia",
                "bank of abyssinia", "boa", "nib", "wegagen", "hibret", "coop", "enat",
                "berhan", "zemen", "oromia bank", "bunna", "abay bank",
                "\u1295\u130d\u12f5 \u1263\u1295\u12ad", "\u12a0\u12cb\u1235", "\u12f3\u1235\u1295", "\u12a0\u1262\u1232\u1292\u12eb"
        };
        for (String bk : bankKeywords) {
            if (sLower.contains(bk) || bLower.contains(bk)) {
                if (!sLower.contains("telebirr") && !sLower.equals("127")) {
                    return false;
                }
            }
        }

        if (bLower.contains("to your telebirr") || bLower.contains("into your telebirr")
                || bLower.contains("loaded to telebirr") || bLower.contains("telebirr deposit")
                || bLower.contains("from your bank") || bLower.contains("top up")
                || bLower.contains("top-up") || bLower.contains("\u12c8\u12f0 \u1274\u120c\u1265\u122d")) {
            return false;
        }

        return true;
    }

    public static synchronized ProcessResult processSms(Context context, String sender, String rawText, long timestampMillis) {
        if (context == null || rawText == null || rawText.trim().isEmpty()) {
            return new ProcessResult(ResultType.IGNORED, 0, "", "");
        }
        Context appCtx = context.getApplicationContext();
        SharedPreferences sp = appCtx.getSharedPreferences("RideLedgerPrefs", Context.MODE_PRIVATE);
        boolean isUserRegistered = sp.getBoolean("isUserRegistered", false);
        boolean userPhoneVerified = sp.getBoolean("userPhoneVerified", false);
        String userPhone = sp.getString("userPhone", "");
        String userLanguage = sp.getString("userLanguage", "AM");

        if (!isUserRegistered || !userPhoneVerified || TextUtils.isEmpty(userPhone)) {
            return new ProcessResult(ResultType.IGNORED, 0, "", "");
        }

        if (timestampMillis <= 0) {
            timestampMillis = System.currentTimeMillis();
        }

        String lower = rawText.toLowerCase(Locale.US);

        // 1. Outgoing / Debit Transactions -> Auto-capture Telebirr-only Daily Expense
        boolean isOutgoing = lower.contains("you have transferred") || lower.contains("transferred etb")
                || lower.contains("sent etb") || lower.contains("debited") || lower.contains("you paid")
                || lower.contains("paid etb") || lower.contains("payment of etb") || lower.contains("withdrawn")
                || rawText.contains("\u120d\u12a8\u12cb\u120d") || rawText.contains("\u120b\u12a9")
                || rawText.contains("\u1270\u1240\u1295\u1236\u120d") || rawText.contains("\u12a8\u134d\u1208\u12cb\u120d");
        if (isOutgoing) {
            return processOutgoingDebit(appCtx, sp, userPhone, sender, rawText, timestampMillis);
        }

        // 2. Filter out Balance inquiries
        boolean isBalance = (lower.contains("balance is") || lower.contains("current balance") || rawText.contains("\u1240\u122a \u1202\u1233\u1265"))
                && !lower.contains("received") && !rawText.contains("\u12f0\u122d\u1236\u12ce\u1273\u120d");
        if (isBalance) {
            return new ProcessResult(ResultType.FILTERED_BALANCE, 0, "", "");
        }

        // 3. Filter out OTP & non-financial alerts
        if (lower.contains("otp") || lower.contains("verification code") || lower.contains("welcome to")) {
            return new ProcessResult(ResultType.IGNORED, 0, "", "");
        }

        // 4. Must be incoming financial payment
        boolean isIncoming = lower.contains("received") || lower.contains("credited") || rawText.contains("\u12f0\u122d\u1236\u12ce\u1273\u120d")
                || rawText.contains("\u1308\u1262 \u1206\u1297\u120d") || lower.contains("deposited");
        if (!isIncoming) {
            return new ProcessResult(ResultType.IGNORED, 0, "", "");
        }

        // Only parse incoming passenger payments when an active journey is running
        LocalDatabaseHelper db = LocalDatabaseHelper.getInstance(appCtx);
        LocalDatabaseHelper.ActiveTripSnapshot snap = db.loadActiveTripState(userPhone);
        if (snap == null || !snap.isActive) {
            return new ProcessResult(ResultType.IGNORED, 0, "", "");
        }

        // 5. Parse details
        String provider = "Telebirr";
        if (lower.contains("cbe") || rawText.contains("\u1295\u130d\u12f5 \u1263\u1295\u12ad")) {
            provider = "CBE Birr";
        }

        String ref = "TB" + (System.currentTimeMillis() % 1000000);
        Pattern refPattern = Pattern.compile("(?i)(?:transaction\\s*(?:number|no|id)|trans\\.?\\s*id|txn\\s*id|ref|\\u12e8\\u130d\\u1265\\u12ed\\u1275\\s*\\u1241\\u1325\\u122d)\\s*(?:is|:)?\\s*([-_A-Za-z0-9]+)");
        Matcher rm = refPattern.matcher(rawText);
        if (rm.find()) {
            ref = rm.group(1);
        }

        if (db.isReferenceProcessed(ref)) {
            return new ProcessResult(ResultType.DUPLICATE_PAYMENT, 0, "", ref);
        }

        long activeDefaultFareCents = snap.defaultFareCents;
        long amountCents = activeDefaultFareCents > 0 ? activeDefaultFareCents : 15000;
        Pattern amtPattern = Pattern.compile("(?i)(?:received|\\u1308\\u1262|\\u1270\\u1240\\u1265\\u1208\\u12cb\\u120d|credited)\\s+(?:ETB|Birr|\\u1265\\u122d)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)");
        Matcher am = amtPattern.matcher(rawText);
        if (am.find()) {
            try {
                double val = Double.parseDouble(am.group(1).replace(",", ""));
                if (val > 0) amountCents = Math.round(val * 100);
            } catch (Exception ignored) {}
        } else {
            Pattern fallbackAmt = Pattern.compile("(?i)(?:ETB|Birr|\\u1265\\u122d)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)");
            Matcher fam = fallbackAmt.matcher(rawText);
            if (fam.find()) {
                try {
                    double val = Double.parseDouble(fam.group(1).replace(",", ""));
                    if (val > 0) amountCents = Math.round(val * 100);
                } catch (Exception ignored) {}
            }
        }

        int existingCount = 0;
        if (!TextUtils.isEmpty(snap.tripId)) {
            List<?> existingList = db.getPaymentsForTrip(snap.tripId);
            if (existingList != null) existingCount = existingList.size();
        }
        String payerName = "Passenger #" + (existingCount + 1);
        String payerPhone = "09" + (int) (Math.random() * 90000000 + 10000000);
        Pattern senderPattern = Pattern.compile("(?i)(?:from|\\u12a8)\\s+([A-Za-z\\u1200-\\u137F\\s]+?)(?:\\s*\\(([\\d*+]{8,16})\\))?\\s+(?:on|\\u1260|at)");
        Matcher sm = senderPattern.matcher(rawText);
        if (sm.find()) {
            payerName = sm.group(1).trim();
            if (sm.group(2) != null) payerPhone = sm.group(2).trim();
        }

        String timeStr = new SimpleDateFormat("hh:mm a", Locale.US).format(new Date(timestampMillis));

        String txnId = "TXN-" + snap.tripId + "-" + System.currentTimeMillis() + "-" + (int) (Math.random() * 9000 + 1000);
        db.insertPayment(
                userPhone,
                txnId,
                snap.tripId,
                snap.routeName,
                provider,
                amountCents,
                ref,
                timestampMillis,
                timestampMillis,
                timeStr,
                payerName,
                payerPhone,
                rawText,
                true,
                "CONFIRMED"
        );
        SyncManager.getInstance().triggerSync(appCtx);

        try {
            Vibrator v = (Vibrator) appCtx.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) v.vibrate(250);
        } catch (Exception ignored) {}

        VoiceAnnouncementManager.getInstance(appCtx).enqueuePaymentAnnouncement(
                ref,
                amountCents,
                payerName,
                provider,
                true,
                userLanguage
        );

        return new ProcessResult(ResultType.INCOMING_TRIP_PAYMENT, amountCents, payerName, ref);
    }

    private static ProcessResult processOutgoingDebit(
            Context appCtx,
            SharedPreferences sp,
            String userPhone,
            String sender,
            String rawText,
            long timestampMillis
    ) {
        if (!isTelebirrSenderOrBody(sender, rawText)) {
            return new ProcessResult(ResultType.IGNORED, 0, "", "");
        }

        String lower = rawText.toLowerCase(Locale.US);
        String provider = "Telebirr";

        String ref = "EXP-" + (timestampMillis % 1000000);
        Pattern refPattern = Pattern.compile("(?i)(?:transaction\\s*(?:number|no|id)|trans\\.?\\s*id|txn\\s*id|ref|\\u12e8\\u130d\\u1265\\u12ed\\u1275\\s*\\u1241\\u1325\\u122d)\\s*(?:is|:)?\\s*([-_A-Za-z0-9]+)");
        Matcher rm = refPattern.matcher(rawText);
        if (rm.find()) {
            ref = rm.group(1).trim();
        }

        String norm = LocalDatabaseHelper.normalizePhoneKey(userPhone);
        String expKey = "daily_expenses_" + (TextUtils.isEmpty(norm) ? "default" : norm);
        String jsonStr = sp.getString(expKey, null);
        if (jsonStr == null && !TextUtils.isEmpty(userPhone)) {
            String legacyKey = "daily_expenses_" + userPhone;
            jsonStr = sp.getString(legacyKey, null);
        }
        if (jsonStr == null) jsonStr = "[]";

        JSONArray existingArr;
        try {
            existingArr = new JSONArray(jsonStr);
            for (int i = 0; i < existingArr.length(); i++) {
                JSONObject o = existingArr.getJSONObject(i);
                String existingRef = o.optString("reference", "");
                if (!TextUtils.isEmpty(ref) && ref.equalsIgnoreCase(existingRef)) {
                    return new ProcessResult(ResultType.DUPLICATE_DEBIT, 0, "", ref);
                }
            }
        } catch (Exception e) {
            existingArr = new JSONArray();
        }

        long amountCents = 0;
        Pattern amtPattern = Pattern.compile("(?i)(?:transferred|sent|paid|debited|withdrawn|\\u120d\\u12a8\\u12cb\\u120d|\\u12a8\\u134d\\u1208\\u12cb\\u120d|\\u1270\\u1240\\u1295\\u1236\\u120d|\\u120b\\u12a9)\\s+(?:of\\s+)?(?:ETB|Birr|\\u1265\\u122d)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)");
        Matcher am = amtPattern.matcher(rawText);
        if (am.find()) {
            try {
                double val = Double.parseDouble(am.group(1).replace(",", ""));
                if (val > 0) amountCents = Math.round(val * 100);
            } catch (Exception ignored) {}
        }
        if (amountCents <= 0) {
            Pattern fallbackAmt = Pattern.compile("(?i)(?:ETB|Birr|\\u1265\\u122d)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)");
            Matcher fam = fallbackAmt.matcher(rawText);
            if (fam.find()) {
                try {
                    double val = Double.parseDouble(fam.group(1).replace(",", ""));
                    if (val > 0) amountCents = Math.round(val * 100);
                } catch (Exception ignored) {}
            }
        }
        if (amountCents <= 0) {
            return new ProcessResult(ResultType.IGNORED, 0, "", "");
        }

        String recipientName = "Telebirr Recipient";
        String recipientPhone = "";
        Pattern recPattern = Pattern.compile("(?i)(?:to|for|\\u1208|\\u12c8\\u12f0)\\s+([A-Za-z0-9\\u1200-\\u137F.\\s&-]+?)(?:\\s*\\(([\\d*+]{7,16})\\))?(?:\\s+(?:on|\\u1260|at|with|whose|account)|[.,;]|$)");
        Matcher recM = recPattern.matcher(rawText);
        if (recM.find()) {
            String nameCandidate = recM.group(1) != null ? recM.group(1).trim() : "";
            if (!nameCandidate.isEmpty() && !nameCandidate.matches("^\\d+$")) {
                recipientName = nameCandidate;
            }
            if (recM.group(2) != null) {
                recipientPhone = recM.group(2).trim();
            }
        }
        if (recipientPhone.isEmpty()) {
            Pattern phonePattern = Pattern.compile("(?:\\+?251|0)?9[\\d*]{7,9}");
            Matcher pm = phonePattern.matcher(rawText);
            if (pm.find()) {
                recipientPhone = pm.group().trim();
            }
        }
        if ("Telebirr Recipient".equals(recipientName) && !recipientPhone.isEmpty()) {
            recipientName = recipientPhone;
        }

        long balanceAfterCents = -1;
        Pattern balPattern = Pattern.compile("(?i)(?:current\\s+balance|balance\\s+is|remaining\\s+balance|\\u1240\\u122a\\s*\\u1202\\u1233\\u1265)\\s*(?:is|:)?\\s*(?:ETB|Birr|\\u1265\\u122d)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)");
        Matcher bm = balPattern.matcher(rawText);
        if (bm.find()) {
            try {
                double balVal = Double.parseDouble(bm.group(1).replace(",", ""));
                balanceAfterCents = Math.round(balVal * 100);
            } catch (Exception ignored) {}
        }

        String category = "Telebirr Transfer";
        if (lower.contains("fuel") || lower.contains("petrol") || lower.contains("diesel") || lower.contains("benzine")
                || lower.contains("totalenergies") || lower.contains("noc ") || lower.contains("oilibya")
                || rawText.contains("\u1290\u12f3\u1305")) {
            category = "Fuel";
        } else if (lower.contains("food") || lower.contains("cafe") || lower.contains("restaurant") || lower.contains("hotel")
                || lower.contains("coffee") || lower.contains("lunch") || lower.contains("dinner")
                || rawText.contains("\u121d\u130d\u1265") || rawText.contains("\u1261\u1293")) {
            category = "Food";
        } else if (lower.contains("garage") || lower.contains("tire") || lower.contains("car wash") || lower.contains("mechanic")
                || lower.contains("spare part") || rawText.contains("\u130b\u122b\u12e5") || rawText.contains("\u130e\u121b")) {
            category = "Maintenance";
        }

        String dateStr = getAddisDateStr(timestampMillis);
        String timeStr = new SimpleDateFormat("hh:mm a", Locale.US).format(new Date(timestampMillis));
        String expId = "EXP-" + System.currentTimeMillis();

        JSONArray newArr = new JSONArray();
        try {
            JSONObject obj = new JSONObject();
            obj.put("id", expId);
            obj.put("dateStr", dateStr);
            obj.put("timeStr", timeStr);
            obj.put("timestampMs", timestampMillis);
            obj.put("amountCents", amountCents);
            obj.put("provider", provider);
            obj.put("reference", ref);
            obj.put("recipientName", recipientName);
            obj.put("recipientPhone", recipientPhone);
            obj.put("category", category);
            obj.put("balanceAfterCents", balanceAfterCents);
            obj.put("rawSms", rawText);
            newArr.put(obj);
            for (int i = 0; i < existingArr.length(); i++) {
                newArr.put(existingArr.getJSONObject(i));
            }
        } catch (Exception ignored) {}

        sp.edit().putString(expKey, newArr.toString()).commit();
        LocalDatabaseHelper.getInstance(appCtx).enqueueExpenseSync(
                userPhone, expId, category, amountCents, provider, recipientName, timestampMillis
        );
        SyncManager.getInstance().triggerSync(appCtx);
        return new ProcessResult(ResultType.OUTGOING_DEBIT, amountCents, recipientName, ref);
    }
}
