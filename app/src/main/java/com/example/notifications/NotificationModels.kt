package com.example.notifications

import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp

enum class NotificationCategory(
    val key: String,
    val titleEn: String,
    val titleBn: String,
    val badgeColor: Color
) {
    ACCOUNT_SECURITY(
        key = "ACCOUNT_SECURITY",
        titleEn = "Account & Security",
        titleBn = "অ্যাকাউন্ট ও নিরাপত্তা",
        badgeColor = Color(0xFF2196F3)
    ),
    SUBSCRIPTION_PAYMENT(
        key = "SUBSCRIPTION_PAYMENT",
        titleEn = "Subscription & Payment",
        titleBn = "সাবস্ক্রিপশন ও পেমেন্ট",
        badgeColor = Color(0xFF4CAF50)
    ),
    REFERRAL_WALLET(
        key = "REFERRAL_WALLET",
        titleEn = "Referral & Wallet",
        titleBn = "রেফারেল ও ওয়ালেট",
        badgeColor = Color(0xFFFF9800)
    ),
    CONTENT_UPDATES(
        key = "CONTENT_UPDATES",
        titleEn = "Content Updates",
        titleBn = "কন্টেন্ট আপডেট",
        badgeColor = Color(0xFFE50914)
    ),
    DOWNLOAD_UPDATES(
        key = "DOWNLOAD_UPDATES",
        titleEn = "Download Updates",
        titleBn = "ডাউনলোড আপডেট",
        badgeColor = Color(0xFF00BCD4)
    ),
    SUPPORT_UPDATES(
        key = "SUPPORT_UPDATES",
        titleEn = "Support Updates",
        titleBn = "সাপোর্ট আপডেট",
        badgeColor = Color(0xFF9C27B0)
    );

    companion object {
        fun fromKey(raw: String?): NotificationCategory {
            if (raw == null) return CONTENT_UPDATES
            return entries.firstOrNull { it.key.equals(raw, ignoreCase = true) }
                ?: when {
                    raw.contains("ACCOUNT", ignoreCase = true) || raw.contains("AUTH", ignoreCase = true) || raw.contains("SECURITY", ignoreCase = true) -> ACCOUNT_SECURITY
                    raw.contains("SUB", ignoreCase = true) || raw.contains("PAY", ignoreCase = true) -> SUBSCRIPTION_PAYMENT
                    raw.contains("REF", ignoreCase = true) || raw.contains("WALLET", ignoreCase = true) -> REFERRAL_WALLET
                    raw.contains("DOWN", ignoreCase = true) -> DOWNLOAD_UPDATES
                    raw.contains("SUPP", ignoreCase = true) || raw.contains("TICKET", ignoreCase = true) -> SUPPORT_UPDATES
                    else -> CONTENT_UPDATES
                }
        }
    }
}

enum class AnnouncementTargetGroup(val key: String, val label: String) {
    ALL("ALL", "All Users (সকল ব্যবহারকারী)"),
    FREE_USERS("FREE_USERS", "Free Users Only (বিজ্ঞাপন সমর্থিত ফ্রি ইউজার)"),
    SUBSCRIBERS("SUBSCRIBERS", "Subscribers Only (অ্যাড-ফ্রি সাবস্ক্রাইবার)"),
    SELECTED_USER("SELECTED_USER", "Specific User ID (নির্দিষ্ট ইউজার)");

    companion object {
        fun fromKey(raw: String?): AnnouncementTargetGroup {
            return entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: ALL
        }
    }
}

enum class DeliveryStatus(val key: String, val label: String) {
    DELIVERED("DELIVERED", "Delivered"),
    PARTIAL("PARTIAL", "Partially Delivered"),
    FAILED("FAILED", "Failed"),
    DISPATCHED("DISPATCHED", "Dispatched");

    companion object {
        fun fromKey(raw: String?): DeliveryStatus {
            return entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: DISPATCHED
        }
    }
}

data class GuddiNotificationItem(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val category: NotificationCategory = NotificationCategory.CONTENT_UPDATES,
    val type: String = "",
    val targetRoute: String? = null,
    val contentId: String? = null,
    val ticketId: String? = null,
    val referralId: String? = null,
    val status: String = "",
    val amountBdt: Int? = null,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class NotificationPreferenceRecord(
    val userId: String = "",
    val contentUpdates: Boolean = true,
    val promotionalAnnouncements: Boolean = true,
    val downloadUpdates: Boolean = true,
    val referralUpdates: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

data class NotificationTokenRecord(
    val tokenId: String = "",
    val userId: String = "",
    val fcmToken: String = "",
    val deviceModel: String = "",
    val platform: String = "ANDROID",
    val updatedAt: Long = System.currentTimeMillis()
)

data class AnnouncementRecord(
    val announcementId: String = "",
    val title: String = "",
    val message: String = "",
    val category: NotificationCategory = NotificationCategory.CONTENT_UPDATES,
    val targetGroup: AnnouncementTargetGroup = AnnouncementTargetGroup.ALL,
    val targetUserId: String? = null,
    val deepLink: String? = null,
    val isPublished: Boolean = false,
    val scheduledAt: Long? = null,
    val publishedAt: Long? = null,
    val createdBy: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class NotificationDeliveryLogRecord(
    val logId: String = "",
    val announcementId: String = "",
    val targetGroup: String = "ALL",
    val recipientCount: Int = 0,
    val successCount: Int = 0,
    val failureCount: Int = 0,
    val status: DeliveryStatus = DeliveryStatus.DISPATCHED,
    val errorMessage: String? = null,
    val deliveredAt: Long = System.currentTimeMillis()
)

sealed interface DeepLinkTarget {
    data class Content(val contentId: String) : DeepLinkTarget
    data object SubscriptionWallet : DeepLinkTarget
    data object ReferralDashboard : DeepLinkTarget
    data class SupportTicket(val ticketId: String) : DeepLinkTarget
    data object Downloads : DeepLinkTarget
    data class Unknown(val rawUri: String) : DeepLinkTarget
}

object NotificationFilterHelper {
    fun filter(
        items: List<GuddiNotificationItem>,
        categoryFilter: NotificationCategory? = null,
        unreadOnly: Boolean = false,
        searchQuery: String = ""
    ): List<GuddiNotificationItem> {
        return items.filter { item ->
            val matchesCategory = categoryFilter == null || item.category == categoryFilter
            val matchesUnread = !unreadOnly || !item.isRead
            val query = searchQuery.trim().lowercase()
            val matchesQuery = query.isEmpty() ||
                item.title.lowercase().contains(query) ||
                item.message.lowercase().contains(query) ||
                item.category.titleEn.lowercase().contains(query) ||
                item.category.titleBn.lowercase().contains(query)
            matchesCategory && matchesUnread && matchesQuery
        }.sortedByDescending { it.createdAt }
    }

    private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

    fun parseDeepLink(rawUri: String?): DeepLinkTarget? {
        if (rawUri.isNullOrBlank()) return null
        val uri = rawUri.trim().take(512)
        return when {
            uri.startsWith("guddi://content/") -> {
                val id = uri.removePrefix("guddi://content/").substringBefore("/").substringBefore("?")
                if (SAFE_ID_REGEX.matches(id)) DeepLinkTarget.Content(id) else null
            }
            uri.startsWith("guddi://wallet") || uri.contains("/subscription") -> {
                DeepLinkTarget.SubscriptionWallet
            }
            uri.startsWith("guddi://referral") || uri.contains("/ref") -> {
                DeepLinkTarget.ReferralDashboard
            }
            uri.startsWith("guddi://support/") -> {
                val ticketId = uri.removePrefix("guddi://support/").substringBefore("/").substringBefore("?")
                if (SAFE_ID_REGEX.matches(ticketId)) DeepLinkTarget.SupportTicket(ticketId) else null
            }
            uri.startsWith("guddi://downloads") -> {
                DeepLinkTarget.Downloads
            }
            else -> DeepLinkTarget.Unknown(uri)
        }
    }

    fun resolveTarget(item: GuddiNotificationItem): DeepLinkTarget? {
        if (!item.targetRoute.isNullOrBlank()) {
            val parsed = parseDeepLink(item.targetRoute)
            if (parsed != null) return parsed
        }
        if (!item.contentId.isNullOrBlank()) {
            return DeepLinkTarget.Content(item.contentId)
        }
        if (!item.ticketId.isNullOrBlank()) {
            return DeepLinkTarget.SupportTicket(item.ticketId)
        }
        return when (item.category) {
            NotificationCategory.CONTENT_UPDATES -> null
            NotificationCategory.SUBSCRIPTION_PAYMENT -> DeepLinkTarget.SubscriptionWallet
            NotificationCategory.REFERRAL_WALLET -> DeepLinkTarget.ReferralDashboard
            NotificationCategory.DOWNLOAD_UPDATES -> DeepLinkTarget.Downloads
            NotificationCategory.SUPPORT_UPDATES -> null
            NotificationCategory.ACCOUNT_SECURITY -> null
        }
    }
}
