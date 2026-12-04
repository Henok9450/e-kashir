package et.ekashir.app.domain.matching

import java.util.Date
import kotlin.math.abs

enum class ScoreBand {
    STRONG_CANDIDATE,
    REVIEW_RECOMMENDED,
    MANUAL_MATCHING
}

data class MatchEvaluation(
    val score: Int,
    val scoreBand: ScoreBand,
    val reasons: List<String>
)

object ReconciliationEngine {

    fun evaluate(
        txAmountCents: Long,
        txTimestamp: Date,
        txSenderPhone: String?,
        tripFareCents: Long,
        tripOutstandingCents: Long,
        tripCompletionTime: Date,
        tripPassengerPhone: String?,
        tripExpectedMethod: String
    ): MatchEvaluation {
        var score = 0
        val reasons = mutableListOf<String>()

        // Factor 1: Amount Match
        if (txAmountCents == tripOutstandingCents) {
            score += 45
            reasons.add("Exact match with outstanding trip balance (+45)")
        } else if (txAmountCents == tripFareCents) {
            score += 35
            reasons.add("Exact match with total agreed fare (+35)")
        } else if (txAmountCents < tripOutstandingCents) {
            score += 20
            reasons.add("Valid partial payment allocation (+20)")
        } else {
            score += 10
            reasons.add("Amount exceeds remaining balance; possible overpayment (+10)")
        }

        // Factor 2: Timestamp proximity
        val diffMinutes = abs(txTimestamp.time - tripCompletionTime.time) / (1000 * 60)
        if (diffMinutes <= 15) {
            score += 35
            reasons.add("Received within $diffMinutes min of trip completion (+35)")
        } else if (diffMinutes <= 60) {
            score += 25
            reasons.add("Received within $diffMinutes min of trip completion (+25)")
        } else if (diffMinutes <= 180) {
            score += 15
            reasons.add("Received within ${diffMinutes / 60} hrs of trip completion (+15)")
        } else {
            score += 5
            reasons.add("Received on the same date (+5)")
        }

        // Factor 3: Phone number matching
        if (!txSenderPhone.isNullOrBlank() && !tripPassengerPhone.isNullOrBlank()) {
            if (normalizePhone(txSenderPhone) == normalizePhone(tripPassengerPhone)) {
                score += 20
                reasons.add("Sender phone matches passenger phone (+20)")
            }
        }

        // Factor 4: Expected payment method
        if (tripExpectedMethod == "TELEBIRR" || tripExpectedMethod == "SPLIT") {
            score += 10
            reasons.add("Matches expected digital/split payment method (+10)")
        }

        val finalScore = minOf(100, score)
        val band = when {
            finalScore >= 95 -> ScoreBand.STRONG_CANDIDATE
            finalScore >= 70 -> ScoreBand.REVIEW_RECOMMENDED
            else -> ScoreBand.MANUAL_MATCHING
        }

        return MatchEvaluation(finalScore, band, reasons)
    }

    private fun normalizePhone(phone: String): String {
        val cleaned = phone.replace(Regex("[^0-9]"), "")
        return if (cleaned.startsWith("251")) "0" + cleaned.substring(3) else cleaned
    }
}
