package com.example.referral

import com.google.firebase.Timestamp

const val REFERRAL_REWARD_BDT: Int = 10
const val BASE_REFERRAL_LINK_URL: String = "https://guddi.app/ref/"
const val REFERRAL_SETTINGS_DOC_ID: String = "global_referral_config"

enum class ReferralStatus(val label: String) {
    PENDING("Pending"),
    QUALIFIED("Qualified"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): ReferralStatus {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
        }
    }
}

enum class TwoDayQualificationRule(val label: String, val description: String) {
    UNRESOLVED(
        label = "Unresolved (Owner Clarification Required)",
        description = "Exact 2-day rule is not yet specified (consecutive active days vs any 2 active days vs 48-hour waiting period). Automated qualification and ৳10 credits remain paused."
    ),
    CONSECUTIVE_ACTIVE_DAYS(
        label = "Consecutive 2 Active Days",
        description = "Referred user must record activity on 2 consecutive calendar days."
    ),
    ANY_TWO_ACTIVE_DAYS(
        label = "Any 2 Active Days",
        description = "Referred user must record activity on any 2 distinct calendar days."
    ),
    FORTY_EIGHT_HOURS_ELAPSED(
        label = "48-Hour Waiting Period",
        description = "At least 48 hours must elapse after referral registration."
    );

    companion object {
        fun fromRaw(raw: String?): TwoDayQualificationRule {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UNRESOLVED
        }
    }
}

data class ReferralDataSummary(
    val userId: String = "",
    val referralCode: String = "",
    val referralLink: String = "",
    val invitedCount: Int = 0
)

data class ReferralRecord(
    val referralId: String = "",
    val referrerUserId: String = "",
    val referredUserId: String = "",
    val referralCode: String = "",
    val referrerDisplayName: String = "",
    val referredDisplayName: String = "",
    val referredContact: String = "",
    val status: ReferralStatus = ReferralStatus.PENDING,
    val hasLoggedIn: Boolean = false,
    val hasDramaOrSeriesActivity: Boolean = false,
    val qualifyingContentTitle: String = "",
    val activeDateKeys: List<String> = emptyList(),
    val twoDayConditionMet: Boolean = false,
    val suspiciousFlags: List<String> = emptyList(),
    val rejectionReason: String = "",
    val rewardGranted: Boolean = false,
    val rewardAmountBdt: Int = REFERRAL_REWARD_BDT,
    val registeredAtMillis: Long = 0L,
    val qualifiedAtMillis: Long = 0L,
    val reviewedAtMillis: Long = 0L,
    val reviewedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class ReferralWalletRecord(
    val userId: String = "",
    val totalEarnedBdt: Double = 0.0,
    val pendingRewardsBdt: Double = 0.0,
    val approvedRewardsBdt: Double = 0.0,
    val pendingWithdrawalBdt: Double = 0.0,
    val withdrawnBdt: Double = 0.0,
    val spentOnPremiumBdt: Double = 0.0,
    val totalSuccessfulReferrals: Int = 0
)

data class ReferralTransactionRecord(
    val txId: String = "",
    val userId: String = "",
    val referralId: String = "",
    val referredUserId: String = "",
    val profitRewardId: String = "",
    val withdrawalId: String = "",
    val type: String = "REFERRAL_REWARD_CREDIT",
    val amountBdt: Double = REFERRAL_REWARD_BDT.toDouble(),
    val status: String = "APPROVED",
    val description: String = "",
    val createdBy: String = "",
    val createdAtMillis: Long = 0L
)

data class ReferralSettingsConfig(
    val configId: String = REFERRAL_SETTINGS_DOC_ID,
    val rewardAmountBdt: Int = REFERRAL_REWARD_BDT,
    val qualificationDaysRequired: Int = 2,
    val twoDayRuleMode: TwoDayQualificationRule = TwoDayQualificationRule.UNRESOLVED,
    val requireLogin: Boolean = true,
    val requireDramaOrSeries: Boolean = true,
    val updatedBy: String = ""
)

data class ReferralNotificationItem(
    val notificationId: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = "",
    val referralId: String = "",
    val status: String = "",
    val amountBdt: Int? = null,
    val isRead: Boolean = false,
    val createdAtMillis: Long = 0L
)

sealed class ReferralAttributionResult {
    data class Applied(val code: String, val referrerUserId: String) : ReferralAttributionResult()
    data object NoCodeProvided : ReferralAttributionResult()
    data class Rejected(val reason: String) : ReferralAttributionResult()
}

const val WALLET_MONTHLY_PREMIUM_PRICE_BDT: Double = 99.0
const val MIN_WITHDRAWAL_AMOUNT_BDT: Double = 500.0

enum class MilestoneTier(
    val requiredReferrals: Int,
    val rewardDays: Int,
    val title: String
) {
    TIER_5(5, 7, "5 Successful Referrals"),
    TIER_10(10, 15, "10 Successful Referrals"),
    TIER_20(20, 30, "20 Successful Referrals");

    fun claimDocId(userId: String): String = "${userId}_$requiredReferrals"
}

data class MilestoneClaimRecord(
    val claimId: String = "",
    val userId: String = "",
    val milestoneCount: Int = 0,
    val rewardDays: Int = 0,
    val successfulReferralsSnapshot: Int = 0,
    val expiresAtMillis: Long = 0L,
    val createdAtMillis: Long = 0L
)

enum class WithdrawalStatus(val label: String) {
    PENDING("Pending Admin Approval"),
    APPROVED("Approved"),
    PAID("Paid"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): WithdrawalStatus {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
        }
    }
}

data class WithdrawalRequestRecord(
    val withdrawalId: String = "",
    val userId: String = "",
    val amountBdt: Double = 0.0,
    val method: String = "bKash",
    val accountNumber: String = "",
    val status: WithdrawalStatus = WithdrawalStatus.PENDING,
    val payoutReference: String = "",
    val rejectionReason: String = "",
    val reviewedBy: String = "",
    val reviewedAtMillis: Long = 0L,
    val createdAtMillis: Long = 0L
)

data class RewardedAdSettingsConfig(
    val configId: String = "global_config",
    val isEnabled: Boolean = true,
    val requiredAdsCount: Int = 3,
    val rewardDurationHours: Int = 6,
    val verificationEndpointUrl: String = "",
    val updatedBy: String = ""
)

data class RewardedAdProgressSummary(
    val creditsInCurrentCycle: Int = 0,
    val totalVerifiedAdsWatched: Int = 0,
    val settings: RewardedAdSettingsConfig = RewardedAdSettingsConfig()
)

