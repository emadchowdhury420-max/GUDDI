package com.example.admin

import androidx.annotation.Keep
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class Step02DateRange(val label: String, val days: Int?) {
    TODAY("Today", 1),
    YESTERDAY("Yesterday", -1),
    LAST_7_DAYS("7 Days", 7),
    LAST_30_DAYS("30 Days", 30),
    YEARLY("Yearly", 365),
    ALL_TIME("All Time", null);

    fun matchesDateKey(dateKey: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (dateKey.isBlank()) return false
        val clean = dateKey.take(10)
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Dhaka")
        }
        val todayStr = fmt.format(Date(nowMs))
        val dayMs = 86_400_000L
        return when (this) {
            TODAY -> clean == todayStr
            YESTERDAY -> clean == fmt.format(Date(nowMs - dayMs))
            LAST_7_DAYS -> clean >= fmt.format(Date(nowMs - 6 * dayMs)) && clean <= todayStr
            LAST_30_DAYS -> clean >= fmt.format(Date(nowMs - 29 * dayMs)) && clean <= todayStr
            YEARLY -> clean.take(4) == todayStr.take(4)
            ALL_TIME -> true
        }
    }
}

enum class AdminPlatformTarget(val label: String) {
    ALL("All Platforms"),
    WEB("Website"),
    ANDROID("Android App");

    companion object {
        fun fromRaw(raw: String?): AdminPlatformTarget =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ALL
    }
}

enum class ManagedAdFormat(val label: String) {
    BANNER("Banner Ad"),
    DISPLAY("Display Ad"),
    NATIVE("Native Ad"),
    IN_FEED("In-Feed Ad"),
    SMARTLINK("Smartlink Ad"),
    INTERSTITIAL("Interstitial Ad"),
    REWARDED("Rewarded Ad"),
    POP("Pop Ad (Where Permitted)");

    companion object {
        fun fromRaw(raw: String?): ManagedAdFormat =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: BANNER
    }
}

@Keep
@IgnoreExtraProperties
data class HomepageSectionConfig(
    val key: String = "",
    val title: String = "",
    val enabled: Boolean = true,
    val order: Int = 1
) {
    companion object {
        val DEFAULTS: List<HomepageSectionConfig> = listOf(
            HomepageSectionConfig("hero_banner", "Hero Banner", true, 1),
            HomepageSectionConfig("featured_movies", "Featured Movies", true, 2),
            HomepageSectionConfig("featured_series", "Featured Web Series", true, 3),
            HomepageSectionConfig("latest_movies", "Latest Movies", true, 4),
            HomepageSectionConfig("popular_movies", "Popular Movies", true, 5),
            HomepageSectionConfig("upcoming_movies", "Upcoming Movies", true, 6),
            HomepageSectionConfig("audio_section", "GUDDI Bhoot.com Audio", true, 7),
            HomepageSectionConfig("category_sections", "Category Sections", true, 8)
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CommunitySettingsConfig(
    val facebookGroupName: String = "GUDDI Movie Reviews & Requests",
    val facebookGroupUrl: String = "",
    val facebookEnabled: Boolean = true,
    val telegramCommunityName: String = "GUDDI Official Community",
    val telegramCommunityUrl: String = "",
    val telegramEnabled: Boolean = true
)

@Keep
@IgnoreExtraProperties
data class PlatformSettingsConfig(
    val platformName: String = "GUDDI Official",
    val websiteName: String = "GUDDI Official",
    val logoUrl: String = "",
    val websiteDescription: String = "Movies, Web Series & Bhoot.com Audio Streaming Platform",
    val appVersion: String = "1.0.0",
    val appDownloadUrl: String = "",
    val contactInfo: String = "emadchowdhury420@gmail.com",
    val maintenanceMode: Boolean = false,
    val videoPlaybackAdCount: Int = 2,
    val downloadAdCount: Int = 1,
    val community: CommunitySettingsConfig = CommunitySettingsConfig(),
    val homepageSections: List<HomepageSectionConfig> = HomepageSectionConfig.DEFAULTS
)

@Keep
@IgnoreExtraProperties
data class AdNetworkConfig(
    val networkId: String = "",
    val name: String = "",
    val enabled: Boolean = false,
    val adCode: String = "",
    val smartlinkUrl: String = "",
    val format: String = ManagedAdFormat.BANNER.name,
    val placementKey: String = "homepage_banner_ad",
    val platform: String = AdminPlatformTarget.ALL.name,
    val priority: Int = 1,
    val rotationWeight: Int = 1,
    val frequencyPerSession: Int = 0,
    val scheduleStart: String = "",
    val scheduleEnd: String = ""
)

@Keep
@IgnoreExtraProperties
data class AdPlacementConfig(
    val placementId: String = "",
    val label: String = "",
    val enabled: Boolean = false,
    val codeOrUrl: String = "",
    val format: String = ManagedAdFormat.BANNER.name,
    val platform: String = AdminPlatformTarget.ALL.name,
    val priority: Int = 1,
    val frequency: Int = 0,
    val responsive: Boolean = true
) {
    companion object {
        val PREDEFINED: List<Pair<String, String>> = listOf(
            "header_ad" to "Header Advertisement",
            "below_header_ad" to "Below Header Advertisement",
            "homepage_banner_ad" to "Homepage Banner Advertisement",
            "hero_section_ad" to "Hero Section Advertisement",
            "featured_section_ad" to "Featured Section Advertisement",
            "between_sections_ad" to "Between Homepage Sections",
            "movie_section_ad" to "Movie Section Advertisement",
            "web_series_section_ad" to "Web Series Section Advertisement",
            "audio_section_ad" to "Audio Section Advertisement",
            "category_page_ad" to "Category Page Advertisement",
            "search_results_ad" to "Search Results Advertisement",
            "movie_details_ad" to "Movie Details Advertisement",
            "series_details_ad" to "Web Series Details Advertisement",
            "episode_details_ad" to "Episode Details Advertisement",
            "video_player_ad" to "Video Player Advertisement",
            "below_video_player_ad" to "Below Video Player Advertisement",
            "downloads_page_ad" to "Downloads Page Advertisement",
            "my_guddi_page_ad" to "My GUDDI Page Advertisement",
            "footer_ad" to "Footer Advertisement",
            "above_footer_ad" to "Above Footer Advertisement",
            "in_feed_ad" to "In-feed Advertisement",
            "sidebar_ad" to "Sidebar Advertisement"
        )
    }
}

@Keep
@IgnoreExtraProperties
data class AnalyticsEventRecord(
    val eventId: String = "",
    val eventType: String = "",
    val platform: String = "ANDROID",
    val contentId: String = "",
    val contentTitle: String = "",
    val categoryName: String = "",
    val query: String = "",
    val dateKey: String = "",
    val visitorToken: String = "",
    val timestampMs: Long = 0L
)

data class AnalyticsSummaryReport(
    val totalVisitorsEstimated: Int = 0,
    val activeVisitorsNowEstimated: Int = 0,
    val todayVisitorsEstimated: Int = 0,
    val yesterdayVisitorsEstimated: Int = 0,
    val weeklyVisitorsEstimated: Int = 0,
    val monthlyVisitorsEstimated: Int = 0,
    val webVisitorsEstimated: Int = 0,
    val androidVisitorsEstimated: Int = 0,
    val newVisitorsEstimated: Int = 0,
    val returningVisitorsEstimated: Int = 0,
    val movieViews: Int = 0,
    val seriesViews: Int = 0,
    val episodeViews: Int = 0,
    val audioPlays: Int = 0,
    val categoryClicks: Int = 0,
    val searchEvents: Int = 0,
    val downloadClicks: Int = 0,
    val downloadsCompleted: Int = 0,
    val adImpressions: Int = 0,
    val adClicks: Int = 0,
    val adCompletions: Int = 0,
    val dailySeries: List<Pair<String, Int>> = emptyList(),
    val topContent: List<Pair<String, Int>> = emptyList(),
    val topDownloads: List<Pair<String, Int>> = emptyList(),
    val topCategories: List<Pair<String, Int>> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class IncomeRecord(
    val recordId: String = "",
    val networkName: String = "",
    val reportDate: String = "",
    val currency: String = "USD",
    val estimatedAmount: Double = 0.0,
    val confirmedAmount: Double = 0.0,
    val notes: String = ""
)

@Keep
@IgnoreExtraProperties
data class IncomePaymentRecord(
    val paymentId: String = "",
    val networkName: String = "",
    val paymentDate: String = "",
    val amount: Double = 0.0,
    val currency: String = "USD",
    val status: String = "PENDING", // PENDING, RECEIVED
    val notes: String = ""
)

data class IncomeSummaryReport(
    val todayIncome: Double = 0.0,
    val yesterdayIncome: Double = 0.0,
    val weeklyIncome: Double = 0.0,
    val monthlyIncome: Double = 0.0,
    val yearlyIncome: Double = 0.0,
    val totalConfirmedIncome: Double = 0.0,
    val totalEstimatedRevenue: Double = 0.0,
    val pendingPayments: Double = 0.0,
    val receivedPayments: Double = 0.0,
    val networkBreakdown: List<Pair<String, Double>> = emptyList(),
    val dailyTrend: List<Pair<String, Double>> = emptyList()
)
