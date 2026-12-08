package com.example.ads

enum class AdProvider(val displayName: String) {
    ADVERTICA("Advertica"),
    ADSTERRA("Adsterra"),
    START_IO("Start.io"),
    NONE("Disabled");

    companion object {
        fun fromRaw(raw: String?): AdProvider {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: START_IO
        }
    }
}

enum class AdFormat(val label: String, val supportsBannerSize: Boolean = false) {
    BANNER_320X50("320×50 Banner", supportsBannerSize = true),
    SMARTLINK("Smartlink", supportsBannerSize = false),
    DIRECT_SMARTLINK("Direct Smartlink", supportsBannerSize = false),
    POPUP("Popup Ad", supportsBannerSize = false),
    REDIRECT("Redirect Ad", supportsBannerSize = false);

    companion object {
        fun fromRaw(raw: String?, fallback: AdFormat = BANNER_320X50): AdFormat {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
        }
    }
}

enum class AdPlacement(
    val key: String,
    val label: String,
    val locationDescription: String,
    val isNewPhase10Placement: Boolean
) {
    HOME_BANNER(
        key = "home_banner",
        label = "1. Home Top Banner (320×50)",
        locationDescription = "Below shortcut bar on Home feed",
        isNewPhase10Placement = false
    ),
    BROWSE_BANNER(
        key = "browse_banner",
        label = "2. Browse / Genres Banner (320×50)",
        locationDescription = "Between Recently Updated & Genres sections",
        isNewPhase10Placement = false
    ),
    DETAIL_BANNER(
        key = "detail_banner",
        label = "3. Content Details Sponsored Slot",
        locationDescription = "Content details sheet below metadata (never blocks Play)",
        isNewPhase10Placement = true
    ),
    DOWNLOADS_AUDIO_SLOT(
        key = "downloads_audio_slot",
        label = "4. Downloads & Bhoot Audio Slot",
        locationDescription = "Downloads tab & Bhoot.com horror audio hub",
        isNewPhase10Placement = true
    ),
    PRE_WATCH_INTERSTITIAL(
        key = "pre_watch_interstitial",
        label = "5. Pre-Watch Popup / Redirect Slot",
        locationDescription = "Frequency-capped free-user gate before video playback",
        isNewPhase10Placement = true
    );

    companion object {
        fun fromKey(key: String?): AdPlacement? {
            return entries.firstOrNull { it.key.equals(key, ignoreCase = true) || it.name.equals(key, ignoreCase = true) }
        }
    }
}

enum class SubscriptionAdStatus(val label: String) {
    FREE("Free User (Ads Enabled)"),
    ACTIVE("Active Subscriber (Ad-Free)"),
    EXPIRED("Expired Subscriber (Ads Restored)"),
    PENDING_PAYMENT("Pending Payment (Ads Enabled)"),
    REJECTED_PAYMENT("Rejected Payment (Ads Enabled)")
}

data class SubscriptionRecord(
    val subId: String = "",
    val userId: String = "",
    val planName: String = "",
    val status: String = "",
    val adFreeActive: Boolean = false,
    val expiresAtMillis: Long? = null
)

data class PaymentRequestStatusRecord(
    val paymentId: String = "",
    val userId: String = "",
    val status: String = ""
)

data class AdEligibilityState(
    val shouldShowAds: Boolean = true,
    val subscriptionStatus: SubscriptionAdStatus = SubscriptionAdStatus.FREE,
    val planName: String = "Free Ad-Supported",
    val expiresAtMillis: Long? = null
)

data class PlacementRule(
    val placement: AdPlacement,
    val enabled: Boolean,
    val provider: AdProvider,
    val format: AdFormat,
    val resolvedCodeOrUrl: String
)

data class AdSettingsConfig(
    val configId: String = "global_config",
    val startIoEnabled: Boolean = true,
    val adverticaEnabled: Boolean = true,
    val adsterraEnabled: Boolean = true,
    val activeProvider: AdProvider = AdProvider.START_IO,
    val fallbackEnabled: Boolean = true,
    val testModeEnabled: Boolean = true,
    val homeBannerEnabled: Boolean = true,
    val browseBannerEnabled: Boolean = true,
    val detailBannerEnabled: Boolean = true,
    val downloadsAudioSlotEnabled: Boolean = true,
    val preWatchInterstitialEnabled: Boolean = true,
    val bannerWidth: Int = 320,
    val bannerHeight: Int = 50,
    val startIoAppId: String = DEFAULT_START_IO_APP_ID,
    val adsterraSmartlinkId: String = DEFAULT_ADSTERRA_SMARTLINK_2_ID,
    val adsterraSmartlinkUrl: String = "",
    val adverticaBannerHtml: String = DEFAULT_ADVERTICA_BANNER_HTML,
    val adverticaSmartlinkUrl: String = DEFAULT_ADVERTICA_SMARTLINK_URL,
    val adverticaDirectSmartlinkUrl: String = DEFAULT_ADVERTICA_DIRECT_SMARTLINK_URL,
    val adverticaPopupScript: String = DEFAULT_ADVERTICA_POPUP_SCRIPT,
    val adverticaRedirectScript: String = DEFAULT_ADVERTICA_REDIRECT_SCRIPT,
    val homePlacementProvider: AdProvider = AdProvider.START_IO,
    val homePlacementFormat: AdFormat = AdFormat.BANNER_320X50,
    val browsePlacementProvider: AdProvider = AdProvider.ADVERTICA,
    val browsePlacementFormat: AdFormat = AdFormat.BANNER_320X50,
    val detailPlacementProvider: AdProvider = AdProvider.ADVERTICA,
    val detailPlacementFormat: AdFormat = AdFormat.SMARTLINK,
    val downloadsAudioPlacementProvider: AdProvider = AdProvider.ADVERTICA,
    val downloadsAudioPlacementFormat: AdFormat = AdFormat.DIRECT_SMARTLINK,
    val preWatchPlacementProvider: AdProvider = AdProvider.ADVERTICA,
    val preWatchPlacementFormat: AdFormat = AdFormat.POPUP,
    val popupMaxPerSession: Int = 2,
    val popupCooldownSeconds: Int = 180,
    val redirectMaxPerSession: Int = 1,
    val redirectCooldownSeconds: Int = 300,
    val forceSuppressAllAds: Boolean = false,
    val updatedBy: String = ""
) {
    fun isPlacementEnabled(placement: AdPlacement): Boolean {
        if (forceSuppressAllAds) return false
        return when (placement) {
            AdPlacement.HOME_BANNER -> homeBannerEnabled
            AdPlacement.BROWSE_BANNER -> browseBannerEnabled
            AdPlacement.DETAIL_BANNER -> detailBannerEnabled
            AdPlacement.DOWNLOADS_AUDIO_SLOT -> downloadsAudioSlotEnabled
            AdPlacement.PRE_WATCH_INTERSTITIAL -> preWatchInterstitialEnabled
        }
    }

    fun isNetworkEnabled(provider: AdProvider): Boolean = when (provider) {
        AdProvider.ADVERTICA -> adverticaEnabled
        AdProvider.ADSTERRA -> adsterraEnabled
        AdProvider.START_IO -> startIoEnabled
        AdProvider.NONE -> false
    }

    fun placementProvider(placement: AdPlacement): AdProvider = when (placement) {
        AdPlacement.HOME_BANNER -> homePlacementProvider
        AdPlacement.BROWSE_BANNER -> browsePlacementProvider
        AdPlacement.DETAIL_BANNER -> detailPlacementProvider
        AdPlacement.DOWNLOADS_AUDIO_SLOT -> downloadsAudioPlacementProvider
        AdPlacement.PRE_WATCH_INTERSTITIAL -> preWatchPlacementProvider
    }

    fun placementFormat(placement: AdPlacement): AdFormat = when (placement) {
        AdPlacement.HOME_BANNER -> homePlacementFormat
        AdPlacement.BROWSE_BANNER -> browsePlacementFormat
        AdPlacement.DETAIL_BANNER -> detailPlacementFormat
        AdPlacement.DOWNLOADS_AUDIO_SLOT -> downloadsAudioPlacementFormat
        AdPlacement.PRE_WATCH_INTERSTITIAL -> preWatchPlacementFormat
    }

    fun resolvePlacementRule(placement: AdPlacement): PlacementRule {
        val provider = placementProvider(placement)
        val format = placementFormat(placement)
        val codeOrUrl = when (provider) {
            AdProvider.START_IO -> "App ID: ${startIoAppId.ifBlank { DEFAULT_START_IO_APP_ID }}"
            AdProvider.ADSTERRA -> adsterraSmartlinkUrl.ifBlank { "Smartlink_2 ID: ${adsterraSmartlinkId.ifBlank { DEFAULT_ADSTERRA_SMARTLINK_2_ID }}" }
            AdProvider.ADVERTICA -> when (format) {
                AdFormat.BANNER_320X50 -> adverticaBannerHtml.ifBlank { DEFAULT_ADVERTICA_BANNER_HTML }
                AdFormat.SMARTLINK -> adverticaSmartlinkUrl.ifBlank { DEFAULT_ADVERTICA_SMARTLINK_URL }
                AdFormat.DIRECT_SMARTLINK -> adverticaDirectSmartlinkUrl.ifBlank { DEFAULT_ADVERTICA_DIRECT_SMARTLINK_URL }
                AdFormat.POPUP -> adverticaPopupScript.ifBlank { DEFAULT_ADVERTICA_POPUP_SCRIPT }
                AdFormat.REDIRECT -> adverticaRedirectScript.ifBlank { DEFAULT_ADVERTICA_REDIRECT_SCRIPT }
            }
            AdProvider.NONE -> ""
        }
        return PlacementRule(
            placement = placement,
            enabled = isPlacementEnabled(placement),
            provider = provider,
            format = format,
            resolvedCodeOrUrl = codeOrUrl
        )
    }

    fun withPlacementConfig(
        placement: AdPlacement,
        enabled: Boolean? = null,
        provider: AdProvider? = null,
        format: AdFormat? = null
    ): AdSettingsConfig = when (placement) {
        AdPlacement.HOME_BANNER -> copy(
            homeBannerEnabled = enabled ?: homeBannerEnabled,
            homePlacementProvider = provider ?: homePlacementProvider,
            homePlacementFormat = format ?: homePlacementFormat
        )
        AdPlacement.BROWSE_BANNER -> copy(
            browseBannerEnabled = enabled ?: browseBannerEnabled,
            browsePlacementProvider = provider ?: browsePlacementProvider,
            browsePlacementFormat = format ?: browsePlacementFormat
        )
        AdPlacement.DETAIL_BANNER -> copy(
            detailBannerEnabled = enabled ?: detailBannerEnabled,
            detailPlacementProvider = provider ?: detailPlacementProvider,
            detailPlacementFormat = format ?: detailPlacementFormat
        )
        AdPlacement.DOWNLOADS_AUDIO_SLOT -> copy(
            downloadsAudioSlotEnabled = enabled ?: downloadsAudioSlotEnabled,
            downloadsAudioPlacementProvider = provider ?: downloadsAudioPlacementProvider,
            downloadsAudioPlacementFormat = format ?: downloadsAudioPlacementFormat
        )
        AdPlacement.PRE_WATCH_INTERSTITIAL -> copy(
            preWatchInterstitialEnabled = enabled ?: preWatchInterstitialEnabled,
            preWatchPlacementProvider = provider ?: preWatchPlacementProvider,
            preWatchPlacementFormat = format ?: preWatchPlacementFormat
        )
    }

    companion object {
        const val DEFAULT_START_IO_APP_ID = "211277591"
        const val DEFAULT_ADSTERRA_SMARTLINK_2_ID = "32678615"
        const val DEFAULT_ADVERTICA_BANNER_HTML =
            """<ins style="width: 320px;height:50px" data-width="320" data-height="50" class="x0b3477aa85" data-domain="//bonepa.com" data-affquery="/ee91fb03aabeeec6fa59/0b3477aa85/?placementName=default"><script src="//bonepa.com/js/responsive.js" async></script></ins>"""
        const val DEFAULT_ADVERTICA_SMARTLINK_URL =
            "https://bonepa.com/026057eb111e9503375e/6a3c32485a/?placementName=GUDDI"
        const val DEFAULT_ADVERTICA_DIRECT_SMARTLINK_URL =
            "https://bonepa.com/026057eb111e9503375e/6a3c32485a/?placementName=GUDDI"
        const val DEFAULT_ADVERTICA_POPUP_SCRIPT =
            """<script type="text/javascript" src="//bonepa.com/642c0c8c884a0bbe76b7/ae95108adc/?placementName=GUDDI"></script>"""
        const val DEFAULT_ADVERTICA_REDIRECT_SCRIPT =
            """<script type="text/javascript" src="//bonepa.com/6a471a6a39d591aaa067/ab16e2b40f/?placementName=GUDDI"></script>"""
    }
}

data class AdDiagnosticEntry(
    val diagId: String = "",
    val provider: String = "",
    val placement: String = "",
    val status: String = "",
    val message: String = "",
    val timestampLabel: String = ""
)

/**
 * Pure centralized ad eligibility check enforcing GUDDI Phase 9/10 rules:
 * - Free user: Ads ENABLED
 * - Verified Active/Trial non-expired subscription: Ads COMPLETELY DISABLED
 * - Expired subscription: Ads AUTOMATICALLY RESTORED
 * - Pending or Rejected payment: NEVER disables ads (Ads ENABLED)
 */
object AdEligibilityResolver {
    fun resolve(
        subscriptions: List<SubscriptionRecord>,
        paymentRequests: List<PaymentRequestStatusRecord>,
        nowMillis: Long = System.currentTimeMillis()
    ): AdEligibilityState {
        val validActive = subscriptions.firstOrNull { sub ->
            val statusActive = sub.status.equals("ACTIVE", ignoreCase = true) ||
                sub.status.equals("TRIAL", ignoreCase = true)
            val notExpired = sub.expiresAtMillis == null || sub.expiresAtMillis > nowMillis
            sub.adFreeActive && statusActive && notExpired
        }

        if (validActive != null) {
            return AdEligibilityState(
                shouldShowAds = false,
                subscriptionStatus = SubscriptionAdStatus.ACTIVE,
                planName = validActive.planName.ifBlank { "GUDDI Ad-Free Pass" },
                expiresAtMillis = validActive.expiresAtMillis
            )
        }

        val expiredSub = subscriptions.firstOrNull { sub ->
            sub.status.equals("EXPIRED", ignoreCase = true) ||
                (sub.expiresAtMillis != null && sub.expiresAtMillis <= nowMillis)
        }
        if (expiredSub != null) {
            return AdEligibilityState(
                shouldShowAds = true,
                subscriptionStatus = SubscriptionAdStatus.EXPIRED,
                planName = expiredSub.planName.ifBlank { "Expired Pass" },
                expiresAtMillis = expiredSub.expiresAtMillis
            )
        }

        if (paymentRequests.any { it.status.equals("PENDING", ignoreCase = true) }) {
            return AdEligibilityState(
                shouldShowAds = true,
                subscriptionStatus = SubscriptionAdStatus.PENDING_PAYMENT,
                planName = "Payment Pending Verification"
            )
        }

        if (paymentRequests.any { it.status.equals("REJECTED", ignoreCase = true) }) {
            return AdEligibilityState(
                shouldShowAds = true,
                subscriptionStatus = SubscriptionAdStatus.REJECTED_PAYMENT,
                planName = "Payment Rejected"
            )
        }

        return AdEligibilityState(
            shouldShowAds = true,
            subscriptionStatus = SubscriptionAdStatus.FREE,
            planName = "Free Ad-Supported"
        )
    }
}

/**
 * Resolves primary + optional single-step fallback provider without ever allowing
 * simultaneous loading or showing ads to active subscribers.
 */
object AdProviderSelector {

    fun supportsFormat(provider: AdProvider, format: AdFormat): Boolean = when (provider) {
        AdProvider.ADVERTICA -> true
        AdProvider.START_IO -> format == AdFormat.BANNER_320X50 || format == AdFormat.POPUP
        AdProvider.ADSTERRA -> format == AdFormat.SMARTLINK || format == AdFormat.DIRECT_SMARTLINK || format == AdFormat.REDIRECT
        AdProvider.NONE -> false
    }

    fun resolveProviderSequence(
        config: AdSettingsConfig,
        eligibility: AdEligibilityState
    ): List<AdProvider> {
        if (!eligibility.shouldShowAds || config.forceSuppressAllAds || config.activeProvider == AdProvider.NONE) {
            return emptyList()
        }

        val sequence = mutableListOf<AdProvider>()
        if (config.isNetworkEnabled(config.activeProvider)) {
            sequence.add(config.activeProvider)
        }

        if (config.fallbackEnabled) {
            val secondary = when (config.activeProvider) {
                AdProvider.START_IO -> AdProvider.ADVERTICA
                AdProvider.ADVERTICA -> AdProvider.START_IO
                AdProvider.ADSTERRA -> AdProvider.ADVERTICA
                AdProvider.NONE -> AdProvider.NONE
            }
            if (config.isNetworkEnabled(secondary) && secondary !in sequence) {
                sequence.add(secondary)
            }
        }
        return sequence
    }

    fun resolvePlacementSequence(
        placement: AdPlacement,
        config: AdSettingsConfig,
        eligibility: AdEligibilityState
    ): List<AdProvider> {
        if (!eligibility.shouldShowAds || config.forceSuppressAllAds || !config.isPlacementEnabled(placement)) {
            return emptyList()
        }
        if (config.activeProvider == AdProvider.NONE) {
            return emptyList()
        }

        val primary = config.placementProvider(placement)
        if (primary == AdProvider.NONE) {
            return emptyList()
        }
        val format = config.placementFormat(placement)

        val candidates = mutableListOf<AdProvider>()
        if (config.isNetworkEnabled(primary) && supportsFormat(primary, format)) {
            candidates.add(primary)
        }

        if (config.fallbackEnabled) {
            val fallbackOrder = listOf(AdProvider.ADVERTICA, AdProvider.START_IO, AdProvider.ADSTERRA)
            val fallback = fallbackOrder.firstOrNull { candidate ->
                candidate != primary &&
                    config.isNetworkEnabled(candidate) &&
                    supportsFormat(candidate, format)
            }
            if (fallback != null && fallback !in candidates) {
                candidates.add(fallback)
            }
        }
        return candidates
    }
}

/**
 * Enforces strict Popup & Redirect session frequency capping & cooldown intervals.
 * Prevents intrusive loops, repeated popups in the same session, and always suppresses for subscribers.
 */
object AdFrequencyCapManager {
    private var popupShownCount = 0
    private var lastPopupShownMs = 0L
    private var redirectShownCount = 0
    private var lastRedirectShownMs = 0L

    @Synchronized
    fun canTrigger(
        format: AdFormat,
        config: AdSettingsConfig,
        eligibility: AdEligibilityState,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!eligibility.shouldShowAds || config.forceSuppressAllAds) {
            return false
        }
        if (!config.isPlacementEnabled(AdPlacement.PRE_WATCH_INTERSTITIAL)) {
            return false
        }
        return when (format) {
            AdFormat.POPUP -> {
                if (config.popupMaxPerSession <= 0) return false
                if (popupShownCount >= config.popupMaxPerSession) return false
                val cooldownMs = config.popupCooldownSeconds.coerceAtLeast(15) * 1000L
                lastPopupShownMs == 0L || (nowMillis - lastPopupShownMs) >= cooldownMs
            }
            AdFormat.REDIRECT -> {
                if (config.redirectMaxPerSession <= 0) return false
                if (redirectShownCount >= config.redirectMaxPerSession) return false
                val cooldownMs = config.redirectCooldownSeconds.coerceAtLeast(30) * 1000L
                lastRedirectShownMs == 0L || (nowMillis - lastRedirectShownMs) >= cooldownMs
            }
            AdFormat.SMARTLINK, AdFormat.DIRECT_SMARTLINK -> {
                val cooldownMs = config.popupCooldownSeconds.coerceAtLeast(15) * 1000L
                (popupShownCount + redirectShownCount) < (config.popupMaxPerSession + config.redirectMaxPerSession).coerceAtLeast(1) &&
                    (lastPopupShownMs == 0L || (nowMillis - lastPopupShownMs) >= cooldownMs)
            }
            AdFormat.BANNER_320X50 -> false
        }
    }

    @Synchronized
    fun recordShown(format: AdFormat, nowMillis: Long = System.currentTimeMillis()) {
        when (format) {
            AdFormat.POPUP, AdFormat.SMARTLINK, AdFormat.DIRECT_SMARTLINK -> {
                popupShownCount++
                lastPopupShownMs = nowMillis
            }
            AdFormat.REDIRECT -> {
                redirectShownCount++
                lastRedirectShownMs = nowMillis
            }
            AdFormat.BANNER_320X50 -> Unit
        }
    }

    @Synchronized
    fun currentPopupCount(): Int = popupShownCount

    @Synchronized
    fun currentRedirectCount(): Int = redirectShownCount

    @Synchronized
    fun resetSession() {
        popupShownCount = 0
        lastPopupShownMs = 0L
        redirectShownCount = 0
        lastRedirectShownMs = 0L
    }
}
