package com.example.data

import android.content.Context
import android.util.Log
import com.example.ads.AdEligibilityResolver
import com.example.ads.AdEligibilityState
import com.example.ads.AdProvider
import com.example.ads.AdSettingsConfig
import com.example.ads.PaymentRequestStatusRecord
import com.example.ads.SubscriptionRecord
import com.example.model.ContinueWatchingEntry
import com.example.model.EpisodeItem
import com.example.model.GenreItem
import com.example.model.LanguageItem
import com.example.model.MediaItem
import com.example.model.SeasonItem
import com.example.profile.AccountDeletionRequestRecord
import com.example.profile.GuddiAppearancePreference
import com.example.profile.GuddiCompanyInfo
import com.example.profile.PaymentHistoryItem
import com.example.profile.SubscriptionDetailsItem
import com.example.profile.SupportSettingsConfig
import com.example.profile.UserProfilePreferences
import com.example.profile.WatchHistoryEntryItem
import com.example.profile.WatchlistEntryItem
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class GuddiFirestoreRepository(
    val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    val firestore: FirebaseFirestore get() = db
    constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing personal Firestore data.")
    }

    /**
     * Real-time published catalog from Firestore, filtered by isPublished == true to match firestore.rules.
     */
    fun observePublishedContent(): Flow<List<MediaItem>> =
        db.collection("content")
            .whereEqualTo("isPublished", true)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { docToMediaItem(it) }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.LIST, "content")
                emit(emptyList())
            }

    fun observeGenres(): Flow<List<GenreItem>> =
        db.collection("genres")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    val name = doc.getString("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    GenreItem(
                        id = doc.id,
                        name = name.uppercase(),
                        emoji = doc.getString("emoji")?.ifBlank { "🎬" } ?: "🎬",
                        count = (doc.get("count") as? Number)?.toInt() ?: 12,
                        coverUrl = doc.getString("coverUrl") ?: ""
                    )
                }
            }
            .catch { error ->
                if (error is CancellationException && error.cause !is FirebaseFirestoreException) throw error
                handleFirestoreError(error, OperationType.LIST, "genres")
                emit(emptyList())
            }

    fun observeLanguages(): Flow<List<LanguageItem>> =
        db.collection("languages")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    val name = doc.getString("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    LanguageItem(
                        id = doc.id,
                        name = name.uppercase(),
                        emoji = doc.getString("emoji")?.ifBlank { "🌐" } ?: "🌐",
                        count = (doc.get("count") as? Number)?.toInt() ?: 10
                    )
                }
            }
            .catch { error ->
                if (error is CancellationException && error.cause !is FirebaseFirestoreException) throw error
                handleFirestoreError(error, OperationType.LIST, "languages")
                emit(emptyList())
            }

    fun observeUserWatchlist(userId: String): Flow<Set<String>> =
        db.collection("watchlist")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { it.getString("contentId") }.toSet()
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "watchlist")
                }
                emit(emptySet())
            }

    fun observeContinueWatching(userId: String): Flow<Map<String, ContinueWatchingEntry>> =
        db.collection("continue_watching")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    val cid = doc.getString("contentId") ?: return@mapNotNull null
                    cid to ContinueWatchingEntry(
                        contentId = cid,
                        episodeId = doc.getString("episodeId"),
                        title = doc.getString("title") ?: "",
                        posterUrl = doc.getString("posterUrl") ?: "",
                        positionMs = (doc.get("positionMs") as? Number)?.toLong() ?: 0L,
                        durationMs = (doc.get("durationMs") as? Number)?.toLong() ?: 0L,
                        progressPercentage = ((doc.get("progressPercentage") as? Number)?.toFloat() ?: 0f) / 100f
                    )
                }.toMap()
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "continue_watching")
                }
                emit(emptyMap())
            }

    fun observeAdFreeStatus(userId: String): Flow<Boolean> =
        observeAdEligibility(userId).map { !it.shouldShowAds }

    /**
     * Trusted backend ad eligibility stream combining verified subscriptions,
     * payment_requests (ensuring PENDING/REJECTED never unlock ad-free), and automatic expiry checks.
     */
    fun observeAdEligibility(userId: String): Flow<AdEligibilityState> {
        val subsFlow: Flow<List<SubscriptionRecord>> = db.collection("subscriptions")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.map { doc ->
                    val expiresTs = doc.get("expiresAt") as? Timestamp
                    SubscriptionRecord(
                        subId = doc.id,
                        userId = doc.getString("userId") ?: userId,
                        planName = doc.getString("planName") ?: "GUDDI Ad-Free Pass",
                        status = doc.getString("status") ?: "",
                        adFreeActive = doc.getBoolean("adFreeActive") == true,
                        expiresAtMillis = expiresTs?.toDate()?.time
                    )
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "subscriptions")
                }
                emit(emptyList())
            }

        val paymentsFlow: Flow<List<PaymentRequestStatusRecord>> = db.collection("payment_requests")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.map { doc ->
                    PaymentRequestStatusRecord(
                        paymentId = doc.id,
                        userId = doc.getString("userId") ?: userId,
                        status = doc.getString("status") ?: ""
                    )
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "payment_requests")
                }
                emit(emptyList())
            }

        // Periodic clock tick ensures expired subscriptions restore ads automatically without restart
        val clockFlow = flow {
            while (true) {
                emit(System.currentTimeMillis())
                delay(30_000L)
            }
        }

        return combine(subsFlow, paymentsFlow, clockFlow) { subs, payments, nowMs ->
            AdEligibilityResolver.resolve(subs, payments, nowMs)
        }.distinctUntilChanged()
    }

    fun observeAdSettings(): Flow<AdSettingsConfig> =
        db.collection("ad_settings")
            .document("global_config")
            .snapshots()
            .map { doc ->
                if (!doc.exists()) {
                    AdSettingsConfig()
                } else {
                    AdSettingsConfig(
                        configId = doc.getString("configId") ?: doc.id,
                        startIoEnabled = doc.getBoolean("startIoEnabled") ?: true,
                        adverticaEnabled = doc.getBoolean("adverticaEnabled") ?: true,
                        adsterraEnabled = doc.getBoolean("adsterraEnabled") ?: true,
                        activeProvider = AdProvider.fromRaw(doc.getString("activeProvider")),
                        fallbackEnabled = doc.getBoolean("fallbackEnabled") ?: true,
                        testModeEnabled = doc.getBoolean("testModeEnabled") ?: false,
                        homeBannerEnabled = doc.getBoolean("homeBannerEnabled") ?: true,
                        browseBannerEnabled = doc.getBoolean("browseBannerEnabled") ?: true,
                        detailBannerEnabled = doc.getBoolean("detailBannerEnabled") ?: true,
                        downloadsAudioSlotEnabled = doc.getBoolean("downloadsAudioSlotEnabled") ?: true,
                        preWatchInterstitialEnabled = doc.getBoolean("preWatchInterstitialEnabled") ?: true,
                        bannerWidth = (doc.get("bannerWidth") as? Number)?.toInt() ?: 320,
                        bannerHeight = (doc.get("bannerHeight") as? Number)?.toInt() ?: 50,
                        startIoAppId = doc.getString("startIoAppId")?.ifBlank { AdSettingsConfig.DEFAULT_START_IO_APP_ID }
                            ?: AdSettingsConfig.DEFAULT_START_IO_APP_ID,
                        adsterraSmartlinkId = doc.getString("adsterraSmartlinkId")?.ifBlank { AdSettingsConfig.DEFAULT_ADSTERRA_SMARTLINK_2_ID }
                            ?: AdSettingsConfig.DEFAULT_ADSTERRA_SMARTLINK_2_ID,
                        adsterraSmartlinkUrl = doc.getString("adsterraSmartlinkUrl") ?: "",
                        adverticaBannerHtml = doc.getString("adverticaBannerHtml")?.ifBlank { AdSettingsConfig.DEFAULT_ADVERTICA_BANNER_HTML }
                            ?: AdSettingsConfig.DEFAULT_ADVERTICA_BANNER_HTML,
                        adverticaSmartlinkUrl = doc.getString("adverticaSmartlinkUrl")?.ifBlank { AdSettingsConfig.DEFAULT_ADVERTICA_SMARTLINK_URL }
                            ?: AdSettingsConfig.DEFAULT_ADVERTICA_SMARTLINK_URL,
                        adverticaDirectSmartlinkUrl = doc.getString("adverticaDirectSmartlinkUrl")?.ifBlank { AdSettingsConfig.DEFAULT_ADVERTICA_DIRECT_SMARTLINK_URL }
                            ?: AdSettingsConfig.DEFAULT_ADVERTICA_DIRECT_SMARTLINK_URL,
                        adverticaPopupScript = doc.getString("adverticaPopupScript")?.ifBlank { AdSettingsConfig.DEFAULT_ADVERTICA_POPUP_SCRIPT }
                            ?: AdSettingsConfig.DEFAULT_ADVERTICA_POPUP_SCRIPT,
                        adverticaRedirectScript = doc.getString("adverticaRedirectScript")?.ifBlank { AdSettingsConfig.DEFAULT_ADVERTICA_REDIRECT_SCRIPT }
                            ?: AdSettingsConfig.DEFAULT_ADVERTICA_REDIRECT_SCRIPT,
                        homePlacementProvider = doc.getString("homePlacementProvider")?.let { AdProvider.fromRaw(it) }
                            ?: AdProvider.START_IO,
                        homePlacementFormat = com.example.ads.AdFormat.fromRaw(doc.getString("homePlacementFormat"), com.example.ads.AdFormat.BANNER_320X50),
                        browsePlacementProvider = doc.getString("browsePlacementProvider")?.let { AdProvider.fromRaw(it) }
                            ?: AdProvider.ADVERTICA,
                        browsePlacementFormat = com.example.ads.AdFormat.fromRaw(doc.getString("browsePlacementFormat"), com.example.ads.AdFormat.BANNER_320X50),
                        detailPlacementProvider = doc.getString("detailPlacementProvider")?.let { AdProvider.fromRaw(it) }
                            ?: AdProvider.ADVERTICA,
                        detailPlacementFormat = com.example.ads.AdFormat.fromRaw(doc.getString("detailPlacementFormat"), com.example.ads.AdFormat.SMARTLINK),
                        downloadsAudioPlacementProvider = doc.getString("downloadsAudioPlacementProvider")?.let { AdProvider.fromRaw(it) }
                            ?: AdProvider.ADVERTICA,
                        downloadsAudioPlacementFormat = com.example.ads.AdFormat.fromRaw(doc.getString("downloadsAudioPlacementFormat"), com.example.ads.AdFormat.DIRECT_SMARTLINK),
                        preWatchPlacementProvider = doc.getString("preWatchPlacementProvider")?.let { AdProvider.fromRaw(it) }
                            ?: AdProvider.ADVERTICA,
                        preWatchPlacementFormat = com.example.ads.AdFormat.fromRaw(doc.getString("preWatchPlacementFormat"), com.example.ads.AdFormat.POPUP),
                        popupMaxPerSession = (doc.get("popupMaxPerSession") as? Number)?.toInt()?.coerceIn(0, 10) ?: 2,
                        popupCooldownSeconds = (doc.get("popupCooldownSeconds") as? Number)?.toInt()?.coerceIn(15, 3600) ?: 180,
                        redirectMaxPerSession = (doc.get("redirectMaxPerSession") as? Number)?.toInt()?.coerceIn(0, 5) ?: 1,
                        redirectCooldownSeconds = (doc.get("redirectCooldownSeconds") as? Number)?.toInt()?.coerceIn(30, 3600) ?: 300,
                        forceSuppressAllAds = doc.getBoolean("forceSuppressAllAds") ?: false,
                        updatedBy = doc.getString("updatedBy") ?: ""
                    )
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.GET, "ad_settings/global_config")
                emit(AdSettingsConfig())
            }
            .distinctUntilChanged()

    suspend fun logAdDiagnostic(
        provider: String,
        placement: String,
        status: String,
        message: String
    ) {
        val uid = auth.currentUser?.uid ?: return
        val docRef = db.collection("ad_diagnostics").document()
        try {
            docRef.set(
                mapOf(
                    "diagId" to docRef.id,
                    "userId" to uid,
                    "provider" to provider.take(24),
                    "placement" to placement.take(60),
                    "status" to status.take(24),
                    "message" to message.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to persist ad diagnostic", e)
        }
    }

    suspend fun getSeasonsForContent(contentId: String): List<SeasonItem> {
        return try {
            val snapshot = db.collection("seasons")
                .whereEqualTo("contentId", contentId)
                .get()
                .await()
            snapshot.documents.mapNotNull { doc ->
                SeasonItem(
                    seasonId = doc.getString("seasonId")?.ifBlank { doc.id } ?: doc.id,
                    contentId = doc.getString("contentId") ?: contentId,
                    seasonNumber = (doc.get("seasonNumber") as? Number)?.toInt() ?: 1,
                    title = doc.getString("title") ?: "Season ${(doc.get("seasonNumber") as? Number)?.toInt() ?: 1}"
                )
            }.sortedBy { it.seasonNumber }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "seasons")
            emptyList()
        }
    }

    suspend fun getEpisodesForContent(contentId: String): List<EpisodeItem> {
        return try {
            val snapshot = db.collection("episodes")
                .whereEqualTo("contentId", contentId)
                .get()
                .await()
            snapshot.documents.mapNotNull { doc ->
                EpisodeItem(
                    episodeId = doc.getString("episodeId")?.ifBlank { doc.id } ?: doc.id,
                    seasonId = doc.getString("seasonId") ?: "",
                    contentId = doc.getString("contentId") ?: contentId,
                    episodeNumber = (doc.get("episodeNumber") as? Number)?.toInt() ?: 1,
                    title = doc.getString("title") ?: "Episode",
                    description = doc.getString("description") ?: "",
                    thumbnailUrl = doc.getString("thumbnailUrl") ?: "",
                    durationMinutes = (doc.get("durationMinutes") as? Number)?.toInt() ?: 45,
                    releaseDate = doc.getString("releaseDate") ?: "2026",
                    videoUrl = doc.getString("videoUrl") ?: ""
                )
            }.sortedBy { it.episodeNumber }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "episodes")
            emptyList()
        }
    }

    suspend fun toggleWatchlist(item: MediaItem, addToWatchlist: Boolean): Result<Unit> {
        var path = "watchlist"
        return try {
            val uid = requireUserId()
            val safeContentId = sanitizeDocId(item.id)
            val docId = "${uid}_$safeContentId"
            path = "watchlist/$docId"
            val docRef = db.collection("watchlist").document(docId)
            if (addToWatchlist) {
                val payload = mapOf(
                    "userId" to uid,
                    "contentId" to item.id.take(128),
                    "title" to item.title.take(200),
                    "posterUrl" to item.posterUrl.take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitRating(contentId: String, ratingValue: Int): Result<Unit> {
        var path = "content_ratings"
        return try {
            val uid = requireUserId()
            val clamped = ratingValue.coerceIn(1, 10)
            val docId = "${uid}_${sanitizeDocId(contentId)}"
            path = "content_ratings/$docId"
            val docRef = db.collection("content_ratings").document(docId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "rating" to clamped,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "contentId" to contentId.take(128),
                        "rating" to clamped,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun savePlaybackProgress(
        contentId: String,
        episodeId: String?,
        title: String,
        posterUrl: String,
        positionMs: Long,
        durationMs: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val safeContentId = sanitizeDocId(contentId)
        val docId = "${uid}_$safeContentId"
        val historyPath = "watch_history/$docId"
        val continuePath = "continue_watching/$docId"

        return try {
            val safePos = positionMs.coerceAtLeast(0L)
            val safeDur = durationMs.coerceAtLeast(0L)
            val pct = if (safeDur > 0L) ((safePos.toDouble() / safeDur.toDouble()) * 100.0).coerceIn(0.0, 100.0) else 0.0

            val historyRef = db.collection("watch_history").document(docId)
            val historyDoc = historyRef.get().await()
            if (historyDoc.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "title" to title.take(200),
                    "positionMs" to safePos,
                    "durationMs" to safeDur,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!episodeId.isNullOrBlank()) updates["episodeId"] = episodeId.take(128)
                historyRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "contentId" to contentId.take(128),
                    "title" to title.take(200),
                    "positionMs" to safePos,
                    "durationMs" to safeDur,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!episodeId.isNullOrBlank()) payload["episodeId"] = episodeId.take(128)
                historyRef.set(payload).await()
            }

            val continueRef = db.collection("continue_watching").document(docId)
            val continueDoc = continueRef.get().await()
            if (continueDoc.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "title" to title.take(200),
                    "posterUrl" to posterUrl.take(1000),
                    "positionMs" to safePos,
                    "durationMs" to safeDur,
                    "progressPercentage" to pct,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!episodeId.isNullOrBlank()) updates["episodeId"] = episodeId.take(128)
                continueRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "contentId" to contentId.take(128),
                    "title" to title.take(200),
                    "posterUrl" to posterUrl.take(1000),
                    "positionMs" to safePos,
                    "durationMs" to safeDur,
                    "progressPercentage" to pct,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!episodeId.isNullOrBlank()) payload["episodeId"] = episodeId.take(128)
                continueRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$historyPath / $continuePath")
            Result.failure(e)
        }
    }

    suspend fun getResumePositionMs(contentId: String): Long {
        val uid = auth.currentUser?.uid ?: return 0L
        val docId = "${uid}_${sanitizeDocId(contentId)}"
        return try {
            val doc = db.collection("watch_history").document(docId).get().await()
            if (doc.exists()) (doc.get("positionMs") as? Number)?.toLong() ?: 0L else 0L
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read resume position for $contentId", e)
            0L
        }
    }

    suspend fun activateAdFreeTrial(): Result<Unit> {
        var path = "subscriptions"
        return try {
            val uid = requireUserId()
            val docId = "${uid}_trial"
            path = "subscriptions/$docId"
            val docRef = db.collection("subscriptions").document(docId)
            val doc = docRef.get().await()
            val sevenDaysMillis = 7L * 24L * 3600_000L
            val expiresTimestamp = Timestamp(java.util.Date(System.currentTimeMillis() + sevenDaysMillis))

            if (doc.exists()) {
                docRef.update(
                    mapOf(
                        "status" to "TRIAL",
                        "adFreeActive" to true,
                        "expiresAt" to expiresTimestamp,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "planName" to "GUDDI Ad-Free Pass (Free Trial)",
                        "status" to "TRIAL",
                        "adFreeActive" to true,
                        "expiresAt" to expiresTimestamp,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncDownloadMetadata(
        contentId: String,
        episodeId: String?,
        title: String,
        quality: String,
        status: String,
        fileSizeMb: Double
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val suffix = episodeId?.takeIf { it.isNotBlank() }?.let { sanitizeDocId(it) } ?: "movie"
        val docId = "${uid}_${sanitizeDocId(contentId)}_$suffix".take(128)
        val path = "downloads/$docId"
        return try {
            val docRef = db.collection("downloads").document(docId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "quality" to quality.take(40),
                        "status" to status,
                        "fileSizeMb" to fileSizeMb.coerceAtLeast(0.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "contentId" to contentId.take(128),
                    "title" to title.take(200),
                    "quality" to quality.take(40),
                    "status" to status,
                    "fileSizeMb" to fileSizeMb.coerceAtLeast(0.0),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!episodeId.isNullOrBlank()) payload["episodeId"] = episodeId.take(128)
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Phase 12: User Profile Preferences, Library, Subscription/Payments, Support & Deletion ---

    fun observeUserPreferences(userId: String): Flow<UserProfilePreferences> =
        db.collection("user_profiles")
            .document(userId)
            .snapshots()
            .map { doc ->
                if (!doc.exists()) {
                    UserProfilePreferences(userId = userId)
                } else {
                    UserProfilePreferences(
                        userId = doc.getString("userId") ?: userId,
                        avatarUrl = doc.getString("avatarUrl")?.ifBlank { "avatar:guddi_logo" } ?: "avatar:guddi_logo",
                        bio = doc.getString("bio") ?: "",
                        preferredLanguage = doc.getString("preferredLanguage")?.ifBlank { "Bangla / English" } ?: "Bangla / English",
                        videoQualityPreference = doc.getString("videoQualityPreference")?.ifBlank { "Auto (Up to 4K)" } ?: "Auto (Up to 4K)",
                        downloadQuality = doc.getString("downloadQuality")?.ifBlank { "1080p Full HD" } ?: "1080p Full HD",
                        pushNotificationsEnabled = doc.getBoolean("pushNotificationsEnabled") ?: true,
                        accountNotificationsEnabled = doc.getBoolean("accountNotificationsEnabled") ?: true,
                        appearancePreference = GuddiAppearancePreference.fromRaw(doc.getString("appearancePreference"))
                    )
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, "user_profiles/$userId")
                }
                emit(UserProfilePreferences(userId = userId))
            }
            .distinctUntilChanged()

    suspend fun saveUserPreferences(userId: String, prefs: UserProfilePreferences): Result<Unit> {
        val path = "user_profiles/$userId"
        return try {
            val docRef = db.collection("user_profiles").document(userId)
            val existing = docRef.get().await()
            val updateFields = mapOf(
                "avatarUrl" to prefs.avatarUrl.trim().take(500),
                "bio" to prefs.bio.trim().take(240),
                "preferredLanguage" to prefs.preferredLanguage.trim().take(40),
                "videoQualityPreference" to prefs.videoQualityPreference.trim().take(32),
                "downloadQuality" to prefs.downloadQuality.trim().take(32),
                "pushNotificationsEnabled" to prefs.pushNotificationsEnabled,
                "accountNotificationsEnabled" to prefs.accountNotificationsEnabled,
                "appearancePreference" to prefs.appearancePreference.id,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                docRef.update(updateFields).await()
            } else {
                docRef.set(
                    updateFields + mapOf(
                        "userId" to userId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeWatchlistItems(userId: String): Flow<List<WatchlistEntryItem>> =
        db.collection("watchlist")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    val cid = doc.getString("contentId") ?: return@mapNotNull null
                    val ts = (doc.get("updatedAt") as? Timestamp) ?: (doc.get("createdAt") as? Timestamp)
                    WatchlistEntryItem(
                        contentId = cid,
                        title = doc.getString("title") ?: "Untitled",
                        posterUrl = doc.getString("posterUrl") ?: "",
                        addedAtMillis = ts?.toDate()?.time ?: 0L
                    )
                }.sortedByDescending { it.addedAtMillis }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "watchlist")
                }
                emit(emptyList())
            }

    fun observeWatchHistory(userId: String): Flow<List<WatchHistoryEntryItem>> =
        db.collection("watch_history")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    val cid = doc.getString("contentId") ?: return@mapNotNull null
                    val ts = (doc.get("updatedAt") as? Timestamp) ?: (doc.get("createdAt") as? Timestamp)
                    WatchHistoryEntryItem(
                        contentId = cid,
                        episodeId = doc.getString("episodeId"),
                        title = doc.getString("title") ?: "Watched Title",
                        positionMs = (doc.get("positionMs") as? Number)?.toLong() ?: 0L,
                        durationMs = (doc.get("durationMs") as? Number)?.toLong() ?: 0L,
                        updatedAtMillis = ts?.toDate()?.time ?: 0L
                    )
                }.sortedByDescending { it.updatedAtMillis }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "watch_history")
                }
                emit(emptyList())
            }

    fun observeSubscriptionDetails(userId: String): Flow<List<SubscriptionDetailsItem>> =
        db.collection("subscriptions")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.map { doc ->
                    val createdTs = doc.get("createdAt") as? Timestamp
                    val expiresTs = doc.get("expiresAt") as? Timestamp
                    SubscriptionDetailsItem(
                        subId = doc.id,
                        planName = doc.getString("planName") ?: "GUDDI Ad-Free Pass",
                        status = doc.getString("status") ?: "FREE",
                        adFreeActive = doc.getBoolean("adFreeActive") == true,
                        startAtMillis = createdTs?.toDate()?.time,
                        expiresAtMillis = expiresTs?.toDate()?.time
                    )
                }.sortedByDescending { it.startAtMillis ?: 0L }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "subscriptions")
                }
                emit(emptyList())
            }

    fun observePaymentHistory(userId: String): Flow<List<PaymentHistoryItem>> =
        db.collection("payment_requests")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.map { doc ->
                    val ts = (doc.get("createdAt") as? Timestamp) ?: (doc.get("updatedAt") as? Timestamp)
                    PaymentHistoryItem(
                        paymentId = doc.getString("paymentId") ?: doc.id,
                        planName = doc.getString("planName") ?: "GUDDI Ad-Free Pass",
                        amount = (doc.get("amount") as? Number)?.toDouble() ?: 0.0,
                        method = doc.getString("method") ?: "bKash Payment",
                        transactionId = doc.getString("transactionId") ?: "",
                        screenshotUrl = doc.getString("screenshotUrl") ?: "",
                        status = doc.getString("status") ?: "PENDING",
                        rejectionReason = doc.getString("rejectionReason") ?: "",
                        createdAtMillis = ts?.toDate()?.time ?: 0L
                    )
                }.sortedByDescending { it.createdAtMillis }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "payment_requests")
                }
                emit(emptyList())
            }

    fun observePaymentSettings(): Flow<com.example.payment.PaymentSettingsConfig> =
        db.collection("payment_settings")
            .document("global_config")
            .snapshots()
            .map { doc ->
                if (!doc.exists()) {
                    com.example.payment.PaymentSettingsConfig()
                } else {
                    com.example.payment.PaymentSettingsConfig(
                        configId = doc.getString("configId") ?: doc.id,
                        bkashMerchantNumber = doc.getString("bkashMerchantNumber") ?: "",
                        bkashMerchantName = doc.getString("bkashMerchantName")?.ifBlank { "GUDDI" } ?: "GUDDI",
                        nagadRecipientNumber = doc.getString("nagadRecipientNumber")?.ifBlank { "+8801817921821" } ?: "+8801817921821",
                        nagadRecipientAccountName = doc.getString("nagadRecipientAccountName")?.ifBlank { "GUDDI" } ?: "GUDDI",
                        updatedBy = doc.getString("updatedBy") ?: ""
                    )
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, "payment_settings/global_config")
                }
                emit(com.example.payment.PaymentSettingsConfig())
            }
            .distinctUntilChanged()

    suspend fun submitPaymentRequest(
        planName: String,
        amount: Double,
        method: String,
        transactionId: String,
        screenshotUrl: String = ""
    ): Result<String> {
        var path = "payment_requests"
        return try {
            val uid = requireUserId()
            val cleanTx = transactionId.trim().uppercase().take(128)
            require(cleanTx.isNotEmpty()) { "Transaction ID is required." }
            require(screenshotUrl.isNotBlank()) { "Payment confirmation screenshot is required." }

            // 1. Check duplicate Transaction ID in existing payment_requests
            val dupQuery = db.collection("payment_requests")
                .whereEqualTo("transactionId", cleanTx)
                .get()
                .await()
            if (!dupQuery.isEmpty) {
                val existingStatus = dupQuery.documents.firstOrNull()?.getString("status") ?: "PENDING"
                return Result.failure(IllegalArgumentException("Duplicate Transaction ID: TrxID '$cleanTx' has already been submitted ($existingStatus)."))
            }

            // 2. Check duplicate Transaction ID in approved premium_sales
            val dupSales = db.collection("premium_sales")
                .whereEqualTo("transactionReference", cleanTx)
                .get()
                .await()
            if (!dupSales.isEmpty) {
                return Result.failure(IllegalArgumentException("Duplicate Transaction ID: TrxID '$cleanTx' has already been approved as a verified sale."))
            }

            val docRef = db.collection("payment_requests").document()
            path = "payment_requests/${docRef.id}"
            val payload = mutableMapOf<String, Any>(
                "paymentId" to docRef.id,
                "userId" to uid,
                "planName" to planName.trim().ifBlank { "Monthly Ad-Free Pass (৳99)" }.take(100),
                "amount" to amount.coerceAtLeast(0.0),
                "method" to method.trim().ifBlank { "bKash Payment" }.take(50),
                "transactionId" to cleanTx,
                "screenshotUrl" to screenshotUrl.trim().take(2000),
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeSupportSettings(): Flow<SupportSettingsConfig> =
        db.collection("support_settings")
            .snapshots()
            .map { snapshot ->
                val doc = snapshot.documents.firstOrNull()
                if (doc == null || !doc.exists()) {
                    SupportSettingsConfig()
                } else {
                    val categoriesRaw = (doc.get("enabledCategories") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.filter { it.isNotBlank() }
                        .orEmpty()
                    SupportSettingsConfig(
                        configId = doc.getString("configId") ?: doc.id,
                        supportEmail = doc.getString("supportEmail")?.ifBlank { GuddiCompanyInfo.SUPPORT_EMAIL }
                            ?: GuddiCompanyInfo.SUPPORT_EMAIL,
                        whatsappLink = doc.getString("whatsappLink") ?: "",
                        telegramLink = doc.getString("telegramLink") ?: "",
                        facebookGroupLink = doc.getString("facebookGroupLink") ?: "",
                        availabilityInfo = doc.getString("availabilityInfo")
                            ?.ifBlank { "Daily 9:00 AM – 11:00 PM (BST / Bangladesh Standard Time)" }
                            ?: "Daily 9:00 AM – 11:00 PM (BST / Bangladesh Standard Time)",
                        enabledCategories = if (categoriesRaw.isNotEmpty()) {
                            categoriesRaw
                        } else {
                            com.example.profile.SupportCategory.entries.map { it.title }
                        }
                    )
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.LIST, "support_settings")
                emit(SupportSettingsConfig())
            }

    fun observeAccountDeletionRequest(userId: String): Flow<AccountDeletionRequestRecord?> =
        db.collection("account_deletion_requests")
            .document(userId)
            .snapshots()
            .map { doc ->
                if (!doc.exists()) null
                else {
                    val ts = (doc.get("createdAt") as? Timestamp)
                    AccountDeletionRequestRecord(
                        requestId = doc.getString("requestId") ?: doc.id,
                        userId = doc.getString("userId") ?: userId,
                        reason = doc.getString("reason") ?: "",
                        status = doc.getString("status") ?: "PENDING",
                        createdAtMillis = ts?.toDate()?.time ?: 0L
                    )
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, "account_deletion_requests/$userId")
                }
                emit(null)
            }

    suspend fun submitAccountDeletionRequest(reason: String): Result<Unit> {
        var path = "account_deletion_requests"
        return try {
            val uid = requireUserId()
            path = "account_deletion_requests/$uid"
            val docRef = db.collection("account_deletion_requests").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "reason" to reason.trim().take(500),
                        "status" to "PENDING",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "requestId" to uid,
                        "userId" to uid,
                        "reason" to reason.trim().take(500),
                        "status" to "PENDING",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelAccountDeletionRequest(): Result<Unit> {
        var path = "account_deletion_requests"
        return try {
            val uid = requireUserId()
            path = "account_deletion_requests/$uid"
            db.collection("account_deletion_requests").document(uid)
                .update(
                    mapOf(
                        "status" to "CANCELLED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun docToMediaItem(doc: DocumentSnapshot): MediaItem? {
        val title = doc.getString("title")?.takeIf { it.isNotBlank() } ?: return null
        val contentType = (doc.getString("contentType") ?: "MOVIE").uppercase()
        val genres = (doc.get("genres") as? List<*>)?.mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } } ?: emptyList()
        val languages = (doc.get("languages") as? List<*>)?.mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } } ?: emptyList()
        val countries = (doc.get("countries") as? List<*>)?.mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } } ?: emptyList()
        val industries = (doc.get("industries") as? List<*>)?.mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } } ?: emptyList()
        val cast = (doc.get("cast") as? List<*>)?.mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } } ?: emptyList()
        val subtitleLangs = (doc.get("subtitleLanguages") as? List<*>)?.mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } } ?: emptyList()
        val quality = doc.getString("quality")?.trim().orEmpty()
        val realRating = (doc.get("rating") as? Number)?.toDouble()?.takeIf { it > 0.0 } ?: 0.0
        val realViewCount = formatViewCountFromFirestore(doc.get("viewCount"))
        val updatedTs = (doc.get("updatedAt") as? Timestamp) ?: (doc.get("createdAt") as? Timestamp)
        val realTimeAgo = formatTimeAgo(updatedTs)
        val isPinnedDoc = doc.getBoolean("isPinned") ?: doc.getBoolean("isFeatured") ?: false
        val isTop10Doc = doc.getBoolean("isTop10") ?: false
        val seasonsCount = (doc.get("seasonsCount") as? Number)?.toInt()?.takeIf { it > 0 }
        val episodesCount = (doc.get("episodesCount") as? Number)?.toInt()?.takeIf { it > 0 }
        val explicitEpInfo = doc.getString("seriesEpisodeInfo")?.trim()?.takeIf { it.isNotBlank() }
        val derivedEpInfo = explicitEpInfo ?: if ((contentType == "SERIES" || contentType == "DRAMA") && episodesCount != null) {
            val sLabel = (seasonsCount ?: 1).toString().padStart(2, '0')
            "S$sLabel | Ep 1-$episodesCount"
        } else {
            null
        }
        val explicitLangTag = doc.getString("languageTag")?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
            ?: when {
                languages.size >= 2 -> "DUAL [${languages.take(2).joinToString("-").uppercase()}]"
                languages.size == 1 -> languages.first().uppercase()
                else -> ""
            }
        val hasSub = doc.getBoolean("hasSubtitle") ?: subtitleLangs.isNotEmpty()
        val isUpcomingDoc = doc.getBoolean("isUpcoming") ?: false
        val releaseDateLabel = doc.getString("releaseDateLabel")?.trim().orEmpty()

        return MediaItem(
            id = doc.getString("contentId")?.ifBlank { doc.id } ?: doc.id,
            title = title,
            originalTitle = doc.getString("originalTitle") ?: "",
            tagline = doc.getString("tagline") ?: "",
            synopsis = doc.getString("synopsis") ?: "",
            posterUrl = doc.getString("posterUrl") ?: "",
            backdropUrl = doc.getString("bannerUrl")?.ifBlank { doc.getString("posterUrl") ?: "" } ?: "",
            videoUrl = doc.getString("videoUrl") ?: "",
            trailerUrl = doc.getString("trailerUrl") ?: "",
            releaseYear = (doc.get("releaseYear") as? Number)?.toInt() ?: 2026,
            durationMinutes = (doc.get("durationMinutes") as? Number)?.toInt() ?: 0,
            episodesCount = episodesCount,
            seasonsCount = seasonsCount,
            maturityRating = doc.getString("maturityRating")?.takeIf { it.isNotBlank() } ?: "U/A",
            qualityBadges = if (quality.isNotBlank()) listOf(quality) else emptyList(),
            genres = genres,
            countries = countries,
            industries = industries,
            matchScore = (doc.get("matchScore") as? Number)?.toInt()?.takeIf { it > 0 } ?: 0,
            imdbRating = realRating,
            isGuddiOriginal = doc.getBoolean("isGuddiOriginal") ?: false,
            isTrending = doc.getBoolean("isFeatured") ?: false,
            isTop10 = isTop10Doc,
            top10Rank = (doc.get("top10Rank") as? Number)?.toInt(),
            cast = cast,
            director = doc.getString("director") ?: "",
            audioLanguages = languages,
            subtitleLanguages = subtitleLangs,
            isPinned = isPinnedDoc,
            qualityTag = quality,
            hasSubtitle = hasSub,
            viewCount = realViewCount,
            languageTag = explicitLangTag,
            contentTypeTag = contentType,
            timeAgo = realTimeAgo,
            seriesEpisodeInfo = derivedEpInfo,
            isUpcoming = isUpcomingDoc,
            releaseDateLabel = releaseDateLabel,
            isAdult18Plus = doc.getBoolean("isAdult18Plus") ?: false,
            isPublished = doc.getBoolean("isPublished") ?: true
        )
    }

    companion object {
        private const val TAG = "GuddiFirestoreRepo"

        fun sanitizeDocId(raw: String): String {
            return raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(80).ifBlank { "item" }
        }

        fun formatViewCountFromFirestore(raw: Any?): String {
            return when (raw) {
                is Number -> {
                    val count = raw.toDouble()
                    when {
                        count <= 0.0 -> ""
                        count >= 1_000_000.0 -> String.format(java.util.Locale.US, "%.2fM", count / 1_000_000.0)
                            .replace(".00M", "M")
                        count >= 1_000.0 -> String.format(java.util.Locale.US, "%.2fK", count / 1_000.0)
                            .replace(".00K", "K")
                        else -> count.toLong().toString()
                    }
                }
                is String -> raw.trim()
                else -> ""
            }
        }

        fun formatTimeAgo(ts: Timestamp?): String {
            ts ?: return ""
            val diffMs = (System.currentTimeMillis() - ts.toDate().time).coerceAtLeast(0L)
            val minutes = diffMs / 60_000L
            val hours = diffMs / 3_600_000L
            val days = diffMs / 86_400_000L
            return when {
                minutes < 1 -> "Just now"
                minutes < 60 -> if (minutes == 1L) "1 min ago" else "$minutes mins ago"
                hours < 24 -> if (hours == 1L) "1 hour ago" else "$hours hours ago"
                days < 30 -> if (days == 1L) "1 day ago" else "$days days ago"
                else -> {
                    val months = days / 30L
                    if (months <= 1L) "1 month ago" else "$months months ago"
                }
            }
        }
    }
}
