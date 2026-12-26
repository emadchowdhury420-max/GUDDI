package com.example.data

import android.content.Context
import com.example.admin.AdNetworkConfig
import com.example.admin.AdPlacementConfig
import com.example.admin.AdminPlatformTarget
import com.example.admin.CommunitySettingsConfig
import com.example.admin.HomepageSectionConfig
import com.example.admin.ManagedAdFormat
import com.example.admin.PlatformSettingsConfig
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * Real-time sync between Firestore admin settings (platform_settings/global_config,
 * ad_networks, ad_placements) and the Android viewer app, plus anonymous
 * privacy-conscious analytics event logging (no login or PII required).
 */
class PlatformSyncManager(
    context: Context,
    private val firestore: FirebaseFirestore = FirestoreProvider.getDatabase(context)
) {
    private val prefs = context.getSharedPreferences("guddi_anonymous_analytics", Context.MODE_PRIVATE)
    private val visitorToken: String = prefs.getString("visitor_token", null)
        ?.takeIf { it.isNotBlank() }
        ?: ("anon_" + UUID.randomUUID().toString().replace("-", "").take(20)).also {
            prefs.edit().putString("visitor_token", it).apply()
        }

    private val _platformSettings = MutableStateFlow(PlatformSettingsConfig())
    val platformSettings: StateFlow<PlatformSettingsConfig> = _platformSettings.asStateFlow()

    private val _adNetworks = MutableStateFlow<List<AdNetworkConfig>>(emptyList())
    val adNetworks: StateFlow<List<AdNetworkConfig>> = _adNetworks.asStateFlow()

    private val _adPlacements = MutableStateFlow<List<AdPlacementConfig>>(emptyList())
    val adPlacements: StateFlow<List<AdPlacementConfig>> = _adPlacements.asStateFlow()

    private val registrations = mutableListOf<ListenerRegistration>()
    private var started = false

    fun start() {
        if (started) return
        started = true

        registrations += firestore.collection("platform_settings")
            .document("global_config")
            .addSnapshotListener { doc, _ ->
                if (doc == null || !doc.exists()) return@addSnapshotListener
                val commMap = doc.get("community") as? Map<*, *>
                val community = CommunitySettingsConfig(
                    facebookGroupName = (commMap?.get("facebookGroupName") as? String)?.ifBlank {
                        "GUDDI Movie Reviews & Requests"
                    } ?: "GUDDI Movie Reviews & Requests",
                    facebookGroupUrl = (commMap?.get("facebookGroupUrl") as? String) ?: "",
                    facebookEnabled = (commMap?.get("facebookEnabled") as? Boolean) ?: true,
                    telegramCommunityName = (commMap?.get("telegramCommunityName") as? String)?.ifBlank {
                        "GUDDI Official Community"
                    } ?: "GUDDI Official Community",
                    telegramCommunityUrl = (commMap?.get("telegramCommunityUrl") as? String) ?: "",
                    telegramEnabled = (commMap?.get("telegramEnabled") as? Boolean) ?: true
                )
                val sectionsRaw = doc.get("homepageSections") as? List<*>
                val sections = sectionsRaw?.mapNotNull { entry ->
                    val map = entry as? Map<*, *> ?: return@mapNotNull null
                    val key = map["key"] as? String ?: return@mapNotNull null
                    HomepageSectionConfig(
                        key = key,
                        title = (map["title"] as? String) ?: key,
                        enabled = (map["enabled"] as? Boolean) ?: true,
                        order = (map["order"] as? Number)?.toInt() ?: 1
                    )
                }?.sortedBy { it.order }?.ifEmpty { HomepageSectionConfig.DEFAULTS }
                    ?: HomepageSectionConfig.DEFAULTS

                _platformSettings.value = PlatformSettingsConfig(
                    platformName = doc.getString("platformName") ?: "GUDDI Official",
                    websiteName = doc.getString("websiteName") ?: "GUDDI Official",
                    logoUrl = doc.getString("logoUrl") ?: "",
                    websiteDescription = doc.getString("websiteDescription") ?: "",
                    appVersion = doc.getString("appVersion") ?: "1.0.0",
                    appDownloadUrl = doc.getString("appDownloadUrl") ?: "",
                    contactInfo = doc.getString("contactInfo") ?: "",
                    maintenanceMode = doc.getBoolean("maintenanceMode") ?: false,
                    videoPlaybackAdCount = 2,
                    downloadAdCount = ((doc.get("downloadAdCount") as? Number)?.toInt() ?: 1).coerceIn(0, 5),
                    community = community,
                    homepageSections = sections
                )
            }

        registrations += firestore.collection("ad_networks")
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                _adNetworks.value = snap.documents.map { doc ->
                    AdNetworkConfig(
                        networkId = doc.id,
                        name = doc.getString("name") ?: "",
                        enabled = doc.getBoolean("enabled") ?: false,
                        adCode = doc.getString("adCode") ?: "",
                        smartlinkUrl = doc.getString("smartlinkUrl") ?: "",
                        format = doc.getString("format") ?: ManagedAdFormat.BANNER.name,
                        placementKey = doc.getString("placementKey") ?: "homepage_banner_ad",
                        platform = doc.getString("platform") ?: AdminPlatformTarget.ALL.name,
                        priority = (doc.get("priority") as? Number)?.toInt() ?: 1,
                        rotationWeight = (doc.get("rotationWeight") as? Number)?.toInt() ?: 1,
                        frequencyPerSession = (doc.get("frequencyPerSession") as? Number)?.toInt() ?: 0,
                        scheduleStart = doc.getString("scheduleStart") ?: "",
                        scheduleEnd = doc.getString("scheduleEnd") ?: ""
                    )
                }.sortedBy { it.priority }
            }

        registrations += firestore.collection("ad_placements")
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                _adPlacements.value = snap.documents.map { doc ->
                    AdPlacementConfig(
                        placementId = doc.id,
                        label = doc.getString("label") ?: doc.id,
                        enabled = doc.getBoolean("enabled") ?: false,
                        codeOrUrl = doc.getString("codeOrUrl") ?: "",
                        format = doc.getString("format") ?: ManagedAdFormat.BANNER.name,
                        platform = doc.getString("platform") ?: AdminPlatformTarget.ALL.name,
                        priority = (doc.get("priority") as? Number)?.toInt() ?: 1,
                        frequency = (doc.get("frequency") as? Number)?.toInt() ?: 0,
                        responsive = doc.getBoolean("responsive") ?: true
                    )
                }
            }

        // Anonymous visitor session ping
        trackEvent(eventType = "VISITOR_PING")
    }

    fun stop() {
        registrations.forEach { it.remove() }
        registrations.clear()
        started = false
    }

    private val sessionImpressionsByNetwork = mutableMapOf<String, Int>()
    private var rotationCursor = 0

    fun recordAdNetworkShown(networkId: String) {
        if (networkId.isBlank()) return
        sessionImpressionsByNetwork[networkId] = (sessionImpressionsByNetwork[networkId] ?: 0) + 1
        rotationCursor++
    }

    fun activeAdCandidatesForAndroid(): List<AdNetworkConfig> {
        val today = currentDateKey()
        val eligible = _adNetworks.value.filter { net ->
            val platformMatch = net.platform.equals("ALL", true) || net.platform.equals("ANDROID", true)
            val afterStart = net.scheduleStart.isBlank() || today >= net.scheduleStart
            val beforeEnd = net.scheduleEnd.isBlank() || today <= net.scheduleEnd
            val urlTrim = net.smartlinkUrl.trim()
            val hasValidUrl = urlTrim.startsWith("https://", true) || urlTrim.startsWith("http://", true)
            val hasPayload = net.adCode.isNotBlank() || hasValidUrl
            val withinFreq = net.frequencyPerSession <= 0 ||
                (sessionImpressionsByNetwork[net.networkId] ?: 0) < net.frequencyPerSession
            net.enabled && platformMatch && afterStart && beforeEnd && hasPayload && withinFreq
        }
        val sorted = eligible.sortedWith(compareBy<AdNetworkConfig> { it.priority }.thenByDescending { it.rotationWeight })
        if (sorted.size <= 1) return sorted
        val shift = rotationCursor % sorted.size
        return sorted.drop(shift) + sorted.take(shift)
    }

    fun activePlacement(placementId: String): AdPlacementConfig? {
        return _adPlacements.value.firstOrNull { p ->
            p.placementId == placementId &&
                p.enabled &&
                (p.platform.equals("ALL", true) || p.platform.equals("ANDROID", true)) &&
                p.codeOrUrl.isNotBlank()
        }
    }

    fun trackEvent(
        eventType: String,
        contentId: String = "",
        contentTitle: String = "",
        categoryName: String = "",
        query: String = ""
    ) {
        val allowed = eventType.trim().uppercase(Locale.US)
        if (allowed !in ALLOWED_EVENT_TYPES) return
        val now = System.currentTimeMillis()
        val id = firestore.collection("analytics_events").document().id
        val payload = mapOf(
            "eventId" to id,
            "eventType" to allowed,
            "platform" to "ANDROID",
            "contentId" to contentId.take(120),
            "contentTitle" to contentTitle.take(200),
            "categoryName" to categoryName.take(100),
            "query" to query.take(120),
            "dateKey" to currentDateKey(now),
            "visitorToken" to visitorToken,
            "timestampMs" to now
        )
        runCatching {
            firestore.collection("analytics_events").document(id).set(payload)
        }
    }

    private fun currentDateKey(nowMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Dhaka")
        }
        return fmt.format(Date(nowMs))
    }

    companion object {
        private val ALLOWED_EVENT_TYPES = setOf(
            "VISITOR_PING",
            "MOVIE_VIEW",
            "SERIES_VIEW",
            "EPISODE_VIEW",
            "AUDIO_PLAY",
            "CATEGORY_CLICK",
            "SEARCH",
            "DOWNLOAD_CLICK",
            "DOWNLOAD_COMPLETED",
            "AD_IMPRESSION",
            "AD_CLICK",
            "AD_COMPLETION"
        )
    }
}
