package et.ekashir.app;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * e-Cashier Financial Ledger Engine
 * Core financial calculation and auditing framework.
 *
 * Guarantees:
 * 1. Strict integer arithmetic (all values stored in integer cents, 0 floating point errors)
 * 2. Standardized timezone: Africa/Addis_Ababa (UTC+3, EAT)
 * 3. Exact ISO-8601 Calendar Week: Monday 00:00:00.000 to Sunday 23:59:59.999
 * 4. Exact Calendar Month: 1st 00:00:00.000 to Last Day 23:59:59.999 (handles leap years)
 * 5. Provider Event Timestamp vs Arrival Timestamp separation
 * 6. Deduplication and Reversal traceability
 */
public class FinancialLedgerEngine {

    public static final String TIMEZONE_ADDIS = "Africa/Addis_Ababa";
    public static final TimeZone TZ_ADDIS = TimeZone.getTimeZone(TIMEZONE_ADDIS);

    // Transaction Classification
    public enum TransactionType {
        INCOMING_PAYMENT,
        REVERSAL,
        OUTGOING_TRANSFER,
        NON_FINANCIAL
    }

    public static class ParsedTransaction {
        public TransactionType type;
        public String provider;
        public String reference;
        public long amountCents; // Always positive integer cents
        public long eventTimestampMs; // Provider event time in EAT
        public boolean isEventTimeReliable;
        public String payerName;
        public String payerPhone;
        public String rawText;
        public String reversalTargetRef; // Target txn ref if this is a reversal

        public ParsedTransaction() {
            this.type = TransactionType.NON_FINANCIAL;
            this.provider = "Telebirr";
            this.amountCents = 0L;
            this.isEventTimeReliable = false;
        }
    }

    public static class FinancialSummary {
        public long telebirrCents;
        public long cashCents;
        public long totalGrossCents;
        public long totalReversalsCents;
        public long totalNetCents;
        public int telebirrTxnCount;
        public int completedTripsCount;
        public int passengerCount;
        public int reversedTxnCount;
        public int pendingReviewCount;

        public FinancialSummary() {
            this.telebirrCents = 0L;
            this.cashCents = 0L;
            this.totalGrossCents = 0L;
            this.totalReversalsCents = 0L;
            this.totalNetCents = 0L;
            this.telebirrTxnCount = 0;
            this.completedTripsCount = 0;
            this.passengerCount = 0;
            this.reversedTxnCount = 0;
            this.pendingReviewCount = 0;
        }

        public void calculateTotals() {
            this.totalGrossCents = this.telebirrCents + this.cashCents;
            this.totalNetCents = this.totalGrossCents - this.totalReversalsCents;
        }
    }

    /**
     * Provider-agnostic Merchant P&L and Settlement Summary.
     * Groups all digital sales dynamically by discovered provider name.
     */
    public static class MerchantSummary {
        public long grossSalesCents;
        public long expensesOutCents;
        public long reversalsCents;
        public long netRevenueCents;
        public long cashSalesCents;
        public long cashExpensesCents;
        public long cashInDrawerCents;
        public long digitalTotalCents;
        public long totalFeesCents;
        public long totalVatCents;
        public int creditCount;
        public int debitCount;
        public int reversedCount;
        public final Map<String, Long> providerTotalsCents = new LinkedHashMap<>();
        public final Map<String, Integer> providerTxnCounts = new LinkedHashMap<>();
        public final Map<String, Long> providerDebitsCents = new LinkedHashMap<>();

        public void addCredit(String provider, long amountCents, long feeCents, long vatCents) {
            if (amountCents <= 0) return;
            String p = (provider == null || provider.trim().isEmpty()) ? "Other" : provider.trim();
            grossSalesCents += amountCents;
            creditCount++;
            totalFeesCents += Math.max(0L, feeCents);
            totalVatCents += Math.max(0L, vatCents);
            if ("Cash".equalsIgnoreCase(p)) {
                cashSalesCents += amountCents;
            } else {
                digitalTotalCents += amountCents;
                Long prev = providerTotalsCents.get(p);
                providerTotalsCents.put(p, (prev != null ? prev : 0L) + amountCents);
                Integer prevCnt = providerTxnCounts.get(p);
                providerTxnCounts.put(p, (prevCnt != null ? prevCnt : 0) + 1);
            }
            recalculate();
        }

        public void addDebit(String provider, long amountCents, long feeCents, long vatCents) {
            if (amountCents <= 0) return;
            String p = (provider == null || provider.trim().isEmpty()) ? "Cash" : provider.trim();
            expensesOutCents += amountCents;
            debitCount++;
            totalFeesCents += Math.max(0L, feeCents);
            totalVatCents += Math.max(0L, vatCents);
            if ("Cash".equalsIgnoreCase(p)) {
                cashExpensesCents += amountCents;
            } else {
                Long prev = providerDebitsCents.get(p);
                providerDebitsCents.put(p, (prev != null ? prev : 0L) + amountCents);
            }
            recalculate();
        }

        public void addReversal(long amountCents) {
            if (amountCents <= 0) return;
            reversalsCents += amountCents;
            reversedCount++;
            recalculate();
        }

        public void recalculate() {
            this.cashInDrawerCents = this.cashSalesCents - this.cashExpensesCents;
            this.netRevenueCents = this.grossSalesCents - this.expensesOutCents - this.reversalsCents;
        }
    }

    public static class DateRange {
        public long startMs;
        public long endMs;
        public String label;

        public DateRange(long startMs, long endMs, String label) {
            this.startMs = startMs;
            this.endMs = endMs;
            this.label = label;
        }
    }

    // ----------------------------------------------------
    // DATE & TIMEZONE BOUNDARIES (Africa/Addis_Ababa)
    // ----------------------------------------------------

    public static Calendar getAddisCalendar() {
        return Calendar.getInstance(TZ_ADDIS, Locale.US);
    }

    public static Calendar getAddisCalendar(long timeMs) {
        Calendar cal = Calendar.getInstance(TZ_ADDIS, Locale.US);
        cal.setTimeInMillis(timeMs);
        return cal;
    }

    /**
     * Daily Range: 00:00:00.000 to 23:59:59.999 in Africa/Addis_Ababa
     */
    public static DateRange getDayRange(long refTimeMs) {
        Calendar cal = getAddisCalendar(refTimeMs);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long startMs = cal.getTimeInMillis();

        cal.set(Calendar.HOUR_OF_DAY, 23);
        cal.set(Calendar.MINUTE, 59);
        cal.set(Calendar.SECOND, 59);
        cal.set(Calendar.MILLISECOND, 999);
        long endMs = cal.getTimeInMillis();

        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.US);
        sdf.setTimeZone(TZ_ADDIS);
        return new DateRange(startMs, endMs, sdf.format(new Date(startMs)));
    }

    /**
     * Yesterday Range: 00:00:00.000 to 23:59:59.999 in Africa/Addis_Ababa
     */
    public static DateRange getYesterdayRange(long refTimeMs) {
        Calendar cal = getAddisCalendar(refTimeMs);
        cal.add(Calendar.DAY_OF_MONTH, -1);
        return getDayRange(cal.getTimeInMillis());
    }

    /**
     * Rolling Last N Days Range (inclusive of today) in Africa/Addis_Ababa
     */
    public static DateRange getLastNDaysRange(long refTimeMs, int days) {
        DateRange today = getDayRange(refTimeMs);
        Calendar cal = getAddisCalendar(today.startMs);
        cal.add(Calendar.DAY_OF_MONTH, -(Math.max(1, days) - 1));
        long startMs = cal.getTimeInMillis();
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM", Locale.US);
        sdf.setTimeZone(TZ_ADDIS);
        String label = sdf.format(new Date(startMs)) + " - " + sdf.format(new Date(today.endMs));
        return new DateRange(startMs, today.endMs, label);
    }

    /**
     * Calendar Week Range: Monday 00:00:00.000 through Sunday 23:59:59.999 in Africa/Addis_Ababa
     */
    public static DateRange getWeekRange(long refTimeMs) {
        Calendar cal = getAddisCalendar(refTimeMs);
        cal.setFirstDayOfWeek(Calendar.MONDAY);

        // Find Monday of this week
        int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
        int daysFromMonday = (dayOfWeek == Calendar.SUNDAY) ? 6 : (dayOfWeek - Calendar.MONDAY);
        cal.add(Calendar.DAY_OF_MONTH, -daysFromMonday);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long startMs = cal.getTimeInMillis();

        // Find Sunday 23:59:59.999 of this week
        cal.add(Calendar.DAY_OF_MONTH, 6);
        cal.set(Calendar.HOUR_OF_DAY, 23);
        cal.set(Calendar.MINUTE, 59);
        cal.set(Calendar.SECOND, 59);
        cal.set(Calendar.MILLISECOND, 999);
        long endMs = cal.getTimeInMillis();

        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM", Locale.US);
        sdf.setTimeZone(TZ_ADDIS);
        String label = sdf.format(new Date(startMs)) + " - " + sdf.format(new Date(endMs));
        return new DateRange(startMs, endMs, label);
    }

    /**
     * Calendar Month Range: 1st 00:00:00.000 through Last Day 23:59:59.999 in Africa/Addis_Ababa
     * Correctly handles 28, 29, 30, and 31 day months.
     */
    public static DateRange getMonthRange(long refTimeMs) {
        Calendar cal = getAddisCalendar(refTimeMs);
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long startMs = cal.getTimeInMillis();

        int maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        cal.set(Calendar.DAY_OF_MONTH, maxDay);
        cal.set(Calendar.HOUR_OF_DAY, 23);
        cal.set(Calendar.MINUTE, 59);
        cal.set(Calendar.SECOND, 59);
        cal.set(Calendar.MILLISECOND, 999);
        long endMs = cal.getTimeInMillis();

        SimpleDateFormat sdf = new SimpleDateFormat("MMMM yyyy", Locale.US);
        sdf.setTimeZone(TZ_ADDIS);
        return new DateRange(startMs, endMs, sdf.format(new Date(startMs)));
    }

    // ----------------------------------------------------
    // TELEBIRR & ETHIOPIAN SMS TRANSACTION PARSING
    // ----------------------------------------------------

    public static ParsedTransaction parseIncomingMessage(String rawText, long arrivalTimestampMs) {
        ParsedTransaction pt = new ParsedTransaction();
        pt.rawText = rawText != null ? rawText.trim() : "";
        pt.eventTimestampMs = arrivalTimestampMs;

        if (pt.rawText.isEmpty()) {
            return pt;
        }

        String lower = pt.rawText.toLowerCase(Locale.ROOT);

        // 1. Check for Reversal / Refund
        boolean isReversal = lower.contains("reversed") || lower.contains("reversal") ||
                lower.contains("refund") || pt.rawText.contains("ተመላሽ") || pt.rawText.contains("ተሰርዟል");

        // 2. Outgoing Check (Only if not a reversal)
        boolean isOutgoing = !isReversal && (lower.contains("you have transferred") || lower.contains("sent etb") ||
                pt.rawText.contains("ልከዋል") || lower.contains("debited") || lower.contains("you paid"));

        if (isOutgoing) {
            pt.type = TransactionType.OUTGOING_TRANSFER;
            return pt;
        }

        // 3. Balance inquiries & OTPs
        boolean isBalance = (lower.contains("balance is") || lower.contains("current balance") || pt.rawText.contains("ቀሪ ሂሳብ"))
                && !lower.contains("received") && !pt.rawText.contains("ደርሶዎታል") && !pt.rawText.contains("ገቢ");
        if (isBalance || lower.contains("otp") || lower.contains("verification code") || lower.contains("welcome to")) {
            pt.type = TransactionType.NON_FINANCIAL;
            return pt;
        }

        // 4. Provider Detection
        if (lower.contains("cbe") || pt.rawText.contains("ንግድ ባንክ")) {
            pt.provider = "CBE Birr";
        } else if (lower.contains("abyssinia") || pt.rawText.contains("አቢሲኒያ")) {
            pt.provider = "BOA";
        } else if (lower.contains("awash") || pt.rawText.contains("አዋሽ")) {
            pt.provider = "Awash";
        } else {
            pt.provider = "Telebirr";
        }

        // 5. Reference Extraction
        pt.reference = extractTransactionReference(pt.rawText);

        // 6. Amount Extraction (Exact integer cents)
        pt.amountCents = extractAmountInCents(pt.rawText);

        // 7. Event Timestamp Extraction (Africa/Addis_Ababa)
        Date eventDate = extractEventDate(pt.rawText);
        if (eventDate != null) {
            pt.eventTimestampMs = eventDate.getTime();
            pt.isEventTimeReliable = true;
        } else {
            pt.eventTimestampMs = arrivalTimestampMs;
            pt.isEventTimeReliable = false;
        }

        // 8. Sender Extraction
        extractSenderInfo(pt);

        if (isReversal) {
            pt.type = TransactionType.REVERSAL;
            pt.reversalTargetRef = extractReversalTarget(pt.rawText);
            return pt;
        }

        boolean isIncoming = lower.contains("received") || lower.contains("credited") ||
                pt.rawText.contains("ደርሶዎታል") || pt.rawText.contains("ገቢ ሆኗል") || lower.contains("deposited");

        if (isIncoming && pt.amountCents > 0) {
            pt.type = TransactionType.INCOMING_PAYMENT;
        } else {
            pt.type = TransactionType.NON_FINANCIAL;
        }

        return pt;
    }

    public static String extractTransactionReference(String text) {
        Pattern pattern = Pattern.compile("(?i)(?:transaction\\s*(?:number|no|id)|trans\\.?\\s*id|txn\\s*id|ref(?:erence)?|የግብይት\\s*ቁጥር)\\s*(?:is|:)?\\s*([-_A-Za-z0-9]+)");
        Matcher m = pattern.matcher(text);
        if (m.find()) {
            return m.group(1).trim();
        }

        // Fallback: 8-16 uppercase alphanumeric token containing at least one digit
        Pattern p2 = Pattern.compile("\\b(?=.*\\d)([A-Z0-9]{8,16})\\b");
        Matcher m2 = p2.matcher(text);
        while (m2.find()) {
            String token = m2.group(1);
            if (!token.equalsIgnoreCase("TELEBIRR") && !token.equalsIgnoreCase("ETHIOTELECOM")) {
                return token;
            }
        }
        return "REF" + (System.currentTimeMillis() % 1000000);
    }

    public static String extractReversalTarget(String text) {
        Pattern pattern = Pattern.compile("(?i)(?:reversal\\s+of\\s+|reversed\\s+transaction\\s+|reversed\\s+|የግብይት\\s*ቁጥር\\s*)([-_A-Za-z0-9]+)");
        Matcher m = pattern.matcher(text);
        if (m.find()) {
            return m.group(1).trim();
        }
        return null;
    }

    public static long extractAmountInCents(String text) {
        if (text == null || text.trim().isEmpty()) return 0L;

        // Pattern A: explicitly preceded by ETB/Birr/Br/ብር: e.g. "ETB 200.00" or "Br 150"
        Pattern p1 = Pattern.compile("(?i)(?:ETB|Birr|Br\\.?|ብር)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)");
        Matcher m1 = p1.matcher(text);
        if (m1.find()) {
            long cents = parseDecimalToCents(m1.group(1).replace(",", ""));
            if (cents > 0) return cents;
        }

        // Pattern B: followed by ETB/Birr/Br/ብር: e.g. "200.00 ETB" or "150 ብር"
        Pattern p2 = Pattern.compile("(?i)([0-9,]+(?:\\.[0-9]{1,2})?)\\s*(?:ETB|Birr|Br\\.?|ብር)");
        Matcher m2 = p2.matcher(text);
        if (m2.find()) {
            long cents = parseDecimalToCents(m2.group(1).replace(",", ""));
            if (cents > 0) return cents;
        }

        // Pattern C: preceded by payment keywords: e.g. "received 200.00" or "ገቢ 150.00"
        Pattern p3 = Pattern.compile("(?i)(?:received|ገቢ|ተቀብለዋል|credited|reversed)\\s+([0-9,]+(?:\\.[0-9]{1,2})?)");
        Matcher m3 = p3.matcher(text);
        if (m3.find()) {
            long cents = parseDecimalToCents(m3.group(1).replace(",", ""));
            if (cents > 0) return cents;
        }

        return 0L;
    }

    public static long parseDecimalToCents(String amountStr) {
        if (amountStr == null || amountStr.trim().isEmpty()) return 0L;
        try {
            String clean = amountStr.trim();
            if (clean.contains(".")) {
                String[] parts = clean.split("\\.");
                long birr = Long.parseLong(parts[0]);
                long cents = 0;
                if (parts.length > 1) {
                    String centStr = parts[1];
                    if (centStr.length() == 1) cents = Long.parseLong(centStr) * 10;
                    else if (centStr.length() >= 2) cents = Long.parseLong(centStr.substring(0, 2));
                }
                return (birr * 100L) + cents;
            } else {
                return Long.parseLong(clean) * 100L;
            }
        } catch (Exception e) {
            return 0L;
        }
    }

    public static Date extractEventDate(String text) {
        // Matches "18/11/2026 23:58:12" or "2026-11-18 23:58:12" or "18/11/2026 at 23:58"
        Pattern p = Pattern.compile("(\\d{1,4}[-/.]\\d{1,2}[-/.]\\d{2,4})(?:\\s+(?:at|በ)?\\s*)(\\d{1,2}:\\d{2}(?::\\d{2})?)");
        Matcher m = p.matcher(text);
        if (m.find()) {
            String datePart = m.group(1);
            String timePart = m.group(2);
            String combined = datePart + " " + timePart;

            String[] formats = new String[]{
                    "dd/MM/yyyy HH:mm:ss",
                    "dd-MM-yyyy HH:mm:ss",
                    "yyyy-MM-dd HH:mm:ss",
                    "dd/MM/yyyy HH:mm",
                    "dd-MM-yyyy HH:mm",
                    "yyyy-MM-dd HH:mm"
            };

            for (String fmt : formats) {
                try {
                    SimpleDateFormat sdf = new SimpleDateFormat(fmt, Locale.US);
                    sdf.setTimeZone(TZ_ADDIS);
                    sdf.setLenient(false);
                    return sdf.parse(combined);
                } catch (ParseException ignored) {}
            }
        }
        return null;
    }

    public static void extractSenderInfo(ParsedTransaction pt) {
        Pattern pattern = Pattern.compile("(?i)(?:from|ከ)\\s+([A-Za-z\\u1200-\\u137F\\s]+?)(?:\\s*\\(([\\d*+]{8,16})\\))?(?:\\s+(?:on|በ|at)|$)");
        Matcher m = pattern.matcher(pt.rawText);
        if (m.find()) {
            String name = m.group(1);
            if (name != null) pt.payerName = name.trim();
            String phone = m.group(2);
            if (phone != null) pt.payerPhone = phone.trim();
        }
        if (pt.payerName == null || pt.payerName.isEmpty()) {
            pt.payerName = "Passenger";
        }
        if (pt.payerPhone == null || pt.payerPhone.isEmpty()) {
            pt.payerPhone = "09********";
        }
    }

    // ----------------------------------------------------
    // PRECISE MONETARY FORMATTING
    // ----------------------------------------------------

    public static String formatEtb(long cents) {
        long absCents = Math.abs(cents);
        long birr = absCents / 100L;
        long rem = absCents % 100L;
        String sign = cents < 0 ? "-" : "";
        return String.format(Locale.US, "ETB %s%,d.%02d", sign, birr, rem);
    }

    public static String formatEtbNoDecimals(long cents) {
        long absCents = Math.abs(cents);
        long birr = absCents / 100L;
        String sign = cents < 0 ? "-" : "";
        return String.format(Locale.US, "ETB %s%,d", sign, birr);
    }
}
