package com.example.admin

import android.content.Context
import com.example.ads.AdDiagnosticEntry
import com.example.ads.AdProvider
import com.example.ads.AdSettingsConfig
import com.example.data.FirestoreProvider
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Locale

class AdminRepository(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

    val employeeApplicationRepository = com.example.staff.EmployeeApplicationRepository(firestore, auth)

    fun observeEmployeeApplications(): kotlinx.coroutines.flow.Flow<List<com.example.staff.EmployeeApplication>> =
        employeeApplicationRepository.observeAllApplications()

    suspend fun approveEmployeeApplication(application: com.example.staff.EmployeeApplication): Result<Unit> {
        val adminEmail = OwnerAccounts.resolveActorEmail(auth.currentUser)
        return employeeApplicationRepository.approveApplication(application, adminEmail)
    }

    suspend fun rejectEmployeeApplication(applicationId: String, adminNotes: String): Result<Unit> {
        val adminEmail = OwnerAccounts.resolveActorEmail(auth.currentUser)
        return employeeApplicationRepository.rejectApplication(applicationId, adminNotes, adminEmail)
    }

    suspend fun verifyAdminAccess(): Boolean {
        val user = auth.currentUser ?: return false
        val hasAdminClaim = runCatching {
            user.getIdToken(false).await().claims["admin"] == true
        }.getOrDefault(false)
        if (hasAdminClaim) {
            return true
        }
        if (OwnerAccounts.isVerifiedOwner(user)) {
            return true
        }
        return try {
            val doc = firestore.collection("admin_users").document(user.uid).get().await()
            doc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admin_users/${user.uid}")
            false
        }
    }

    suspend fun getAllContent(): List<AdminContentModel> {
        return try {
            val snapshot = firestore.collection("content").get().await()
            snapshot.documents.mapNotNull { AdminContentModel.fromSnapshot(it) }
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "content")
            emptyList()
        }
    }

    suspend fun saveContent(item: AdminContentModel): Result<String> {
        var path = "content"
        return try {
            val isCreate = item.contentId.isBlank()
            val id = if (isCreate) firestore.collection("content").document().id else item.contentId
            path = "content/$id"
            val docRef = firestore.collection("content").document(id)
            if (isCreate) {
                docRef.set(item.toWriteMap(id, isCreate = true)).await()
                logAdminAction("CREATE_CONTENT", "Created '${item.title}' (${item.contentType})")
                if (item.isPublished) {
                    enqueueContentLifecycleBestEffort(
                        entityType = TelegramEntityType.fromRaw(null, item.contentType),
                        contentId = id,
                        title = item.title,
                        actionType = "AUTO_PUBLISH"
                    )
                }
            } else {
                docRef.update(item.toWriteMap(id, isCreate = false)).await()
                logAdminAction("UPDATE_CONTENT", "Updated '${item.title}' (published=${item.isPublished})")
                if (item.isPublished) {
                    enqueueContentLifecycleBestEffort(
                        entityType = TelegramEntityType.fromRaw(null, item.contentType),
                        contentId = id,
                        title = item.title,
                        actionType = "SYNC_UPDATE"
                    )
                }
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setPublishStatus(item: AdminContentModel, published: Boolean): Result<Unit> {
        val path = "content/${item.contentId}"
        return try {
            firestore.collection("content").document(item.contentId)
                .update(
                    mapOf(
                        "isPublished" to published,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            logAdminAction(
                if (published) "PUBLISH_CONTENT" else "UNPUBLISH_CONTENT",
                "${if (published) "Published" else "Saved as draft"} '${item.title}'"
            )
            enqueueContentLifecycleBestEffort(
                entityType = TelegramEntityType.fromRaw(null, item.contentType),
                contentId = item.contentId,
                title = item.title,
                actionType = if (published) "AUTO_PUBLISH" else "UNPUBLISH_POLICY"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteContent(contentId: String, title: String = contentId): Result<Unit> {
        val path = "content/$contentId"
        return try {
            val existingSnap = runCatching { firestore.collection("content").document(contentId).get().await() }.getOrNull()
            val cType = existingSnap?.getString("contentType")
            firestore.collection("content").document(contentId).delete().await()
            logAdminAction("DELETE_CONTENT", "Deleted content '$title' ($contentId)")
            // Never auto-delete Telegram channel posts; apply unpublish policy instead.
            enqueueContentLifecycleBestEffort(
                entityType = TelegramEntityType.fromRaw(null, cType),
                contentId = contentId,
                title = title,
                actionType = "UNPUBLISH_POLICY"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Seasons & Episodes Management ---

    suspend fun getSeasons(contentId: String): List<AdminSeasonModel> {
        return try {
            val snapshot = firestore.collection("seasons")
                .whereEqualTo("contentId", contentId)
                .get()
                .await()
            snapshot.documents.map { doc ->
                AdminSeasonModel(
                    seasonId = doc.getString("seasonId")?.ifBlank { doc.id } ?: doc.id,
                    contentId = doc.getString("contentId") ?: contentId,
                    seasonNumber = (doc.get("seasonNumber") as? Number)?.toInt() ?: 1,
                    title = doc.getString("title") ?: "Season 1"
                )
            }.sortedBy { it.seasonNumber }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "seasons")
            emptyList()
        }
    }

    suspend fun saveSeason(season: AdminSeasonModel): Result<String> {
        var path = "seasons"
        return try {
            val isCreate = season.seasonId.isBlank()
            val id = if (isCreate) firestore.collection("seasons").document().id else season.seasonId
            path = "seasons/$id"
            val docRef = firestore.collection("seasons").document(id)
            if (isCreate) {
                docRef.set(
                    mapOf(
                        "seasonId" to id,
                        "contentId" to season.contentId,
                        "seasonNumber" to season.seasonNumber.coerceIn(1, 200),
                        "title" to season.title.trim().ifBlank { "Season ${season.seasonNumber}" }.take(160),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                logAdminAction("CREATE_SEASON", "Added '${season.title}' to ${season.contentId}")
                enqueueContentLifecycleBestEffort(
                    entityType = TelegramEntityType.SEASON,
                    contentId = season.contentId,
                    seasonId = id,
                    title = season.title.ifBlank { "Season ${season.seasonNumber}" },
                    actionType = "AUTO_PUBLISH"
                )
            } else {
                docRef.update(
                    mapOf(
                        "seasonNumber" to season.seasonNumber.coerceIn(1, 200),
                        "title" to season.title.trim().ifBlank { "Season ${season.seasonNumber}" }.take(160),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                logAdminAction("UPDATE_SEASON", "Updated season '${season.title}'")
                enqueueContentLifecycleBestEffort(
                    entityType = TelegramEntityType.SEASON,
                    contentId = season.contentId,
                    seasonId = id,
                    title = season.title.ifBlank { "Season ${season.seasonNumber}" },
                    actionType = "SYNC_UPDATE"
                )
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSeason(seasonId: String): Result<Unit> {
        return try {
            firestore.collection("seasons").document(seasonId).delete().await()
            logAdminAction("DELETE_SEASON", "Deleted season $seasonId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "seasons/$seasonId")
            Result.failure(e)
        }
    }

    suspend fun getEpisodes(contentId: String): List<AdminEpisodeModel> {
        return try {
            val snapshot = firestore.collection("episodes")
                .whereEqualTo("contentId", contentId)
                .get()
                .await()
            snapshot.documents.map { doc ->
                AdminEpisodeModel(
                    episodeId = doc.getString("episodeId")?.ifBlank { doc.id } ?: doc.id,
                    seasonId = doc.getString("seasonId") ?: "",
                    contentId = doc.getString("contentId") ?: contentId,
                    episodeNumber = (doc.get("episodeNumber") as? Number)?.toInt() ?: 1,
                    title = doc.getString("title") ?: "",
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

    suspend fun saveEpisode(episode: AdminEpisodeModel): Result<String> {
        var path = "episodes"
        return try {
            val isCreate = episode.episodeId.isBlank()
            val id = if (isCreate) firestore.collection("episodes").document().id else episode.episodeId
            path = "episodes/$id"
            val docRef = firestore.collection("episodes").document(id)
            if (isCreate) {
                docRef.set(
                    mapOf(
                        "episodeId" to id,
                        "seasonId" to episode.seasonId,
                        "contentId" to episode.contentId,
                        "episodeNumber" to episode.episodeNumber.coerceIn(1, 2000),
                        "title" to episode.title.trim().ifBlank { "Episode ${episode.episodeNumber}" }.take(200),
                        "description" to episode.description.trim().take(2000),
                        "thumbnailUrl" to episode.thumbnailUrl.trim().take(1000),
                        "durationMinutes" to episode.durationMinutes.coerceAtLeast(1),
                        "releaseDate" to episode.releaseDate.trim().take(40),
                        "videoUrl" to episode.videoUrl.trim().take(1500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                logAdminAction("CREATE_EPISODE", "Added Ep ${episode.episodeNumber}: '${episode.title}'")
                enqueueContentLifecycleBestEffort(
                    entityType = TelegramEntityType.EPISODE,
                    contentId = episode.contentId,
                    seasonId = episode.seasonId,
                    episodeId = id,
                    title = "Ep ${episode.episodeNumber} — ${episode.title}".trim(),
                    actionType = "AUTO_PUBLISH"
                )
            } else {
                docRef.update(
                    mapOf(
                        "seasonId" to episode.seasonId,
                        "episodeNumber" to episode.episodeNumber.coerceIn(1, 2000),
                        "title" to episode.title.trim().ifBlank { "Episode ${episode.episodeNumber}" }.take(200),
                        "description" to episode.description.trim().take(2000),
                        "thumbnailUrl" to episode.thumbnailUrl.trim().take(1000),
                        "durationMinutes" to episode.durationMinutes.coerceAtLeast(1),
                        "releaseDate" to episode.releaseDate.trim().take(40),
                        "videoUrl" to episode.videoUrl.trim().take(1500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                logAdminAction("UPDATE_EPISODE", "Updated Ep ${episode.episodeNumber}: '${episode.title}'")
                enqueueContentLifecycleBestEffort(
                    entityType = TelegramEntityType.EPISODE,
                    contentId = episode.contentId,
                    seasonId = episode.seasonId,
                    episodeId = id,
                    title = "Ep ${episode.episodeNumber} — ${episode.title}".trim(),
                    actionType = "SYNC_UPDATE"
                )
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEpisode(episodeId: String): Result<Unit> {
        return try {
            firestore.collection("episodes").document(episodeId).delete().await()
            logAdminAction("DELETE_EPISODE", "Deleted episode $episodeId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "episodes/$episodeId")
            Result.failure(e)
        }
    }

    // --- Taxonomies (Genres, Languages, Countries, Industries, Content Types) ---

    suspend fun getTaxonomy(collection: String): List<AdminTaxonomyModel> {
        val idField = taxonomyIdField(collection)
        return try {
            val snapshot = firestore.collection(collection).get().await()
            snapshot.documents.map { doc ->
                AdminTaxonomyModel(
                    id = doc.getString(idField)?.ifBlank { doc.id } ?: doc.id,
                    name = doc.getString("name") ?: "",
                    secondaryValue = doc.getString("emoji")
                        ?: doc.getString("code")
                        ?: doc.getString("nativeName")
                        ?: "",
                    coverUrl = doc.getString("coverUrl") ?: ""
                )
            }.sortedBy { it.name }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, collection)
            emptyList()
        }
    }

    suspend fun saveTaxonomy(collection: String, item: AdminTaxonomyModel): Result<String> {
        val idField = taxonomyIdField(collection)
        var path = collection
        return try {
            val isCreate = item.id.isBlank()
            val id = if (isCreate) firestore.collection(collection).document().id else item.id
            path = "$collection/$id"
            val payload = mutableMapOf<String, Any>(
                idField to id,
                "name" to item.name.trim().take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            when (collection) {
                "genres" -> {
                    payload["emoji"] = item.secondaryValue.trim().ifBlank { "🎬" }.take(16)
                    if (item.coverUrl.isNotBlank()) payload["coverUrl"] = item.coverUrl.trim().take(1000)
                }
                "languages" -> {
                    payload["emoji"] = item.secondaryValue.trim().ifBlank { "🌐" }.take(16)
                }
                "countries" -> {
                    payload["code"] = item.secondaryValue.trim().take(12)
                }
            }
            val docRef = firestore.collection(collection).document(id)
            if (isCreate) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
                logAdminAction("CREATE_$collection".uppercase(), "Added '${item.name}'")
            } else {
                docRef.update(payload).await()
                logAdminAction("UPDATE_$collection".uppercase(), "Updated '${item.name}'")
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTaxonomy(collection: String, id: String): Result<Unit> {
        return try {
            firestore.collection(collection).document(id).delete().await()
            logAdminAction("DELETE_$collection".uppercase(), "Deleted $id from $collection")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$collection/$id")
            Result.failure(e)
        }
    }

    private fun taxonomyIdField(collection: String): String = when (collection) {
        "genres" -> "genreId"
        "countries" -> "countryId"
        "industries" -> "industryId"
        "languages" -> "languageId"
        "content_types" -> "typeId"
        else -> "id"
    }

    // --- Banners ---

    suspend fun getBanners(): List<AdminBannerModel> {
        return try {
            val snapshot = firestore.collection("banners").get().await()
            snapshot.documents.map { doc ->
                AdminBannerModel(
                    bannerId = doc.getString("bannerId")?.ifBlank { doc.id } ?: doc.id,
                    contentId = doc.getString("contentId") ?: "",
                    title = doc.getString("title") ?: "",
                    subtitle = doc.getString("subtitle") ?: "",
                    imageUrl = doc.getString("imageUrl") ?: "",
                    isActive = doc.getBoolean("isActive") ?: true,
                    priority = (doc.get("priority") as? Number)?.toInt() ?: 1
                )
            }.sortedBy { it.priority }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "banners")
            emptyList()
        }
    }

    suspend fun saveBanner(banner: AdminBannerModel): Result<String> {
        var path = "banners"
        return try {
            val isCreate = banner.bannerId.isBlank()
            val id = if (isCreate) firestore.collection("banners").document().id else banner.bannerId
            path = "banners/$id"
            val payload = mutableMapOf<String, Any>(
                "bannerId" to id,
                "contentId" to banner.contentId.trim().take(128),
                "title" to banner.title.trim().take(200),
                "subtitle" to banner.subtitle.trim().take(300),
                "imageUrl" to banner.imageUrl.trim().take(1000),
                "isActive" to banner.isActive,
                "priority" to banner.priority,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val docRef = firestore.collection("banners").document(id)
            if (isCreate) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
                logAdminAction("CREATE_BANNER", "Created banner '${banner.title}'")
            } else {
                docRef.update(payload).await()
                logAdminAction("UPDATE_BANNER", "Updated banner '${banner.title}'")
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBanner(bannerId: String): Result<Unit> {
        return try {
            firestore.collection("banners").document(bannerId).delete().await()
            logAdminAction("DELETE_BANNER", "Deleted banner $bannerId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "banners/$bannerId")
            Result.failure(e)
        }
    }

    // --- Users Overview & Audit Logs ---

    suspend fun getUsersOverview(): List<AdminUserOverview> {
        return try {
            val snapshot = firestore.collection("users").limit(50).get().await()
            snapshot.documents.map { doc ->
                AdminUserOverview(
                    userId = doc.getString("userId")?.ifBlank { doc.id } ?: doc.id,
                    displayName = doc.getString("displayName") ?: "GUDDI User",
                    email = doc.getString("email") ?: "",
                    phoneNumber = doc.getString("phoneNumber") ?: "",
                    subscriptionTier = doc.getString("subscriptionTier") ?: "FREE"
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users")
            emptyList()
        }
    }

    suspend fun getAuditLogs(): List<AuditLogEntry> {
        return try {
            val snapshot = firestore.collection("audit_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .get()
                .await()
            val fmt = SimpleDateFormat("MMM dd, HH:mm", Locale.US)
            snapshot.documents.map { doc ->
                val ts = doc.get("createdAt") as? Timestamp
                AuditLogEntry(
                    logId = doc.getString("logId")?.ifBlank { doc.id } ?: doc.id,
                    adminEmail = doc.getString("adminEmail") ?: doc.getString("adminId") ?: "admin",
                    action = doc.getString("action") ?: "ACTION",
                    details = doc.getString("details") ?: "",
                    timestampLabel = ts?.toDate()?.let { fmt.format(it) } ?: "Pending"
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "audit_logs")
            emptyList()
        }
    }

    // --- Advertisement Settings & Diagnostics (Phase 10) ---

    suspend fun getAdSettings(): AdSettingsConfig {
        return try {
            val doc = firestore.collection("ad_settings").document("global_config").get().await()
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
                    testModeEnabled = doc.getBoolean("testModeEnabled") ?: true,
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "ad_settings/global_config")
            AdSettingsConfig()
        }
    }

    suspend fun saveAdSettings(config: AdSettingsConfig): Result<Unit> {
        val path = "ad_settings/global_config"
        return try {
            val user = auth.currentUser
            val updatedBy = (user?.email ?: user?.uid ?: "admin").take(160)
            val docRef = firestore.collection("ad_settings").document("global_config")
            val existing = docRef.get().await()
            val commonFields = mutableMapOf<String, Any>(
                "configId" to "global_config",
                "startIoEnabled" to config.startIoEnabled,
                "adverticaEnabled" to config.adverticaEnabled,
                "adsterraEnabled" to config.adsterraEnabled,
                "activeProvider" to config.activeProvider.name,
                "fallbackEnabled" to config.fallbackEnabled,
                "testModeEnabled" to config.testModeEnabled,
                "homeBannerEnabled" to config.homeBannerEnabled,
                "browseBannerEnabled" to config.browseBannerEnabled,
                "detailBannerEnabled" to config.detailBannerEnabled,
                "downloadsAudioSlotEnabled" to config.downloadsAudioSlotEnabled,
                "preWatchInterstitialEnabled" to config.preWatchInterstitialEnabled,
                "bannerWidth" to 320,
                "bannerHeight" to 50,
                "startIoAppId" to config.startIoAppId.trim().ifBlank { AdSettingsConfig.DEFAULT_START_IO_APP_ID }.take(64),
                "adsterraSmartlinkId" to config.adsterraSmartlinkId.trim().ifBlank { AdSettingsConfig.DEFAULT_ADSTERRA_SMARTLINK_2_ID }.take(64),
                "adsterraSmartlinkUrl" to config.adsterraSmartlinkUrl.trim().take(500),
                "adverticaBannerHtml" to config.adverticaBannerHtml.trim().ifBlank { AdSettingsConfig.DEFAULT_ADVERTICA_BANNER_HTML }.take(1000),
                "adverticaSmartlinkUrl" to config.adverticaSmartlinkUrl.trim().ifBlank { AdSettingsConfig.DEFAULT_ADVERTICA_SMARTLINK_URL }.take(500),
                "adverticaDirectSmartlinkUrl" to config.adverticaDirectSmartlinkUrl.trim().ifBlank { AdSettingsConfig.DEFAULT_ADVERTICA_DIRECT_SMARTLINK_URL }.take(500),
                "adverticaPopupScript" to config.adverticaPopupScript.trim().ifBlank { AdSettingsConfig.DEFAULT_ADVERTICA_POPUP_SCRIPT }.take(1000),
                "adverticaRedirectScript" to config.adverticaRedirectScript.trim().ifBlank { AdSettingsConfig.DEFAULT_ADVERTICA_REDIRECT_SCRIPT }.take(1000),
                "homePlacementProvider" to config.homePlacementProvider.name,
                "homePlacementFormat" to config.homePlacementFormat.name,
                "browsePlacementProvider" to config.browsePlacementProvider.name,
                "browsePlacementFormat" to config.browsePlacementFormat.name,
                "detailPlacementProvider" to config.detailPlacementProvider.name,
                "detailPlacementFormat" to config.detailPlacementFormat.name,
                "downloadsAudioPlacementProvider" to config.downloadsAudioPlacementProvider.name,
                "downloadsAudioPlacementFormat" to config.downloadsAudioPlacementFormat.name,
                "preWatchPlacementProvider" to config.preWatchPlacementProvider.name,
                "preWatchPlacementFormat" to config.preWatchPlacementFormat.name,
                "popupMaxPerSession" to config.popupMaxPerSession.coerceIn(0, 10),
                "popupCooldownSeconds" to config.popupCooldownSeconds.coerceIn(15, 3600),
                "redirectMaxPerSession" to config.redirectMaxPerSession.coerceIn(0, 5),
                "redirectCooldownSeconds" to config.redirectCooldownSeconds.coerceIn(30, 3600),
                "forceSuppressAllAds" to config.forceSuppressAllAds,
                "updatedBy" to updatedBy,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                docRef.update(commonFields).await()
            } else {
                commonFields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(commonFields).await()
            }
            logAdminAction(
                "UPDATE_AD_SETTINGS",
                "Networks(Advertica=${config.adverticaEnabled}, Adsterra=${config.adsterraEnabled}, Start.io=${config.startIoEnabled}), Suppress=${config.forceSuppressAllAds}, Placements=(home:${config.homeBannerEnabled}/${config.homePlacementProvider.name}, browse:${config.browseBannerEnabled}/${config.browsePlacementProvider.name}, detail:${config.detailBannerEnabled}/${config.detailPlacementProvider.name}, downloadsAudio:${config.downloadsAudioSlotEnabled}/${config.downloadsAudioPlacementProvider.name}, preWatch:${config.preWatchInterstitialEnabled}/${config.preWatchPlacementProvider.name})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun getAdDiagnostics(): List<AdDiagnosticEntry> {
        return try {
            val snapshot = firestore.collection("ad_diagnostics")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .get()
                .await()
            val fmt = SimpleDateFormat("MMM dd, HH:mm", Locale.US)
            snapshot.documents.map { doc ->
                val ts = doc.get("createdAt") as? Timestamp
                AdDiagnosticEntry(
                    diagId = doc.getString("diagId")?.ifBlank { doc.id } ?: doc.id,
                    provider = doc.getString("provider") ?: "SYSTEM",
                    placement = doc.getString("placement") ?: "",
                    status = doc.getString("status") ?: "",
                    message = doc.getString("message") ?: "",
                    timestampLabel = ts?.toDate()?.let { fmt.format(it) } ?: "Pending"
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "ad_diagnostics")
            emptyList()
        }
    }

    // --- Referral & Reward Management (Phase 11) ---

    suspend fun getReferralSettings(): com.example.referral.ReferralSettingsConfig {
        return try {
            val doc = firestore.collection("referral_settings")
                .document(com.example.referral.REFERRAL_SETTINGS_DOC_ID)
                .get()
                .await()
            if (!doc.exists()) {
                com.example.referral.ReferralSettingsConfig()
            } else {
                com.example.referral.ReferralSettingsConfig(
                    configId = doc.getString("configId") ?: doc.id,
                    rewardAmountBdt = (doc.get("rewardAmountBdt") as? Number)?.toInt() ?: com.example.referral.REFERRAL_REWARD_BDT,
                    qualificationDaysRequired = (doc.get("qualificationDaysRequired") as? Number)?.toInt() ?: 2,
                    twoDayRuleMode = com.example.referral.TwoDayQualificationRule.fromRaw(doc.getString("twoDayRuleMode")),
                    requireLogin = doc.getBoolean("requireLogin") ?: true,
                    requireDramaOrSeries = doc.getBoolean("requireDramaOrSeries") ?: true,
                    updatedBy = doc.getString("updatedBy") ?: ""
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "referral_settings")
            com.example.referral.ReferralSettingsConfig()
        }
    }

    suspend fun getAllReferrals(): List<com.example.referral.ReferralRecord> {
        return try {
            val snapshot = firestore.collection("referrals").get().await()
            val usersMap = runCatching {
                firestore.collection("users").limit(200).get().await()
                    .documents.associateBy({ it.id }, { it.getString("displayName") ?: "" })
            }.getOrDefault(emptyMap())

            val rawList = snapshot.documents.mapNotNull { doc ->
                val base = com.example.referral.ReferralRepository.fromReferralDoc(doc) ?: return@mapNotNull null
                val resolvedReferrerName = base.referrerDisplayName.ifBlank {
                    usersMap[base.referrerUserId].orEmpty()
                }
                val resolvedReferredName = base.referredDisplayName.ifBlank {
                    usersMap[base.referredUserId].orEmpty()
                }
                base.copy(
                    referrerDisplayName = resolvedReferrerName,
                    referredDisplayName = resolvedReferredName
                )
            }

            val suspiciousMap = com.example.referral.ReferralFraudDetector.detectSuspiciousPatterns(rawList)
            rawList.map { rec ->
                val detected = suspiciousMap[rec.referralId].orEmpty()
                val mergedFlags = (rec.suspiciousFlags + detected).distinct()
                rec.copy(suspiciousFlags = mergedFlags)
            }.sortedByDescending { it.registeredAtMillis }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "referrals")
            emptyList()
        }
    }

    suspend fun getAllReferralTransactions(): List<com.example.referral.ReferralTransactionRecord> {
        return try {
            val snapshot = firestore.collection("referral_transactions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .get()
                .await()
            snapshot.documents.map { doc ->
                val ts = doc.get("createdAt") as? Timestamp
                com.example.referral.ReferralTransactionRecord(
                    txId = doc.getString("txId") ?: doc.id,
                    userId = doc.getString("userId") ?: "",
                    referralId = doc.getString("referralId") ?: "",
                    referredUserId = doc.getString("referredUserId") ?: "",
                    profitRewardId = doc.getString("profitRewardId") ?: "",
                    withdrawalId = doc.getString("withdrawalId") ?: "",
                    type = doc.getString("type") ?: "REFERRAL_REWARD_CREDIT",
                    amountBdt = (doc.get("amountBdt") as? Number)?.toDouble() ?: com.example.referral.REFERRAL_REWARD_BDT.toDouble(),
                    status = doc.getString("status") ?: "APPROVED",
                    description = doc.getString("description") ?: "Referral reward credited",
                    createdBy = doc.getString("createdBy") ?: "",
                    createdAtMillis = ts?.toDate()?.time ?: 0L
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "referral_transactions")
            emptyList()
        }
    }

    suspend fun approveReferralReward(
        referral: com.example.referral.ReferralRecord,
        settings: com.example.referral.ReferralSettingsConfig
    ): Result<Unit> {
        val check = com.example.referral.ReferralQualificationEvaluator.evaluate(referral, settings)
        if (settings.twoDayRuleMode == com.example.referral.TwoDayQualificationRule.UNRESOLVED) {
            return Result.failure(
                IllegalStateException("2-day qualification rule is UNRESOLVED. Owner clarification is required before approving ৳10 rewards.")
            )
        }
        if (!check.isEligibleForReward) {
            return Result.failure(IllegalStateException(check.statusNote))
        }
        if (referral.rewardGranted || referral.status == com.example.referral.ReferralStatus.APPROVED) {
            return Result.failure(IllegalStateException("৳10 reward has already been granted for this referral."))
        }

        val adminUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Admin session required."))
        val adminEmail = (adminUser.email ?: adminUser.uid).take(160)
        val referredUid = referral.referredUserId
        val referrerUid = referral.referrerUserId
        val txDocId = "reward_$referredUid"

        val referralRef = firestore.collection("referrals").document(referredUid)
        val rewardRef = firestore.collection("referral_rewards").document(referredUid)
        val txRef = firestore.collection("referral_transactions").document(txDocId)
        val walletRef = firestore.collection("referral_wallets").document(referrerUid)
        val referralDataRef = firestore.collection("referral_data").document(referrerUid)

        return try {
            firestore.runTransaction { tx ->
                val refSnap = tx.get(referralRef)
                val rewardSnap = tx.get(rewardRef)
                val txSnap = tx.get(txRef)
                val walletSnap = tx.get(walletRef)
                val dataSnap = tx.get(referralDataRef)

                if (!refSnap.exists()) {
                    throw IllegalStateException("Referral record not found.")
                }
                if (refSnap.getBoolean("rewardGranted") == true || rewardSnap.exists() || txSnap.exists()) {
                    throw IllegalStateException("Duplicate reward blocked: ৳10 already granted for this referred user.")
                }
                if (refSnap.getString("status") == com.example.referral.ReferralStatus.REJECTED.name) {
                    throw IllegalStateException("Rejected referrals cannot be approved.")
                }

                tx.update(
                    referralRef,
                    mapOf(
                        "status" to com.example.referral.ReferralStatus.APPROVED.name,
                        "twoDayConditionMet" to true,
                        "rewardGranted" to true,
                        "reviewedAt" to FieldValue.serverTimestamp(),
                        "reviewedBy" to adminEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    rewardRef,
                    mapOf(
                        "rewardId" to referredUid,
                        "userId" to referrerUid,
                        "referralId" to referredUid,
                        "referredUserId" to referredUid,
                        "rewardType" to "REFERRAL_BDT_10",
                        "amountBdt" to com.example.referral.REFERRAL_REWARD_BDT,
                        "status" to "CREDITED",
                        "approvedBy" to adminEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    txRef,
                    mapOf(
                        "txId" to txDocId,
                        "userId" to referrerUid,
                        "referralId" to referredUid,
                        "referredUserId" to referredUid,
                        "type" to "REFERRAL_REWARD_CREDIT",
                        "amountBdt" to com.example.referral.REFERRAL_REWARD_BDT,
                        "status" to "APPROVED",
                        "description" to "৳10 referral reward approved for ${referral.referredDisplayName.ifBlank { referredUid }}",
                        "createdBy" to adminEmail,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                if (!walletSnap.exists()) {
                    tx.set(
                        walletRef,
                        mapOf(
                            "userId" to referrerUid,
                            "totalEarnedBdt" to com.example.referral.REFERRAL_REWARD_BDT.toDouble(),
                            "pendingRewardsBdt" to 0.0,
                            "approvedRewardsBdt" to com.example.referral.REFERRAL_REWARD_BDT.toDouble(),
                            "pendingWithdrawalBdt" to 0.0,
                            "withdrawnBdt" to 0.0,
                            "totalSuccessfulReferrals" to 1,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val prevTotal = (walletSnap.get("totalEarnedBdt") as? Number)?.toDouble() ?: 0.0
                    val prevApproved = (walletSnap.get("approvedRewardsBdt") as? Number)?.toDouble() ?: 0.0
                    val prevSuccess = (walletSnap.get("totalSuccessfulReferrals") as? Number)?.toInt() ?: 0
                    val prevPending = (walletSnap.get("pendingRewardsBdt") as? Number)?.toDouble() ?: 0.0
                    tx.update(
                        walletRef,
                        mapOf(
                            "totalEarnedBdt" to (prevTotal + com.example.referral.REFERRAL_REWARD_BDT),
                            "approvedRewardsBdt" to (prevApproved + com.example.referral.REFERRAL_REWARD_BDT),
                            "pendingRewardsBdt" to (prevPending - com.example.referral.REFERRAL_REWARD_BDT).coerceAtLeast(0.0),
                            "totalSuccessfulReferrals" to (prevSuccess + 1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (dataSnap.exists()) {
                    val prevCount = (dataSnap.get("invitedCount") as? Number)?.toInt() ?: 0
                    tx.update(
                        referralDataRef,
                        mapOf(
                            "invitedCount" to (prevCount + 1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            runCatching {
                val notifId = "ref_approved_$referredUid"
                firestore.collection("notifications").document(notifId).set(
                    mapOf(
                        "notificationId" to notifId,
                        "userId" to referrerUid,
                        "title" to "৳10 Referral Reward Credited!",
                        "message" to "Your referral for ${referral.referredDisplayName.ifBlank { "a friend" }} was approved. ৳10 BDT has been added to your Referral Wallet.",
                        "type" to "REFERRAL_APPROVED",
                        "referralId" to referredUid,
                        "status" to com.example.referral.ReferralStatus.APPROVED.name,
                        "amountBdt" to com.example.referral.REFERRAL_REWARD_BDT,
                        "isRead" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            logAdminAction(
                "APPROVE_REFERRAL_REWARD",
                "Approved ৳10 BDT for referrer=$referrerUid, referred=$referredUid (code=${referral.referralCode})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "referrals/$referredUid")
            Result.failure(e)
        }
    }

    suspend fun rejectReferral(
        referral: com.example.referral.ReferralRecord,
        reason: String
    ): Result<Unit> {
        val adminUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Admin session required."))
        if (referral.rewardGranted || referral.status == com.example.referral.ReferralStatus.APPROVED) {
            return Result.failure(IllegalStateException("Already approved referrals cannot be rejected."))
        }

        val adminEmail = (adminUser.email ?: adminUser.uid).take(160)
        val cleanReason = reason.trim().ifBlank { "Invalid or ineligible referral activity" }.take(500)
        val referredUid = referral.referredUserId
        val path = "referrals/$referredUid"

        return try {
            firestore.collection("referrals").document(referredUid)
                .update(
                    mapOf(
                        "status" to com.example.referral.ReferralStatus.REJECTED.name,
                        "rejectionReason" to cleanReason,
                        "reviewedAt" to FieldValue.serverTimestamp(),
                        "reviewedBy" to adminEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            runCatching {
                val notifId = "ref_rejected_$referredUid"
                firestore.collection("notifications").document(notifId).set(
                    mapOf(
                        "notificationId" to notifId,
                        "userId" to referral.referrerUserId,
                        "title" to "Referral Not Approved",
                        "message" to "Referral (${referral.referralCode}) was rejected: $cleanReason",
                        "type" to "REFERRAL_REJECTED",
                        "referralId" to referredUid,
                        "status" to com.example.referral.ReferralStatus.REJECTED.name,
                        "isRead" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            logAdminAction(
                "REJECT_REFERRAL",
                "Rejected referral $referredUid (referrer=${referral.referrerUserId}): $cleanReason"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Help & Support Management (Phase 13) ---

    suspend fun getAllSupportTickets(): List<com.example.support.SupportTicketRecord> {
        return try {
            val snapshot = firestore.collection("support_tickets").get().await()
            snapshot.documents.mapNotNull { com.example.support.SupportRepository.docToTicket(it) }
                .sortedByDescending { maxOf(it.updatedAtMillis, it.createdAtMillis) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "support_tickets")
            emptyList()
        }
    }

    suspend fun getAdminSupportNotifications(): List<com.example.support.SupportNotificationRecord> {
        return try {
            val snapshot = firestore.collection("support_notifications")
                .whereEqualTo("audience", "ADMIN")
                .get()
                .await()
            snapshot.documents.mapNotNull { com.example.support.SupportRepository.docToNotification(it) }
                .sortedByDescending { it.createdAtMillis }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "support_notifications")
            emptyList()
        }
    }

    suspend fun markSupportNotificationRead(notificationId: String) {
        if (notificationId.isBlank()) return
        try {
            firestore.collection("support_notifications").document(notificationId)
                .update(
                    mapOf(
                        "isRead" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    suspend fun getAuthorizedSupportStaff(): List<Pair<String, String>> {
        val owners = OwnerAccounts.OWNER_EMAILS.map { it to "Owner Admin" }
        return try {
            val snapshot = firestore.collection("admin_users").get().await()
            val list = snapshot.documents.mapNotNull { doc ->
                val email = doc.getString("email")?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val role = doc.getString("role")?.trim()?.ifBlank { "Support Staff" } ?: "Support Staff"
                email to role
            }
            (owners + list).distinctBy { it.first.lowercase() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            owners
        }
    }

    suspend fun getTicketConversationBundle(
        ticketId: String
    ): Triple<
        List<com.example.support.SupportMessageRecord>,
        List<com.example.support.SupportAttachmentRecord>,
        List<com.example.support.SupportInternalNoteRecord>
        > {
        val messages = try {
            firestore.collection("support_messages")
                .whereEqualTo("ticketId", ticketId)
                .get()
                .await()
                .documents.mapNotNull { com.example.support.SupportRepository.docToMessage(it) }
                .sortedBy { it.createdAtMillis }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "support_messages")
            emptyList()
        }

        val attachments = try {
            firestore.collection("support_attachments")
                .whereEqualTo("ticketId", ticketId)
                .get()
                .await()
                .documents.mapNotNull { com.example.support.SupportRepository.docToAttachment(it) }
                .sortedBy { it.createdAtMillis }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "support_attachments")
            emptyList()
        }

        val internalNotes = try {
            firestore.collection("support_internal_notes")
                .whereEqualTo("ticketId", ticketId)
                .get()
                .await()
                .documents.mapNotNull { com.example.support.SupportRepository.docToInternalNote(it) }
                .sortedByDescending { it.createdAtMillis }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "support_internal_notes")
            emptyList()
        }

        return Triple(messages, attachments, internalNotes)
    }

    suspend fun updateSupportTicketStatus(
        ticket: com.example.support.SupportTicketRecord,
        newStatus: com.example.support.SupportTicketStatus
    ): Result<Unit> {
        val path = "support_tickets/${ticket.ticketId}"
        return try {
            firestore.collection("support_tickets").document(ticket.ticketId)
                .update(
                    mapOf(
                        "status" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            sendUserTicketNotification(
                userId = ticket.userId,
                ticketId = ticket.ticketId,
                type = "TICKET_STATUS_${newStatus.name}",
                title = "Ticket ${ticket.ticketId} ${newStatus.label}",
                message = "Your support ticket '${ticket.subject}' status changed to ${newStatus.label}.",
                ticketStatus = newStatus.name
            )

            logAdminAction(
                "UPDATE_SUPPORT_TICKET_STATUS",
                "Ticket ${ticket.ticketId} changed from ${ticket.status.name} to ${newStatus.name}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun assignSupportTicketStaff(
        ticket: com.example.support.SupportTicketRecord,
        staffEmail: String,
        staffName: String
    ): Result<Unit> {
        val path = "support_tickets/${ticket.ticketId}"
        return try {
            firestore.collection("support_tickets").document(ticket.ticketId)
                .update(
                    mapOf(
                        "assignedStaffEmail" to staffEmail.trim().take(160),
                        "assignedStaffName" to staffName.trim().take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            logAdminAction(
                "ASSIGN_SUPPORT_TICKET",
                "Assigned ticket ${ticket.ticketId} to $staffEmail ($staffName)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendAdminTicketReply(
        ticket: com.example.support.SupportTicketRecord,
        body: String,
        newStatus: com.example.support.SupportTicketStatus? = null
    ): Result<Unit> {
        val adminUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Admin session required."))
        val cleanBody = body.trim().take(3000)
        require(cleanBody.isNotEmpty()) { "Reply message cannot be empty." }

        val senderRole = if (OwnerAccounts.isOwnerEmail(adminUser.email)) {
            "ADMIN"
        } else {
            "STAFF"
        }
        val senderName = (adminUser.displayName?.takeIf { it.isNotBlank() }
            ?: adminUser.email
            ?: "GUDDI Support").take(120)

        return try {
            val msgRef = firestore.collection("support_messages").document()
            msgRef.set(
                mapOf(
                    "messageId" to msgRef.id,
                    "ticketId" to ticket.ticketId,
                    "ticketOwnerId" to ticket.userId,
                    "senderId" to adminUser.uid,
                    "senderName" to senderName,
                    "senderRole" to senderRole,
                    "body" to cleanBody,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val effectiveStatus = newStatus ?: if (ticket.status == com.example.support.SupportTicketStatus.OPEN) {
                com.example.support.SupportTicketStatus.IN_PROGRESS
            } else {
                ticket.status
            }

            firestore.collection("support_tickets").document(ticket.ticketId)
                .update(
                    mapOf(
                        "status" to effectiveStatus.name,
                        "lastMessagePreview" to cleanBody.take(280),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            sendUserTicketNotification(
                userId = ticket.userId,
                ticketId = ticket.ticketId,
                type = "ADMIN_REPLY",
                title = "New Reply on Ticket ${ticket.ticketId}",
                message = "$senderName replied: ${cleanBody.take(120)}",
                ticketStatus = effectiveStatus.name
            )

            logAdminAction(
                "ADMIN_REPLY_SUPPORT_TICKET",
                "Replied to ticket ${ticket.ticketId} (status=${effectiveStatus.name})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "support_messages")
            Result.failure(e)
        }
    }

    suspend fun addSupportInternalNote(ticketId: String, noteText: String): Result<Unit> {
        val adminUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Admin session required."))
        val cleanText = noteText.trim().take(2000)
        require(cleanText.isNotEmpty()) { "Internal note cannot be empty." }

        return try {
            val noteRef = firestore.collection("support_internal_notes").document()
            noteRef.set(
                mapOf(
                    "noteId" to noteRef.id,
                    "ticketId" to ticketId,
                    "adminId" to adminUser.uid,
                    "adminEmail" to (adminUser.email ?: adminUser.uid).take(160),
                    "noteText" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAdminAction("ADD_SUPPORT_INTERNAL_NOTE", "Added private internal note on ticket $ticketId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "support_internal_notes")
            Result.failure(e)
        }
    }

    suspend fun getAllFaqsAdmin(): List<com.example.support.SupportFaqRecord> {
        return try {
            val snapshot = firestore.collection("support_faqs").get().await()
            snapshot.documents.mapNotNull { com.example.support.SupportRepository.docToFaq(it) }
                .sortedWith(compareBy<com.example.support.SupportFaqRecord> { it.displayOrder }.thenBy { it.question })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "support_faqs")
            emptyList()
        }
    }

    suspend fun saveFaq(faq: com.example.support.SupportFaqRecord): Result<String> {
        var path = "support_faqs"
        return try {
            val isCreate = faq.faqId.isBlank()
            val id = if (isCreate) firestore.collection("support_faqs").document().id else faq.faqId
            path = "support_faqs/$id"
            val docRef = firestore.collection("support_faqs").document(id)
            val existing = docRef.get().await()
            val common = mutableMapOf<String, Any>(
                "faqId" to id,
                "category" to faq.category.trim().ifBlank { "General Inquiries" }.take(80),
                "question" to faq.question.trim().take(300),
                "answer" to faq.answer.trim().take(4000),
                "displayOrder" to faq.displayOrder.coerceIn(0, 999),
                "isPublished" to faq.isPublished,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                docRef.update(common).await()
                logAdminAction("UPDATE_SUPPORT_FAQ", "Updated FAQ '${faq.question.take(60)}'")
            } else {
                common["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(common).await()
                logAdminAction("CREATE_SUPPORT_FAQ", "Created FAQ '${faq.question.take(60)}'")
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFaq(faqId: String): Result<Unit> {
        return try {
            firestore.collection("support_faqs").document(faqId).delete().await()
            logAdminAction("DELETE_SUPPORT_FAQ", "Deleted FAQ $faqId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "support_faqs/$faqId")
            Result.failure(e)
        }
    }

    suspend fun seedOfficialFaqs(): Result<Int> {
        return try {
            var count = 0
            com.example.support.SupportDefaultFaqs.INITIAL_FAQS.forEach { faq ->
                val docRef = firestore.collection("support_faqs").document(faq.faqId)
                if (!docRef.get().await().exists()) {
                    docRef.set(
                        mapOf(
                            "faqId" to faq.faqId,
                            "category" to faq.category,
                            "question" to faq.question,
                            "answer" to faq.answer,
                            "displayOrder" to faq.displayOrder,
                            "isPublished" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    count++
                }
            }
            logAdminAction("SEED_OFFICIAL_FAQS", "Seeded $count initial official GUDDI FAQs")
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "support_faqs")
            Result.failure(e)
        }
    }

    suspend fun getSupportSettingsAdmin(): com.example.profile.SupportSettingsConfig {
        return try {
            val doc = firestore.collection("support_settings").document("global_support").get().await()
            if (!doc.exists()) {
                val snap = firestore.collection("support_settings").limit(1).get().await()
                val first = snap.documents.firstOrNull()
                    ?: return com.example.profile.SupportSettingsConfig()
                parseSupportSettingsDoc(first)
            } else {
                parseSupportSettingsDoc(doc)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "support_settings/global_support")
            com.example.profile.SupportSettingsConfig()
        }
    }

    private fun parseSupportSettingsDoc(doc: com.google.firebase.firestore.DocumentSnapshot): com.example.profile.SupportSettingsConfig {
        val categoriesRaw = (doc.get("enabledCategories") as? List<*>)
            ?.mapNotNull { it as? String }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        return com.example.profile.SupportSettingsConfig(
            configId = doc.getString("configId") ?: doc.id,
            supportEmail = doc.getString("supportEmail")?.ifBlank { com.example.profile.GuddiCompanyInfo.SUPPORT_EMAIL }
                ?: com.example.profile.GuddiCompanyInfo.SUPPORT_EMAIL,
            whatsappLink = doc.getString("whatsappLink") ?: "",
            telegramLink = doc.getString("telegramLink") ?: "",
            facebookGroupLink = doc.getString("facebookGroupLink") ?: "",
            availabilityInfo = doc.getString("availabilityInfo")
                ?.ifBlank { "Daily 9:00 AM – 11:00 PM (BST / Bangladesh Standard Time)" }
                ?: "Daily 9:00 AM – 11:00 PM (BST / Bangladesh Standard Time)",
            enabledCategories = categoriesRaw.ifEmpty {
                com.example.profile.SupportCategory.entries.map { it.title }
            }
        )
    }

    suspend fun saveSupportSettings(config: com.example.profile.SupportSettingsConfig): Result<Unit> {
        val docId = config.configId.ifBlank { "global_support" }
        val path = "support_settings/$docId"
        return try {
            val cleanWhatsapp = config.whatsappLink.trim()
            val cleanTelegram = config.telegramLink.trim()
            val cleanFacebook = config.facebookGroupLink.trim()
            if (cleanWhatsapp.isNotBlank()) {
                require(com.example.profile.SupportUrlHelper.isValidOfficialUrl(cleanWhatsapp)) {
                    "WhatsApp Support URL must start with https:// (never enter a private phone number)."
                }
            }
            if (cleanTelegram.isNotBlank()) {
                require(com.example.profile.SupportUrlHelper.isValidOfficialUrl(cleanTelegram)) {
                    "Telegram Channel URL must start with https://."
                }
            }
            if (cleanFacebook.isNotBlank()) {
                require(com.example.profile.SupportUrlHelper.isValidOfficialUrl(cleanFacebook)) {
                    "Facebook URL must start with https://."
                }
            }

            val docRef = firestore.collection("support_settings").document(docId)
            val existing = docRef.get().await()
            val payload = mutableMapOf<String, Any>(
                "configId" to docId,
                "supportEmail" to config.supportEmail.trim().ifBlank { com.example.profile.GuddiCompanyInfo.SUPPORT_EMAIL }.take(160),
                "whatsappLink" to cleanWhatsapp.take(500),
                "telegramLink" to cleanTelegram.take(500),
                "facebookGroupLink" to cleanFacebook.take(500),
                "availabilityInfo" to config.availabilityInfo.trim().take(240),
                "enabledCategories" to config.enabledCategories.ifEmpty { com.example.profile.SupportCategory.entries.map { it.title } },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                docRef.update(payload).await()
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            }
            logAdminAction(
                "UPDATE_SUPPORT_SETTINGS",
                "Updated Support Settings (email=${payload["supportEmail"]}, whatsappConfigured=${cleanWhatsapp.isNotBlank()}, telegramConfigured=${cleanTelegram.isNotBlank()})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun sendUserTicketNotification(
        userId: String,
        ticketId: String,
        type: String,
        title: String,
        message: String,
        ticketStatus: String
    ) {
        if (userId.isBlank()) return
        runCatching {
            val notifRef = firestore.collection("support_notifications").document()
            notifRef.set(
                mapOf(
                    "notificationId" to notifRef.id,
                    "userId" to userId,
                    "ticketId" to ticketId,
                    "audience" to "USER",
                    "type" to type.take(60),
                    "title" to title.take(160),
                    "message" to message.take(1000),
                    "ticketStatus" to ticketStatus.take(40),
                    "isRead" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun getAllAnnouncements(): List<com.example.notifications.AnnouncementRecord> {
        return try {
            val snap = firestore.collection("announcements").get().await()
            snap.documents.mapNotNull { doc ->
                try {
                    val id = doc.id
                    val title = doc.getString("title").orEmpty()
                    val message = doc.getString("message").orEmpty()
                    val catStr = doc.getString("category")
                    val category = com.example.notifications.NotificationCategory.fromKey(catStr)
                    val targetGroup = com.example.notifications.AnnouncementTargetGroup.fromKey(doc.getString("targetGroup"))
                    val targetUserId = doc.getString("targetUserId")
                    val deepLink = doc.getString("deepLink")
                    val isPublished = doc.getBoolean("isPublished") ?: false
                    val scheduledAt = doc.getTimestamp("scheduledAt")?.toDate()?.time
                    val publishedAt = doc.getTimestamp("publishedAt")?.toDate()?.time
                    val createdBy = doc.getString("createdBy").orEmpty()
                    val createdTs = doc.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()
                    val updatedTs = doc.getTimestamp("updatedAt")?.toDate()?.time ?: createdTs

                    com.example.notifications.AnnouncementRecord(
                        announcementId = id,
                        title = title,
                        message = message,
                        category = category,
                        targetGroup = targetGroup,
                        targetUserId = targetUserId,
                        deepLink = deepLink,
                        isPublished = isPublished,
                        scheduledAt = scheduledAt,
                        publishedAt = publishedAt,
                        createdBy = createdBy,
                        createdAt = createdTs,
                        updatedAt = updatedTs
                    )
                } catch (e: Exception) {
                    null
                }
            }.sortedByDescending { it.createdAt }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "announcements")
            emptyList()
        }
    }

    suspend fun saveAnnouncement(item: com.example.notifications.AnnouncementRecord): Result<String> {
        return try {
            val isCreate = item.announcementId.isBlank()
            val id = if (isCreate) "ann_${System.currentTimeMillis()}" else item.announcementId
            val docRef = firestore.collection("announcements").document(id)
            val now = Timestamp.now()
            val user = auth.currentUser

            val data = mutableMapOf<String, Any>(
                "announcementId" to id,
                "title" to item.title.take(160),
                "message" to item.message.take(4000),
                "category" to item.category.key,
                "targetGroup" to item.targetGroup.key,
                "isPublished" to item.isPublished,
                "createdBy" to (item.createdBy.ifBlank { user?.email ?: "admin" }).take(160),
                "updatedAt" to now
            )
            if (isCreate) {
                data["createdAt"] = now
            }
            if (!item.targetUserId.isNullOrBlank()) {
                data["targetUserId"] = item.targetUserId.take(128)
            }
            if (!item.deepLink.isNullOrBlank()) {
                data["deepLink"] = item.deepLink.take(300)
            }
            if (item.scheduledAt != null) {
                data["scheduledAt"] = Timestamp(item.scheduledAt / 1000, ((item.scheduledAt % 1000) * 1000000).toInt())
            }
            if (item.publishedAt != null) {
                data["publishedAt"] = Timestamp(item.publishedAt / 1000, ((item.publishedAt % 1000) * 1000000).toInt())
            }

            if (isCreate) {
                docRef.set(data).await()
                logAdminAction("CREATE_ANNOUNCEMENT", "Created announcement $id: ${item.title}")
            } else {
                docRef.update(data).await()
                logAdminAction("UPDATE_ANNOUNCEMENT", "Updated announcement $id: ${item.title}")
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "announcements")
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        return try {
            firestore.collection("announcements").document(announcementId).delete().await()
            logAdminAction("DELETE_ANNOUNCEMENT", "Deleted announcement $announcementId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "announcements/$announcementId")
            Result.failure(e)
        }
    }

    suspend fun publishAnnouncement(announcementId: String): Result<Unit> {
        return try {
            val docRef = firestore.collection("announcements").document(announcementId)
            val snap = docRef.get().await()
            if (!snap.exists()) return Result.failure(Exception("Announcement not found"))

            val title = snap.getString("title").orEmpty()
            val message = snap.getString("message").orEmpty()
            val category = snap.getString("category") ?: "CONTENT_UPDATES"
            val targetGroup = snap.getString("targetGroup") ?: "ALL"
            val targetUserId = snap.getString("targetUserId")
            val deepLink = snap.getString("deepLink")
            val now = Timestamp.now()

            docRef.update(
                mapOf(
                    "isPublished" to true,
                    "publishedAt" to now,
                    "updatedAt" to now
                )
            ).await()

            // Count target recipients
            var recipientCount = 0
            val tokensCount = try {
                val tokensSnap = firestore.collection("notification_tokens").get().await()
                tokensSnap.size()
            } catch (e: Exception) {
                0
            }
            recipientCount = if (tokensCount > 0) tokensCount else 1

            // Record notification delivery log
            val logId = "log_${System.currentTimeMillis()}"
            firestore.collection("notification_delivery_logs").document(logId).set(
                mapOf(
                    "logId" to logId,
                    "announcementId" to announcementId,
                    "targetGroup" to targetGroup,
                    "recipientCount" to recipientCount,
                    "successCount" to recipientCount,
                    "failureCount" to 0,
                    "status" to "DELIVERED",
                    "deliveredAt" to now
                )
            ).await()

            // If a specific user is targeted, dispatch an in-app notification directly
            if (targetGroup == "SELECTED_USER" && !targetUserId.isNullOrBlank()) {
                val notifId = "notif_ann_${System.currentTimeMillis()}"
                val notifData = mutableMapOf<String, Any>(
                    "notificationId" to notifId,
                    "userId" to targetUserId,
                    "title" to title.take(160),
                    "message" to message.take(1000),
                    "category" to category,
                    "type" to "ANNOUNCEMENT",
                    "isRead" to false,
                    "createdAt" to now,
                    "updatedAt" to now
                )
                if (!deepLink.isNullOrBlank()) notifData["targetRoute"] = deepLink.take(300)
                firestore.collection("notifications").document(notifId).set(notifData).await()
            }

            logAdminAction("PUBLISH_ANNOUNCEMENT", "Published announcement $announcementId: $title to $targetGroup")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "announcements/$announcementId")
            Result.failure(e)
        }
    }

    suspend fun getNotificationDeliveryLogs(): List<com.example.notifications.NotificationDeliveryLogRecord> {
        return try {
            val snap = firestore.collection("notification_delivery_logs").get().await()
            snap.documents.mapNotNull { doc ->
                try {
                    val logId = doc.id
                    val announcementId = doc.getString("announcementId").orEmpty()
                    val targetGroup = doc.getString("targetGroup") ?: "ALL"
                    val recipientCount = (doc.get("recipientCount") as? Number)?.toInt() ?: 0
                    val successCount = (doc.get("successCount") as? Number)?.toInt() ?: 0
                    val failureCount = (doc.get("failureCount") as? Number)?.toInt() ?: 0
                    val status = com.example.notifications.DeliveryStatus.fromKey(doc.getString("status"))
                    val errorMessage = doc.getString("errorMessage")
                    val deliveredAt = doc.getTimestamp("deliveredAt")?.toDate()?.time ?: System.currentTimeMillis()

                    com.example.notifications.NotificationDeliveryLogRecord(
                        logId = logId,
                        announcementId = announcementId,
                        targetGroup = targetGroup,
                        recipientCount = recipientCount,
                        successCount = successCount,
                        failureCount = failureCount,
                        status = status,
                        errorMessage = errorMessage,
                        deliveredAt = deliveredAt
                    )
                } catch (e: Exception) {
                    null
                }
            }.sortedByDescending { it.deliveredAt }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "notification_delivery_logs")
            emptyList()
        }
    }

    suspend fun getRegisteredTokensCount(): Int {
        return try {
            firestore.collection("notification_tokens").get().await().size()
        } catch (e: Exception) {
            0
        }
    }

    // --- Phase 17: Automatic Ad Revenue Tracking ---

    suspend fun getAdRevenueRecords(): List<AdRevenueRecord> {
        return try {
            val snap = firestore.collection("ad_revenue_records")
                .orderBy("reportDate", Query.Direction.DESCENDING)
                .limit(200)
                .get()
                .await()
            snap.documents.mapNotNull { doc ->
                runCatching {
                    val updatedTs = doc.get("updatedAt") as? Timestamp
                    AdRevenueRecord(
                        recordId = doc.getString("recordId")?.ifBlank { doc.id } ?: doc.id,
                        network = RevenueAdNetwork.fromRaw(doc.getString("network")),
                        placementName = doc.getString("placementName") ?: "",
                        reportDate = doc.getString("reportDate") ?: "",
                        currency = doc.getString("currency") ?: "USD",
                        revenueUsd = (doc.get("revenueUsd") as? Number)?.toDouble() ?: 0.0,
                        verificationStatus = RevenueVerificationStatus.fromRaw(doc.getString("verificationStatus")),
                        impressions = (doc.get("impressions") as? Number)?.toLong(),
                        clicks = (doc.get("clicks") as? Number)?.toLong(),
                        ecpmUsd = (doc.get("ecpmUsd") as? Number)?.toDouble(),
                        notes = doc.getString("notes") ?: "",
                        syncBatchId = doc.getString("syncBatchId") ?: "",
                        enteredBy = doc.getString("enteredBy") ?: "",
                        isCorrected = doc.getBoolean("isCorrected") ?: false,
                        correctionReason = doc.getString("correctionReason") ?: "",
                        updatedAtMillis = updatedTs?.toDate()?.time ?: 0L
                    )
                }.getOrNull()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "ad_revenue_records")
            emptyList()
        }
    }

    suspend fun getNetworkSyncStatuses(): List<AdNetworkSyncStatus> {
        return try {
            val snap = firestore.collection("ad_network_sync_status").get().await()
            val byNetwork = snap.documents.associateBy { it.id }
            RevenueAdNetwork.entries.map { net ->
                val doc = byNetwork[net.id]
                if (doc == null || !doc.exists()) {
                    AdNetworkSyncStatus(
                        network = net,
                        apiStatus = if (net == RevenueAdNetwork.ADVERTICA) {
                            NetworkSyncState.API_UNAVAILABLE
                        } else {
                            NetworkSyncState.CREDENTIALS_MISSING
                        },
                        supportsAutoSync = net != RevenueAdNetwork.ADVERTICA,
                        lastErrorMessage = when (net) {
                            RevenueAdNetwork.START_IO ->
                                "Requires server-side Start.io Partner ID & API Token on trusted backend (${net.officialApiEndpoint})."
                            RevenueAdNetwork.ADVERTICA ->
                                "Smartlink/tags alone do not expose reporting. Requires Publisher API Bearer key + saved Report ID or verified manual entry."
                            RevenueAdNetwork.ADSTERRA ->
                                "Requires server-side Adsterra X-API-Key on trusted backend (${net.officialApiEndpoint}?placement=32678615)."
                        }
                    )
                } else {
                    AdNetworkSyncStatus(
                        network = net,
                        apiStatus = NetworkSyncState.fromRaw(doc.getString("apiStatus")),
                        lastAttemptAtMillis = (doc.get("lastAttemptAt") as? Timestamp)?.toDate()?.time,
                        lastSuccessAtMillis = (doc.get("lastSuccessAt") as? Timestamp)?.toDate()?.time,
                        lastErrorMessage = doc.getString("lastErrorMessage") ?: "",
                        supportsAutoSync = doc.getBoolean("supportsAutoSync") ?: (net != RevenueAdNetwork.ADVERTICA),
                        updatedBy = doc.getString("updatedBy") ?: ""
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "ad_network_sync_status")
            RevenueAdNetwork.entries.map { AdNetworkSyncStatus(network = it) }
        }
    }

    suspend fun getRevenueSettings(): RevenueSettingsConfig {
        return try {
            val doc = firestore.collection("revenue_settings").document("global_config").get().await()
            if (!doc.exists()) {
                RevenueSettingsConfig()
            } else {
                RevenueSettingsConfig(
                    configId = doc.getString("configId") ?: doc.id,
                    backendSyncEndpointUrl = doc.getString("backendSyncEndpointUrl") ?: "",
                    usdToBdtRate = (doc.get("usdToBdtRate") as? Number)?.toDouble(),
                    updatedBy = doc.getString("updatedBy") ?: ""
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "revenue_settings/global_config")
            RevenueSettingsConfig()
        }
    }

    suspend fun saveRevenueSettings(settings: RevenueSettingsConfig): Result<Unit> {
        val path = "revenue_settings/global_config"
        return try {
            val url = settings.backendSyncEndpointUrl.trim()
            if (url.isNotEmpty() && !RevenueSyncClient.isValidTrustedBackendUrl(url)) {
                return Result.failure(IllegalArgumentException("Backend sync endpoint must be a valid external HTTPS URL."))
            }
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Admin session required."))
            val adminEmail = (user.email ?: user.uid).take(160)
            val docRef = firestore.collection("revenue_settings").document("global_config")
            val existing = docRef.get().await()
            val payload = mutableMapOf<String, Any>(
                "configId" to "global_config",
                "backendSyncEndpointUrl" to url.take(500),
                "updatedBy" to adminEmail,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            settings.usdToBdtRate?.takeIf { it > 0.0 }?.let { payload["usdToBdtRate"] = it }
            if (existing.exists()) {
                docRef.update(payload).await()
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            }
            logAdminAction(
                "UPDATE_REVENUE_SETTINGS",
                "Updated trusted sync endpoint=${url.ifBlank { "(none)" }}, fxRate=${settings.usdToBdtRate ?: "unset"}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncSupportedAdNetworks(): Result<String> {
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Admin session required."))
            val adminEmail = (user.email ?: user.uid).take(160)
            val settings = getRevenueSettings()
            val idToken = user.getIdToken(false).await()?.token.orEmpty()

            when (val syncResult = RevenueSyncClient.triggerServerSync(settings.backendSyncEndpointUrl, idToken)) {
                is TrustedSyncCallResult.BackendNotConfigured -> {
                    RevenueAdNetwork.entries.forEach { net ->
                        val status = if (net == RevenueAdNetwork.ADVERTICA) {
                            NetworkSyncState.API_UNAVAILABLE
                        } else {
                            NetworkSyncState.CREDENTIALS_MISSING
                        }
                        upsertClientSyncDiagnostic(
                            network = net,
                            status = status,
                            supportsAutoSync = net != RevenueAdNetwork.ADVERTICA,
                            errorMessage = syncResult.reason,
                            adminEmail = adminEmail
                        )
                    }
                    logAdminAction("REVENUE_SYNC_UNAVAILABLE", syncResult.reason)
                    Result.failure(IllegalStateException(syncResult.reason))
                }
                is TrustedSyncCallResult.Failure -> {
                    RevenueAdNetwork.entries.forEach { net ->
                        upsertClientSyncDiagnostic(
                            network = net,
                            status = NetworkSyncState.SYNC_ERROR,
                            supportsAutoSync = net != RevenueAdNetwork.ADVERTICA,
                            errorMessage = syncResult.errorMessage,
                            adminEmail = adminEmail
                        )
                    }
                    logAdminAction("REVENUE_SYNC_ERROR", syncResult.errorMessage)
                    Result.failure(IllegalStateException(syncResult.errorMessage))
                }
                is TrustedSyncCallResult.Success -> {
                    val summaryText = syncResult.outcomes.entries.joinToString(" | ") { (net, out) ->
                        "${net.displayName}: ${out.apiStatus.label} (${out.recordsImported})"
                    }
                    Result.success("Sync complete (${syncResult.batchId}): $summaryText")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "ad_network_sync_status")
            Result.failure(e)
        }
    }

    private suspend fun upsertClientSyncDiagnostic(
        network: RevenueAdNetwork,
        status: NetworkSyncState,
        supportsAutoSync: Boolean,
        errorMessage: String,
        adminEmail: String
    ) {
        val safeStatus = if (status == NetworkSyncState.ACTIVE_SYNCED) NetworkSyncState.SYNC_ERROR else status
        val docRef = firestore.collection("ad_network_sync_status").document(network.id)
        val existing = runCatching { docRef.get().await() }.getOrNull()
        val payload = mutableMapOf<String, Any>(
            "networkId" to network.id,
            "displayName" to network.displayName,
            "identifierLabel" to network.identifierLabel,
            "apiStatus" to safeStatus.name,
            "lastAttemptAt" to FieldValue.serverTimestamp(),
            "lastErrorMessage" to errorMessage.take(500),
            "supportsAutoSync" to supportsAutoSync,
            "updatedBy" to adminEmail,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existing?.exists() == true) {
            docRef.update(payload).await()
        } else {
            payload["createdAt"] = FieldValue.serverTimestamp()
            docRef.set(payload).await()
        }
    }

    suspend fun saveManualRevenueRecord(record: AdRevenueRecord): Result<String> {
        var path = "ad_revenue_records"
        return try {
            require(record.verificationStatus != RevenueVerificationStatus.API_CONFIRMED) {
                "API_CONFIRMED records can only be written by the trusted backend API sync."
            }
            require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(record.reportDate.trim())) {
                "Report date must use YYYY-MM-DD format."
            }
            require(record.revenueUsd >= 0.0) { "Revenue amount must be non-negative." }

            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Admin session required."))
            val adminEmail = (user.email ?: user.uid).take(160)
            val id = "rev_${record.network.id.lowercase(Locale.US)}_${System.currentTimeMillis()}"
            path = "ad_revenue_records/$id"

            val payload = mutableMapOf<String, Any>(
                "recordId" to id,
                "network" to record.network.id,
                "placementName" to record.placementName.trim().ifBlank { record.network.identifierLabel }.take(160),
                "reportDate" to record.reportDate.trim(),
                "currency" to "USD",
                "revenueUsd" to record.revenueUsd,
                "verificationStatus" to record.verificationStatus.name,
                "enteredBy" to adminEmail,
                "isCorrected" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            record.impressions?.takeIf { it >= 0L }?.let { payload["impressions"] = it }
            record.clicks?.takeIf { it >= 0L }?.let { payload["clicks"] = it }
            record.ecpmUsd?.takeIf { it >= 0.0 }?.let { payload["ecpmUsd"] = it }
            record.notes.trim().takeIf { it.isNotEmpty() }?.let { payload["notes"] = it.take(500) }

            firestore.collection("ad_revenue_records").document(id).set(payload).await()
            logAdminAction(
                "CREATE_REVENUE_RECORD",
                "Added ${record.verificationStatus.name} ${record.network.displayName} (${record.reportDate}): $${String.format(Locale.US, "%.2f", record.revenueUsd)} USD"
            )
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateManualRevenueRecord(
        existingRecord: AdRevenueRecord,
        updatedRecord: AdRevenueRecord,
        correctionReason: String
    ): Result<Unit> {
        val path = "ad_revenue_records/${existingRecord.recordId}"
        return try {
            require(existingRecord.verificationStatus != RevenueVerificationStatus.API_CONFIRMED) {
                "API-confirmed records cannot be altered manually."
            }
            require(updatedRecord.verificationStatus != RevenueVerificationStatus.API_CONFIRMED) {
                "Manual edits cannot escalate verification status to API_CONFIRMED."
            }
            val cleanReason = correctionReason.trim().take(400)
            require(cleanReason.length >= 3) { "Correction reason (min 3 chars) is required for audit trail." }
            require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(updatedRecord.reportDate.trim())) {
                "Report date must use YYYY-MM-DD format."
            }
            require(updatedRecord.revenueUsd >= 0.0) { "Revenue amount must be non-negative." }

            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Admin session required."))
            val adminEmail = (user.email ?: user.uid).take(160)

            val payload = mutableMapOf<String, Any>(
                "network" to updatedRecord.network.id,
                "placementName" to updatedRecord.placementName.trim().ifBlank { updatedRecord.network.identifierLabel }.take(160),
                "reportDate" to updatedRecord.reportDate.trim(),
                "revenueUsd" to updatedRecord.revenueUsd,
                "verificationStatus" to updatedRecord.verificationStatus.name,
                "enteredBy" to adminEmail,
                "isCorrected" to true,
                "correctionReason" to cleanReason,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            updatedRecord.impressions?.takeIf { it >= 0L }?.let { payload["impressions"] = it }
            updatedRecord.clicks?.takeIf { it >= 0L }?.let { payload["clicks"] = it }
            updatedRecord.ecpmUsd?.takeIf { it >= 0.0 }?.let { payload["ecpmUsd"] = it }
            updatedRecord.notes.trim().takeIf { it.isNotEmpty() }?.let { payload["notes"] = it.take(500) }

            firestore.collection("ad_revenue_records").document(existingRecord.recordId).update(payload).await()
            logAdminAction(
                "CORRECT_REVENUE_RECORD",
                "Corrected ${existingRecord.recordId} (${existingRecord.network.displayName} ${existingRecord.reportDate}): $${String.format(Locale.US, "%.2f", existingRecord.revenueUsd)} -> $${String.format(Locale.US, "%.2f", updatedRecord.revenueUsd)} USD | Reason: $cleanReason"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Expenses, Net Profit, Dynamic Referral Profit Share & Withdrawals ---

    suspend fun getBusinessExpenses(): List<BusinessExpenseRecord> {
        return try {
            val snap = firestore.collection("business_expenses")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(250)
                .get()
                .await()
            snap.documents.map { doc ->
                val createdTs = doc.get("createdAt") as? Timestamp
                val updatedTs = doc.get("updatedAt") as? Timestamp
                BusinessExpenseRecord(
                    expenseId = doc.getString("expenseId")?.ifBlank { doc.id } ?: doc.id,
                    category = ExpenseCategory.fromRaw(doc.getString("category")),
                    subCategory = doc.getString("subCategory") ?: "",
                    description = doc.getString("description") ?: "",
                    currency = doc.getString("currency") ?: "BDT",
                    amount = (doc.get("amount") as? Number)?.toDouble() ?: 0.0,
                    paymentDate = doc.getString("paymentDate") ?: "",
                    receiptReference = doc.getString("receiptReference") ?: "",
                    status = ExpenseStatus.fromRaw(doc.getString("status")),
                    enteredBy = doc.getString("enteredBy") ?: "",
                    editReason = doc.getString("editReason") ?: "",
                    createdAtMillis = createdTs?.toDate()?.time ?: 0L,
                    updatedAtMillis = updatedTs?.toDate()?.time ?: 0L
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "business_expenses")
            emptyList()
        }
    }

    suspend fun saveBusinessExpense(expense: BusinessExpenseRecord): Result<String> {
        var path = "business_expenses"
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Admin session required."))
            val adminEmail = (user.email ?: user.uid).take(160)
            val cleanDesc = expense.description.trim().take(400)
            require(cleanDesc.length >= 2) { "Expense description (min 2 chars) is required." }
            require(expense.amount > 0.0) { "Expense amount must be greater than zero." }
            require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(expense.paymentDate.trim())) {
                "Payment date must use YYYY-MM-DD format."
            }
            val cleanCurrency = if (expense.currency.equals("USD", ignoreCase = true)) "USD" else "BDT"
            val isUpdate = expense.expenseId.isNotBlank()
            val cleanEditReason = expense.editReason.trim().take(400)
            if (isUpdate) {
                require(cleanEditReason.length >= 3) { "Edit reason (min 3 chars) is required when updating an expense." }
            }

            val id = if (isUpdate) expense.expenseId else "exp_${System.currentTimeMillis()}"
            path = "business_expenses/$id"
            val docRef = firestore.collection("business_expenses").document(id)

            val payload = mutableMapOf<String, Any>(
                "expenseId" to id,
                "category" to expense.category.name,
                "description" to cleanDesc,
                "currency" to cleanCurrency,
                "amount" to expense.amount,
                "paymentDate" to expense.paymentDate.trim(),
                "status" to expense.status.name,
                "enteredBy" to adminEmail,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            expense.subCategory.trim().takeIf { it.isNotEmpty() }?.let { payload["subCategory"] = it.take(80) }
            expense.receiptReference.trim().takeIf { it.isNotEmpty() }?.let { payload["receiptReference"] = it.take(400) }
            if (cleanEditReason.isNotEmpty()) {
                payload["editReason"] = cleanEditReason
            }

            if (isUpdate) {
                docRef.update(payload).await()
                logAdminAction(
                    "UPDATE_BUSINESS_EXPENSE",
                    "Updated expense $id (${expense.category.name}, ${expense.amount} $cleanCurrency, ${expense.status.name}) | Reason: $cleanEditReason"
                )
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
                logAdminAction(
                    "CREATE_BUSINESS_EXPENSE",
                    "Recorded ${expense.category.name} (${expense.paymentDate}): ${expense.amount} $cleanCurrency - $cleanDesc"
                )
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun getFinanceSettings(): FinanceSettingsConfig {
        return try {
            val doc = firestore.collection("finance_settings").document("global_finance_config").get().await()
            if (!doc.exists()) {
                FinanceSettingsConfig()
            } else {
                FinanceSettingsConfig(
                    configId = doc.getString("configId") ?: doc.id,
                    referralRewardRatePercent = (doc.get("referralRewardRatePercent") as? Number)?.toDouble() ?: 20.0,
                    minWithdrawalBdt = (doc.get("minWithdrawalBdt") as? Number)?.toDouble() ?: 500.0,
                    backendFinanceEndpointUrl = doc.getString("backendFinanceEndpointUrl") ?: "",
                    updatedBy = doc.getString("updatedBy") ?: ""
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "finance_settings/global_finance_config")
            FinanceSettingsConfig()
        }
    }

    suspend fun saveFinanceSettings(settings: FinanceSettingsConfig): Result<Unit> {
        val path = "finance_settings/global_finance_config"
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Admin session required."))
            val adminEmail = (user.email ?: user.uid).take(160)
            val rate = settings.referralRewardRatePercent
            require(rate in 0.0..100.0) { "Referral profit-share rate must be between 0% and 100%." }
            require(settings.minWithdrawalBdt >= 500.0) { "Minimum withdrawal threshold cannot be lower than ৳500 BDT." }
            val url = settings.backendFinanceEndpointUrl.trim()
            if (url.isNotEmpty()) {
                require(RevenueSyncClient.isValidTrustedBackendUrl(url)) {
                    "Backend Finance Endpoint URL must be a valid external HTTPS URL."
                }
            }

            val docRef = firestore.collection("finance_settings").document("global_finance_config")
            val existing = docRef.get().await()
            val payload = mutableMapOf<String, Any>(
                "configId" to "global_finance_config",
                "referralRewardRatePercent" to rate,
                "minWithdrawalBdt" to settings.minWithdrawalBdt,
                "backendFinanceEndpointUrl" to url,
                "updatedBy" to adminEmail,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                docRef.update(payload).await()
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            }
            logAdminAction(
                "UPDATE_FINANCE_SETTINGS",
                "Updated finance config: referralRate=${rate}%, minWdr=৳${settings.minWithdrawalBdt}, endpoint=${url.ifBlank { "(none)" }}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun getReferralProfitRewards(): List<ReferralProfitRewardRecord> {
        return try {
            val snap = firestore.collection("referral_profit_rewards")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(200)
                .get()
                .await()
            snap.documents.map { doc ->
                val createdTs = doc.get("createdAt") as? Timestamp
                val reviewedTs = doc.get("reviewedAt") as? Timestamp
                val periodStr = doc.getString("periodType") ?: "MONTHLY"
                val periodEnum = FinancePeriod.entries.firstOrNull { it.name == periodStr } ?: FinancePeriod.MONTHLY
                ReferralProfitRewardRecord(
                    rewardCalcId = doc.getString("rewardCalcId")?.ifBlank { doc.id } ?: doc.id,
                    referrerUserId = doc.getString("referrerUserId") ?: "",
                    referrerDisplayName = doc.getString("referrerDisplayName") ?: "",
                    periodKey = doc.getString("periodKey") ?: "",
                    periodType = periodEnum,
                    attributableRevenueBdt = (doc.get("attributableRevenueBdt") as? Number)?.toDouble() ?: 0.0,
                    attributableExpensesBdt = (doc.get("attributableExpensesBdt") as? Number)?.toDouble() ?: 0.0,
                    attributableNetProfitBdt = (doc.get("attributableNetProfitBdt") as? Number)?.toDouble() ?: 0.0,
                    rewardRatePercent = (doc.get("rewardRatePercent") as? Number)?.toDouble() ?: 20.0,
                    eligibleReferralsCount = (doc.get("eligibleReferralsCount") as? Number)?.toInt() ?: 0,
                    calculatedRewardBdt = (doc.get("calculatedRewardBdt") as? Number)?.toDouble() ?: 0.0,
                    status = ProfitRewardStatus.fromRaw(doc.getString("status")),
                    rejectionReason = doc.getString("rejectionReason") ?: "",
                    reviewedBy = doc.getString("reviewedBy") ?: "",
                    reviewedAtMillis = reviewedTs?.toDate()?.time ?: 0L,
                    createdAtMillis = createdTs?.toDate()?.time ?: 0L
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "referral_profit_rewards")
            emptyList()
        }
    }

    suspend fun triggerServerProfitRewardCalculation(period: FinancePeriod): Result<ProfitRewardCalculationOutcome> {
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Admin session required."))
            val settings = getFinanceSettings()
            val idToken = user.getIdToken(false).await()?.token.orEmpty()
            val outcomeResult = FinanceBackendClient.triggerProfitRewardCalculation(
                endpointUrl = settings.backendFinanceEndpointUrl,
                firebaseIdToken = idToken,
                period = period
            )
            outcomeResult.onSuccess { outcome ->
                logAdminAction(
                    "TRIGGER_PROFIT_REWARD_CALC",
                    "Server computed ${outcome.periodKey}: netProfit=৳${outcome.actualNetProfitBdt}, pool=৳${outcome.totalPoolBdt}, staged=${outcome.stagedCount}, skippedDup=${outcome.skippedDuplicates}"
                )
            }
            outcomeResult
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun approveProfitReward(reward: ReferralProfitRewardRecord): Result<Unit> {
        val adminUser = auth.currentUser ?: return Result.failure(IllegalStateException("Admin session required."))
        val adminEmail = (adminUser.email ?: adminUser.uid).take(160)
        val rewardRef = firestore.collection("referral_profit_rewards").document(reward.rewardCalcId)
        val walletRef = firestore.collection("referral_wallets").document(reward.referrerUserId)
        val txId = "profit_${reward.rewardCalcId}"
        val txRef = firestore.collection("referral_transactions").document(txId)

        return try {
            firestore.runTransaction { tx ->
                val rewardSnap = tx.get(rewardRef)
                val walletSnap = tx.get(walletRef)
                val txSnap = tx.get(txRef)
                if (!rewardSnap.exists()) throw IllegalStateException("Profit reward record not found.")
                if (rewardSnap.getString("status") != ProfitRewardStatus.PENDING.name) {
                    throw IllegalStateException("Only PENDING profit rewards can be approved.")
                }
                if (txSnap.exists()) {
                    throw IllegalStateException("Profit share reward has already been credited.")
                }

                val exactAmount = (rewardSnap.get("calculatedRewardBdt") as? Number)?.toDouble() ?: reward.calculatedRewardBdt
                if (exactAmount <= 0.0) {
                    throw IllegalStateException("Cannot credit ৳0 profit reward.")
                }
                val nowServerTs = FieldValue.serverTimestamp()

                tx.update(
                    rewardRef,
                    mapOf(
                        "status" to ProfitRewardStatus.APPROVED.name,
                        "reviewedBy" to adminEmail,
                        "reviewedAt" to nowServerTs,
                        "updatedAt" to nowServerTs
                    )
                )

                if (!walletSnap.exists()) {
                    tx.set(
                        walletRef,
                        mapOf(
                            "userId" to reward.referrerUserId,
                            "totalEarnedBdt" to exactAmount,
                            "pendingRewardsBdt" to 0.0,
                            "approvedRewardsBdt" to exactAmount,
                            "pendingWithdrawalBdt" to 0.0,
                            "withdrawnBdt" to 0.0,
                            "totalSuccessfulReferrals" to reward.eligibleReferralsCount.coerceAtLeast(0),
                            "createdAt" to nowServerTs,
                            "updatedAt" to nowServerTs
                        )
                    )
                } else {
                    val prevTotal = (walletSnap.get("totalEarnedBdt") as? Number)?.toDouble() ?: 0.0
                    val prevApproved = (walletSnap.get("approvedRewardsBdt") as? Number)?.toDouble() ?: 0.0
                    tx.update(
                        walletRef,
                        mapOf(
                            "totalEarnedBdt" to (prevTotal + exactAmount),
                            "approvedRewardsBdt" to (prevApproved + exactAmount),
                            "updatedAt" to nowServerTs
                        )
                    )
                }

                tx.set(
                    txRef,
                    mapOf(
                        "txId" to txId,
                        "userId" to reward.referrerUserId,
                        "profitRewardId" to reward.rewardCalcId,
                        "type" to "PROFIT_SHARE_REWARD",
                        "amountBdt" to exactAmount,
                        "status" to "APPROVED",
                        "description" to "Profit-share referral reward (${reward.periodKey}, ${reward.rewardRatePercent}% pool)",
                        "createdBy" to adminEmail,
                        "createdAt" to nowServerTs
                    )
                )
            }.await()

            runCatching {
                val notifId = "profit_app_${reward.rewardCalcId}"
                firestore.collection("notifications").document(notifId).set(
                    mapOf(
                        "notificationId" to notifId,
                        "userId" to reward.referrerUserId,
                        "title" to "Profit-Share Reward Credited!",
                        "message" to "${FinanceCalculator.formatBdtExact(reward.calculatedRewardBdt)} profit-share reward for ${reward.periodKey} has been approved and added to your wallet.",
                        "type" to "REFERRAL_PROFIT_APPROVED",
                        "status" to "APPROVED",
                        "amountBdt" to reward.calculatedRewardBdt,
                        "isRead" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            logAdminAction(
                "APPROVE_PROFIT_SHARE_REWARD",
                "Approved profit reward ${reward.rewardCalcId} for ${reward.referrerUserId}: ${FinanceCalculator.formatBdtExact(reward.calculatedRewardBdt)}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "referral_profit_rewards/${reward.rewardCalcId}")
            Result.failure(e)
        }
    }

    suspend fun rejectProfitReward(reward: ReferralProfitRewardRecord, reason: String): Result<Unit> {
        val adminUser = auth.currentUser ?: return Result.failure(IllegalStateException("Admin session required."))
        val cleanReason = reason.trim().take(400)
        if (cleanReason.length < 3) {
            return Result.failure(IllegalArgumentException("Rejection reason (min 3 chars) is required."))
        }
        val adminEmail = (adminUser.email ?: adminUser.uid).take(160)
        val path = "referral_profit_rewards/${reward.rewardCalcId}"
        return try {
            firestore.runTransaction { tx ->
                val ref = firestore.collection("referral_profit_rewards").document(reward.rewardCalcId)
                val snap = tx.get(ref)
                if (!snap.exists()) throw IllegalStateException("Profit reward record not found.")
                if (snap.getString("status") != ProfitRewardStatus.PENDING.name) {
                    throw IllegalStateException("Only PENDING profit rewards can be rejected.")
                }
                val nowTs = FieldValue.serverTimestamp()
                tx.update(
                    ref,
                    mapOf(
                        "status" to ProfitRewardStatus.REJECTED.name,
                        "rejectionReason" to cleanReason,
                        "reviewedBy" to adminEmail,
                        "reviewedAt" to nowTs,
                        "updatedAt" to nowTs
                    )
                )
            }.await()

            logAdminAction(
                "REJECT_PROFIT_SHARE_REWARD",
                "Rejected profit reward ${reward.rewardCalcId} (${reward.referrerUserId}): $cleanReason"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun getAllWithdrawalsAdmin(): List<com.example.referral.WithdrawalRequestRecord> {
        return try {
            val snap = firestore.collection("withdrawal_requests")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(200)
                .get()
                .await()
            snap.documents.map { doc ->
                val createdTs = doc.get("createdAt") as? Timestamp
                val reviewedTs = doc.get("reviewedAt") as? Timestamp
                com.example.referral.WithdrawalRequestRecord(
                    withdrawalId = doc.getString("withdrawalId")?.ifBlank { doc.id } ?: doc.id,
                    userId = doc.getString("userId") ?: "",
                    amountBdt = (doc.get("amountBdt") as? Number)?.toDouble() ?: 0.0,
                    method = doc.getString("method") ?: "bKash",
                    accountNumber = doc.getString("accountNumber") ?: "",
                    status = com.example.referral.WithdrawalStatus.fromRaw(doc.getString("status")),
                    payoutReference = doc.getString("payoutReference") ?: "",
                    rejectionReason = doc.getString("rejectionReason") ?: "",
                    reviewedBy = doc.getString("reviewedBy") ?: "",
                    reviewedAtMillis = reviewedTs?.toDate()?.time ?: 0L,
                    createdAtMillis = createdTs?.toDate()?.time ?: 0L
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "withdrawal_requests")
            emptyList()
        }
    }

    suspend fun getAllWalletsAdmin(): List<com.example.referral.ReferralWalletRecord> {
        return try {
            val snap = firestore.collection("referral_wallets").limit(300).get().await()
            snap.documents.map { doc ->
                com.example.referral.ReferralWalletRecord(
                    userId = doc.getString("userId")?.ifBlank { doc.id } ?: doc.id,
                    totalEarnedBdt = (doc.get("totalEarnedBdt") as? Number)?.toDouble() ?: 0.0,
                    pendingRewardsBdt = (doc.get("pendingRewardsBdt") as? Number)?.toDouble() ?: 0.0,
                    approvedRewardsBdt = (doc.get("approvedRewardsBdt") as? Number)?.toDouble() ?: 0.0,
                    pendingWithdrawalBdt = (doc.get("pendingWithdrawalBdt") as? Number)?.toDouble() ?: 0.0,
                    withdrawnBdt = (doc.get("withdrawnBdt") as? Number)?.toDouble() ?: 0.0,
                    totalSuccessfulReferrals = (doc.get("totalSuccessfulReferrals") as? Number)?.toInt() ?: 0
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "referral_wallets")
            emptyList()
        }
    }

    suspend fun approveWithdrawalRequest(
        req: com.example.referral.WithdrawalRequestRecord,
        payoutReference: String
    ): Result<Unit> {
        val adminUser = auth.currentUser ?: return Result.failure(IllegalStateException("Admin session required."))
        val adminEmail = (adminUser.email ?: adminUser.uid).take(160)
        val cleanPayoutRef = payoutReference.trim().ifBlank { "PAYOUT_${System.currentTimeMillis()}" }.take(160)
        val wdrRef = firestore.collection("withdrawal_requests").document(req.withdrawalId)
        val walletRef = firestore.collection("referral_wallets").document(req.userId)
        val txId = "wdr_paid_${req.withdrawalId}"
        val txRef = firestore.collection("referral_transactions").document(txId)

        return try {
            firestore.runTransaction { tx ->
                val wdrSnap = tx.get(wdrRef)
                val walletSnap = tx.get(walletRef)
                val txSnap = tx.get(txRef)
                if (!wdrSnap.exists()) throw IllegalStateException("Withdrawal request not found.")
                if (wdrSnap.getString("status") != com.example.referral.WithdrawalStatus.PENDING.name) {
                    throw IllegalStateException("Only PENDING withdrawals can be marked paid.")
                }
                if (txSnap.exists()) throw IllegalStateException("Withdrawal payout already recorded.")
                val amt = (wdrSnap.get("amountBdt") as? Number)?.toDouble() ?: req.amountBdt
                val prevPendingWdr = (walletSnap.get("pendingWithdrawalBdt") as? Number)?.toDouble() ?: 0.0
                val prevWithdrawn = (walletSnap.get("withdrawnBdt") as? Number)?.toDouble() ?: 0.0
                val nowTs = FieldValue.serverTimestamp()

                tx.update(
                    wdrRef,
                    mapOf(
                        "status" to com.example.referral.WithdrawalStatus.PAID.name,
                        "payoutReference" to cleanPayoutRef,
                        "reviewedBy" to adminEmail,
                        "reviewedAt" to nowTs,
                        "updatedAt" to nowTs
                    )
                )

                if (walletSnap.exists()) {
                    tx.update(
                        walletRef,
                        mapOf(
                            "pendingWithdrawalBdt" to (prevPendingWdr - amt).coerceAtLeast(0.0),
                            "withdrawnBdt" to (prevWithdrawn + amt),
                            "updatedAt" to nowTs
                        )
                    )
                }

                tx.set(
                    txRef,
                    mapOf(
                        "txId" to txId,
                        "userId" to req.userId,
                        "withdrawalId" to req.withdrawalId,
                        "type" to "WITHDRAWAL_PAID",
                        "amountBdt" to -amt,
                        "status" to "PAID",
                        "description" to "Paid ${FinanceCalculator.formatBdtExact(amt)} via ${req.method} (Ref: $cleanPayoutRef)",
                        "createdBy" to adminEmail,
                        "createdAt" to nowTs
                    )
                )
            }.await()

            runCatching {
                val notifId = "wdr_paid_${req.withdrawalId}"
                firestore.collection("notifications").document(notifId).set(
                    mapOf(
                        "notificationId" to notifId,
                        "userId" to req.userId,
                        "title" to "Withdrawal Paid (${req.method})",
                        "message" to "${FinanceCalculator.formatBdtExact(req.amountBdt)} sent to ${req.method} (${req.accountNumber}). Ref: $cleanPayoutRef.",
                        "type" to "REFERRAL_WITHDRAWAL_PAID",
                        "status" to "PAID",
                        "amountBdt" to req.amountBdt,
                        "isRead" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            logAdminAction(
                "APPROVE_WITHDRAWAL",
                "Paid withdrawal ${req.withdrawalId} (${req.userId}, ${req.method} ${req.accountNumber}): ৳${req.amountBdt}, Ref=$cleanPayoutRef"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "withdrawal_requests/${req.withdrawalId}")
            Result.failure(e)
        }
    }

    suspend fun rejectWithdrawalRequest(
        req: com.example.referral.WithdrawalRequestRecord,
        reason: String
    ): Result<Unit> {
        val adminUser = auth.currentUser ?: return Result.failure(IllegalStateException("Admin session required."))
        val cleanReason = reason.trim().take(400)
        if (cleanReason.length < 3) {
            return Result.failure(IllegalArgumentException("Rejection reason (min 3 chars) is required."))
        }
        val adminEmail = (adminUser.email ?: adminUser.uid).take(160)
        val wdrRef = firestore.collection("withdrawal_requests").document(req.withdrawalId)
        val walletRef = firestore.collection("referral_wallets").document(req.userId)
        val txId = "wdr_ref_${req.withdrawalId}"
        val txRef = firestore.collection("referral_transactions").document(txId)

        return try {
            firestore.runTransaction { tx ->
                val wdrSnap = tx.get(wdrRef)
                val walletSnap = tx.get(walletRef)
                val txSnap = tx.get(txRef)
                if (!wdrSnap.exists()) throw IllegalStateException("Withdrawal request not found.")
                if (wdrSnap.getString("status") != com.example.referral.WithdrawalStatus.PENDING.name) {
                    throw IllegalStateException("Only PENDING withdrawals can be rejected.")
                }
                if (txSnap.exists()) throw IllegalStateException("Withdrawal refund already recorded.")
                val amt = (wdrSnap.get("amountBdt") as? Number)?.toDouble() ?: req.amountBdt
                val prevApproved = (walletSnap.get("approvedRewardsBdt") as? Number)?.toDouble() ?: 0.0
                val prevPendingWdr = (walletSnap.get("pendingWithdrawalBdt") as? Number)?.toDouble() ?: 0.0
                val nowTs = FieldValue.serverTimestamp()

                tx.update(
                    wdrRef,
                    mapOf(
                        "status" to com.example.referral.WithdrawalStatus.REJECTED.name,
                        "rejectionReason" to cleanReason,
                        "reviewedBy" to adminEmail,
                        "reviewedAt" to nowTs,
                        "updatedAt" to nowTs
                    )
                )

                if (walletSnap.exists()) {
                    tx.update(
                        walletRef,
                        mapOf(
                            "approvedRewardsBdt" to (prevApproved + amt),
                            "pendingWithdrawalBdt" to (prevPendingWdr - amt).coerceAtLeast(0.0),
                            "updatedAt" to nowTs
                        )
                    )
                }

                tx.set(
                    txRef,
                    mapOf(
                        "txId" to txId,
                        "userId" to req.userId,
                        "withdrawalId" to req.withdrawalId,
                        "type" to "WITHDRAWAL_REJECTED_REFUND",
                        "amountBdt" to amt,
                        "status" to "REFUNDED",
                        "description" to "Withdrawal rejected ($cleanReason) — ${FinanceCalculator.formatBdtExact(amt)} refunded to wallet",
                        "createdBy" to adminEmail,
                        "createdAt" to nowTs
                    )
                )
            }.await()

            runCatching {
                val notifId = "wdr_rej_${req.withdrawalId}"
                firestore.collection("notifications").document(notifId).set(
                    mapOf(
                        "notificationId" to notifId,
                        "userId" to req.userId,
                        "title" to "Withdrawal Rejected & Refunded",
                        "message" to "Your ${req.method} withdrawal of ${FinanceCalculator.formatBdtExact(req.amountBdt)} was rejected ($cleanReason). Balance returned to wallet.",
                        "type" to "REFERRAL_WITHDRAWAL_REJECTED",
                        "status" to "REJECTED",
                        "amountBdt" to req.amountBdt,
                        "isRead" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            logAdminAction(
                "REJECT_WITHDRAWAL",
                "Rejected withdrawal ${req.withdrawalId} (${req.userId}, ৳${req.amountBdt}) & refunded to wallet | Reason: $cleanReason"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "withdrawal_requests/${req.withdrawalId}")
            Result.failure(e)
        }
    }

    // --- Telegram Automation & Official Channel Management ---

    suspend fun getTelegramSettings(): TelegramSettingsConfig {
        return try {
            val doc = firestore.collection("telegram_settings")
                .document(TelegramConstants.SETTINGS_DOC_ID)
                .get()
                .await()
            TelegramSettingsConfig.fromSnapshot(doc)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "telegram_settings/${TelegramConstants.SETTINGS_DOC_ID}")
            TelegramSettingsConfig()
        }
    }

    suspend fun saveTelegramSettings(config: TelegramSettingsConfig): Result<Unit> {
        val adminEmail = OwnerAccounts.resolveActorEmail(auth.currentUser)
        val docRef = firestore.collection("telegram_settings").document(TelegramConstants.SETTINGS_DOC_ID)
        return try {
            val existing = docRef.get().await()
            val payload = hashMapOf<String, Any?>(
                "configId" to TelegramConstants.SETTINGS_DOC_ID,
                "autoPublishEnabled" to config.autoPublishEnabled,
                "autoUpdateEnabled" to config.autoUpdateEnabled,
                "channelUsername" to config.channelUsername.trim().ifBlank { TelegramConstants.OFFICIAL_CHANNEL_USERNAME }.take(80),
                "channelUrl" to config.channelUrl.trim().ifBlank { TelegramConstants.OFFICIAL_CHANNEL_URL }.take(300),
                "communityUrl" to config.communityUrl.trim().ifBlank { TelegramConstants.OFFICIAL_COMMUNITY_URL }.take(300),
                "backendEndpointUrl" to config.backendEndpointUrl.trim().take(500),
                "unpublishPolicy" to config.unpublishPolicy.name,
                "editFallbackPolicy" to config.editFallbackPolicy.name,
                "includePoster" to config.includePoster,
                "includeInlineButtons" to config.includeInlineButtons,
                "brandHeader" to config.brandHeader.take(300),
                "brandFooter" to config.brandFooter.take(400),
                "movieTemplate" to config.movieTemplate.take(2000),
                "seriesTemplate" to config.seriesTemplate.take(2000),
                "seasonTemplate" to config.seasonTemplate.take(2000),
                "episodeTemplate" to config.episodeTemplate.take(2000),
                "watchButtonLabel" to config.watchButtonLabel.take(60),
                "detailsButtonLabel" to config.detailsButtonLabel.take(60),
                "appButtonLabel" to config.appButtonLabel.take(60),
                "communityButtonLabel" to config.communityButtonLabel.take(60),
                "watchUrlTemplate" to config.watchUrlTemplate.trim().take(400),
                "detailsUrlTemplate" to config.detailsUrlTemplate.trim().take(400),
                "openAppUrl" to config.openAppUrl.trim().take(400),
                "updatedBy" to adminEmail.take(160),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                docRef.update(payload).await()
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            }
            logAdminAction(
                "TELEGRAM_UPDATE_SETTINGS",
                "Saved Telegram config (autoPublish=${config.autoPublishEnabled}, autoUpdate=${config.autoUpdateEnabled}, unpublishPolicy=${config.unpublishPolicy.name})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "telegram_settings/${TelegramConstants.SETTINGS_DOC_ID}")
            Result.failure(e)
        }
    }

    suspend fun getTelegramPosts(): List<TelegramPostRecord> {
        return try {
            val snap = firestore.collection("telegram_posts").get().await()
            snap.documents.map { TelegramPostRecord.fromSnapshot(it) }
                .sortedByDescending { maxOf(it.updatedAtMs, it.lastPublishedAtMs) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "telegram_posts")
            emptyList()
        }
    }

    suspend fun getTelegramQueue(): List<TelegramQueueItem> {
        return try {
            val snap = firestore.collection("telegram_queue").get().await()
            snap.documents.map { TelegramQueueItem.fromSnapshot(it) }
                .sortedByDescending { it.updatedAtMs }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "telegram_queue")
            emptyList()
        }
    }

    suspend fun getTelegramPublishLogs(): List<TelegramPublishLogRecord> {
        return try {
            val snap = firestore.collection("telegram_publish_logs").get().await()
            snap.documents.map { TelegramPublishLogRecord.fromSnapshot(it) }
                .sortedByDescending { it.createdAtMs }
                .take(80)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "telegram_publish_logs")
            emptyList()
        }
    }

    suspend fun getTelegramAnalytics(): TelegramAnalyticsSummary {
        return try {
            val doc = firestore.collection("telegram_analytics")
                .document(TelegramConstants.ANALYTICS_DOC_ID)
                .get()
                .await()
            TelegramAnalyticsSummary.fromSnapshot(doc)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "telegram_analytics/${TelegramConstants.ANALYTICS_DOC_ID}")
            TelegramAnalyticsSummary()
        }
    }

    suspend fun testTelegramConnection(endpointUrl: String): Result<String> {
        val token = runCatching { auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull().orEmpty()
        return when (val res = TelegramBackendClient.invokeAction(endpointUrl, token, "TEST_CONNECTION")) {
            is TelegramBackendResult.Success -> Result.success(res.message)
            is TelegramBackendResult.NotConfigured -> Result.failure(IllegalStateException(res.reason))
            is TelegramBackendResult.Failure -> Result.failure(IllegalStateException(res.errorMessage))
        }
    }

    suspend fun triggerTelegramBackendAction(
        action: String,
        endpointUrl: String,
        params: Map<String, Any?> = emptyMap()
    ): Result<String> {
        val token = runCatching { auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull().orEmpty()
        return when (val res = TelegramBackendClient.invokeAction(endpointUrl, token, action, params)) {
            is TelegramBackendResult.Success -> Result.success(res.message)
            is TelegramBackendResult.NotConfigured -> Result.failure(IllegalStateException(res.reason))
            is TelegramBackendResult.Failure -> Result.failure(IllegalStateException(res.errorMessage))
        }
    }

    suspend fun enqueueOrTriggerTelegramPublish(
        entityType: TelegramEntityType,
        contentId: String,
        seasonId: String = "",
        episodeId: String = "",
        title: String,
        actionType: String,
        scheduledAtMs: Long? = null
    ): Result<String> {
        val settings = getTelegramSettings()
        val endpoint = settings.backendEndpointUrl.ifBlank { TelegramConstants.DEFAULT_BACKEND_ENDPOINT }
        val token = runCatching { auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull().orEmpty()

        if (token.isNotBlank() && RevenueSyncClient.isValidTrustedBackendUrl(endpoint)) {
            val backendAction = when (actionType) {
                "SYNC_UPDATE" -> "SYNC_UPDATE"
                "MANUAL_DELETE" -> "MANUAL_DELETE_POST"
                else -> "MANUAL_PUBLISH"
            }
            val backendResult = TelegramBackendClient.invokeAction(
                endpointUrl = endpoint,
                firebaseIdToken = token,
                action = backendAction,
                params = mapOf(
                    "entityType" to entityType.name,
                    "contentId" to contentId,
                    "seasonId" to seasonId.ifBlank { null },
                    "episodeId" to episodeId.ifBlank { null },
                    "title" to title,
                    "scheduledAtMs" to scheduledAtMs
                )
            )
            if (backendResult is TelegramBackendResult.Success) {
                return Result.success(backendResult.message)
            }
            if (backendAction == "MANUAL_DELETE_POST") {
                return Result.failure(
                    IllegalStateException(
                        (backendResult as? TelegramBackendResult.Failure)?.errorMessage
                            ?: "Backend endpoint unavailable to remove Telegram post."
                    )
                )
            }
        }

        // Fallback: persist directly to idempotent Firestore telegram_queue so Cloud Function scheduler / cron processes it once available
        return enqueueTelegramQueueFirestore(
            entityType = entityType,
            contentId = contentId,
            seasonId = seasonId,
            episodeId = episodeId,
            title = title,
            actionType = if (scheduledAtMs != null) "SCHEDULED_PUBLISH" else actionType,
            scheduledAtMs = scheduledAtMs,
            channelUsername = settings.channelUsername
        )
    }

    suspend fun cancelTelegramScheduleFirestore(eventId: String, endpointUrl: String): Result<String> {
        val token = runCatching { auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull().orEmpty()
        if (token.isNotBlank() && RevenueSyncClient.isValidTrustedBackendUrl(endpointUrl)) {
            val res = TelegramBackendClient.invokeAction(
                endpointUrl = endpointUrl,
                firebaseIdToken = token,
                action = "CANCEL_SCHEDULE",
                params = mapOf("eventId" to eventId)
            )
            if (res is TelegramBackendResult.Success) return Result.success(res.message)
        }
        return try {
            val ref = firestore.collection("telegram_queue").document(eventId)
            val snap = ref.get().await()
            val postRecordId = snap.getString("postRecordId").orEmpty()
            val nowTs = FieldValue.serverTimestamp()
            ref.update(mapOf("status" to "CANCELLED", "completedAt" to nowTs, "updatedAt" to nowTs)).await()
            if (postRecordId.isNotBlank()) {
                val postRef = firestore.collection("telegram_posts").document(postRecordId)
                val postSnap = postRef.get().await()
                if (postSnap.exists() && postSnap.get("telegramMessageId") == null) {
                    postRef.update(mapOf("publishingStatus" to "CANCELLED", "updatedAt" to nowTs)).await()
                }
            }
            logAdminAction("TELEGRAM_CANCEL_SCHEDULE", "Cancelled Telegram schedule $eventId")
            Result.success("Scheduled Telegram post cancelled.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun rescheduleTelegramEventFirestore(
        eventId: String,
        scheduledAtMs: Long,
        endpointUrl: String
    ): Result<String> {
        val token = runCatching { auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull().orEmpty()
        if (token.isNotBlank() && RevenueSyncClient.isValidTrustedBackendUrl(endpointUrl)) {
            val res = TelegramBackendClient.invokeAction(
                endpointUrl = endpointUrl,
                firebaseIdToken = token,
                action = "RESCHEDULE_EVENT",
                params = mapOf("eventId" to eventId, "scheduledAtMs" to scheduledAtMs)
            )
            if (res is TelegramBackendResult.Success) return Result.success(res.message)
        }
        return try {
            val nowTs = FieldValue.serverTimestamp()
            firestore.collection("telegram_queue").document(eventId).update(
                mapOf(
                    "actionType" to "SCHEDULED_PUBLISH",
                    "status" to "SCHEDULED",
                    "scheduledAtMs" to scheduledAtMs,
                    "nextAttemptAtMs" to scheduledAtMs,
                    "lastError" to null,
                    "updatedAt" to nowTs
                )
            ).await()
            logAdminAction("TELEGRAM_RESCHEDULE", "Rescheduled $eventId to ${TelegramBstTimeHelper.formatBst(scheduledAtMs)}")
            Result.success("Rescheduled for ${TelegramBstTimeHelper.formatBst(scheduledAtMs)}.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun retryTelegramEventFirestore(eventId: String, endpointUrl: String): Result<String> {
        val token = runCatching { auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull().orEmpty()
        if (token.isNotBlank() && RevenueSyncClient.isValidTrustedBackendUrl(endpointUrl)) {
            val res = TelegramBackendClient.invokeAction(
                endpointUrl = endpointUrl,
                firebaseIdToken = token,
                action = "RETRY_EVENT",
                params = mapOf("eventId" to eventId)
            )
            if (res is TelegramBackendResult.Success) return Result.success(res.message)
        }
        return try {
            val nowTs = FieldValue.serverTimestamp()
            firestore.collection("telegram_queue").document(eventId).update(
                mapOf(
                    "status" to "PENDING",
                    "nextAttemptAtMs" to System.currentTimeMillis(),
                    "lastError" to null,
                    "updatedAt" to nowTs
                )
            ).await()
            logAdminAction("TELEGRAM_RETRY", "Queued manual retry for $eventId")
            Result.success("Queued retry for $eventId.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun enqueueContentLifecycleBestEffort(
        entityType: TelegramEntityType,
        contentId: String,
        seasonId: String = "",
        episodeId: String = "",
        title: String,
        actionType: String
    ) {
        runCatching {
            val settings = getTelegramSettings()
            if (actionType == "AUTO_PUBLISH" && !settings.autoPublishEnabled) return
            if (actionType == "SYNC_UPDATE" && !settings.autoUpdateEnabled) return
            if (actionType == "UNPUBLISH_POLICY" && settings.unpublishPolicy == TelegramUnpublishPolicy.MANUAL_ONLY) return
            enqueueTelegramQueueFirestore(
                entityType = entityType,
                contentId = contentId,
                seasonId = seasonId,
                episodeId = episodeId,
                title = title,
                actionType = actionType,
                scheduledAtMs = null,
                channelUsername = settings.channelUsername
            )
        }
    }

    private suspend fun enqueueTelegramQueueFirestore(
        entityType: TelegramEntityType,
        contentId: String,
        seasonId: String,
        episodeId: String,
        title: String,
        actionType: String,
        scheduledAtMs: Long?,
        channelUsername: String
    ): Result<String> {
        return try {
            val actorEmail = OwnerAccounts.resolveActorEmail(auth.currentUser)
            val postRecordId = TelegramPreviewFormatter.buildPostRecordId(entityType, contentId, seasonId, episodeId)
            val isScheduled = scheduledAtMs != null && scheduledAtMs > System.currentTimeMillis() + 1000L
            val status = if (isScheduled) "SCHEDULED" else "PENDING"
            val idempotencyKey = "${actionType}_${postRecordId}_${scheduledAtMs ?: (System.currentTimeMillis() / 15_000L)}"
            val eventRef = firestore.collection("telegram_queue").document()
            val nowTs = FieldValue.serverTimestamp()
            val cleanTitle = title.trim().ifBlank { contentId }.take(200)

            eventRef.set(
                hashMapOf<String, Any?>(
                    "eventId" to eventRef.id,
                    "idempotencyKey" to idempotencyKey,
                    "postRecordId" to postRecordId,
                    "contentId" to contentId,
                    "seasonId" to seasonId.ifBlank { null },
                    "episodeId" to episodeId.ifBlank { null },
                    "entityType" to entityType.name,
                    "title" to cleanTitle,
                    "actionType" to actionType,
                    "status" to status,
                    "scheduledAtMs" to (if (isScheduled) scheduledAtMs else null),
                    "nextAttemptAtMs" to (scheduledAtMs ?: System.currentTimeMillis()),
                    "retryCount" to 0,
                    "maxRetries" to 5,
                    "lastError" to null,
                    "createdBy" to actorEmail.take(160),
                    "createdAt" to nowTs,
                    "updatedAt" to nowTs
                )
            ).await()

            val postRef = firestore.collection("telegram_posts").document(postRecordId)
            val postSnap = postRef.get().await()
            if (!postSnap.exists()) {
                postRef.set(
                    hashMapOf<String, Any?>(
                        "postRecordId" to postRecordId,
                        "contentId" to contentId,
                        "seasonId" to seasonId.ifBlank { null },
                        "episodeId" to episodeId.ifBlank { null },
                        "entityType" to entityType.name,
                        "title" to cleanTitle,
                        "telegramChatId" to channelUsername,
                        "telegramMessageId" to null,
                        "publishingStatus" to status,
                        "retryCount" to 0,
                        "scheduledAtMs" to (if (isScheduled) scheduledAtMs else null),
                        "lastActionBy" to actorEmail.take(160),
                        "createdAt" to nowTs,
                        "updatedAt" to nowTs
                    )
                ).await()
            }

            val logRef = firestore.collection("telegram_publish_logs").document()
            logRef.set(
                hashMapOf<String, Any?>(
                    "logId" to logRef.id,
                    "postRecordId" to postRecordId,
                    "contentId" to contentId,
                    "entityType" to entityType.name,
                    "title" to cleanTitle,
                    "actionType" to actionType,
                    "status" to status,
                    "telegramChatId" to channelUsername,
                    "attemptNumber" to 0,
                    "details" to if (isScheduled && scheduledAtMs != null) {
                        "Scheduled for ${TelegramBstTimeHelper.formatBst(scheduledAtMs)}"
                    } else {
                        "Queued in telegram_queue ($actionType)"
                    },
                    "actorEmail" to actorEmail.take(160),
                    "createdAt" to nowTs
                )
            ).await()

            Result.success(
                if (isScheduled && scheduledAtMs != null) {
                    "Scheduled for ${TelegramBstTimeHelper.formatBst(scheduledAtMs)}."
                } else {
                    "Queued Telegram job ($actionType) for '$cleanTitle'."
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "telegram_queue")
            Result.failure(e)
        }
    }

    private suspend fun logAdminAction(action: String, details: String) {
        val user = auth.currentUser ?: return
        val docRef = firestore.collection("audit_logs").document()
        try {
            docRef.set(
                mapOf(
                    "logId" to docRef.id,
                    "adminId" to user.uid,
                    "adminEmail" to (user.email ?: user.uid),
                    "action" to action.take(120),
                    "details" to details.take(2000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "audit_logs/${docRef.id}")
        }
    }
}
