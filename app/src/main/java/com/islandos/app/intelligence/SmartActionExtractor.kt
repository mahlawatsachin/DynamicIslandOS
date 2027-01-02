package com.islandos.app.intelligence

/**
 * Extracts high-value structured actions from notification text and clipboard snippets
 * using pre-compiled regular expressions (zero allocations for patterns at call time).
 */
object SmartActionExtractor {

    data class UpiTransaction(
        val compactLabel: String, // e.g. "₹+500" or "₹-240"
        val isCredit: Boolean,
        val rawAmount: String,
    )

    data class ExtractedActions(
        val upi: UpiTransaction? = null,
        val otpCode: String? = null,
        val meetingUrl: String? = null,
        val trackingOrPnr: String? = null,
        val firstUrl: String? = null,
        val quickReplies: List<String> = emptyList(),
    )

    private val UPI_CREDIT_REGEX = Regex("\\b(?:credited|received|deposited|refund(?:ed)?)\\b", RegexOption.IGNORE_CASE)
    private val UPI_DEBIT_REGEX = Regex("\\b(?:debited|paid|sent|spent|withdrawn|deducted)\\b", RegexOption.IGNORE_CASE)
    private val INR_AMOUNT_REGEX = Regex("(?:₹|Rs\\.?|INR)\\s?([\\d,]+(?:\\.\\d{1,2})?)", RegexOption.IGNORE_CASE)

    private val OTP_KEYWORDS_REGEX = Regex(
        "\\b(?:otp|verification\\s*code|verify\\s*code|security\\s*code|one[-\\s]?time|passcode|login\\s*code|auth\\s*code|2fa|pin\\s*is)\\b",
        RegexOption.IGNORE_CASE,
    )
    private val OTP_CODE_REGEX = Regex("\\b(\\d{4,8})\\b")

    private val MEETING_URL_REGEX = Regex(
        "https?://(?:meet\\.google\\.com/[\\w-]+|(?:[\\w-]+\\.)?zoom\\.us/(?:j|my)/[\\w?=.-]+|teams\\.microsoft\\.com/[^\\s]+)",
        RegexOption.IGNORE_CASE,
    )

    private val PNR_REGEX = Regex(
        "\\b(?:PNR|AWB|TRACK(?:ING)?|ORDER)[:\\s#-]*([A-Z0-9]{6,14})\\b|\\bPNR\\s*[:#-]?\\s*(\\d{10})\\b",
        RegexOption.IGNORE_CASE,
    )

    private val TEN_DIGIT_PNR_FALLBACK = Regex(
        "(?:train|irctc|flight|booking|ticket).{0,25}\\b(\\d{10})\\b",
        RegexOption.IGNORE_CASE,
    )

    private val URL_REGEX = Regex("https?://[^\\s)]+", RegexOption.IGNORE_CASE)

    private val PROMPT_OR_REPO_REGEX = Regex(
        "(?:github\\.com/[^\\s]+|gitlab\\.com/[^\\s]+|\\bprompt\\b|\\bsystem\\s+instruction\\b)",
        RegexOption.IGNORE_CASE,
    )

    val DEFAULT_QUICK_REPLIES = listOf("On my way", "Call in 10m", "OK")

    fun extractAll(title: String, text: String, isMessage: Boolean): ExtractedActions {
        val combined = "$title $text"
        val upi = extractUpi(combined)
        val otp = if (upi == null) extractOtp(combined) else null
        val meetingUrl = extractMeetingUrl(combined)
        val trackingId = extractTrackingOrPnr(combined)
        val url = URL_REGEX.find(combined)?.value
        val replies = if (isMessage) DEFAULT_QUICK_REPLIES else emptyList()
        return ExtractedActions(
            upi = upi,
            otpCode = otp,
            meetingUrl = meetingUrl,
            trackingOrPnr = trackingId,
            firstUrl = url,
            quickReplies = replies,
        )
    }

    fun extractUpi(combined: String): UpiTransaction? {
        val amountMatch = INR_AMOUNT_REGEX.find(combined) ?: return null
        val rawAmount = amountMatch.groupValues[1].replace(",", "").trim()
        if (rawAmount.isBlank()) return null

        val isCredit = UPI_CREDIT_REGEX.containsMatchIn(combined)
        val isDebit = UPI_DEBIT_REGEX.containsMatchIn(combined)
        if (!isCredit && !isDebit) return null

        // If both appear (e.g. "paid by X, credited to you"), prefer the first match order.
        val resolvedCredit = when {
            isCredit && !isDebit -> true
            !isCredit && isDebit -> false
            else -> {
                val creditIdx = UPI_CREDIT_REGEX.find(combined)?.range?.first ?: Int.MAX_VALUE
                val debitIdx = UPI_DEBIT_REGEX.find(combined)?.range?.first ?: Int.MAX_VALUE
                creditIdx <= debitIdx
            }
        }
        val sign = if (resolvedCredit) "+" else "-"
        return UpiTransaction(
            compactLabel = "₹$sign$rawAmount",
            isCredit = resolvedCredit,
            rawAmount = rawAmount,
        )
    }

    fun extractOtp(combined: String): String? {
        if (!OTP_KEYWORDS_REGEX.containsMatchIn(combined)) return null
        return OTP_CODE_REGEX.find(combined)?.groupValues?.get(1)
    }

    fun extractMeetingUrl(combined: String): String? =
        MEETING_URL_REGEX.find(combined)?.value

    fun extractTrackingOrPnr(combined: String): String? {
        PNR_REGEX.find(combined)?.let { match ->
            val first = match.groupValues.getOrNull(1).orEmpty()
            val second = match.groupValues.getOrNull(2).orEmpty()
            return (first.ifBlank { second }).takeIf { it.length >= 6 }
        }
        return TEN_DIGIT_PNR_FALLBACK.find(combined)?.groupValues?.getOrNull(1)
    }

    fun extractFirstUrl(text: String): String? =
        URL_REGEX.find(text)?.value

    fun isPromptOrRepo(text: String): Boolean =
        PROMPT_OR_REPO_REGEX.containsMatchIn(text)
}
