package com.example.admin

import android.content.Context
import com.example.data.FirestoreProvider
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class Step02AdminRepository(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

    private fun actorEmail(): String = OwnerAccounts.resolveActorEmail(auth.currentUser)

    private suspend fun writeAuditLog(action: String, details: String) {
        val logId = firestore.collection("audit_logs").document().id
        runCatching {
            firestore.collection("audit_logs").document(logId).set(
                mapOf(
                    "logId" to logId,
                    "adminEmail" to actorEmail(),
                    "action" to action.take(80),
                    "details" to details.take(600),
                    "timestamp" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    // --- Platform, Community & Homepage Settings ---

    suspend fun getPlatformSettings(): PlatformSettingsConfig {
        return try {
            val doc = firestore.collection("platform_settings").document("global_config").get().await()
            if (!doc.exists()) return PlatformSettingsConfig()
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

            PlatformSettingsConfig(
                platformName = doc.getString("platformName") ?: "GUDDI Official",
                websiteName = doc.getString("websiteName") ?: "GUDDI Official",
                logoUrl = doc.getString("logoUrl") ?: "",
                websiteDescription = doc.getString("websiteDescription") ?: "",
                appVersion = doc.getString("appVersion") ?: "1.0.0",
                appDownloadUrl = doc.getString("appDownloadUrl") ?: "",
                contactInfo = doc.getString("contactInfo") ?: "",
                maintenanceMode = doc.getBoolean("maintenanceMode") ?: false,
                videoPlaybackAdCount = ((doc.get("videoPlaybackAdCount") as? Number)?.toInt() ?: 2).coerceIn(2, 2),
                downloadAdCount = ((doc.get("downloadAdCount") as? Number)?.toInt() ?: 1).coerceIn(0, 5),
                community = community,
                homepageSections = sections
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "platform_settings/global_config")
            PlatformSettingsConfig()
        }
    }

    suspend fun savePlatformSettings(config: PlatformSettingsConfig, auditTag: String = "UPDATE_PLATFORM_SETTINGS"): Result<Unit> {
        return try {
            val payload = mapOf(
                "platformName" to config.platformName.trim().ifBlank { "GUDDI Official" }.take(100),
                "websiteName" to config.websiteName.trim().ifBlank { "GUDDI Official" }.take(100),
                "logoUrl" to config.logoUrl.trim().take(1000),
                "websiteDescription" to config.websiteDescription.trim().take(500),
                "appVersion" to config.appVersion.trim().take(40),
                "appDownloadUrl" to config.appDownloadUrl.trim().take(1000),
                "contactInfo" to config.contactInfo.trim().take(200),
                "maintenanceMode" to config.maintenanceMode,
                "videoPlaybackAdCount" to 2, // Mandatory 2 pre-playback ads globally
                "downloadAdCount" to config.downloadAdCount.coerceIn(0, 5),
                "community" to mapOf(
                    "facebookGroupName" to config.community.facebookGroupName.trim().take(120),
                    "facebookGroupUrl" to config.community.facebookGroupUrl.trim().take(1000),
                    "facebookEnabled" to config.community.facebookEnabled,
                    "telegramCommunityName" to config.community.telegramCommunityName.trim().take(120),
                    "telegramCommunityUrl" to config.community.telegramCommunityUrl.trim().take(1000),
                    "telegramEnabled" to config.community.telegramEnabled
                ),
                "homepageSections" to config.homepageSections.mapIndexed { idx, s ->
                    mapOf(
                        "key" to s.key,
                        "title" to s.title.trim().take(120),
                        "enabled" to s.enabled,
                        "order" to idx + 1
                    )
                },
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to actorEmail()
            )
            firestore.collection("platform_settings").document("global_config").set(payload).await()
            writeAuditLog(auditTag, "Updated platform settings (downloadAds=${config.downloadAdCount}, maintenance=${config.maintenanceMode})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "platform_settings/global_config")
            Result.failure(e)
        }
    }

    // --- Ad Networks CRUD ---

    suspend fun getAdNetworks(): List<AdNetworkConfig> {
        return try {
            val snap = firestore.collection("ad_networks").get().await()
            snap.documents.map { doc ->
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "ad_networks")
            emptyList()
        }
    }

    suspend fun saveAdNetwork(network: AdNetworkConfig): Result<Unit> {
        return try {
            val id = network.networkId.ifBlank { firestore.collection("ad_networks").document().id }
            val payload = mapOf(
                "networkId" to id,
                "name" to network.name.trim().ifBlank { "Unnamed Network" }.take(100),
                "enabled" to network.enabled,
                "adCode" to network.adCode.trim().take(8000),
                "smartlinkUrl" to network.smartlinkUrl.trim().take(1500),
                "format" to network.format.trim().take(40),
                "placementKey" to network.placementKey.trim().take(80),
                "platform" to network.platform.trim().take(20),
                "priority" to network.priority.coerceIn(1, 100),
                "rotationWeight" to network.rotationWeight.coerceIn(1, 100),
                "frequencyPerSession" to network.frequencyPerSession.coerceIn(0, 100),
                "scheduleStart" to network.scheduleStart.trim().take(20),
                "scheduleEnd" to network.scheduleEnd.trim().take(20),
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to actorEmail()
            )
            firestore.collection("ad_networks").document(id).set(payload).await()
            writeAuditLog("SAVE_AD_NETWORK", "Saved ad network '${network.name}' (enabled=${network.enabled})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "ad_networks")
            Result.failure(e)
        }
    }

    suspend fun deleteAdNetwork(networkId: String): Result<Unit> {
        return try {
            firestore.collection("ad_networks").document(networkId).delete().await()
            writeAuditLog("DELETE_AD_NETWORK", "Deleted ad network '$networkId'")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "ad_networks/$networkId")
            Result.failure(e)
        }
    }

    // --- 22 Predefined Ad Placements ---

    suspend fun getAdPlacements(): List<AdPlacementConfig> {
        return try {
            val snap = firestore.collection("ad_placements").get().await()
            val savedById = snap.documents.associateBy { it.id }
            AdPlacementConfig.PREDEFINED.map { (id, label) ->
                val doc = savedById[id]
                if (doc == null) {
                    AdPlacementConfig(placementId = id, label = label)
                } else {
                    AdPlacementConfig(
                        placementId = id,
                        label = doc.getString("label")?.ifBlank { label } ?: label,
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "ad_placements")
            AdPlacementConfig.PREDEFINED.map { (id, label) -> AdPlacementConfig(placementId = id, label = label) }
        }
    }

    suspend fun saveAdPlacement(placement: AdPlacementConfig): Result<Unit> {
        return try {
            val payload = mapOf(
                "placementId" to placement.placementId,
                "label" to placement.label.trim().take(120),
                "enabled" to placement.enabled,
                "codeOrUrl" to placement.codeOrUrl.trim().take(8000),
                "format" to placement.format.trim().take(40),
                "platform" to placement.platform.trim().take(20),
                "priority" to placement.priority.coerceIn(1, 100),
                "frequency" to placement.frequency.coerceIn(0, 100),
                "responsive" to placement.responsive,
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to actorEmail()
            )
            firestore.collection("ad_placements").document(placement.placementId).set(payload).await()
            writeAuditLog("SAVE_AD_PLACEMENT", "Updated ad placement '${placement.placementId}' (enabled=${placement.enabled})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "ad_placements/${placement.placementId}")
            Result.failure(e)
        }
    }

    // --- Real Privacy-Conscious Analytics ---

    suspend fun getAnalyticsEvents(limitCount: Long = 100): List<AnalyticsEventRecord> {
        return try {
            val snap = firestore.collection("analytics_events")
                .orderBy("timestampMs", Query.Direction.DESCENDING)
                .limit(limitCount)
                .get()
                .await()
            snap.documents.map { doc ->
                AnalyticsEventRecord(
                    eventId = doc.id,
                    eventType = doc.getString("eventType") ?: "",
                    platform = doc.getString("platform") ?: "ANDROID",
                    contentId = doc.getString("contentId") ?: "",
                    contentTitle = doc.getString("contentTitle") ?: "",
                    categoryName = doc.getString("categoryName") ?: "",
                    query = doc.getString("query") ?: "",
                    dateKey = doc.getString("dateKey") ?: "",
                    visitorToken = doc.getString("visitorToken") ?: "",
                    timestampMs = (doc.get("timestampMs") as? Number)?.toLong() ?: 0L
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "analytics_events")
            emptyList()
        }
    }

    // --- Income Records & Payments (Owner/Admin Only) ---

    suspend fun getIncomeRecords(): List<IncomeRecord> {
        return try {
            val snap = firestore.collection("income_records")
                .orderBy("reportDate", Query.Direction.DESCENDING)
                .limit(100)
                .get()
                .await()
            snap.documents.map { doc ->
                IncomeRecord(
                    recordId = doc.id,
                    networkName = doc.getString("networkName") ?: "",
                    reportDate = doc.getString("reportDate") ?: "",
                    currency = doc.getString("currency") ?: "USD",
                    estimatedAmount = (doc.get("estimatedAmount") as? Number)?.toDouble() ?: 0.0,
                    confirmedAmount = (doc.get("confirmedAmount") as? Number)?.toDouble() ?: 0.0,
                    notes = doc.getString("notes") ?: ""
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "income_records")
            emptyList()
        }
    }

    suspend fun saveIncomeRecord(record: IncomeRecord): Result<Unit> {
        return try {
            val id = record.recordId.ifBlank { firestore.collection("income_records").document().id }
            val payload = mapOf(
                "recordId" to id,
                "networkName" to record.networkName.trim().ifBlank { "Manual" }.take(100),
                "reportDate" to record.reportDate.trim().take(10),
                "currency" to record.currency.trim().ifBlank { "USD" }.take(10),
                "estimatedAmount" to record.estimatedAmount.coerceAtLeast(0.0),
                "confirmedAmount" to record.confirmedAmount.coerceAtLeast(0.0),
                "notes" to record.notes.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to actorEmail()
            )
            firestore.collection("income_records").document(id).set(payload).await()
            writeAuditLog("SAVE_INCOME_RECORD", "Saved income for ${record.networkName} (${record.reportDate})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "income_records")
            Result.failure(e)
        }
    }

    suspend fun deleteIncomeRecord(recordId: String): Result<Unit> {
        return try {
            firestore.collection("income_records").document(recordId).delete().await()
            writeAuditLog("DELETE_INCOME_RECORD", "Deleted income record '$recordId'")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "income_records/$recordId")
            Result.failure(e)
        }
    }

    suspend fun getIncomePayments(): List<IncomePaymentRecord> {
        return try {
            val snap = firestore.collection("income_payments")
                .orderBy("paymentDate", Query.Direction.DESCENDING)
                .limit(500)
                .get()
                .await()
            snap.documents.map { doc ->
                IncomePaymentRecord(
                    paymentId = doc.id,
                    networkName = doc.getString("networkName") ?: "",
                    paymentDate = doc.getString("paymentDate") ?: "",
                    amount = (doc.get("amount") as? Number)?.toDouble() ?: 0.0,
                    currency = doc.getString("currency") ?: "USD",
                    status = doc.getString("status") ?: "PENDING",
                    notes = doc.getString("notes") ?: ""
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "income_payments")
            emptyList()
        }
    }

    suspend fun saveIncomePayment(payment: IncomePaymentRecord): Result<Unit> {
        return try {
            val id = payment.paymentId.ifBlank { firestore.collection("income_payments").document().id }
            val normalizedStatus = if (payment.status.equals("RECEIVED", ignoreCase = true)) "RECEIVED" else "PENDING"
            val payload = mapOf(
                "paymentId" to id,
                "networkName" to payment.networkName.trim().ifBlank { "Manual" }.take(100),
                "paymentDate" to payment.paymentDate.trim().take(10),
                "amount" to payment.amount.coerceAtLeast(0.0),
                "currency" to payment.currency.trim().ifBlank { "USD" }.take(10),
                "status" to normalizedStatus,
                "notes" to payment.notes.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to actorEmail()
            )
            firestore.collection("income_payments").document(id).set(payload).await()
            writeAuditLog("SAVE_INCOME_PAYMENT", "Saved $normalizedStatus payment (${payment.amount} ${payment.currency}) for ${payment.networkName}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "income_payments")
            Result.failure(e)
        }
    }

    suspend fun deleteIncomePayment(paymentId: String): Result<Unit> {
        return try {
            firestore.collection("income_payments").document(paymentId).delete().await()
            writeAuditLog("DELETE_INCOME_PAYMENT", "Deleted payment record '$paymentId'")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "income_payments/$paymentId")
            Result.failure(e)
        }
    }

    suspend fun getCatalogCounts(): CatalogCounts {
        return try {
            val seasons = runCatching { firestore.collection("seasons").get().await().size() }.getOrDefault(0)
            val episodes = runCatching { firestore.collection("episodes").get().await().size() }.getOrDefault(0)
            val audioStories = runCatching { firestore.collection("bhoot_audio_stories").get().await().size() }.getOrDefault(0)
            val genres = runCatching { firestore.collection("genres").get().await().size() }.getOrDefault(0)
            CatalogCounts(
                seasonsCount = seasons,
                episodesCount = episodes,
                audioCount = audioStories,
                categoriesCount = genres
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            CatalogCounts()
        }
    }

    data class CatalogCounts(
        val seasonsCount: Int = 0,
        val episodesCount: Int = 0,
        val audioCount: Int = 0,
        val categoriesCount: Int = 0
    )

    companion object {
        fun computeAnalyticsSummary(
            events: List<AnalyticsEventRecord>,
            range: Step02DateRange,
            nowMs: Long = System.currentTimeMillis()
        ): AnalyticsSummaryReport {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("Asia/Dhaka")
            }
            val todayKey = fmt.format(Date(nowMs))
            val yesterdayKey = fmt.format(Date(nowMs - 86_400_000L))
            val weekStart = fmt.format(Date(nowMs - 6 * 86_400_000L))
            val monthStart = fmt.format(Date(nowMs - 29 * 86_400_000L))
            val activeCutoff = nowMs - 15 * 60_000L

            val allVisitors = events.mapNotNull { it.visitorToken.takeIf(String::isNotBlank) }.toSet()
            val activeNow = events.filter { it.timestampMs >= activeCutoff }
                .mapNotNull { it.visitorToken.takeIf(String::isNotBlank) }.toSet()
            val todayVisitors = events.filter { it.dateKey == todayKey }
                .mapNotNull { it.visitorToken.takeIf(String::isNotBlank) }.toSet()
            val yesterdayVisitors = events.filter { it.dateKey == yesterdayKey }
                .mapNotNull { it.visitorToken.takeIf(String::isNotBlank) }.toSet()
            val weeklyVisitors = events.filter { it.dateKey >= weekStart && it.dateKey <= todayKey }
                .mapNotNull { it.visitorToken.takeIf(String::isNotBlank) }.toSet()
            val monthlyVisitors = events.filter { it.dateKey >= monthStart && it.dateKey <= todayKey }
                .mapNotNull { it.visitorToken.takeIf(String::isNotBlank) }.toSet()

            val filtered = events.filter { range.matchesDateKey(it.dateKey, nowMs) }
            val filteredVisitors = filtered.mapNotNull { it.visitorToken.takeIf(String::isNotBlank) }.toSet()
            val webVisitors = filtered.filter { it.platform.equals("WEB", true) }
                .mapNotNull { it.visitorToken.takeIf(String::isNotBlank) }.toSet()
            val androidVisitors = filtered.filter { it.platform.equals("ANDROID", true) }
                .mapNotNull { it.visitorToken.takeIf(String::isNotBlank) }.toSet()

            val earliestByVisitor = events.groupBy { it.visitorToken }
                .filterKeys { it.isNotBlank() }
                .mapValues { (_, list) -> list.minOfOrNull { it.dateKey } ?: "" }
            val returningCount = filteredVisitors.count { tok ->
                val firstDate = earliestByVisitor[tok].orEmpty()
                firstDate.isNotBlank() && firstDate < todayKey
            }
            val newCount = (filteredVisitors.size - returningCount).coerceAtLeast(0)

            val dailyMap = filtered.groupBy { it.dateKey.ifBlank { todayKey } }
                .mapValues { it.value.size }
                .toSortedMap()

            val topContent = filtered.filter {
                it.eventType in listOf("MOVIE_VIEW", "SERIES_VIEW", "EPISODE_VIEW", "AUDIO_PLAY") && it.contentTitle.isNotBlank()
            }.groupingBy { it.contentTitle }.eachCount().entries.sortedByDescending { it.value }.take(8).map { it.key to it.value }

            val topDownloads = filtered.filter {
                it.eventType == "DOWNLOAD_CLICK" && it.contentTitle.isNotBlank()
            }.groupingBy { it.contentTitle }.eachCount().entries.sortedByDescending { it.value }.take(8).map { it.key to it.value }

            val topCategories = filtered.filter {
                it.eventType == "CATEGORY_CLICK" && it.categoryName.isNotBlank()
            }.groupingBy { it.categoryName }.eachCount().entries.sortedByDescending { it.value }.take(8).map { it.key to it.value }

            return AnalyticsSummaryReport(
                totalVisitorsEstimated = allVisitors.size,
                activeVisitorsNowEstimated = activeNow.size,
                todayVisitorsEstimated = todayVisitors.size,
                yesterdayVisitorsEstimated = yesterdayVisitors.size,
                weeklyVisitorsEstimated = weeklyVisitors.size,
                monthlyVisitorsEstimated = monthlyVisitors.size,
                webVisitorsEstimated = webVisitors.size,
                androidVisitorsEstimated = androidVisitors.size,
                newVisitorsEstimated = newCount,
                returningVisitorsEstimated = returningCount,
                movieViews = filtered.count { it.eventType == "MOVIE_VIEW" },
                seriesViews = filtered.count { it.eventType == "SERIES_VIEW" },
                episodeViews = filtered.count { it.eventType == "EPISODE_VIEW" },
                audioPlays = filtered.count { it.eventType == "AUDIO_PLAY" },
                categoryClicks = filtered.count { it.eventType == "CATEGORY_CLICK" },
                searchEvents = filtered.count { it.eventType == "SEARCH" },
                downloadClicks = filtered.count { it.eventType == "DOWNLOAD_CLICK" },
                downloadsCompleted = filtered.count { it.eventType == "DOWNLOAD_COMPLETED" },
                adImpressions = filtered.count { it.eventType == "AD_IMPRESSION" },
                adClicks = filtered.count { it.eventType == "AD_CLICK" },
                adCompletions = filtered.count { it.eventType == "AD_COMPLETION" },
                dailySeries = dailyMap.entries.toList().takeLast(14).map { it.key.takeLast(5) to it.value },
                topContent = topContent,
                topDownloads = topDownloads,
                topCategories = topCategories
            )
        }

        fun computeIncomeSummary(
            records: List<IncomeRecord>,
            payments: List<IncomePaymentRecord>,
            range: Step02DateRange,
            nowMs: Long = System.currentTimeMillis()
        ): IncomeSummaryReport {
            val today = Step02DateRange.TODAY
            val yesterday = Step02DateRange.YESTERDAY
            val weekly = Step02DateRange.LAST_7_DAYS
            val monthly = Step02DateRange.LAST_30_DAYS
            val yearly = Step02DateRange.YEARLY

            val filtered = records.filter { range.matchesDateKey(it.reportDate, nowMs) }
            val filteredPayments = payments.filter { range.matchesDateKey(it.paymentDate, nowMs) }

            val breakdown = filtered.groupBy { it.networkName.ifBlank { "Other" } }
                .mapValues { (_, list) -> list.sumOf { it.confirmedAmount } }
                .entries.sortedByDescending { it.value }.map { it.key to it.value }

            val trend = filtered.groupBy { it.reportDate.take(10) }
                .mapValues { (_, list) -> list.sumOf { it.confirmedAmount } }
                .toSortedMap().entries.toList().takeLast(14).map { it.key.takeLast(5) to it.value }

            return IncomeSummaryReport(
                todayIncome = records.filter { today.matchesDateKey(it.reportDate, nowMs) }.sumOf { it.confirmedAmount },
                yesterdayIncome = records.filter { yesterday.matchesDateKey(it.reportDate, nowMs) }.sumOf { it.confirmedAmount },
                weeklyIncome = records.filter { weekly.matchesDateKey(it.reportDate, nowMs) }.sumOf { it.confirmedAmount },
                monthlyIncome = records.filter { monthly.matchesDateKey(it.reportDate, nowMs) }.sumOf { it.confirmedAmount },
                yearlyIncome = records.filter { yearly.matchesDateKey(it.reportDate, nowMs) }.sumOf { it.confirmedAmount },
                totalConfirmedIncome = filtered.sumOf { it.confirmedAmount },
                totalEstimatedRevenue = filtered.sumOf { it.estimatedAmount },
                pendingPayments = filteredPayments.filter { it.status.equals("PENDING", true) }.sumOf { it.amount },
                receivedPayments = filteredPayments.filter { it.status.equals("RECEIVED", true) }.sumOf { it.amount },
                networkBreakdown = breakdown,
                dailyTrend = trend
            )
        }
    }
}
