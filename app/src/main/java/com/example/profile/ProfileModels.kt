package com.example.profile

import androidx.compose.ui.graphics.Color

enum class GuddiAppearancePreference(val id: String, val label: String, val description: String) {
    OBSIDIAN_DARK(
        id = "OBSIDIAN_DARK",
        label = "GUDDI Obsidian Dark",
        description = "Standard deep cinema black canvas (#08080C) with elevated surface cards"
    ),
    AMOLED_BLACK(
        id = "AMOLED_BLACK",
        label = "True AMOLED Black",
        description = "Pure #000000 black background optimized for OLED battery saving"
    );

    companion object {
        fun fromRaw(raw: String?): GuddiAppearancePreference {
            return entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: OBSIDIAN_DARK
        }
    }
}

data class CuratedAvatarOption(
    val key: String,
    val label: String,
    val emoji: String,
    val accentColor: Color
)

val CURATED_AVATAR_OPTIONS: List<CuratedAvatarOption> = listOf(
    CuratedAvatarOption("avatar:guddi_logo", "GUDDI Signature", "🎬", Color(0xFFE50914)),
    CuratedAvatarOption("avatar:cinema_crown", "Cinema Royal", "👑", Color(0xFFFFC107)),
    CuratedAvatarOption("avatar:drama_star", "Drama Fan", "🎭", Color(0xFF00E676)),
    CuratedAvatarOption("avatar:popcorn_night", "Night Binger", "🍿", Color(0xFF2979FF)),
    CuratedAvatarOption("avatar:clapper_pro", "Director Cut", "🎥", Color(0xFFFF5252)),
    CuratedAvatarOption("avatar:ticket_vip", "Premiere Club", "🎟️", Color(0xFFAB47BC))
)

data class UserProfilePreferences(
    val userId: String = "",
    val avatarUrl: String = "avatar:guddi_logo",
    val bio: String = "",
    val preferredLanguage: String = "Bangla / English",
    val videoQualityPreference: String = "Auto (Up to 4K)",
    val downloadQuality: String = "1080p Full HD",
    val pushNotificationsEnabled: Boolean = true,
    val accountNotificationsEnabled: Boolean = true,
    val appearancePreference: GuddiAppearancePreference = GuddiAppearancePreference.OBSIDIAN_DARK
)

data class WatchlistEntryItem(
    val contentId: String = "",
    val title: String = "",
    val posterUrl: String = "",
    val addedAtMillis: Long = 0L
)

data class WatchHistoryEntryItem(
    val contentId: String = "",
    val episodeId: String? = null,
    val title: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAtMillis: Long = 0L
)

enum class SupportCategory(val title: String, val hint: String) {
    APP_ACCESS("App Access & Streaming", "Instant login-free streaming access across movies, dramas, and web series"),
    VIDEO_PLAYBACK("Video Playback", "Streaming buffering, audio/subtitle tracks, or 4K quality selection"),
    DOWNLOAD_PROBLEMS("Download Problems", "Offline downloads, pause/resume, failed tasks, or offline playback"),
    REFERRAL_REWARDS("Referral & Rewards", "Referral codes, deep links, ৳10 BDT reward qualification, or Referral Wallet"),
    WITHDRAWAL_PAYOUT("Referral Withdrawal (bKash/Nagad)", "Referral Wallet cash withdrawal requests (min ৳500 BDT) via bKash or Nagad"),
    TECHNICAL_SUPPORT("Technical Support", "App crashes, device compatibility, or storage/network issues"),
    REPORT_PROBLEM("Report a Problem", "Report broken links, incorrect metadata, or security concerns"),
    GENERAL_INQUIRIES("General Inquiries", "Questions about GUDDI content, features, or ChowdhuryShaheb Technologies");

    companion object {
        fun fromTitleOrName(raw: String?): SupportCategory {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.title.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            } ?: GENERAL_INQUIRIES
        }
    }
}

data class SupportSettingsConfig(
    val configId: String = "global_support",
    val supportEmail: String = GuddiCompanyInfo.SUPPORT_EMAIL,
    val whatsappLink: String = "",
    val telegramLink: String = "",
    val facebookGroupLink: String = "",
    val availabilityInfo: String = "Daily 9:00 AM – 11:00 PM (BST / Bangladesh Standard Time)",
    val enabledCategories: List<String> = SupportCategory.entries.map { it.title }
)

object SupportUrlHelper {
    fun isValidOfficialUrl(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (!trimmed.startsWith("https://")) return false
        return trimmed.length >= 12 && !trimmed.contains(" ")
    }

    fun sanitizeConfiguredChannelUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        return trimmed.takeIf { isValidOfficialUrl(it) }
    }

    fun buildGmailSupportUri(
        category: SupportCategory,
        userId: String?,
        email: String = GuddiCompanyInfo.SUPPORT_EMAIL
    ): String {
        val subject = java.net.URLEncoder.encode("[GUDDI Support] ${category.title}", "UTF-8").replace("+", "%20")
        val uidPart = userId?.take(16)?.ifBlank { "guest" } ?: "guest"
        val body = java.net.URLEncoder.encode(
            "Category: ${category.title}\nAccount Ref: $uidPart\n\nDescribe your issue below:\n",
            "UTF-8"
        ).replace("+", "%20")
        return "mailto:$email?subject=$subject&body=$body"
    }
}

object GuddiCompanyInfo {
    const val APP_DISPLAY_NAME = "GUDDI"
    const val COMPANY_NAME = "ChowdhuryShaheb Technologies"
    const val OWNER_NAME = "ChowdhuryShaheb"
    const val SUPPORT_EMAIL = "emadchowdhury420@gmail.com"
    const val COPYRIGHT_NOTICE = "© 2026 ChowdhuryShaheb Technologies. All rights reserved."
    // Exact owner-specified company address (verbatim)
    const val COMPANY_ADDRESS =
        "Village/Road: Kagapasha, Post Office: Kagapasha – 3350, Baniachong, Habiganj,Sylhet, Bangladesh"

    const val ABOUT_GUDDI =
        "GUDDI is an OTT streaming mobile application built for Bangla, Hindi, English, South Asian, and global movies, dramas, and web series. Every title on GUDDI is completely open to stream without login barriers or paid subscriptions."

    const val ABOUT_COMPANY =
        "ChowdhuryShaheb Technologies is an independent software and digital media technology studio founded by ChowdhuryShaheb in Baniachong, Habiganj, Sylhet, Bangladesh, dedicated to crafting reliable mobile streaming and consumer platforms."

    val PRIVACY_POLICY_SECTIONS: List<Pair<String, String>> = listOf(
        "1. Instant Login-Free Viewing" to
            "GUDDI lets normal viewers launch directly into the Home screen and stream all movies, dramas, and web series without creating an account, password, or personal login.",
        "2. Watch History, Library & Preferences" to
            "Your Watchlist, Watch History, Continue Watching progress, playback quality, and notification toggles are stored on your device profile to keep your viewing seamless.",
        "3. Advertising & User Privacy Controls" to
            "All streaming on GUDDI is free and supported by Start.io, Advertica, and Adsterra advertising placements. You can toggle personalized ad consent anytime under Ad Privacy & Consent.",
        "4. Offline Downloads" to
            "Downloaded videos are stored strictly inside GUDDI's app-private storage directory on your device for offline playback.",
        "5. Privacy Contact" to
            "Contact $SUPPORT_EMAIL for any privacy inquiries or support assistance."
    )

    val TERMS_CONDITIONS_SECTIONS: List<Pair<String, String>> = listOf(
        "1. Service Access & Fair Use" to
            "GUDDI provides free streaming and offline playback access to published catalog titles for personal, non-commercial viewing.",
        "2. Ad-Supported Free Streaming" to
            "All movies, dramas, and web series remain free and unlocked for all viewers, supported by in-app advertisements.",
        "3. Referral Cash Rewards" to
            "Eligible successful referrals earn ৳10 BDT upon verified qualification and Admin review. Once available Referral Wallet rewards reach ৳500 BDT, cash withdrawals can be requested via bKash or Nagad.",
        "4. Content & Integrity" to
            "Users must use GUDDI strictly for personal entertainment and must not attempt to tamper with ad delivery, referral controls, or digital protections.",
        "5. Governing Developer & Support" to
            "Operated by $COMPANY_NAME (Owner: $OWNER_NAME), $COMPANY_ADDRESS."
    )
}

data class DeviceSessionInfo(
    val deviceManufacturer: String,
    val deviceModel: String,
    val androidVersion: String,
    val sdkInt: Int,
    val appVersionName: String,
    val appVersionCode: Int,
    val authProviderLabel: String,
    val userIdShort: String,
    val accountCreatedAtMillis: Long?,
    val lastSignInAtMillis: Long?
)

data class AccountDeletionRequestRecord(
    val requestId: String = "",
    val userId: String = "",
    val reason: String = "",
    val status: String = "PENDING",
    val createdAtMillis: Long = 0L
)
