package com.example.admin

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object TelegramConstants {
    const val SETTINGS_DOC_ID = "global_config"
    const val ANALYTICS_DOC_ID = "summary"
    const val OFFICIAL_CHANNEL_USERNAME = "@GUDDIOfficial"
    const val OFFICIAL_CHANNEL_URL = "https://t.me/GUDDIOfficial"
    const val OFFICIAL_COMMUNITY_URL = "https://t.me/GUDDIOfficial_Community"
    const val DEFAULT_BACKEND_ENDPOINT =
        "https://asia-southeast1-ai-studio-android-guddi-0bdd6c31-2e55-4606-a3ed-6d083b49b403.cloudfunctions.net/telegramManage"

    const val DEFAULT_HEADER = "🎬 <b>GUDDI OFFICIAL</b> • <i>Stream Now</i>"
    const val DEFAULT_FOOTER = "━━━━━━━━━━━━━━\n🔥 <b>GUDDI</b> • Watch Anytime on Mobile"
    const val DEFAULT_MOVIE_TEMPLATE =
        "{{HEADER}}\n\n🎥 <b>{{TITLE}}</b> ({{BADGE}})\n{{META_LINES}}\n\n{{DESCRIPTION}}\n\n{{FOOTER}}"
    const val DEFAULT_SERIES_TEMPLATE =
        "{{HEADER}}\n\n📺 <b>{{TITLE}}</b> ({{BADGE}})\n{{META_LINES}}\n\n{{DESCRIPTION}}\n\n{{FOOTER}}"
    const val DEFAULT_SEASON_TEMPLATE =
        "{{HEADER}}\n\n📚 <b>{{SERIES_TITLE}}</b> — <b>{{SEASON_TITLE}}</b>\n{{META_LINES}}\n\n{{DESCRIPTION}}\n\n{{FOOTER}}"
    const val DEFAULT_EPISODE_TEMPLATE =
        "{{HEADER}}\n\n▶️ <b>{{SERIES_TITLE}}</b>\n📌 <b>{{SEASON_TITLE}} • {{EPISODE_LABEL}}</b>\n{{META_LINES}}\n\n{{DESCRIPTION}}\n\n{{FOOTER}}"
}

enum class TelegramEntityType(val label: String) {
    MOVIE("Movie"),
    SERIES("Web Series"),
    SEASON("Season"),
    EPISODE("Episode");

    companion object {
        fun fromRaw(raw: String?, contentType: String? = null): TelegramEntityType {
            val clean = raw?.trim()?.uppercase(Locale.US).orEmpty()
            entries.firstOrNull { it.name == clean }?.let { return it }
            return when (contentType?.trim()?.uppercase(Locale.US)) {
                "SERIES", "DRAMA" -> SERIES
                else -> MOVIE
            }
        }
    }
}

enum class TelegramPublishStatus(val label: String) {
    PENDING("Pending"),
    SCHEDULED("Scheduled"),
    PUBLISHING("Publishing"),
    PUBLISHED("Published"),
    UPDATED("Updated"),
    FAILED("Failed"),
    CANCELLED("Cancelled"),
    UNAVAILABLE_MARKED("Unavailable Notice"),
    DELETED_MANUALLY("Removed Manually");

    companion object {
        fun fromRaw(raw: String?): TelegramPublishStatus {
            val clean = raw?.trim()?.uppercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.name == clean } ?: PENDING
        }
    }
}

enum class TelegramUnpublishPolicy(val label: String, val description: String) {
    KEEP_AS_IS(
        "Keep Telegram Post As-Is",
        "Never auto-delete posts when content is unpublished in CMS."
    ),
    MARK_UNAVAILABLE_NOTICE(
        "Update With Unavailable Notice",
        "Keep post and edit caption cleanly to mark content currently unavailable."
    ),
    MANUAL_ONLY(
        "Manual Owner Control Only",
        "Take zero automatic action on unpublish; Owner decides manually."
    );

    companion object {
        fun fromRaw(raw: String?): TelegramUnpublishPolicy {
            val clean = raw?.trim()?.uppercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.name == clean } ?: KEEP_AS_IS
        }
    }
}

enum class TelegramEditFallbackPolicy(val label: String) {
    FAIL_WITHOUT_DUPLICATE("Fail Without Duplicate"),
    RESEND_IF_EDIT_FAILS("Resend If Missing");

    companion object {
        fun fromRaw(raw: String?): TelegramEditFallbackPolicy {
            val clean = raw?.trim()?.uppercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.name == clean } ?: FAIL_WITHOUT_DUPLICATE
        }
    }
}

data class TelegramSettingsConfig(
    val configId: String = TelegramConstants.SETTINGS_DOC_ID,
    val autoPublishEnabled: Boolean = true,
    val autoUpdateEnabled: Boolean = true,
    val channelUsername: String = TelegramConstants.OFFICIAL_CHANNEL_USERNAME,
    val channelUrl: String = TelegramConstants.OFFICIAL_CHANNEL_URL,
    val communityUrl: String = TelegramConstants.OFFICIAL_COMMUNITY_URL,
    val backendEndpointUrl: String = TelegramConstants.DEFAULT_BACKEND_ENDPOINT,
    val unpublishPolicy: TelegramUnpublishPolicy = TelegramUnpublishPolicy.KEEP_AS_IS,
    val editFallbackPolicy: TelegramEditFallbackPolicy = TelegramEditFallbackPolicy.FAIL_WITHOUT_DUPLICATE,
    val includePoster: Boolean = true,
    val includeInlineButtons: Boolean = true,
    val brandHeader: String = TelegramConstants.DEFAULT_HEADER,
    val brandFooter: String = TelegramConstants.DEFAULT_FOOTER,
    val movieTemplate: String = TelegramConstants.DEFAULT_MOVIE_TEMPLATE,
    val seriesTemplate: String = TelegramConstants.DEFAULT_SERIES_TEMPLATE,
    val seasonTemplate: String = TelegramConstants.DEFAULT_SEASON_TEMPLATE,
    val episodeTemplate: String = TelegramConstants.DEFAULT_EPISODE_TEMPLATE,
    val watchButtonLabel: String = "Watch on GUDDI",
    val detailsButtonLabel: String = "View Details",
    val appButtonLabel: String = "Open GUDDI App",
    val communityButtonLabel: String = "Join Community",
    val watchUrlTemplate: String = "",
    val detailsUrlTemplate: String = "",
    val openAppUrl: String = "",
    val lastConnectionStatus: String = "NOT_CHECKED",
    val lastConnectionBotUsername: String = "",
    val lastConnectionMessage: String = "",
    val lastConnectionCheckedAtMs: Long = 0L,
    val updatedBy: String = ""
) {
    companion object {
        fun fromSnapshot(doc: DocumentSnapshot?): TelegramSettingsConfig {
            if (doc == null || !doc.exists()) return TelegramSettingsConfig()
            return TelegramSettingsConfig(
                configId = doc.getString("configId") ?: TelegramConstants.SETTINGS_DOC_ID,
                autoPublishEnabled = doc.getBoolean("autoPublishEnabled") ?: true,
                autoUpdateEnabled = doc.getBoolean("autoUpdateEnabled") ?: true,
                channelUsername = doc.getString("channelUsername")?.ifBlank { TelegramConstants.OFFICIAL_CHANNEL_USERNAME }
                    ?: TelegramConstants.OFFICIAL_CHANNEL_USERNAME,
                channelUrl = doc.getString("channelUrl")?.ifBlank { TelegramConstants.OFFICIAL_CHANNEL_URL }
                    ?: TelegramConstants.OFFICIAL_CHANNEL_URL,
                communityUrl = doc.getString("communityUrl")?.ifBlank { TelegramConstants.OFFICIAL_COMMUNITY_URL }
                    ?: TelegramConstants.OFFICIAL_COMMUNITY_URL,
                backendEndpointUrl = doc.getString("backendEndpointUrl")?.ifBlank { TelegramConstants.DEFAULT_BACKEND_ENDPOINT }
                    ?: TelegramConstants.DEFAULT_BACKEND_ENDPOINT,
                unpublishPolicy = TelegramUnpublishPolicy.fromRaw(doc.getString("unpublishPolicy")),
                editFallbackPolicy = TelegramEditFallbackPolicy.fromRaw(doc.getString("editFallbackPolicy")),
                includePoster = doc.getBoolean("includePoster") ?: true,
                includeInlineButtons = doc.getBoolean("includeInlineButtons") ?: true,
                brandHeader = doc.getString("brandHeader") ?: TelegramConstants.DEFAULT_HEADER,
                brandFooter = doc.getString("brandFooter") ?: TelegramConstants.DEFAULT_FOOTER,
                movieTemplate = doc.getString("movieTemplate")?.ifBlank { TelegramConstants.DEFAULT_MOVIE_TEMPLATE }
                    ?: TelegramConstants.DEFAULT_MOVIE_TEMPLATE,
                seriesTemplate = doc.getString("seriesTemplate")?.ifBlank { TelegramConstants.DEFAULT_SERIES_TEMPLATE }
                    ?: TelegramConstants.DEFAULT_SERIES_TEMPLATE,
                seasonTemplate = doc.getString("seasonTemplate")?.ifBlank { TelegramConstants.DEFAULT_SEASON_TEMPLATE }
                    ?: TelegramConstants.DEFAULT_SEASON_TEMPLATE,
                episodeTemplate = doc.getString("episodeTemplate")?.ifBlank { TelegramConstants.DEFAULT_EPISODE_TEMPLATE }
                    ?: TelegramConstants.DEFAULT_EPISODE_TEMPLATE,
                watchButtonLabel = doc.getString("watchButtonLabel") ?: "Watch on GUDDI",
                detailsButtonLabel = doc.getString("detailsButtonLabel") ?: "View Details",
                appButtonLabel = doc.getString("appButtonLabel") ?: "Open GUDDI App",
                communityButtonLabel = doc.getString("communityButtonLabel") ?: "Join Community",
                watchUrlTemplate = doc.getString("watchUrlTemplate") ?: "",
                detailsUrlTemplate = doc.getString("detailsUrlTemplate") ?: "",
                openAppUrl = doc.getString("openAppUrl") ?: "",
                lastConnectionStatus = doc.getString("lastConnectionStatus") ?: "NOT_CHECKED",
                lastConnectionBotUsername = doc.getString("lastConnectionBotUsername") ?: "",
                lastConnectionMessage = doc.getString("lastConnectionMessage") ?: "",
                lastConnectionCheckedAtMs = doc.getTimestamp("lastConnectionCheckedAt")?.toDate()?.time ?: 0L,
                updatedBy = doc.getString("updatedBy") ?: ""
            )
        }
    }
}

data class TelegramPostRecord(
    val postRecordId: String = "",
    val contentId: String = "",
    val seasonId: String = "",
    val episodeId: String = "",
    val entityType: TelegramEntityType = TelegramEntityType.MOVIE,
    val title: String = "",
    val telegramChatId: String = TelegramConstants.OFFICIAL_CHANNEL_USERNAME,
    val telegramMessageId: Long? = null,
    val publishingStatus: TelegramPublishStatus = TelegramPublishStatus.PENDING,
    val captionText: String = "",
    val captionHash: String = "",
    val posterUrl: String = "",
    val mediaType: String = "TEXT",
    val retryCount: Int = 0,
    val scheduledAtMs: Long? = null,
    val lastError: String = "",
    val lastActionBy: String = "",
    val lastPublishedAtMs: Long = 0L,
    val lastUpdatedAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
) {
    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): TelegramPostRecord {
            return TelegramPostRecord(
                postRecordId = doc.getString("postRecordId")?.ifBlank { doc.id } ?: doc.id,
                contentId = doc.getString("contentId") ?: "",
                seasonId = doc.getString("seasonId") ?: "",
                episodeId = doc.getString("episodeId") ?: "",
                entityType = TelegramEntityType.fromRaw(doc.getString("entityType")),
                title = doc.getString("title") ?: "",
                telegramChatId = doc.getString("telegramChatId") ?: TelegramConstants.OFFICIAL_CHANNEL_USERNAME,
                telegramMessageId = (doc.get("telegramMessageId") as? Number)?.toLong(),
                publishingStatus = TelegramPublishStatus.fromRaw(doc.getString("publishingStatus")),
                captionText = doc.getString("captionText") ?: "",
                captionHash = doc.getString("captionHash") ?: "",
                posterUrl = doc.getString("posterUrl") ?: "",
                mediaType = doc.getString("mediaType") ?: "TEXT",
                retryCount = (doc.get("retryCount") as? Number)?.toInt() ?: 0,
                scheduledAtMs = (doc.get("scheduledAtMs") as? Number)?.toLong(),
                lastError = doc.getString("lastError") ?: "",
                lastActionBy = doc.getString("lastActionBy") ?: "",
                lastPublishedAtMs = doc.getTimestamp("lastPublishedAt")?.toDate()?.time ?: 0L,
                lastUpdatedAtMs = doc.getTimestamp("lastUpdatedAt")?.toDate()?.time ?: 0L,
                updatedAtMs = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            )
        }
    }
}

data class TelegramQueueItem(
    val eventId: String = "",
    val idempotencyKey: String = "",
    val postRecordId: String = "",
    val contentId: String = "",
    val seasonId: String = "",
    val episodeId: String = "",
    val entityType: TelegramEntityType = TelegramEntityType.MOVIE,
    val title: String = "",
    val actionType: String = "MANUAL_PUBLISH",
    val status: TelegramPublishStatus = TelegramPublishStatus.PENDING,
    val scheduledAtMs: Long? = null,
    val nextAttemptAtMs: Long? = null,
    val retryCount: Int = 0,
    val maxRetries: Int = 5,
    val lastError: String = "",
    val createdBy: String = "",
    val updatedAtMs: Long = 0L
) {
    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): TelegramQueueItem {
            return TelegramQueueItem(
                eventId = doc.getString("eventId")?.ifBlank { doc.id } ?: doc.id,
                idempotencyKey = doc.getString("idempotencyKey") ?: "",
                postRecordId = doc.getString("postRecordId") ?: "",
                contentId = doc.getString("contentId") ?: "",
                seasonId = doc.getString("seasonId") ?: "",
                episodeId = doc.getString("episodeId") ?: "",
                entityType = TelegramEntityType.fromRaw(doc.getString("entityType")),
                title = doc.getString("title") ?: "",
                actionType = doc.getString("actionType") ?: "MANUAL_PUBLISH",
                status = TelegramPublishStatus.fromRaw(doc.getString("status")),
                scheduledAtMs = (doc.get("scheduledAtMs") as? Number)?.toLong(),
                nextAttemptAtMs = (doc.get("nextAttemptAtMs") as? Number)?.toLong(),
                retryCount = (doc.get("retryCount") as? Number)?.toInt() ?: 0,
                maxRetries = (doc.get("maxRetries") as? Number)?.toInt() ?: 5,
                lastError = doc.getString("lastError") ?: "",
                createdBy = doc.getString("createdBy") ?: "",
                updatedAtMs = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            )
        }
    }
}

data class TelegramPublishLogRecord(
    val logId: String = "",
    val postRecordId: String = "",
    val contentId: String = "",
    val entityType: TelegramEntityType = TelegramEntityType.MOVIE,
    val title: String = "",
    val actionType: String = "",
    val status: TelegramPublishStatus = TelegramPublishStatus.PENDING,
    val telegramChatId: String = TelegramConstants.OFFICIAL_CHANNEL_USERNAME,
    val telegramMessageId: Long? = null,
    val attemptNumber: Int = 1,
    val errorMessage: String = "",
    val details: String = "",
    val actorEmail: String = "",
    val createdAtMs: Long = 0L
) {
    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): TelegramPublishLogRecord {
            return TelegramPublishLogRecord(
                logId = doc.getString("logId")?.ifBlank { doc.id } ?: doc.id,
                postRecordId = doc.getString("postRecordId") ?: "",
                contentId = doc.getString("contentId") ?: "",
                entityType = TelegramEntityType.fromRaw(doc.getString("entityType")),
                title = doc.getString("title") ?: "",
                actionType = doc.getString("actionType") ?: "",
                status = TelegramPublishStatus.fromRaw(doc.getString("status")),
                telegramChatId = doc.getString("telegramChatId") ?: TelegramConstants.OFFICIAL_CHANNEL_USERNAME,
                telegramMessageId = (doc.get("telegramMessageId") as? Number)?.toLong(),
                attemptNumber = (doc.get("attemptNumber") as? Number)?.toInt() ?: 1,
                errorMessage = doc.getString("errorMessage") ?: "",
                details = doc.getString("details") ?: "",
                actorEmail = doc.getString("actorEmail") ?: "",
                createdAtMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L
            )
        }
    }
}

data class TelegramAnalyticsSummary(
    val totalPublished: Int = 0,
    val totalUpdated: Int = 0,
    val pendingCount: Int = 0,
    val scheduledCount: Int = 0,
    val failedCount: Int = 0,
    val cancelledCount: Int = 0,
    val lastSuccessfulPublishMs: Long = 0L,
    val lastFailedPublishMs: Long = 0L,
    val lastPublishedTitle: String = "",
    val lastErrorSummary: String = ""
) {
    companion object {
        fun fromSnapshot(doc: DocumentSnapshot?): TelegramAnalyticsSummary {
            if (doc == null || !doc.exists()) return TelegramAnalyticsSummary()
            return TelegramAnalyticsSummary(
                totalPublished = (doc.get("totalPublished") as? Number)?.toInt() ?: 0,
                totalUpdated = (doc.get("totalUpdated") as? Number)?.toInt() ?: 0,
                pendingCount = (doc.get("pendingCount") as? Number)?.toInt() ?: 0,
                scheduledCount = (doc.get("scheduledCount") as? Number)?.toInt() ?: 0,
                failedCount = (doc.get("failedCount") as? Number)?.toInt() ?: 0,
                cancelledCount = (doc.get("cancelledCount") as? Number)?.toInt() ?: 0,
                lastSuccessfulPublishMs = doc.getTimestamp("lastSuccessfulPublish")?.toDate()?.time ?: 0L,
                lastFailedPublishMs = doc.getTimestamp("lastFailedPublish")?.toDate()?.time ?: 0L,
                lastPublishedTitle = doc.getString("lastPublishedTitle") ?: "",
                lastErrorSummary = doc.getString("lastErrorSummary") ?: ""
            )
        }
    }
}

data class TelegramButtonSpec(
    val label: String,
    val url: String
)

data class TelegramPostPreview(
    val entityType: TelegramEntityType,
    val title: String,
    val captionHtml: String,
    val captionReadable: String,
    val posterUrl: String,
    val mediaType: String,
    val buttons: List<TelegramButtonSpec>,
    val captionHash: String
)

object TelegramBstTimeHelper {
    private val bstTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

    fun formatBst(millis: Long): String {
        if (millis <= 0L) return "Not recorded"
        val fmt = SimpleDateFormat("yyyy-MM-dd hh:mm a 'BST'", Locale.US)
        fmt.timeZone = bstTimeZone
        return fmt.format(Date(millis))
    }

    fun parseBstDateTime(dateIso: String, time24: String): Long? {
        val cleanDate = dateIso.trim()
        val cleanTime = time24.trim()
        if (!Regex("""^\d{4}-\d{2}-\d{2}$""").matches(cleanDate)) return null
        if (!Regex("""^\d{2}:\d{2}$""").matches(cleanTime)) return null
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
            timeZone = bstTimeZone
            isLenient = false
        }
        return runCatching { fmt.parse("$cleanDate $cleanTime")?.time }.getOrNull()
    }

    fun defaultScheduleInputs(minutesAhead: Long = 30L, nowMs: Long = System.currentTimeMillis()): Pair<String, String> {
        val target = Date(nowMs + minutesAhead * 60_000L)
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = bstTimeZone }
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = bstTimeZone }
        return dateFmt.format(target) to timeFmt.format(target)
    }
}

object TelegramPreviewFormatter {

    fun buildPostRecordId(
        entityType: TelegramEntityType,
        contentId: String,
        seasonId: String = "",
        episodeId: String = ""
    ): String {
        val cleanContentId = contentId.trim()
        return when {
            entityType == TelegramEntityType.SEASON && seasonId.isNotBlank() ->
                "SEASON_${cleanContentId}_${seasonId.trim()}"
            entityType == TelegramEntityType.EPISODE && episodeId.isNotBlank() ->
                "EPISODE_${cleanContentId}_${episodeId.trim()}"
            else -> "${entityType.name}_$cleanContentId"
        }
    }

    fun escapeHtml(raw: String): String {
        return raw
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }

    fun isValidHttpUrl(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return false
        return runCatching {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.US)
            (scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    private fun expandUrl(
        template: String,
        contentId: String,
        seasonId: String,
        episodeId: String,
        entityType: TelegramEntityType
    ): String {
        val raw = template.trim()
        if (raw.isEmpty()) return ""
        val replaced = raw
            .replace("{{CONTENT_ID}}", URLEncoder.encode(contentId, "UTF-8"))
            .replace("{{SEASON_ID}}", URLEncoder.encode(seasonId, "UTF-8"))
            .replace("{{EPISODE_ID}}", URLEncoder.encode(episodeId, "UTF-8"))
            .replace("{{ENTITY_TYPE}}", URLEncoder.encode(entityType.name, "UTF-8"))
        return if (isValidHttpUrl(replaced)) replaced else ""
    }

    fun formatPreview(
        entityType: TelegramEntityType,
        content: AdminContentModel,
        season: AdminSeasonModel? = null,
        episode: AdminEpisodeModel? = null,
        settings: TelegramSettingsConfig = TelegramSettingsConfig()
    ): TelegramPostPreview {
        val seriesTitle = content.title.trim()
        val seasonNumLabel = season?.takeIf { it.seasonNumber > 0 }?.let { "Season ${it.seasonNumber}" }.orEmpty()
        val seasonTitle = season?.title?.trim()?.ifBlank { seasonNumLabel } ?: seasonNumLabel
        val epNumLabel = episode?.takeIf { it.episodeNumber > 0 }?.let { "Episode ${it.episodeNumber}" }.orEmpty()
        val epTitlePart = episode?.title?.trim().orEmpty()
        val episodeLabel = listOf(epNumLabel, epTitlePart).filter { it.isNotBlank() }.joinToString(" — ")

        val displayTitle = when (entityType) {
            TelegramEntityType.EPISODE -> listOf(seriesTitle, episodeLabel).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Untitled Episode" }
            TelegramEntityType.SEASON -> listOf(seriesTitle, seasonTitle).filter { it.isNotBlank() }.joinToString(" — ").ifBlank { "Untitled Season" }
            else -> seriesTitle.ifBlank { "Untitled" }
        }

        val badge = when (entityType) {
            TelegramEntityType.MOVIE -> "Movie"
            TelegramEntityType.SERIES -> if (content.contentType.equals("DRAMA", true)) "Drama Series" else "Web Series"
            TelegramEntityType.SEASON -> "New Season"
            TelegramEntityType.EPISODE -> "New Episode"
        }

        val metaLines = buildList {
            val cleanGenres = content.genres.map { it.trim() }.filter { it.isNotBlank() }
            if (cleanGenres.isNotEmpty()) add("🎭 <b>Genre:</b> ${escapeHtml(cleanGenres.joinToString(", "))}")

            val cleanLangs = content.languages.map { it.trim() }.filter { it.isNotBlank() }
            if (cleanLangs.isNotEmpty()) add("🌐 <b>Language:</b> ${escapeHtml(cleanLangs.joinToString(", "))}")

            if (content.releaseYear > 1900) add("📅 <b>Release Year:</b> ${content.releaseYear}")

            if (entityType == TelegramEntityType.SERIES) {
                if (content.seasonsCount > 0) add("📚 <b>Seasons:</b> ${content.seasonsCount}")
                if (content.episodesCount > 0) add("🎞️ <b>Episodes:</b> ${content.episodesCount}")
            }

            if (entityType == TelegramEntityType.SEASON && season != null && season.seasonNumber > 0) {
                add("🗂️ <b>Season:</b> Season ${season.seasonNumber}")
            }

            if (entityType == TelegramEntityType.EPISODE && episode != null) {
                if (episode.durationMinutes > 0) add("⏱️ <b>Runtime:</b> ${episode.durationMinutes} min")
                if (episode.releaseDate.trim().isNotBlank()) add("📅 <b>Released:</b> ${escapeHtml(episode.releaseDate.trim())}")
            } else if (content.durationMinutes > 0) {
                add("⏱️ <b>Runtime:</b> ${content.durationMinutes} min")
            }

            if (content.quality.trim().isNotBlank()) add("✨ <b>Quality:</b> ${escapeHtml(content.quality.trim())}")
            if (content.maturityRating.trim().isNotBlank()) add("🔞 <b>Rating:</b> ${escapeHtml(content.maturityRating.trim())}")
        }.joinToString("\n")

        val rawDesc = when {
            entityType == TelegramEntityType.EPISODE && !episode?.description.isNullOrBlank() -> episode!!.description.trim()
            content.synopsis.isNotBlank() -> content.synopsis.trim()
            else -> ""
        }

        val candidatePoster = if (settings.includePoster) {
            if (entityType == TelegramEntityType.EPISODE) {
                episode?.thumbnailUrl?.takeIf { it.isNotBlank() } ?: content.posterUrl.ifBlank { content.bannerUrl }
            } else {
                content.posterUrl.ifBlank { content.bannerUrl }
            }
        } else ""
        val posterUrl = if (isValidHttpUrl(candidatePoster)) candidatePoster.trim() else ""
        val mediaType = if (posterUrl.isNotEmpty()) "PHOTO" else "TEXT"
        val maxLen = if (mediaType == "PHOTO") 1024 else 4096

        val template = when (entityType) {
            TelegramEntityType.MOVIE -> settings.movieTemplate
            TelegramEntityType.SERIES -> settings.seriesTemplate
            TelegramEntityType.SEASON -> settings.seasonTemplate
            TelegramEntityType.EPISODE -> settings.episodeTemplate
        }

        fun assemble(desc: String): String {
            val formattedDesc = if (desc.isNotBlank()) "📝 ${escapeHtml(desc)}" else ""
            return template
                .replace("{{HEADER}}", settings.brandHeader.trim())
                .replace("{{TITLE}}", escapeHtml(displayTitle))
                .replace("{{SERIES_TITLE}}", escapeHtml(seriesTitle))
                .replace("{{SEASON_TITLE}}", escapeHtml(seasonTitle))
                .replace("{{EPISODE_LABEL}}", escapeHtml(episodeLabel))
                .replace("{{BADGE}}", escapeHtml(badge))
                .replace("{{META_LINES}}", metaLines)
                .replace("{{DESCRIPTION}}", formattedDesc)
                .replace("{{FOOTER}}", settings.brandFooter.trim())
                .replace(Regex("""\n{3,}"""), "\n\n")
                .trim()
        }

        var captionHtml = assemble(rawDesc)
        if (captionHtml.length > maxLen && rawDesc.isNotEmpty()) {
            val targetLen = (rawDesc.length - (captionHtml.length - maxLen) - 4).coerceAtLeast(0)
            val truncatedDesc = if (targetLen > 12) "${rawDesc.take(targetLen).trim()}..." else ""
            captionHtml = assemble(truncatedDesc)
        }
        if (captionHtml.length > maxLen) {
            captionHtml = captionHtml.take(maxLen - 3).trimEnd() + "..."
        }

        val buttons = buildList {
            if (settings.includeInlineButtons) {
                val sId = season?.seasonId.orEmpty()
                val eId = episode?.episodeId.orEmpty()
                val watchUrl = expandUrl(settings.watchUrlTemplate, content.contentId, sId, eId, entityType)
                if (watchUrl.isNotEmpty() && settings.watchButtonLabel.isNotBlank()) {
                    add(TelegramButtonSpec(settings.watchButtonLabel.trim(), watchUrl))
                }
                val detailsUrl = expandUrl(settings.detailsUrlTemplate, content.contentId, sId, eId, entityType)
                if (detailsUrl.isNotEmpty() && settings.detailsButtonLabel.isNotBlank()) {
                    add(TelegramButtonSpec(settings.detailsButtonLabel.trim(), detailsUrl))
                }
                val appUrl = expandUrl(settings.openAppUrl, content.contentId, sId, eId, entityType)
                if (appUrl.isNotEmpty() && settings.appButtonLabel.isNotBlank()) {
                    add(TelegramButtonSpec(settings.appButtonLabel.trim(), appUrl))
                }
                val commUrl = if (isValidHttpUrl(settings.communityUrl)) settings.communityUrl.trim() else ""
                if (commUrl.isNotEmpty() && settings.communityButtonLabel.isNotBlank()) {
                    add(TelegramButtonSpec(settings.communityButtonLabel.trim(), commUrl))
                }
            }
        }

        val readable = captionHtml
            .replace(Regex("</?(b|i|code|u|s)>"), "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")

        val digestInput = "$captionHtml|$posterUrl|$mediaType|${buttons.joinToString { "${it.label}:${it.url}" }}"
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(digestInput.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        return TelegramPostPreview(
            entityType = entityType,
            title = displayTitle,
            captionHtml = captionHtml,
            captionReadable = readable,
            posterUrl = posterUrl,
            mediaType = mediaType,
            buttons = buttons,
            captionHash = hash
        )
    }
}
