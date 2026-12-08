package com.example.admin

import androidx.annotation.Keep
import com.example.referral.ReferralTransactionRecord
import com.example.referral.ReferralWalletRecord
import com.example.referral.WithdrawalRequestRecord
import com.example.referral.WithdrawalStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

enum class ExpenseCategory(val label: String) {
    EXPENSE("Business Expense"),
    FEE("Gateway / Bank Fee"),
    REFUND("Customer Refund"),
    TAX("Tax / VAT"),
    ADJUSTMENT("Financial Adjustment");

    companion object {
        fun fromRaw(raw: String?): ExpenseCategory {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: EXPENSE
        }
    }
}

enum class ExpenseStatus(val label: String) {
    CONFIRMED("Confirmed"),
    PENDING_ADJUSTMENT("Pending Adjustment"),
    VOIDED("Voided");

    companion object {
        fun fromRaw(raw: String?): ExpenseStatus {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: CONFIRMED
        }
    }
}

enum class FinancePeriod(val label: String, val backendKey: String) {
    DAILY("Daily", "DAILY"),
    WEEKLY("Weekly", "WEEKLY"),
    MONTHLY("Monthly", "MONTHLY"),
    ALL_TIME("All Time", "ALL_TIME");

    fun toRevenuePeriod(): RevenuePeriod = when (this) {
        DAILY -> RevenuePeriod.TODAY
        WEEKLY -> RevenuePeriod.LAST_7_DAYS
        MONTHLY -> RevenuePeriod.MONTHLY
        ALL_TIME -> RevenuePeriod.ALL_TIME
    }

    fun buildPeriodKey(nowMillis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Dhaka")
        }
        val dateStr = fmt.format(Date(nowMillis))
        return when (this) {
            DAILY -> "DAILY_$dateStr"
            WEEKLY -> "WEEKLY_$dateStr"
            MONTHLY -> "MONTHLY_${dateStr.take(7)}"
            ALL_TIME -> "ALL_TIME"
        }
    }
}

enum class ProfitRewardStatus(val label: String) {
    PENDING("Pending Approval"),
    APPROVED("Approved & Credited"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): ProfitRewardStatus {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
        }
    }
}

@Keep
data class BusinessExpenseRecord(
    val expenseId: String = "",
    val category: ExpenseCategory = ExpenseCategory.EXPENSE,
    val subCategory: String = "",
    val description: String = "",
    val currency: String = "BDT",
    val amount: Double = 0.0,
    val paymentDate: String = "",
    val receiptReference: String = "",
    val status: ExpenseStatus = ExpenseStatus.CONFIRMED,
    val enteredBy: String = "",
    val editReason: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

@Keep
data class FinanceSettingsConfig(
    val configId: String = "global_finance_config",
    val referralRewardRatePercent: Double = 20.0,
    val minWithdrawalBdt: Double = 500.0,
    val walletPremiumPriceBdt: Double = 99.0,
    val backendFinanceEndpointUrl: String = "",
    val updatedBy: String = ""
)

@Keep
data class ReferralProfitRewardRecord(
    val rewardCalcId: String = "",
    val referrerUserId: String = "",
    val referrerDisplayName: String = "",
    val periodKey: String = "",
    val periodType: FinancePeriod = FinancePeriod.MONTHLY,
    val attributableRevenueBdt: Double = 0.0,
    val attributableExpensesBdt: Double = 0.0,
    val attributableNetProfitBdt: Double = 0.0,
    val rewardRatePercent: Double = 20.0,
    val eligibleReferralsCount: Int = 0,
    val calculatedRewardBdt: Double = 0.0,
    val status: ProfitRewardStatus = ProfitRewardStatus.PENDING,
    val rejectionReason: String = "",
    val reviewedBy: String = "",
    val reviewedAtMillis: Long = 0L,
    val createdAtMillis: Long = 0L
)

data class FinanceDashboardReport(
    val period: FinancePeriod,
    val periodKey: String,
    val confirmedAdRevenueUsd: Double,
    val estimatedAdRevenueUsd: Double,
    val confirmedAdRevenueBdt: Double,
    val approvedPremiumSalesBdt: Double,
    val approvedSalesCount: Int,
    val totalCollectedRevenueBdt: Double,
    val confirmedBusinessExpensesBdt: Double,
    val confirmedDeductionsBdt: Double,
    val totalExpensesBdt: Double,
    val pendingAdjustmentExpensesBdt: Double,
    val unconvertedExpensesUsd: Double,
    val actualNetProfitBdt: Double,
    val referralRewardRatePercent: Double,
    val calculatedProfitPoolPreviewBdt: Double,
    val pendingProfitRewardLiabilitiesBdt: Double,
    val approvedAndPaidReferralRewardsBdt: Double,
    val pendingWithdrawalRequestsCount: Int,
    val pendingWithdrawalAmountBdt: Double,
    val completedWithdrawalPaymentsCount: Int,
    val completedWithdrawalAmountBdt: Double,
    val totalWalletLiabilitiesBdt: Double,
    val usdToBdtRate: Double?
)

object FinanceCalculator {

    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    fun summarize(
        period: FinancePeriod,
        adRecords: List<AdRevenueRecord>,
        premiumSales: List<PremiumSaleRecord>,
        expenses: List<BusinessExpenseRecord>,
        profitRewards: List<ReferralProfitRewardRecord>,
        withdrawals: List<WithdrawalRequestRecord>,
        wallets: List<ReferralWalletRecord>,
        referralTransactions: List<ReferralTransactionRecord>,
        revenueSettings: RevenueSettingsConfig,
        financeSettings: FinanceSettingsConfig,
        nowMillis: Long = System.currentTimeMillis()
    ): FinanceDashboardReport {
        val revPeriod = period.toRevenuePeriod()
        val uniqueAds = adRecords.distinctBy { it.recordId }
            .filter { revPeriod.includesReportDate(it.reportDate, nowMillis) }
        val uniqueSales = premiumSales.distinctBy { it.saleId.ifBlank { it.paymentId } }
            .filter { !it.paymentMethod.equals("REWARDED_AD", ignoreCase = true) }
            .filter { revPeriod.includesTimestamp(it.approvedAtMillis, nowMillis) }
        val uniqueExpenses = expenses.distinctBy { it.expenseId }
            .filter { it.status != ExpenseStatus.VOIDED }
            .filter { revPeriod.includesReportDate(it.paymentDate, nowMillis) }

        val confirmedAdUsd = uniqueAds
            .filter { it.verificationStatus == RevenueVerificationStatus.API_CONFIRMED || it.verificationStatus == RevenueVerificationStatus.MANUAL_VERIFIED }
            .sumOf { it.revenueUsd.coerceAtLeast(0.0) }
        val estimatedAdUsd = uniqueAds
            .filter { it.verificationStatus == RevenueVerificationStatus.ESTIMATED }
            .sumOf { it.revenueUsd.coerceAtLeast(0.0) }

        val validFx = revenueSettings.usdToBdtRate?.takeIf { it > 0.0 }
        val confirmedAdBdt = if (validFx != null) confirmedAdUsd * validFx else 0.0
        val approvedSalesBdt = uniqueSales.sumOf { it.approvedAmountBdt.coerceAtLeast(0.0) }

        var businessExpensesBdt = 0.0
        var deductionsBdt = 0.0
        var pendingAdjustmentBdt = 0.0
        var unconvertedUsdExp = 0.0

        for (exp in uniqueExpenses) {
            val amt = exp.amount.coerceAtLeast(0.0)
            val isUsd = exp.currency.equals("USD", ignoreCase = true)
            if (isUsd && validFx == null) {
                unconvertedUsdExp += amt
            }
            val bdtVal = if (isUsd) (validFx?.let { amt * it } ?: 0.0) else amt
            if (exp.status == ExpenseStatus.PENDING_ADJUSTMENT) {
                pendingAdjustmentBdt += bdtVal
                continue
            }
            if (exp.category == ExpenseCategory.EXPENSE) {
                businessExpensesBdt += bdtVal
            } else {
                deductionsBdt += bdtVal
            }
        }

        val totalRevenueBdt = round2(approvedSalesBdt + confirmedAdBdt)
        val totalExpensesBdt = round2(businessExpensesBdt + deductionsBdt)
        val actualNetProfitBdt = round2(totalRevenueBdt - totalExpensesBdt)
        val rate = financeSettings.referralRewardRatePercent.coerceIn(0.0, 100.0)
        val previewPool = if (actualNetProfitBdt > 0.0 && rate > 0.0) {
            round2(actualNetProfitBdt * (rate / 100.0))
        } else {
            0.0
        }

        val filteredProfitRewards = profitRewards.filter {
            period == FinancePeriod.ALL_TIME ||
                it.periodType == period ||
                revPeriod.includesTimestamp(it.createdAtMillis, nowMillis)
        }
        val pendingProfitLiabilities = filteredProfitRewards
            .filter { it.status == ProfitRewardStatus.PENDING }
            .sumOf { it.calculatedRewardBdt.coerceAtLeast(0.0) }

        val approvedProfitRewards = filteredProfitRewards
            .filter { it.status == ProfitRewardStatus.APPROVED }
            .sumOf { it.calculatedRewardBdt.coerceAtLeast(0.0) }

        val legacyCreditedRewards = referralTransactions
            .filter { it.type == "REFERRAL_REWARD_CREDIT" && revPeriod.includesTimestamp(it.createdAtMillis, nowMillis) }
            .sumOf { it.amountBdt.coerceAtLeast(0.0) }

        val approvedAndPaidRewardsBdt = round2(approvedProfitRewards + legacyCreditedRewards)

        val pendingWithdrawals = withdrawals.filter { it.status == WithdrawalStatus.PENDING }
        val completedWithdrawals = withdrawals.filter {
            (it.status == WithdrawalStatus.PAID || it.status == WithdrawalStatus.APPROVED) &&
                revPeriod.includesTimestamp(
                    if (it.reviewedAtMillis > 0L) it.reviewedAtMillis else it.createdAtMillis,
                    nowMillis
                )
        }

        val totalWalletLiabilities = wallets.sumOf {
            (it.approvedRewardsBdt + it.pendingWithdrawalBdt).coerceAtLeast(0.0)
        }

        return FinanceDashboardReport(
            period = period,
            periodKey = period.buildPeriodKey(nowMillis),
            confirmedAdRevenueUsd = round2(confirmedAdUsd),
            estimatedAdRevenueUsd = round2(estimatedAdUsd),
            confirmedAdRevenueBdt = round2(confirmedAdBdt),
            approvedPremiumSalesBdt = round2(approvedSalesBdt),
            approvedSalesCount = uniqueSales.size,
            totalCollectedRevenueBdt = totalRevenueBdt,
            confirmedBusinessExpensesBdt = round2(businessExpensesBdt),
            confirmedDeductionsBdt = round2(deductionsBdt),
            totalExpensesBdt = totalExpensesBdt,
            pendingAdjustmentExpensesBdt = round2(pendingAdjustmentBdt),
            unconvertedExpensesUsd = round2(unconvertedUsdExp),
            actualNetProfitBdt = actualNetProfitBdt,
            referralRewardRatePercent = rate,
            calculatedProfitPoolPreviewBdt = previewPool,
            pendingProfitRewardLiabilitiesBdt = round2(pendingProfitLiabilities),
            approvedAndPaidReferralRewardsBdt = approvedAndPaidRewardsBdt,
            pendingWithdrawalRequestsCount = pendingWithdrawals.size,
            pendingWithdrawalAmountBdt = round2(pendingWithdrawals.sumOf { it.amountBdt }),
            completedWithdrawalPaymentsCount = completedWithdrawals.size,
            completedWithdrawalAmountBdt = round2(completedWithdrawals.sumOf { it.amountBdt }),
            totalWalletLiabilitiesBdt = round2(totalWalletLiabilities),
            usdToBdtRate = validFx
        )
    }

    fun formatBdtExact(amount: Double): String {
        val rounded = round2(amount)
        return if (rounded % 1.0 == 0.0) {
            String.format(Locale.US, "৳%.0f", rounded)
        } else {
            String.format(Locale.US, "৳%.2f", rounded)
        }
    }
}
