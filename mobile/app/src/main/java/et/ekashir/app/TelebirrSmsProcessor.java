package et.ekashir.app;

import android.content.Context;

/**
 * Compatibility facade delegating to DynamicSmsParserEngine.
 * Preserved during Phase 1 -> Phase 2 transition so MainActivity callers compile cleanly.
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
        public final String provider;

        public ProcessResult(ResultType type, long amountCents, String partyName, String reference) {
            this(type, amountCents, partyName, reference, "");
        }

        public ProcessResult(ResultType type, long amountCents, String partyName, String reference, String provider) {
            this.type = type;
            this.amountCents = amountCents;
            this.partyName = partyName;
            this.reference = reference;
            this.provider = provider != null ? provider : "";
        }
    }

    public static boolean isTelebirrSenderOrBody(String sender, String rawText) {
        if (rawText == null || rawText.trim().isEmpty()) return false;
        String lower = rawText.toLowerCase();
        return lower.contains("etb") || lower.contains("birr") || rawText.contains("ብር");
    }

    public static synchronized ProcessResult processSms(Context context, String sender, String rawText, long timestampMillis) {
        DynamicSmsParserEngine.ProcessResult r = DynamicSmsParserEngine.processSms(context, sender, rawText, timestampMillis);
        return mapResult(r);
    }

    public static ProcessResult mapResult(DynamicSmsParserEngine.ProcessResult r) {
        if (r == null) {
            return new ProcessResult(ResultType.IGNORED, 0, "", "", "");
        }
        ResultType mapped;
        switch (r.type) {
            case FILTERED_BALANCE:
                mapped = ResultType.FILTERED_BALANCE;
                break;
            case DUPLICATE_TRANSACTION:
                mapped = "DEBIT".equalsIgnoreCase(r.direction) ? ResultType.DUPLICATE_DEBIT : ResultType.DUPLICATE_PAYMENT;
                break;
            case INCOMING_CREDIT:
                mapped = ResultType.INCOMING_TRIP_PAYMENT;
                break;
            case OUTGOING_DEBIT:
                mapped = ResultType.OUTGOING_DEBIT;
                break;
            default:
                mapped = ResultType.IGNORED;
                break;
        }
        return new ProcessResult(mapped, r.amountCents, r.counterparty, r.reference, r.provider);
    }
}
