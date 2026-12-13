package com.example.model

data class MediaItem(
    val id: String,
    val title: String,
    val originalTitle: String = "",
    val tagline: String = "",
    val synopsis: String,
    val posterRes: Int? = null,
    val backdropRes: Int? = null,
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val videoUrl: String = "",
    val trailerUrl: String = "",
    val releaseYear: Int = 2026,
    val durationMinutes: Int = 120,
    val episodesCount: Int? = null,
    val seasonsCount: Int? = null,
    val maturityRating: String = "18+",
    val qualityBadges: List<String> = listOf("4K WEB-DL", "HDR10+", "DOLBY ATMOS"),
    val genres: List<String> = listOf("Action", "Thriller"),
    val countries: List<String> = listOf("Bangladesh"),
    val industries: List<String> = listOf("Dhallywood"),
    val matchScore: Int = 0,
    val imdbRating: Double = 0.0,
    val isGuddiOriginal: Boolean = false,
    val isTrending: Boolean = false,
    val isTop10: Boolean = false,
    val top10Rank: Int? = null,
    val cast: List<String> = emptyList(),
    val director: String = "",
    val audioLanguages: List<String> = emptyList(),
    val subtitleLanguages: List<String> = emptyList(),
    val continueWatchingProgress: Float? = null,
    val resumePositionMs: Long = 0L,
    val isPinned: Boolean = false,
    val qualityTag: String = "",
    val hasSubtitle: Boolean = false,
    val viewCount: String = "",
    val languageTag: String = "",
    val contentTypeTag: String = "MOVIE",
    val timeAgo: String = "",
    val seriesEpisodeInfo: String? = null,
    val isUpcoming: Boolean = false,
    val releaseDateLabel: String = "",
    val isAdult18Plus: Boolean = false,
    val isPublished: Boolean = true
)

data class SeasonItem(
    val seasonId: String = "",
    val contentId: String = "",
    val seasonNumber: Int = 1,
    val title: String = "Season 1"
)

data class EpisodeItem(
    val episodeId: String = "",
    val seasonId: String = "",
    val contentId: String = "",
    val episodeNumber: Int = 1,
    val title: String = "",
    val description: String = "",
    val thumbnailUrl: String = "",
    val durationMinutes: Int = 45,
    val releaseDate: String = "2026",
    val videoUrl: String = ""
)

data class ContinueWatchingEntry(
    val contentId: String,
    val episodeId: String? = null,
    val title: String = "",
    val posterUrl: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val progressPercentage: Float = 0f
)

data class GenreItem(
    val id: String,
    val name: String,
    val emoji: String,
    val count: Int = 42,
    val coverUrl: String = ""
)

data class LanguageItem(
    val id: String,
    val name: String,
    val emoji: String,
    val count: Int = 38
)

data class ShortcutTile(
    val id: String,
    val label: String,
    val emoji: String,
    val badge: String? = null
)

data class OttPlatform(
    val id: String,
    val name: String,
    val newCount: Int,
    val logoText: String,
    val logoRes: Int? = null,
    val logoBgColor: Long = 0xFFFFFFFF,
    val borderColor: Long = 0xFF333344
)

data class FaqItem(
    val question: String,
    val answer: String
)

enum class NavigationTab(val title: String, val testTag: String) {
    HOME("Home", "nav_tab_home"),
    DOWNLOADS("Downloads", "nav_tab_downloads"),
    MY_GUDDI("My GUDDI", "nav_tab_my_guddi")
}

fun isDramaOrSeriesContent(
    contentTypeTag: String,
    seasonsCount: Int?,
    episodeId: String?
): Boolean {
    if (!episodeId.isNullOrBlank()) return true
    if ((seasonsCount ?: 0) > 0) return true
    val cleanType = contentTypeTag.trim().uppercase()
    return cleanType == "DRAMA" || cleanType == "SERIES" || cleanType == "WEB_SERIES"
}
