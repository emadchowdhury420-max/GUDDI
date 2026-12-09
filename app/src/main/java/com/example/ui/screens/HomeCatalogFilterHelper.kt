package com.example.ui.screens

import com.example.model.MediaItem
import com.example.ui.components.RecentlyUpdatedHelper

data class HomeCollectionGroup(
    val id: String,
    val title: String,
    val filterKey: String,
    val items: List<MediaItem>
)

object HomeCatalogFilterHelper {

    fun isUpcomingItem(item: MediaItem): Boolean =
        !item.isAdult18Plus && (item.isUpcoming || item.releaseYear > 2026)

    fun isGeneralCatalogItem(item: MediaItem): Boolean =
        !item.isAdult18Plus && !isUpcomingItem(item)

    fun matchesCategoryOrGenre(item: MediaItem, filterKey: String): Boolean {
        val key = filterKey.trim()
        if (key.isEmpty()) return true

        return when (key.lowercase()) {
            "top 10", "top 10 this week" ->
                item.isTop10 || item.imdbRating >= 8.5

            "collections" ->
                item.isPinned

            "new & popular" ->
                RecentlyUpdatedHelper.isNewUpload(item) ||
                    RecentlyUpdatedHelper.parseViewCount(item.viewCount) >= 50_000.0 ||
                    item.isPinned

            "series", "web series", "series & tv shows" ->
                item.contentTypeTag.equals("SERIES", ignoreCase = true) ||
                    item.contentTypeTag.equals("DRAMA", ignoreCase = true)

            "movies" ->
                item.contentTypeTag.equals("MOVIE", ignoreCase = true)

            "drama", "k/j/c drama", "k/j/c-drama" ->
                item.genres.any { it.contains("Drama", ignoreCase = true) } ||
                    item.contentTypeTag.equals("DRAMA", ignoreCase = true) ||
                    item.languageTag.contains("KOREAN", ignoreCase = true) ||
                    item.languageTag.contains("JAPANESE", ignoreCase = true) ||
                    item.languageTag.contains("CHINESE", ignoreCase = true)

            "south indian" ->
                item.languageTag.contains("TAMIL", ignoreCase = true) ||
                    item.languageTag.contains("TELUGU", ignoreCase = true) ||
                    item.languageTag.contains("MALAYALAM", ignoreCase = true) ||
                    item.languageTag.contains("KANNADA", ignoreCase = true) ||
                    item.languageTag.contains("DUAL", ignoreCase = true) ||
                    item.industries.any { it.contains("South", ignoreCase = true) || it.contains("Tollywood", ignoreCase = true) }

            "ongoing series" ->
                !item.seriesEpisodeInfo.isNullOrBlank()

            "running" ->
                RecentlyUpdatedHelper.isRunningSeries(item)

            "anime", "anime zone" ->
                item.genres.any { it.contains("Anime", ignoreCase = true) || it.contains("Animation", ignoreCase = true) } ||
                    item.industries.any { it.contains("Anime", ignoreCase = true) } ||
                    item.title.contains("Psyren", ignoreCase = true) ||
                    item.title.contains("Anime", ignoreCase = true)

            "animation" ->
                item.genres.any { it.contains("Animation", ignoreCase = true) } ||
                    item.industries.any { it.contains("Animation", ignoreCase = true) }

            "livenow" ->
                item.contentTypeTag.equals("LIVE", ignoreCase = true) ||
                    item.genres.any { it.contains("Live", ignoreCase = true) || it.contains("Sports", ignoreCase = true) || it.contains("FIFA", ignoreCase = true) } ||
                    item.title.contains("Live", ignoreCase = true)

            "bangla dub", "bangla dubbed" ->
                item.languageTag.contains("BANGLA", ignoreCase = true) ||
                    item.audioLanguages.any { it.contains("Bangla", ignoreCase = true) }

            "hindi dub", "hindi dubbed" ->
                item.languageTag.contains("HINDI", ignoreCase = true) ||
                    item.audioLanguages.any { it.contains("Hindi", ignoreCase = true) }

            "dual audio" ->
                item.languageTag.contains("DUAL", ignoreCase = true) ||
                    item.audioLanguages.size >= 2

            "bollywood" ->
                item.industries.any { it.contains("Bollywood", ignoreCase = true) } ||
                    item.languageTag.contains("HINDI", ignoreCase = true)

            "mcu", "marvel cinematic universe" ->
                item.genres.any { it.contains("Superhero", ignoreCase = true) } ||
                    item.industries.any { it.contains("Marvel", ignoreCase = true) || it.contains("MCU", ignoreCase = true) } ||
                    item.title.contains("Marvel", ignoreCase = true) ||
                    item.title.contains("Avengers", ignoreCase = true) ||
                    item.synopsis.contains("Marvel", ignoreCase = true)

            "dc", "dc universe" ->
                item.genres.any { it.contains("Superhero", ignoreCase = true) } ||
                    item.industries.any { it.contains("DC", ignoreCase = true) } ||
                    item.title.contains("Batman", ignoreCase = true) ||
                    item.title.contains("Superman", ignoreCase = true) ||
                    item.synopsis.contains("DC", ignoreCase = true)

            "wwe" ->
                item.genres.any { it.contains("Sports", ignoreCase = true) || it.contains("Action", ignoreCase = true) } &&
                    (item.title.contains("WWE", ignoreCase = true) || item.synopsis.contains("WWE", ignoreCase = true) || item.industries.any { it.contains("WWE", ignoreCase = true) })

            "netflix" ->
                item.isGuddiOriginal || item.industries.any {
                    it.contains("Netflix", ignoreCase = true) ||
                        it.contains("Hollywood", ignoreCase = true) ||
                        it.contains("Bollywood", ignoreCase = true)
                }

            "prime" ->
                item.title.contains("Panchayat", ignoreCase = true) ||
                    item.genres.any { it.contains("Comedy", ignoreCase = true) } ||
                    item.industries.any { it.contains("Prime", ignoreCase = true) }

            "chorki" ->
                item.title.contains("Palestine", ignoreCase = true) ||
                    item.title.contains("DeSu", ignoreCase = true) ||
                    item.industries.any { it.contains("Dhallywood", ignoreCase = true) || it.contains("Chorki", ignoreCase = true) }

            "hoichoi" ->
                item.title.contains("Feluda", ignoreCase = true) ||
                    item.title.contains("Byomkesh", ignoreCase = true) ||
                    item.languageTag.contains("BANGLA", ignoreCase = true) ||
                    item.industries.any { it.contains("Hoichoi", ignoreCase = true) }

            "jiohotstar" ->
                item.genres.any { it.contains("Drama", ignoreCase = true) || it.contains("Action", ignoreCase = true) } ||
                    item.industries.any { it.contains("Hotstar", ignoreCase = true) }

            "sonyliv" ->
                item.genres.any { it.contains("Crime", ignoreCase = true) || it.contains("Thriller", ignoreCase = true) } ||
                    item.industries.any { it.contains("SonyLiv", ignoreCase = true) }

            "zee5" ->
                item.genres.any { it.contains("Suspense", ignoreCase = true) || it.contains("Mystery", ignoreCase = true) || it.contains("Thriller", ignoreCase = true) } ||
                    item.languageTag.contains("HINDI", ignoreCase = true) ||
                    item.industries.any { it.contains("Zee5", ignoreCase = true) }

            "bongo" ->
                item.languageTag.contains("BANGLA", ignoreCase = true) ||
                    item.industries.any { it.contains("Bongo", ignoreCase = true) }

            else ->
                item.genres.any { it.equals(key, ignoreCase = true) || it.contains(key, ignoreCase = true) } ||
                    item.industries.any { it.equals(key, ignoreCase = true) || it.contains(key, ignoreCase = true) } ||
                    item.languageTag.contains(key, ignoreCase = true) ||
                    item.audioLanguages.any { it.contains(key, ignoreCase = true) } ||
                    item.title.contains(key, ignoreCase = true) ||
                    item.synopsis.contains(key, ignoreCase = true) ||
                    item.tagline.contains(key, ignoreCase = true)
        }
    }

    fun matchesLanguage(item: MediaItem, languageFilter: String): Boolean {
        val key = languageFilter.trim()
        if (key.isEmpty()) return true
        return when (key.uppercase()) {
            "BANGLA DUBBED" ->
                item.languageTag.contains("BANGLA", ignoreCase = true) ||
                    item.audioLanguages.any { it.contains("Bangla", ignoreCase = true) }
            "HINDI DUBBED" ->
                item.languageTag.contains("HINDI", ignoreCase = true) ||
                    item.audioLanguages.any { it.contains("Hindi", ignoreCase = true) }
            "DUAL AUDIO" ->
                item.languageTag.contains("DUAL", ignoreCase = true) ||
                    item.audioLanguages.size >= 2
            else ->
                item.languageTag.contains(key, ignoreCase = true) ||
                    item.audioLanguages.any { it.contains(key, ignoreCase = true) }
        }
    }

    fun filterItems(
        items: List<MediaItem>,
        selectedContentType: String = "All",
        searchQuery: String = "",
        activeGenreFilter: String? = null,
        activeLanguageFilter: String? = null
    ): List<MediaItem> = items.filter { item ->
        val matchesType = when (selectedContentType) {
            "Movies" -> item.contentTypeTag.equals("MOVIE", ignoreCase = true)
            "Series" -> item.contentTypeTag.equals("SERIES", ignoreCase = true) ||
                item.contentTypeTag.equals("DRAMA", ignoreCase = true)
            "Free" -> !item.isAdult18Plus
            else -> true
        }
        val matchesSearch = searchQuery.isBlank() ||
            item.title.contains(searchQuery, ignoreCase = true) ||
            item.originalTitle.contains(searchQuery, ignoreCase = true) ||
            item.genres.any { it.contains(searchQuery, ignoreCase = true) } ||
            item.industries.any { it.contains(searchQuery, ignoreCase = true) } ||
            item.languageTag.contains(searchQuery, ignoreCase = true) ||
            item.audioLanguages.any { it.contains(searchQuery, ignoreCase = true) }

        val matchesGenre = activeGenreFilter.isNullOrBlank() || matchesCategoryOrGenre(item, activeGenreFilter)
        val matchesLang = activeLanguageFilter.isNullOrBlank() || matchesLanguage(item, activeLanguageFilter)

        matchesType && matchesSearch && matchesGenre && matchesLang
    }

    fun buildCollectionGroups(catalog: List<MediaItem>): List<HomeCollectionGroup> {
        val candidates = listOf(
            Triple("col-pinned", "Featured & Pinned Picks", "Collections"),
            Triple("col-bangla", "Bangla Cinema & Originals", "BANGLA"),
            Triple("col-hindi", "Bollywood & Hindi Hits", "HINDI"),
            Triple("col-thriller", "Crime & Thriller Saga", "THRILLER"),
            Triple("col-series", "Binge-Worthy Web Series", "Series")
        )
        return candidates.mapNotNull { (id, title, filterKey) ->
            val matched = catalog.filter { matchesCategoryOrGenre(it, filterKey) }
            if (matched.isNotEmpty()) {
                HomeCollectionGroup(id = id, title = title, filterKey = filterKey, items = matched)
            } else {
                null
            }
        }
    }
}
