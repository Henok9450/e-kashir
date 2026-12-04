package et.ekashir.app.domain.parser

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern

data class ParsedSms(
    val provider: String,
    val transactionRef: String?,
    val amountCents: Long,
    val currency: String = "ETB",
    val timestamp: Date,
    val senderName: String?,
    val senderPhone: String?,
    val rawText: String,
    val confidenceScore: Int,
    val errors: List<String>
)

object TelebirrSmsParser {

    fun parse(rawText: String): ParsedSms {
        val text = rawText.trim()
        val errors = mutableListOf<String>()

        val provider = detectProvider(text)
        val ref = extractTransactionRef(text)
        if (ref == null) {
            errors.add("Transaction reference could not be detected")
        }

        val amountCents = extractAmountCents(text)
        if (amountCents <= 0L) {
            errors.add("Amount could not be extracted or is zero")
        }

        val timestamp = extractDate(text) ?: Date()
        val (senderName, senderPhone) = extractSender(text)

        var confidence = 50
        if (provider != "UNKNOWN") confidence += 15
        if (ref != null) confidence += 20
        if (amountCents > 0L) confidence += 15

        return ParsedSms(
            provider = provider,
            transactionRef = ref,
            amountCents = amountCents,
            currency = "ETB",
            timestamp = timestamp,
            senderName = senderName,
            senderPhone = senderPhone,
            rawText = text,
            confidenceScore = minOf(100, confidence),
            errors = errors
        )
    }

    private fun detectProvider(text: String): String {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            lower.contains("telebirr") || text.contains("ቴሌብር") || text.contains("የግብይት ቁጥር") -> "TELEBIRR"
            lower.contains("cbe") || lower.contains("commercial bank") || text.contains("የኢትዮጵያ ንግድ ባንክ") -> "CBE"
            lower.contains("abyssinia") || lower.contains("boa") || text.contains("አቢሲኒያ") -> "BOA"
            lower.contains("awash") || text.contains("አዋሽ") -> "AWASH"
            else -> "UNKNOWN"
        }
    }

    private fun extractTransactionRef(text: String): String? {
        val patterns = listOf(
            Pattern.compile("""(?:transaction\s*(?:number|no|id)\s*(?:is|:)?\s*)([A-Za-z0-9]+)""", Pattern.CASE_INSENSITIVE),
            Pattern.compile("""(?:trans\.?\s*id\s*:\s*)([A-Za-z0-9]+)""", Pattern.CASE_INSENSITIVE),
            Pattern.compile("""(?:txn\s*id\s*:\s*)([A-Za-z0-9]+)""", Pattern.CASE_INSENSITIVE),
            Pattern.compile("""የግብይት\s*ቁጥር\s*[:፡]?\s*([A-Za-z0-9]+)""")
        )

        for (p in patterns) {
            val matcher = p.matcher(text)
            if (matcher.find()) {
                return matcher.group(1)?.trim()
            }
        }

        // Fallback: 8-12 uppercase alphanumeric
        val fallback = Pattern.compile("""\b([A-Z0-9]{8,12})\b""").matcher(text)
        if (fallback.find()) {
            return fallback.group(1)?.trim()
        }
        return null
    }

    private fun extractAmountCents(text: String): Long {
        val enPattern = Pattern.compile("""(?:ETB|Birr|ብር)\s*([0-9,]+(?:\.[0-9]{1,2})?)""", Pattern.CASE_INSENSITIVE)
        val enMatcher = enPattern.matcher(text)
        if (enMatcher.find()) {
            val cleaned = enMatcher.group(1)?.replace(",", "") ?: "0"
            val value = cleaned.toDoubleOrNull() ?: 0.0
            return (value * 100).toLong()
        }

        val amPattern = Pattern.compile("""([0-9,]+(?:\.[0-9]{1,2})?)\s*(?:ብር|ETB)""", Pattern.CASE_INSENSITIVE)
        val amMatcher = amPattern.matcher(text)
        if (amMatcher.find()) {
            val cleaned = amMatcher.group(1)?.replace(",", "") ?: "0"
            val value = cleaned.toDoubleOrNull() ?: 0.0
            return (value * 100).toLong()
        }

        return 0L
    }

    private fun extractDate(text: String): Date? {
        val datePattern = Pattern.compile("""(\d{1,4}[-/.]\d{1,2}[-/.]\d{2,4})\s+(\d{1,2}:\d{2}(?::\d{2})?)""")
        val matcher = datePattern.matcher(text)
        if (matcher.find()) {
            val dateStr = "${matcher.group(1)} ${matcher.group(2)}"
            val formats = listOf(
                "dd/MM/yyyy HH:mm:ss",
                "dd-MM-yyyy HH:mm:ss",
                "yyyy-MM-dd HH:mm:ss",
                "dd/MM/yyyy HH:mm"
            )
            for (fmt in formats) {
                try {
                    return SimpleDateFormat(fmt, Locale.US).parse(dateStr)
                } catch (_: Exception) {}
            }
        }
        return null
    }

    private fun extractSender(text: String): Pair<String?, String?> {
        val pattern = Pattern.compile("""(?:from|ከ)\s+([A-Za-z\u1200-\u137F\s]+?)(?:\s*\((09\d{8}|2519\d{8}|07\d{8}|2517\d{8})\))?(?:\s+(?:on|በ|at))""", Pattern.CASE_INSENSITIVE)
        val matcher = pattern.matcher(text)
        if (matcher.find()) {
            val name = matcher.group(1)?.trim()
            val phone = matcher.group(2)?.trim()
            return Pair(name, phone)
        }
        return Pair(null, null)
    }
}
