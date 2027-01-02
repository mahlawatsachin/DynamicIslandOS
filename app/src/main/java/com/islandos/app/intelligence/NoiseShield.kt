package com.islandos.app.intelligence

import android.app.Notification
import com.islandos.app.model.CalibrationSettings

/**
 * Fast, pre-compiled on-device notification scoring & spam filter.
 *
 * Score bands:
 * - `< 0`: **BLOCK** (spam/marketing promo)
 * - `0..39`: Low signal (dropped unless Noise Shield is off)
 * - `40..79`: **GROUPABLE** (chat messages & standard alerts)
 * - `>= 80`: **HIGH PRIORITY** (calls, OTPs, UPI/bank, delivery/ride ETA, PNR, timers, alarms)
 */
object NoiseShield {

    enum class Verdict {
        BLOCK,
        DROP_LOW,
        GROUPABLE,
        HIGH_PRIORITY,
    }

    data class Evaluation(
        val score: Int,
        val verdict: Verdict,
        val reason: String,
    )

    private val SPAM_REGEX = Regex(
        "\\b(?:\\d+%\\s*off|mega\\s*sale|flash\\s*sale|sale\\s*is\\s*live|cashback\\s*offer|" +
            "limited\\s*time|buy\\s*now|coupon|promo\\s*code|win\\s*₹|win\\s*rs|" +
            "claim\\s*now|flat\\s*\\d+%|special\\s*offer|hurry|last\\s*chance)\\b",
        RegexOption.IGNORE_CASE,
    )

    private val HIGH_SIGNAL_REGEX = Regex(
        "\\b(?:otp|verification\\s*code|credited|debited|paid\\s*₹|received\\s*₹|" +
            "pnr|flight|train|boarding|arriving|out\\s*for\\s*delivery|driver|" +
            "meet\\.google\\.com|zoom\\.us|teams\\.microsoft\\.com|alarm|timer)\\b",
        RegexOption.IGNORE_CASE,
    )

    private val CHAT_PACKAGES = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "com.instagram.android",
        "com.google.android.apps.messaging",
        "org.thoughtcrime.securesms",
        "com.discord",
        "com.slack",
    )

    /**
     * Checks per-app Blacklist/Whitelist rules and adaptive 1-hour mute state via [FilterManager].
     */
    fun isPackageAllowed(packageName: String, settings: CalibrationSettings): Boolean =
        FilterManager.isPackageAllowed(packageName, settings)

    /**
     * Evaluates a notification using pre-compiled regexes, custom keyword rules, and category signals.
     */
    fun evaluate(
        packageName: String,
        title: String,
        text: String,
        category: String?,
        isOngoing: Boolean,
        settings: CalibrationSettings,
    ): Evaluation {
        // Explicit per-app filter or temporary 1h mute always wins.
        if (!FilterManager.isPackageAllowed(packageName, settings)) {
            return Evaluation(score = -100, verdict = Verdict.BLOCK, reason = "Filtered or muted app")
        }

        // Never block active calls, alarms, or navigation.
        if (category == Notification.CATEGORY_CALL ||
            category == Notification.CATEGORY_ALARM ||
            category == Notification.CATEGORY_NAVIGATION
        ) {
            return Evaluation(score = 100, verdict = Verdict.HIGH_PRIORITY, reason = "Critical system category")
        }

        val combined = "$title $text"

        // Custom Always-Allow keywords take precedence over spam/block rules.
        if (FilterManager.matchesAllowedKeyword(combined, settings)) {
            return Evaluation(score = 92, verdict = Verdict.HIGH_PRIORITY, reason = "Custom allow keyword")
        }

        // Custom Block keywords immediately drop & count against Blocked today.
        if (FilterManager.matchesBlockedKeyword(combined, settings)) {
            return Evaluation(score = -80, verdict = Verdict.BLOCK, reason = "Custom block keyword")
        }

        val isHighSignalMatch = HIGH_SIGNAL_REGEX.containsMatchIn(combined)
        val isSpamMatch = SPAM_REGEX.containsMatchIn(combined)

        if (!settings.noiseShieldEnabled) {
            val score = if (isHighSignalMatch) 90 else 60
            return Evaluation(
                score = score,
                verdict = if (score >= 80) Verdict.HIGH_PRIORITY else Verdict.GROUPABLE,
                reason = "Noise Shield disabled",
            )
        }

        var score = 45
        if (isOngoing) score += 20
        if (category == Notification.CATEGORY_MESSAGE || CHAT_PACKAGES.contains(packageName)) score += 15
        if (category == Notification.CATEGORY_EVENT || category == Notification.CATEGORY_ERROR) score += 25
        if (isHighSignalMatch) score += 50
        if (isSpamMatch && !isHighSignalMatch) score -= 75

        return when {
            score < 0 -> Evaluation(score = score, verdict = Verdict.BLOCK, reason = "Spam/marketing promo")
            score >= 80 -> Evaluation(score = score, verdict = Verdict.HIGH_PRIORITY, reason = "High-priority signal")
            score >= 40 -> Evaluation(score = score, verdict = Verdict.GROUPABLE, reason = "Groupable message")
            else -> Evaluation(score = score, verdict = Verdict.DROP_LOW, reason = "Low score")
        }
    }
}
