package com.example.admin

import androidx.annotation.Keep
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class RevenueAdNetwork(
    val id: String,
    val displayName: String,
    val identifierLabel: String,
    val placementsDescription: String,
    val officialApiEndpoint: String
) {
    START_IO(
        id = "START_IO",
        displayName = "Start.io",
        identifierLabel = "App ID: 211277591",
        placementsDescription = "320×50 Banner SDK (App ID 211277591)",
        officialApiEndpoint = "https://api.start.io/pub/report/1.0"
    ),
    ADVERTICA(
        id = "ADVERTICA",
        displayName = "Advertica",
        identifierLabel = "320×50 + Smartlink 6a3c32485a + Popup/Redirect",
        placementsDescription = "320×50 Banner, Smartlink (bonepa.com/026057eb111e9503375e/6a3c32485a/?placementName=GUDDI), Popup & Redirect",
        officialApiEndpoint = "https://publisher.advertica.com/api/v1/reports/{reportId}"
    ),
    ADSTERRA(
        id = "ADSTERRA",
        displayName = "Adsterra",
        identifierLabel = "Smartlink_2 ID: 32678615",
        placementsDescription = "Smartlink_2 Placement ID: 32678615",
        officialApiEndpoint = "https://api3.adsterratools.com/publisher/stats.json"
    );

    companion object {
        fun fromRaw(raw: String?): RevenueAdNetwork {
            return entries.firstOrNull { it.id.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: START_IO
        }
    }
}

enum class RevenuePeriod(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    LAST_7_DAYS("Last 7 Days"),
    LAST_30_DAYS("Last 30 Days"),
    MONTHLY("This Month"),
    ALL_TIME("All Time");

    fun resolveUtcDateBounds(nowMillis: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val cal = Calendar.getInstance(tz).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayStart = cal.timeInMillis
        val todayEnd = todayStart + 86_400_000L - 1L
        return when (this) {
            TODAY -> todayStart to todayEnd
            YESTERDAY -> (todayStart - 86_400_000L) to (todayStart - 1L)
            LAST_7_DAYS -> (todayStart - 6L * 86_400_000L) to todayEnd
            LAST_30_DAYS -> (todayStart - 29L * 86_400_000L) to todayEnd
            MONTHLY -> {
                val monthStart = Calendar.getInstance(tz).apply {
                    timeInMillis = todayStart
                    set(Calendar.DAY_OF_MONTH, 1)
                }.timeInMillis
                monthStart to todayEnd
            }
            ALL_TIME -> 0L to Long.MAX_VALUE
        }
    }

    fun includesReportDate(reportDate: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (this == ALL_TIME) return true
        val parsedMs = parseYyyyMmDdMiddayMillis(reportDate) ?: return false
        val (startMs, endMs) = resolveUtcDateBounds(nowMillis)
        return parsedMs in startMs..endMs
    }

    fun includesTimestamp(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (this == ALL_TIME) return true
        if (timestampMillis <= 0L) return false
        val (startMs, endMs) = resolveUtcDateBounds(nowMillis)
        return timestampMillis in startMs..endMs
    }

    companion object {
        fun parseYyyyMmDdMiddayMillis(dateStr: String): Long? {
            if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(dateStr.trim())) return null
            return runCatching {
                val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    isLenient = false
                    timeZone = TimeZone.getTimeZone("Asia/Dhaka")
                }
                val startOfDay = fmt.parse(dateStr.trim())?.time ?: return null
                startOfDay + 12L * 3600_000L
            }.getOrNull()
        }

        fun todayYyyyMmDd(nowMillis: Long = System.currentTimeMillis()): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("Asia/Dhaka")
            }
            return fmt.format(Date(nowMillis))
        }
    }
}

enum class RevenueVerificationStatus(val label: String) {
    API_CONFIRMED("API Confirmed"),
    MANUAL_VERIFIED("Manual Verified"),
    ESTIMATED("Estimated");

    companion object {
        fun fromRaw(raw: String?): RevenueVerificationStatus {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MANUAL_VERIFIED
        }
    }
}

enum class NetworkSyncState(val label: String) {
    ACTIVE_SYNCED("API Synced"),
    CREDENTIALS_MISSING("Backend API Credentials Not Set"),
    API_UNAVAILABLE("Automatic API Unavailable"),
    SYNC_ERROR("Sync Error"),
    MANUAL_ONLY("Manual Reporting");

    companion object {
        fun fromRaw(raw: String?): NetworkSyncState {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CREDENTIALS_MISSING
        }
    }
}

@Keep
data class AdRevenueRecord(
    val recordId: String = "",
    val network: RevenueAdNetwork = RevenueAdNetwork.START_IO,
    val placementName: String = "",
    val reportDate: String = "",
    val currency: String = "USD",
    val revenueUsd: Double = 0.0,
    val verificationStatus: RevenueVerificationStatus = RevenueVerificationStatus.MANUAL_VERIFIED,
    val impressions: Long? = null,
    val clicks: Long? = null,
    val ecpmUsd: Double? = null,
    val notes: String = "",
    val syncBatchId: String = "",
    val enteredBy: String = "",
    val isCorrected: Boolean = false,
    val correctionReason: String = "",
    val updatedAtMillis: Long = 0L
)

@Keep
data class AdNetworkSyncStatus(
    val network: RevenueAdNetwork,
    val apiStatus: NetworkSyncState = NetworkSyncState.CREDENTIALS_MISSING,
    val lastAttemptAtMillis: Long? = null,
    val lastSuccessAtMillis: Long? = null,
    val lastErrorMessage: String = "Configure trusted backend sync URL & server-side network API keys to enable automatic reporting.",
    val supportsAutoSync: Boolean = true,
    val updatedBy: String = ""
)

@Keep
data class PremiumSaleRecord(
    val saleId: String = "",
    val paymentId: String = "",
    val userId: String = "",
    val subscriptionPackage: String = "Monthly Ad-Free Pass (৳99)",
    val paymentMethod: String = "bKash",
    val approvedAmountBdt: Double = 0.0,
    val transactionReference: String = "",
    val durationDays: Int = 30,
    val approvedBy: String = "",
    val approvedAtMillis: Long = 0L
)

@Keep
data class PendingPaymentReviewItem(
    val paymentId: String = "",
    val userId: String = "",
    val planName: String = "Monthly Ad-Free Pass (৳99)",
    val amount: Double = 99.0,
    val method: String = "bKash Payment",
    val transactionId: String = "",
    val status: String = "PENDING",
    val rejectionReason: String = "",
    val createdAtMillis: Long = 0L,
    val screenshotUrl: String = ""
)

@Keep
data class RevenueSettingsConfig(
    val configId: String = "global_config",
    val backendSyncEndpointUrl: String = "",
    val usdToBdtRate: Double? = null,
    val updatedBy: String = ""
)

data class NetworkRevenueSummary(
    val network: RevenueAdNetwork,
    val apiConfirmedUsd: Double,
    val manualVerifiedUsd: Double,
    val estimatedUsd: Double,
    val impressions: Long?,
    val clicks: Long?,
    val weightedEcpmUsd: Double?,
    val placementBreakdown: Map<String, Double>,
    val recordCount: Int
) {
    val totalConfirmedUsd: Double get() = apiConfirmedUsd + manualVerifiedUsd
}

data class RevenueSummaryReport(
    val period: RevenuePeriod,
    val networkSummaries: Map<RevenueAdNetwork, NetworkRevenueSummary>,
    val totalApiConfirmedAdUsd: Double,
    val totalManualVerifiedAdUsd: Double,
    val totalEstimatedAdUsd: Double,
    val approvedPremiumSalesBdt: Double,
    val approvedSalesCount: Int,
    val pendingPaymentsExcludedCount: Int,
    val rejectedPaymentsExcludedCount: Int,
    val consolidatedConfirmedBdt: Double?,
    val usdToBdtRate: Double?,
    val lastSuccessSyncMillis: Long?
) {
    val totalConfirmedAdUsd: Double get() = totalApiConfirmedAdUsd + totalManualVerifiedAdUsd
}

object RevenueAggregator {
    fun summarize(
        period: RevenuePeriod,
        adRecords: List<AdRevenueRecord>,
        premiumSales: List<PremiumSaleRecord>,
        paymentRequests: List<PendingPaymentReviewItem>,
        syncStatuses: List<AdNetworkSyncStatus>,
        settings: RevenueSettingsConfig,
        nowMillis: Long = System.currentTimeMillis()
    ): RevenueSummaryReport {
        val filteredAds = adRecords.filter { period.includesReportDate(it.reportDate, nowMillis) }
        val filteredSales = premiumSales.filter { period.includesTimestamp(it.approvedAtMillis, nowMillis) }
        val filteredPayments = paymentRequests.filter { period.includesTimestamp(it.createdAtMillis, nowMillis) }

        val perNetwork = RevenueAdNetwork.entries.associateWith { network ->
            val rows = filteredAds.filter { it.network == network }
            val apiConfirmed = rows.filter { it.verificationStatus == RevenueVerificationStatus.API_CONFIRMED }.sumOf { it.revenueUsd }
            val manualVerified = rows.filter { it.verificationStatus == RevenueVerificationStatus.MANUAL_VERIFIED }.sumOf { it.revenueUsd }
            val estimated = rows.filter { it.verificationStatus == RevenueVerificationStatus.ESTIMATED }.sumOf { it.revenueUsd }

            val impValues = rows.mapNotNull { it.impressions }
            val totalImpressions = if (impValues.isEmpty()) null else impValues.sum()

            val clickValues = rows.mapNotNull { it.clicks }
            val totalClicks = if (clickValues.isEmpty()) null else clickValues.sum()

            val confirmedPlusManual = apiConfirmed + manualVerified
            val weightedEcpm = when {
                totalImpressions != null && totalImpressions > 0L && confirmedPlusManual > 0.0 -> {
                    (confirmedPlusManual / totalImpressions.toDouble()) * 1000.0
                }
                else -> {
                    val ecpmList = rows.mapNotNull { it.ecpmUsd }
                    if (ecpmList.isNotEmpty()) ecpmList.average() else null
                }
            }

            val placementMap = rows
                .groupBy { it.placementName.ifBlank { network.identifierLabel } }
                .mapValues { (_, list) ->
                    list.filter { it.verificationStatus != RevenueVerificationStatus.ESTIMATED }.sumOf { it.revenueUsd }
                }

            NetworkRevenueSummary(
                network = network,
                apiConfirmedUsd = apiConfirmed,
                manualVerifiedUsd = manualVerified,
                estimatedUsd = estimated,
                impressions = totalImpressions,
                clicks = totalClicks,
                weightedEcpmUsd = weightedEcpm,
                placementBreakdown = placementMap,
                recordCount = rows.size
            )
        }

        val totalApiConfirmedUsd = perNetwork.values.sumOf { it.apiConfirmedUsd }
        val totalManualVerifiedUsd = perNetwork.values.sumOf { it.manualVerifiedUsd }
        val totalEstimatedUsd = perNetwork.values.sumOf { it.estimatedUsd }
        val approvedPremiumBdt = filteredSales.sumOf { it.approvedAmountBdt }
        val rate = settings.usdToBdtRate?.takeIf { it > 0.0 }
        val consolidatedBdt = rate?.let { fx ->
            ((totalApiConfirmedUsd + totalManualVerifiedUsd) * fx) + approvedPremiumBdt
        }

        val lastSuccess = syncStatuses.mapNotNull { it.lastSuccessAtMillis }.maxOrNull()

        return RevenueSummaryReport(
            period = period,
            networkSummaries = perNetwork,
            totalApiConfirmedAdUsd = totalApiConfirmedUsd,
            totalManualVerifiedAdUsd = totalManualVerifiedUsd,
            totalEstimatedAdUsd = totalEstimatedUsd,
            approvedPremiumSalesBdt = approvedPremiumBdt,
            approvedSalesCount = filteredSales.size,
            pendingPaymentsExcludedCount = filteredPayments.count { it.status.equals("PENDING", ignoreCase = true) },
            rejectedPaymentsExcludedCount = filteredPayments.count { it.status.equals("REJECTED", ignoreCase = true) },
            consolidatedConfirmedBdt = consolidatedBdt,
            usdToBdtRate = rate,
            lastSuccessSyncMillis = lastSuccess
        )
    }

    fun inferDurationDays(planName: String): Int {
        val lower = planName.lowercase(Locale.US)
        return when {
            lower.contains("annual") || lower.contains("yearly") || lower.contains("365") -> 365
            lower.contains("quarter") || lower.contains("90") || lower.contains("3 month") -> 90
            lower.contains("week") || lower.contains("7") -> 7
            else -> 30
        }
    }

    fun formatUsd(amount: Double): String = String.format(Locale.US, "$%.2f", amount)

    fun formatBdt(amount: Double): String = String.format(Locale.US, "৳%.0f", amount)
}

object RevenueCsvExporter {
    fun buildReportCsv(
        period: RevenuePeriod,
        adRecords: List<AdRevenueRecord>,
        premiumSales: List<PremiumSaleRecord>,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val sb = StringBuilder()
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

        sb.appendLine("GUDDI Revenue Report (${period.label})")
        sb.appendLine("Section,ID,Source/Method,Package/Placement,Date,Amount,Currency,Verification/Status,Impressions,Clicks,eCPM_USD,Actor,Notes")

        adRecords.filter { period.includesReportDate(it.reportDate, nowMillis) }.forEach { rec ->
            sb.appendLine(
                listOf(
                    "AD_REVENUE",
                    rec.recordId,
                    rec.network.displayName,
                    rec.placementName,
                    rec.reportDate,
                    String.format(Locale.US, "%.4f", rec.revenueUsd),
                    rec.currency,
                    rec.verificationStatus.name,
                    rec.impressions?.toString() ?: "",
                    rec.clicks?.toString() ?: "",
                    rec.ecpmUsd?.let { String.format(Locale.US, "%.4f", it) } ?: "",
                    rec.enteredBy,
                    rec.correctionReason.ifBlank { rec.notes }
                ).joinToString(",") { escapeCsv(it) }
            )
        }

        premiumSales.filter { period.includesTimestamp(it.approvedAtMillis, nowMillis) }.forEach { sale ->
            val dateStr = if (sale.approvedAtMillis > 0L) dateFmt.format(Date(sale.approvedAtMillis)) else ""
            sb.appendLine(
                listOf(
                    "PREMIUM_SALE",
                    sale.saleId,
                    sale.paymentMethod,
                    "${sale.subscriptionPackage} (${sale.durationDays}d)",
                    dateStr,
                    String.format(Locale.US, "%.2f", sale.approvedAmountBdt),
                    "BDT",
                    "APPROVED",
                    "",
                    "",
                    "",
                    sale.approvedBy,
                    "User=${sale.userId}; TrxID=${sale.transactionReference}"
                ).joinToString(",") { escapeCsv(it) }
            )
        }

        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        val sanitized = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$sanitized\"" else sanitized
    }
}
