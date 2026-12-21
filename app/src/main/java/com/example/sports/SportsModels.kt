package com.example.sports

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class SportCategory(val label: String, val emoji: String) {
    FOOTBALL("Football", "⚽"),
    CRICKET("Cricket", "🏏");

    companion object {
        fun fromWire(value: String?): SportCategory {
            return entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: FOOTBALL
        }
    }
}

enum class MatchStatus(val label: String) {
    LIVE("LIVE"),
    UPCOMING("UPCOMING"),
    ENDED("ENDED");

    companion object {
        fun fromWire(value: String?): MatchStatus {
            return entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: UPCOMING
        }
    }
}

enum class StreamSourceType(val label: String) {
    DIRECT("Direct Stream"),
    EMBED("Authorized Embed");

    companion object {
        fun fromWire(value: String?): StreamSourceType {
            return entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: DIRECT
        }
    }
}

enum class SportsSubTab(val label: String) {
    LIVE("Live Matches"),
    UPCOMING("Upcoming"),
    HIGHLIGHTS("Highlights")
}

/**
 * Authorized streaming server entry for multi-server selection & priority ordering.
 */
@Keep
@IgnoreExtraProperties
data class SportsStreamServer(
    val serverId: String = "",
    val label: String = "",
    val url: String = "",
    val sourceType: String = StreamSourceType.DIRECT.name,
    val priority: Int = 1,
    @get:PropertyName("isEnabled")
    @PropertyName("isEnabled")
    val isEnabled: Boolean = true,
    @get:PropertyName("embedAllowed")
    @PropertyName("embedAllowed")
    val embedAllowed: Boolean = true
) {
    val sourceTypeEnum: StreamSourceType get() = StreamSourceType.fromWire(sourceType)
}

/**
 * Shared Cloud Firestore match record aligned 1:1 with /sports_matches/{matchId}.
 * Accessible to normal users without login when isVisible == true.
 */
@Keep
@IgnoreExtraProperties
data class SportsMatch(
    val matchId: String = "",
    val sport: String = SportCategory.FOOTBALL.name,
    val tournamentName: String = "",
    val teamAName: String = "",
    val teamALogoUrl: String = "",
    val teamBName: String = "",
    val teamBLogoUrl: String = "",
    val scoreText: String = "",
    val status: String = MatchStatus.UPCOMING.name,
    val startTimeEpochMs: Long = 0L,
    val endTimeEpochMs: Long? = null,
    val venue: String = "",
    val matchBannerUrl: String = "",
    val liveStreamUrl: String = "",
    val streamSourceLabel: String = "",
    val streamServers: List<SportsStreamServer> = emptyList(),
    @get:PropertyName("isVisible")
    @PropertyName("isVisible")
    val isVisible: Boolean = true,
    @get:PropertyName("isFeatured")
    @PropertyName("isFeatured")
    val isFeatured: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val categoryEnum: SportCategory get() = SportCategory.fromWire(sport)
    val storedStatusEnum: MatchStatus get() = MatchStatus.fromWire(status)
    val matchTitle: String get() = "${teamAName.ifBlank { "Team A" }} vs ${teamBName.ifBlank { "Team B" }}"
}

/**
 * Shared Cloud Firestore match highlight record aligned 1:1 with /sports_highlights/{highlightId}.
 * Accessible to normal users without login when isVisible == true.
 */
@Keep
@IgnoreExtraProperties
data class SportsHighlight(
    val highlightId: String = "",
    val sport: String = SportCategory.FOOTBALL.name,
    val title: String = "",
    val tournamentName: String = "",
    val matchId: String = "",
    val thumbnailUrl: String = "",
    val videoUrl: String = "",
    val sourceType: String = StreamSourceType.DIRECT.name,
    @get:PropertyName("embedAllowed")
    @PropertyName("embedAllowed")
    val embedAllowed: Boolean = true,
    val durationSeconds: Int = 0,
    val releaseDate: String = "",
    val sourceLabel: String = "",
    @get:PropertyName("isVisible")
    @PropertyName("isVisible")
    val isVisible: Boolean = true,
    @get:PropertyName("isFeatured")
    @PropertyName("isFeatured")
    val isFeatured: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val categoryEnum: SportCategory get() = SportCategory.fromWire(sport)
    val sourceTypeEnum: StreamSourceType get() = StreamSourceType.fromWire(sourceType)
}

object SportsHelper {
    private val ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
    private const val TWO_HOURS_MS = 2 * 60 * 60 * 1000L
    private const val FOUR_HOURS_MS = 4 * 60 * 60 * 1000L

    fun isValidMediaUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.length > 2000) return false
        return trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
    }

    /**
     * Authorized embed players must strictly use HTTPS to avoid mixed content or insecure frames.
     */
    fun isValidEmbedUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.length > 2000) return false
        return trimmed.startsWith("https://", ignoreCase = true)
    }

    fun isValidOptionalUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        return trimmed.isEmpty() || isValidMediaUrl(trimmed)
    }

    fun isValidFirestoreId(id: String): Boolean {
        return id.length in 1..128 && ID_REGEX.matches(id)
    }

    fun generateId(prefix: String, label: String): String {
        val slug = label.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "item" }
        val suffix = (System.currentTimeMillis() % 100_000L).toString()
        return "${prefix}_${slug}_$suffix".take(120)
    }

    /**
     * Returns enabled, valid authorized servers ordered by ascending priority (1 = highest).
     * Seamlessly falls back to legacy liveStreamUrl if streamServers is empty.
     */
    fun getOrderedActiveServers(match: SportsMatch): List<SportsStreamServer> {
        val fromList = match.streamServers
            .filter { it.isEnabled && isValidMediaUrl(it.url) }
            .sortedWith(compareBy<SportsStreamServer> { it.priority }.thenBy { it.label.lowercase(Locale.US) })
        if (fromList.isNotEmpty()) return fromList

        return if (isValidMediaUrl(match.liveStreamUrl)) {
            listOf(
                SportsStreamServer(
                    serverId = "legacy_primary",
                    label = match.streamSourceLabel.ifBlank { "Server 1 — Official Source" },
                    url = match.liveStreamUrl.trim(),
                    sourceType = StreamSourceType.DIRECT.name,
                    priority = 1,
                    isEnabled = true,
                    embedAllowed = true
                )
            )
        } else {
            emptyList()
        }
    }

    fun getHighlightServer(highlight: SportsHighlight): SportsStreamServer? {
        if (!isValidMediaUrl(highlight.videoUrl)) return null
        return SportsStreamServer(
            serverId = "hl_${highlight.highlightId}",
            label = highlight.sourceLabel.ifBlank { "Authorized Highlight" },
            url = highlight.videoUrl.trim(),
            sourceType = highlight.sourceTypeEnum.name,
            priority = 1,
            isEnabled = true,
            embedAllowed = highlight.embedAllowed
        )
    }

    /**
     * Automatically updates effective match status based on scheduled start/end time.
     * - Manually ENDED matches always remain ENDED.
     * - UPCOMING matches transition to LIVE once startTimeEpochMs passes, and ENDED after endTime.
     * - LIVE matches transition to ENDED once explicit endTimeEpochMs passes.
     */
    fun resolveEffectiveStatus(match: SportsMatch, nowMs: Long = System.currentTimeMillis()): MatchStatus {
        val stored = match.storedStatusEnum
        if (stored == MatchStatus.ENDED) return MatchStatus.ENDED

        val explicitEnd = match.endTimeEpochMs?.takeIf { it > 0L }
        val defaultDuration = if (match.categoryEnum == SportCategory.CRICKET) FOUR_HOURS_MS else TWO_HOURS_MS
        val computedEnd = explicitEnd ?: if (match.startTimeEpochMs > 0L) match.startTimeEpochMs + defaultDuration else 0L

        return when (stored) {
            MatchStatus.LIVE -> {
                if (explicitEnd != null && nowMs >= explicitEnd) MatchStatus.ENDED else MatchStatus.LIVE
            }
            MatchStatus.UPCOMING -> {
                if (match.startTimeEpochMs > 0L && nowMs >= match.startTimeEpochMs) {
                    if (computedEnd > 0L && nowMs >= computedEnd) MatchStatus.ENDED else MatchStatus.LIVE
                } else {
                    MatchStatus.UPCOMING
                }
            }
            MatchStatus.ENDED -> MatchStatus.ENDED
        }
    }

    fun formatDurationSeconds(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatMatchDate(epochMs: Long): String {
        if (epochMs <= 0L) return "TBD"
        val fmt = SimpleDateFormat("EEE, dd MMM yyyy", Locale.US)
        return fmt.format(Date(epochMs))
    }

    fun formatMatchTime(epochMs: Long): String {
        if (epochMs <= 0L) return "Time TBD"
        val fmt = SimpleDateFormat("hh:mm a", Locale.US)
        return fmt.format(Date(epochMs))
    }

    fun formatIsoDateTimeInput(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        return fmt.format(Date(epochMs))
    }

    fun parseDateTimeInput(raw: String): Long? {
        val cleaned = raw.trim().replace("T", " ")
        if (cleaned.isEmpty()) return null
        val patterns = listOf("yyyy-MM-dd HH:mm", "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd")
        for (pattern in patterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                    timeZone = TimeZone.getDefault()
                }
                val parsed = fmt.parse(cleaned)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // Try next format
            }
        }
        return null
    }

    fun formatCountdown(startTimeEpochMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (startTimeEpochMs <= 0L) return "Schedule pending"
        val diff = startTimeEpochMs - nowMs
        if (diff <= 0L) return "Starting now"
        val totalMinutes = diff / 60_000L
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes % (24 * 60)) / 60
        val minutes = totalMinutes % 60
        return when {
            days > 0L -> "Starts in ${days}d ${hours}h"
            hours > 0L -> "Starts in ${hours}h ${minutes}m"
            else -> "Starts in ${minutes.coerceAtLeast(1)}m"
        }
    }

    fun teamMonogram(teamName: String): String {
        val words = teamName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            words.isEmpty() -> "TM"
            words.size == 1 -> words[0].take(2).uppercase(Locale.US)
            else -> "${words[0].first()}${words[1].first()}".uppercase(Locale.US)
        }
    }

    fun filterMatches(
        matches: List<SportsMatch>,
        sport: SportCategory,
        status: MatchStatus,
        searchQuery: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<SportsMatch> {
        val q = searchQuery.trim().lowercase(Locale.US)
        return matches.filter { match ->
            val matchesSport = match.categoryEnum == sport
            val effectiveStatus = resolveEffectiveStatus(match, nowMs)
            val matchesStatus = effectiveStatus == status
            val matchesQuery = q.isEmpty() ||
                match.teamAName.lowercase(Locale.US).contains(q) ||
                match.teamBName.lowercase(Locale.US).contains(q) ||
                match.tournamentName.lowercase(Locale.US).contains(q) ||
                match.venue.lowercase(Locale.US).contains(q)
            matchesSport && matchesStatus && matchesQuery
        }.let { list ->
            when (status) {
                MatchStatus.LIVE -> list.sortedWith(
                    compareByDescending<SportsMatch> { it.isFeatured }
                        .thenByDescending { it.startTimeEpochMs }
                )
                MatchStatus.UPCOMING -> list.sortedWith(
                    compareBy<SportsMatch> { if (it.startTimeEpochMs > 0L) it.startTimeEpochMs else Long.MAX_VALUE }
                )
                MatchStatus.ENDED -> list.sortedByDescending { it.startTimeEpochMs }
            }
        }
    }

    fun filterHighlights(
        highlights: List<SportsHighlight>,
        sport: SportCategory,
        searchQuery: String
    ): List<SportsHighlight> {
        val q = searchQuery.trim().lowercase(Locale.US)
        return highlights.filter { hl ->
            val matchesSport = hl.categoryEnum == sport
            val matchesQuery = q.isEmpty() ||
                hl.title.lowercase(Locale.US).contains(q) ||
                hl.tournamentName.lowercase(Locale.US).contains(q) ||
                hl.sourceLabel.lowercase(Locale.US).contains(q)
            matchesSport && matchesQuery
        }.sortedWith(
            compareByDescending<SportsHighlight> { it.isFeatured }
                .thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
        )
    }
}
