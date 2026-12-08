package com.example.referral

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object ReferralCodeGenerator {

    private val ALLOWED_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val VALID_CODE_REGEX = Regex("^[A-Z0-9]{6,32}$")

    fun normalizeCode(raw: String?): String {
        return raw.orEmpty()
            .trim()
            .uppercase(Locale.US)
            .replace(Regex("[^A-Z0-9]"), "")
    }

    fun isValidCodeFormat(raw: String?): Boolean {
        val normalized = normalizeCode(raw)
        return normalized.matches(VALID_CODE_REGEX)
    }

    fun generateDeterministicCode(userId: String, salt: Int = 0): String {
        val cleanUid = userId.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")
        val seedInput = "$cleanUid:$salt"
        var hash = 7L
        for (ch in seedInput) {
            hash = hash * 31L + ch.code.toLong()
        }
        val sb = StringBuilder("GUDDI")
        var current = abs(hash)
        repeat(5) { idx ->
            val charIdx = ((current + idx * 17L) % ALLOWED_CHARS.length).toInt()
            sb.append(ALLOWED_CHARS[charIdx])
            current /= ALLOWED_CHARS.length
            if (current == 0L) {
                current = abs(hash + (idx + 1) * 977L)
            }
        }
        return sb.toString()
    }

    fun buildReferralLink(code: String): String {
        val normalized = normalizeCode(code)
        return "$BASE_REFERRAL_LINK_URL$normalized"
    }

    fun extractCodeFromDeepLink(rawUri: String?): String? {
        if (rawUri.isNullOrBlank()) return null
        val trimmed = rawUri.trim()
        val refMatch = Regex("(?:https?://guddi\\.app/ref/|guddi://ref/)([A-Za-z0-9_-]{6,32})").find(trimmed)
        if (refMatch != null) {
            val candidate = normalizeCode(refMatch.groupValues[1])
            return candidate.takeIf { isValidCodeFormat(it) }
        }
        val queryMatch = Regex("[?&](?:ref|code)=([A-Za-z0-9_-]{6,32})").find(trimmed)
        if (queryMatch != null) {
            val candidate = normalizeCode(queryMatch.groupValues[1])
            return candidate.takeIf { isValidCodeFormat(it) }
        }
        return null
    }
}

data class QualificationCheckResult(
    val hasLoggedIn: Boolean,
    val hasDramaOrSeriesActivity: Boolean,
    val twoDayRuleMode: TwoDayQualificationRule,
    val twoDayConditionMet: Boolean,
    val isEligibleForReward: Boolean,
    val statusNote: String
)

object ReferralQualificationEvaluator {

    private val DAY_FORMAT = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Asia/Dhaka")
    }

    fun formatDateKey(timeMillis: Long): String {
        return synchronized(DAY_FORMAT) {
            DAY_FORMAT.format(Date(timeMillis))
        }
    }

    fun isDramaOrSeriesContent(
        contentTypeTag: String?,
        seasonsCount: Int? = null,
        episodeId: String? = null
    ): Boolean {
        val normalized = contentTypeTag.orEmpty().trim().uppercase(Locale.US)
        if (normalized == "DRAMA" || normalized == "SERIES" || normalized == "WEB SERIES" || normalized == "K-DRAMA" || normalized == "KDrama".uppercase(Locale.US)) {
            return true
        }
        if (normalized == "MOVIE" || normalized == "SHORT" || normalized == "TRAILER") {
            return false
        }
        return !episodeId.isNullOrBlank() || (seasonsCount != null && seasonsCount > 0)
    }

    fun evaluate(
        referral: ReferralRecord,
        settings: ReferralSettingsConfig,
        nowMillis: Long = System.currentTimeMillis()
    ): QualificationCheckResult {
        val loginOk = !settings.requireLogin || referral.hasLoggedIn
        val dramaOrSeriesOk = !settings.requireDramaOrSeries || referral.hasDramaOrSeriesActivity

        if (settings.twoDayRuleMode == TwoDayQualificationRule.UNRESOLVED) {
            return QualificationCheckResult(
                hasLoggedIn = referral.hasLoggedIn,
                hasDramaOrSeriesActivity = referral.hasDramaOrSeriesActivity,
                twoDayRuleMode = TwoDayQualificationRule.UNRESOLVED,
                twoDayConditionMet = false,
                isEligibleForReward = false,
                statusNote = "2-day qualification rule unresolved: awaiting owner clarification (consecutive days vs any 2 active days vs 48h wait). ৳10 credit is blocked."
            )
        }

        val twoDayMet = when (settings.twoDayRuleMode) {
            TwoDayQualificationRule.UNRESOLVED -> false
            TwoDayQualificationRule.CONSECUTIVE_ACTIVE_DAYS -> hasConsecutiveActiveDays(referral.activeDateKeys)
            TwoDayQualificationRule.ANY_TWO_ACTIVE_DAYS -> referral.activeDateKeys.distinct().size >= 2
            TwoDayQualificationRule.FORTY_EIGHT_HOURS_ELAPSED -> {
                referral.registeredAtMillis > 0L &&
                    (nowMillis - referral.registeredAtMillis) >= 48L * 60L * 60L * 1000L
            }
        }

        val eligible = loginOk && dramaOrSeriesOk && twoDayMet && referral.status != ReferralStatus.REJECTED
        val note = when {
            referral.status == ReferralStatus.REJECTED -> "Referral rejected: ${referral.rejectionReason.ifBlank { "Invalid referral" }}"
            referral.rewardGranted || referral.status == ReferralStatus.APPROVED -> "Reward of ৳$REFERRAL_REWARD_BDT already approved and credited."
            eligible -> "All qualification conditions satisfied. Ready for Admin ৳$REFERRAL_REWARD_BDT approval."
            !loginOk -> "Waiting for referred user login."
            !dramaOrSeriesOk -> "Waiting for Drama or Web Series watch/download activity."
            else -> "Waiting for 2-day qualification period (${settings.twoDayRuleMode.label})."
        }

        return QualificationCheckResult(
            hasLoggedIn = referral.hasLoggedIn,
            hasDramaOrSeriesActivity = referral.hasDramaOrSeriesActivity,
            twoDayRuleMode = settings.twoDayRuleMode,
            twoDayConditionMet = twoDayMet,
            isEligibleForReward = eligible,
            statusNote = note
        )
    }

    private fun hasConsecutiveActiveDays(dateKeys: List<String>): Boolean {
        val parsedDays = dateKeys.distinct().mapNotNull { key ->
            runCatching {
                synchronized(DAY_FORMAT) { DAY_FORMAT.parse(key)?.time }
            }.getOrNull()
        }.sorted()
        if (parsedDays.size < 2) return false
        val oneDayMs = 24L * 60L * 60L * 1000L
        for (i in 0 until parsedDays.size - 1) {
            val diff = parsedDays[i + 1] - parsedDays[i]
            if (diff in (oneDayMs - 3_600_000L)..(oneDayMs + 3_600_000L)) {
                return true
            }
        }
        return false
    }
}

object ReferralFraudDetector {

    const val FLAG_HIGH_VELOCITY = "HIGH_SIGNUP_VELOCITY"
    const val FLAG_DUPLICATE_CONTACT = "DUPLICATE_CONTACT_PATTERN"
    const val FLAG_SELF_REFERRAL_BLOCKED = "SELF_REFERRAL_ATTEMPT"

    /**
     * Flags unusual patterns for Admin review without auto-rejecting legitimate shared-device
     * or shared-network users (e.g., family members on the same Wi-Fi).
     */
    fun detectSuspiciousPatterns(allReferrals: List<ReferralRecord>): Map<String, List<String>> {
        val result = mutableMapOf<String, MutableList<String>>()
        val byReferrer = allReferrals.groupBy { it.referrerUserId }

        for ((_, group) in byReferrer) {
            val sorted = group.sortedBy { it.registeredAtMillis }
            // Check 1-hour burst (>= 5 signups within 60 minutes)
            for (i in sorted.indices) {
                val windowStart = sorted[i].registeredAtMillis
                if (windowStart <= 0L) continue
                val burst = sorted.filter {
                    it.registeredAtMillis >= windowStart &&
                        it.registeredAtMillis - windowStart <= 60L * 60L * 1000L
                }
                if (burst.size >= 5) {
                    burst.forEach { record ->
                        result.getOrPut(record.referralId) { mutableListOf() }
                            .apply { if (!contains(FLAG_HIGH_VELOCITY)) add(FLAG_HIGH_VELOCITY) }
                    }
                }
            }
        }

        // Duplicate normalized contact across multiple referrals
        val byContact = allReferrals
            .filter { it.referredContact.isNotBlank() }
            .groupBy { it.referredContact.trim().lowercase(Locale.US) }
        for ((_, group) in byContact) {
            if (group.size > 1) {
                group.forEach { record ->
                    result.getOrPut(record.referralId) { mutableListOf() }
                        .apply { if (!contains(FLAG_DUPLICATE_CONTACT)) add(FLAG_DUPLICATE_CONTACT) }
                }
            }
        }

        return result
    }
}
