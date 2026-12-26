package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ads.AdEligibilityState
import com.example.ads.AdPlacement
import com.example.ads.AdSettingsConfig
import com.example.ads.GuddiBannerAdSlot
import com.example.data.GuddiCatalogRepository
import com.example.model.ContinueWatchingEntry
import com.example.model.GenreItem
import com.example.model.LanguageItem
import com.example.model.MediaItem
import com.example.ui.components.AgeVerificationDialog
import com.example.ui.components.GuddiGenresSection
import com.example.ui.components.GuddiHeader
import com.example.ui.components.GuddiHeroCarouselBanner
import com.example.ui.components.GuddiLanguagesSection
import com.example.ui.components.GuddiRecentlyUpdated
import com.example.ui.components.GuddiShortcutsAndSearch
import com.example.ui.components.GuddiSupportAndFaq
import com.example.ui.components.RecentlyUpdatedCard
import com.example.ui.components.RecentlyUpdatedHelper
import com.example.ui.components.Top10RankedCard
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBackground
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    onMediaClick: (MediaItem) -> Unit,
    onPlayClick: (MediaItem) -> Unit,
    onWatchlistToggle: (MediaItem) -> Unit,
    onCastClick: () -> Unit,
    onShareClick: (MediaItem) -> Unit,
    onTelegramChannelClick: () -> Unit,
    onTelegramCommunityClick: () -> Unit,
    onNotificationClick: () -> Unit = {},
    unreadNotificationCount: Int = 0,
    watchlist: Set<String>,
    publishedContent: List<MediaItem> = emptyList(),
    firestoreGenres: List<GenreItem> = emptyList(),
    firestoreLanguages: List<LanguageItem> = emptyList(),
    continueWatchingMap: Map<String, ContinueWatchingEntry> = emptyMap(),
    adSettings: AdSettingsConfig = AdSettingsConfig(),
    adEligibility: AdEligibilityState = AdEligibilityState(),
    bhootStories: List<com.example.audio.BhootAudioStory> = emptyList(),
    bhootArtists: List<com.example.audio.BhootArtist> = emptyList(),
    audioPlaybackState: com.example.audio.BhootPlaybackState = com.example.audio.BhootPlaybackState(),
    onPlayBhootStory: (com.example.audio.BhootAudioStory) -> Unit = {},
    onOpenBhootHub: () -> Unit = {},
    sportsMatches: List<com.example.sports.SportsMatch> = emptyList(),
    sportsHighlights: List<com.example.sports.SportsHighlight> = emptyList(),
    onOpenSportsHub: (com.example.sports.SportCategory, com.example.sports.SportsSubTab) -> Unit = { _, _ -> },
    onWatchSportsLive: (com.example.sports.SportsMatch) -> Unit = {},
    onOpenAdminPanel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedContentType by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var activeGenreFilter by remember { mutableStateOf<String?>(null) }
    var activeLanguageFilter by remember { mutableStateOf<String?>(null) }
    var showAgeVerification by remember { mutableStateOf(false) }
    var isAgeVerified by remember { mutableStateOf(false) }
    var showAdultContentModal by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // Strict separation between general catalog and Upcoming releases
    val upcomingItems = remember(publishedContent) {
        publishedContent.filter { HomeCatalogFilterHelper.isUpcomingItem(it) }
    }

    val mergedCatalog = remember(publishedContent) {
        val cmsGeneral = publishedContent.filter { HomeCatalogFilterHelper.isGeneralCatalogItem(it) }
        val cmsIds = cmsGeneral.map { it.id }.toSet()
        cmsGeneral + GuddiCatalogRepository.recentlyUpdatedItems.filter {
            it.id !in cmsIds && HomeCatalogFilterHelper.isGeneralCatalogItem(it)
        }
    }

    val heroItems = remember(publishedContent) {
        val cmsHero = publishedContent.filter { HomeCatalogFilterHelper.isGeneralCatalogItem(it) }.take(4)
        val cmsIds = cmsHero.map { it.id }.toSet()
        (cmsHero + GuddiCatalogRepository.heroCarouselItems.filter { it.id !in cmsIds }).take(6)
    }

    val adultPool = remember(publishedContent) {
        val cmsAdult = publishedContent.filter { it.isAdult18Plus }
        val cmsIds = cmsAdult.map { it.id }.toSet()
        cmsAdult + GuddiCatalogRepository.adultItems.filter { it.id !in cmsIds }
    }

    val shortcutTiles = remember { GuddiCatalogRepository.shortcutTiles }
    val ottPlatforms = remember { GuddiCatalogRepository.ottPlatforms }
    val specialZones = remember { GuddiCatalogRepository.specialZones }
    val genres = remember(firestoreGenres) {
        if (firestoreGenres.isNotEmpty()) firestoreGenres else GuddiCatalogRepository.genresList
    }
    val languages = remember(firestoreLanguages) {
        if (firestoreLanguages.isNotEmpty()) firestoreLanguages else GuddiCatalogRepository.languagesList
    }
    val faqs = remember { GuddiCatalogRepository.faqList }

    val continueWatchingItems = remember(continueWatchingMap, mergedCatalog, heroItems) {
        val allKnown = (heroItems + mergedCatalog).associateBy { it.id }
        continueWatchingMap.values.mapNotNull { entry ->
            val media = allKnown[entry.contentId] ?: return@mapNotNull null
            media.copy(
                continueWatchingProgress = entry.progressPercentage.coerceIn(0f, 1f),
                resumePositionMs = entry.positionMs
            )
        }
    }

    val filteredRecentlyUpdated = remember(
        mergedCatalog,
        selectedContentType,
        searchQuery,
        activeGenreFilter,
        activeLanguageFilter
    ) {
        HomeCatalogFilterHelper.filterItems(
            items = mergedCatalog,
            selectedContentType = selectedContentType,
            searchQuery = searchQuery,
            activeGenreFilter = activeGenreFilter,
            activeLanguageFilter = activeLanguageFilter
        )
    }

    val collectionGroups = remember(mergedCatalog) {
        HomeCatalogFilterHelper.buildCollectionGroups(mergedCatalog)
    }

    val top10Items = remember(mergedCatalog) {
        mergedCatalog.filter { it.isTop10 || it.imdbRating >= 8.5 }.take(10)
            .ifEmpty { mergedCatalog.take(10) }
    }
    val newAndPopularItems = remember(mergedCatalog) {
        mergedCatalog.filter {
            RecentlyUpdatedHelper.isNewUpload(it) ||
                RecentlyUpdatedHelper.parseViewCount(it.viewCount) >= 50_000.0 ||
                it.isPinned
        }.take(12)
    }
    val seriesItems = remember(mergedCatalog) {
        mergedCatalog.filter {
            it.contentTypeTag.equals("SERIES", ignoreCase = true) ||
                it.contentTypeTag.equals("DRAMA", ignoreCase = true)
        }
    }
    val dramaItems = remember(mergedCatalog) {
        mergedCatalog.filter { HomeCatalogFilterHelper.matchesCategoryOrGenre(it, "K/J/C Drama") }
    }
    val southIndianItems = remember(mergedCatalog) {
        mergedCatalog.filter { HomeCatalogFilterHelper.matchesCategoryOrGenre(it, "South Indian") }
    }
    val ongoingItems = remember(mergedCatalog) {
        mergedCatalog.filter { HomeCatalogFilterHelper.matchesCategoryOrGenre(it, "Ongoing Series") }
    }
    val animeItems = remember(mergedCatalog) {
        mergedCatalog.filter { HomeCatalogFilterHelper.matchesCategoryOrGenre(it, "Anime Zone") }
    }
    val animationItems = remember(mergedCatalog) {
        mergedCatalog.filter { HomeCatalogFilterHelper.matchesCategoryOrGenre(it, "Animation") }
    }

    val activeFilterSummary = remember(
        selectedContentType,
        searchQuery,
        activeGenreFilter,
        activeLanguageFilter
    ) {
        buildList {
            if (selectedContentType != "All") add("Type: $selectedContentType")
            if (searchQuery.isNotBlank()) add("Search: \"${searchQuery.trim()}\"")
            if (!activeGenreFilter.isNullOrBlank()) add("Category/Genre: $activeGenreFilter")
            if (!activeLanguageFilter.isNullOrBlank()) add("Language: $activeLanguageFilter")
        }.takeIf { it.isNotEmpty() }?.joinToString(" • ")
    }

    val displaySectionTitle = remember(activeGenreFilter, activeLanguageFilter, searchQuery, selectedContentType) {
        val genreFilter = activeGenreFilter
        val langFilter = activeLanguageFilter
        when {
            !genreFilter.isNullOrBlank() -> genreFilter.uppercase()
            !langFilter.isNullOrBlank() -> langFilter.uppercase()
            searchQuery.isNotBlank() -> "SEARCH RESULTS"
            selectedContentType != "All" -> selectedContentType.uppercase()
            else -> "RECENTLY UPDATED"
        }
    }

    val clearAllFilters: () -> Unit = {
        selectedContentType = "All"
        searchQuery = ""
        activeGenreFilter = null
        activeLanguageFilter = null
    }

    // Compute exact LazyColumn item index of the primary 30-card display section
    val hasActiveChips = activeGenreFilter != null || activeLanguageFilter != null
    val recentlyUpdatedItemIndex = 3 +
        (if (hasActiveChips) 1 else 0) +
        (if (continueWatchingItems.isNotEmpty()) 1 else 0)

    val scrollToDisplayArea: () -> Unit = {
        coroutineScope.launch {
            listState.animateScrollToItem(recentlyUpdatedItemIndex)
        }
    }

    val applyCategoryFilter: (String) -> Unit = { filterKey ->
        activeGenreFilter = filterKey
        scrollToDisplayArea()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GuddiBackground)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_dashboard_scroll"),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            // 0. Featured Hero Carousel Banner
            item {
                GuddiHeroCarouselBanner(
                    items = heroItems,
                    onPlayClick = onPlayClick,
                    onAddToListClick = onWatchlistToggle,
                    onShareClick = onShareClick,
                    onItemClick = onMediaClick,
                    watchlist = watchlist
                )
            }

            // Dedicated Top Entry Card: GUDDI BHOOT.COM Audio
            item(key = "guddi_featured_zone_cards") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GuddiZoneEntryCard(
                        icon = Icons.Default.Headphones,
                        title = "GUDDI BHOOT.COM",
                        badgeText = "LIVE AUDIO",
                        subtitle = "ভয়ের অডিও রাত • Bengali Horror Audio Stories",
                        ctaText = "Listen",
                        testTag = "home_entry_card_guddi_audio",
                        onClick = onOpenBhootHub
                    )
                }
            }

            // 1. Category Shortcuts, WATCH BY OTT, Search & Special Collections
            item {
                GuddiShortcutsAndSearch(
                    selectedFilter = selectedContentType,
                    onFilterSelected = { selectedContentType = it },
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    onSearchSubmit = { query ->
                        searchQuery = query
                        if (query.isNotBlank()) scrollToDisplayArea()
                    },
                    shortcutTiles = shortcutTiles,
                    onShortcutClick = { tile ->
                        val next = if (activeGenreFilter == tile.label) null else tile.label
                        activeGenreFilter = next
                        if (next != null) scrollToDisplayArea()
                    },
                    ottPlatforms = ottPlatforms,
                    onOttPlatformClick = { platform ->
                        val next = if (activeGenreFilter == platform.name) null else platform.name
                        activeGenreFilter = next
                        if (next != null) scrollToDisplayArea()
                    },
                    specialZones = specialZones,
                    onSpecialZoneClick = { zone ->
                        val next = if (activeGenreFilter == zone.label) null else zone.label
                        activeGenreFilter = next
                        if (next != null) scrollToDisplayArea()
                    },
                    onAdultSectionClick = {
                        if (isAgeVerified) showAdultContentModal = true else showAgeVerification = true
                    },
                    activeOttFilter = activeGenreFilter,
                    onAllOttClick = { activeGenreFilter = null },
                    activeLanguageFilter = activeLanguageFilter,
                    onQuickGenreFilter = { genre ->
                        activeGenreFilter = if (activeGenreFilter == genre) null else genre
                        if (activeGenreFilter != null) scrollToDisplayArea()
                    },
                    onQuickLanguageFilter = { lang ->
                        activeLanguageFilter = if (activeLanguageFilter == lang) null else lang
                        if (activeLanguageFilter != null) scrollToDisplayArea()
                    },
                    onClearAllFilters = clearAllFilters,
                    onAudioClick = onOpenBhootHub
                )
            }

            // Active Filter Indicator Chip Bar (optional item)
            if (hasActiveChips) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        activeGenreFilter?.let { g ->
                            ActiveFilterPill(label = "Filter: $g") { activeGenreFilter = null }
                        }
                        activeLanguageFilter?.let { l ->
                            ActiveFilterPill(label = "Language: $l") { activeLanguageFilter = null }
                        }
                    }
                }
            }

            // Approved 320x50 Home Banner Ad Slot (suppressed automatically for active subscribers)
            item {
                GuddiBannerAdSlot(
                    placement = AdPlacement.HOME_BANNER,
                    adSettings = adSettings,
                    eligibility = adEligibility
                )
            }

            // Continue Watching Row (optional item)
            if (continueWatchingItems.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "CONTINUE WATCHING",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 20.sp,
                        letterSpacing = 1.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(continueWatchingItems, key = { it.id }) { cwItem ->
                            ContinueWatchingCard(
                                item = cwItem,
                                onClick = { onPlayClick(cwItem) }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }

            // PART 01 & PART 04: Primary 30-Card 2-Column Display & Combined Search Results Area
            item(key = "recently_updated_anchor") {
                GuddiRecentlyUpdated(
                    items = filteredRecentlyUpdated,
                    onMediaClick = onMediaClick,
                    sectionTitle = displaySectionTitle,
                    activeFilterSummary = activeFilterSummary,
                    onClearFilter = clearAllFilters
                )
            }

            // GUDDI Sports Zone Promotional Entry (Immediately below Movie Cards and immediately above Upcoming Movies)
            item(key = "guddi_sports_zone_section") {
                Spacer(modifier = Modifier.height(20.dp))
                com.example.sports.SportsZoneHomeSection(
                    matches = sportsMatches,
                    highlights = sportsHighlights,
                    onOpenHub = onOpenSportsHub,
                    onWatchLive = onWatchSportsLive
                )
                Spacer(modifier = Modifier.height(24.dp))
            }

            // PART 02: Upcoming Movies Section (strictly isolated from general catalog)
            item(key = "upcoming_movies_section") {
                Spacer(modifier = Modifier.height(4.dp))
                UpcomingMoviesSection(
                    upcomingItems = upcomingItems,
                    onMediaClick = onMediaClick
                )
            }

            // PART 03: Exact Category Display Sequence (1..10)
            // 1. Top 10 This Week
            item {
                Spacer(modifier = Modifier.height(24.dp))
                CategorySectionHeader(
                    title = "TOP 10 THIS WEEK",
                    iconRes = "🏆",
                    onShowAllClick = { applyCategoryFilter("Top 10") }
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(top10Items, key = { _, item -> "top10_${item.id}" }) { index, item ->
                        Top10RankedCard(
                            rank = index + 1,
                            item = item,
                            onClick = onMediaClick
                        )
                    }
                }
            }

            // 2. Collections
            item {
                Spacer(modifier = Modifier.height(24.dp))
                CategorySectionHeader(
                    title = "COLLECTIONS",
                    iconRes = "📚",
                    onShowAllClick = { applyCategoryFilter("Collections") }
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(collectionGroups, key = { it.id }) { group ->
                        CollectionGroupCard(
                            group = group,
                            onClick = { applyCategoryFilter(group.filterKey) }
                        )
                    }
                }
            }

            // 3. New & Popular
            item {
                CategoryCarouselSection(
                    title = "NEW & POPULAR",
                    iconRes = "🔥",
                    items = newAndPopularItems,
                    onShowAllClick = { applyCategoryFilter("New & Popular") },
                    onMediaClick = onMediaClick
                )
            }

            // 4. Series & TV Shows
            item {
                CategoryCarouselSection(
                    title = "SERIES & TV SHOWS",
                    iconRes = "📺",
                    items = seriesItems,
                    onShowAllClick = { applyCategoryFilter("Series") },
                    onMediaClick = onMediaClick
                )
            }

            // 5. K/J/C Drama
            item {
                CategoryCarouselSection(
                    title = "K/J/C DRAMA",
                    iconRes = "🇰🇷",
                    items = dramaItems,
                    onShowAllClick = { applyCategoryFilter("K/J/C Drama") },
                    onMediaClick = onMediaClick
                )
            }

            // 6. South Indian
            item {
                CategoryCarouselSection(
                    title = "SOUTH INDIAN",
                    iconRes = "🎬",
                    items = southIndianItems,
                    onShowAllClick = { applyCategoryFilter("South Indian") },
                    onMediaClick = onMediaClick
                )
            }

            // 7. Ongoing Series
            item {
                CategoryCarouselSection(
                    title = "ONGOING SERIES",
                    iconRes = "⏳",
                    items = ongoingItems,
                    onShowAllClick = { applyCategoryFilter("Ongoing Series") },
                    onMediaClick = onMediaClick
                )
            }

            // 8. Anime Zone
            item {
                CategoryCarouselSection(
                    title = "ANIME ZONE",
                    iconRes = "🍥",
                    items = animeItems,
                    onShowAllClick = { applyCategoryFilter("Anime Zone") },
                    onMediaClick = onMediaClick
                )
            }

            // 9. Animation
            item {
                CategoryCarouselSection(
                    title = "ANIMATION",
                    iconRes = "🎨",
                    items = animationItems,
                    onShowAllClick = { applyCategoryFilter("Animation") },
                    onMediaClick = onMediaClick
                )
            }

            // 10. Other Existing Categories: 18+ Adult (Age-Gated)
            item {
                Spacer(modifier = Modifier.height(24.dp))
                CategorySectionHeader(
                    title = "18+ ADULT",
                    iconRes = "🔞",
                    onShowAllClick = {
                        if (isAgeVerified) showAdultContentModal = true else showAgeVerification = true
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(adultPool, key = { "adult_${it.id}" }) { item ->
                        RecentlyUpdatedCard(
                            item = item,
                            onClick = {
                                if (isAgeVerified) onMediaClick(item) else showAgeVerification = true
                            },
                            modifier = Modifier.width(166.dp)
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }

            // Browse Banner Ad Slot
            item {
                GuddiBannerAdSlot(
                    placement = AdPlacement.BROWSE_BANNER,
                    adSettings = adSettings,
                    eligibility = adEligibility
                )
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }

            // GUDDI Bhoot.com Audio Inline Preview Section
            item(key = "bhoot_audio_stories_section") {
                com.example.audio.BhootAudioHomeSection(
                    stories = bhootStories,
                    artists = bhootArtists,
                    playbackState = audioPlaybackState,
                    onPlayStory = onPlayBhootStory,
                    onOpenHub = onOpenBhootHub
                )
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Genres Section (2-Column Grid -> filters directly into top 30 display area)
            item {
                GuddiGenresSection(
                    genres = genres,
                    onGenreClick = { genre ->
                        val next = if (activeGenreFilter == genre.name) null else genre.name
                        activeGenreFilter = next
                        if (next != null) scrollToDisplayArea()
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(28.dp)) }

            // Languages Section (2-Column Grid -> filters directly into top 30 display area)
            item {
                GuddiLanguagesSection(
                    languages = languages,
                    onLanguageClick = { lang ->
                        val next = if (activeLanguageFilter == lang.name) null else lang.name
                        activeLanguageFilter = next
                        if (next != null) scrollToDisplayArea()
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(28.dp)) }

            // Official Telegram Channel & Community + FAQ Section
            item {
                GuddiSupportAndFaq(
                    faqs = faqs,
                    onTelegramChannelClick = onTelegramChannelClick,
                    onTelegramCommunityClick = onTelegramCommunityClick
                )
            }

            // Footer Branding
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 36.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "GUDDI OTT STREAMING NETWORK",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 16.sp,
                        letterSpacing = 1.5.sp,
                        color = GuddiRedPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Stream All Movies, Dramas & Series • Unlimited Free Access",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextMuted
                    )
                }
            }
        }

        // Floating Top Header overlaying the Hero banner
        GuddiHeader(
            onLogoClick = clearAllFilters,
            onCastClick = onCastClick,
            onNotificationClick = onNotificationClick,
            unreadNotificationCount = unreadNotificationCount,
            onSecretLogoTap = onOpenAdminPanel,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        if (showAgeVerification) {
            AgeVerificationDialog(
                onConfirm = {
                    isAgeVerified = true
                    showAgeVerification = false
                    showAdultContentModal = true
                },
                onDismiss = {
                    showAgeVerification = false
                }
            )
        }

        if (showAdultContentModal) {
            AdultContentModal(
                items = adultPool,
                onDismiss = { showAdultContentModal = false },
                onMediaClick = onMediaClick
            )
        }
    }
}

@Composable
private fun CategoryCarouselSection(
    title: String,
    iconRes: String,
    items: List<MediaItem>,
    onShowAllClick: () -> Unit,
    onMediaClick: (MediaItem) -> Unit
) {
    Spacer(modifier = Modifier.height(24.dp))
    CategorySectionHeader(
        title = title,
        iconRes = iconRes,
        onShowAllClick = onShowAllClick
    )
    Spacer(modifier = Modifier.height(10.dp))
    if (items.isEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(GuddiSurface)
                .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
                .clickable(onClick = onShowAllClick)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "No titles published in $title yet",
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                color = GuddiTextMuted
            )
            Text(
                text = "Browse ›",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = Color(0xFF00BFA5)
            )
        }
    } else {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items, key = { "${title}_${it.id}" }) { item ->
                RecentlyUpdatedCard(
                    item = item,
                    onClick = onMediaClick,
                    modifier = Modifier.width(166.dp)
                )
            }
        }
    }
}

@Composable
private fun CollectionGroupCard(
    group: HomeCollectionGroup,
    onClick: () -> Unit
) {
    val previewPosters = group.items.map { it.posterUrl }.filter { it.isNotBlank() }.take(3)
    Column(
        modifier = Modifier
            .width(190.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0D1117))
            .border(1.dp, Color(0xFF232B38), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("collection_card_${group.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .background(GuddiSurfaceVariant)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                previewPosters.forEach { poster ->
                    AsyncImage(
                        model = poster,
                        contentDescription = group.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xCC0D1117))
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF00796B))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "${group.items.size} titles",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = Color.White
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CollectionsBookmark,
                contentDescription = null,
                tint = Color(0xFF00BFA5),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = group.title,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ActiveFilterPill(label: String, onClear: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(GuddiRedPrimary.copy(alpha = 0.2f))
            .border(1.dp, GuddiRedPrimary, RoundedCornerShape(20.dp))
            .clickable(onClick = onClear)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            color = Color.White
        )
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Clear Filter",
            tint = Color.White,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun ContinueWatchingCard(
    item: MediaItem,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(GuddiSurfaceVariant)
            .border(1.dp, Color(0xFF2A2E3D), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = item.backdropUrl.ifBlank { item.posterUrl },
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
        )
        LinearProgressIndicator(
            progress = { item.continueWatchingProgress ?: 0.1f },
            color = GuddiRedPrimary,
            trackColor = GuddiSurface,
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
        )
        Text(
            text = item.title,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun CategorySectionHeader(
    title: String,
    iconRes: String,
    onShowAllClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(20.dp)
                    .background(Color(0xFF00BFA5), RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$iconRes $title",
                fontFamily = BebasNeueFontFamily,
                fontSize = 20.sp,
                letterSpacing = 1.sp,
                color = Color.White
            )
        }
        Surface(
            onClick = onShowAllClick,
            shape = RoundedCornerShape(8.dp),
            color = GuddiSurfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, Color(0xFF2C323E), RoundedCornerShape(8.dp))
        ) {
            Text(
                text = "Show All ›",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun UpcomingMoviesSection(
    upcomingItems: List<MediaItem>,
    onMediaClick: (MediaItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("upcoming_movies_section")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(20.dp)
                        .background(GuddiRedPrimary, RoundedCornerShape(2.dp))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "UPCOMING MOVIES & SERIES",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 20.sp,
                    letterSpacing = 1.sp,
                    color = Color.White
                )
            }
            if (upcomingItems.isNotEmpty()) {
                Text(
                    text = "${upcomingItems.size} scheduled",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = Color(0xFFFFB300)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        if (upcomingItems.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = "Upcoming Schedule",
                    tint = Color(0xFFFFB300),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "No upcoming releases scheduled yet. Admin-published upcoming titles will appear separately here.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = GuddiTextMuted
                )
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(upcomingItems, key = { "upcoming_${it.id}" }) { item ->
                    val releaseBadge = item.releaseDateLabel.ifBlank {
                        if (item.releaseYear > 0) "${item.releaseYear}" else "COMING SOON"
                    }
                    Column(
                        modifier = Modifier
                            .width(156.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0A0B0F))
                            .border(1.dp, Color(0xFF282E3A), RoundedCornerShape(10.dp))
                            .clickable { onMediaClick(item) }
                            .testTag("upcoming_card_${item.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        ) {
                            AsyncImage(
                                model = item.posterUrl,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFFFF8F00))
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = releaseBadge,
                                    fontFamily = BebasNeueFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color.Black
                                )
                            }
                            if (item.qualityTag.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFF103F7F))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = item.qualityTag,
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.sp,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            if (item.languageTag.isNotBlank() || item.contentTypeTag.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (item.languageTag.isNotBlank()) {
                                        Text(
                                            text = item.languageTag,
                                            fontFamily = OutfitFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 8.sp,
                                            color = Color(0xFF00E676),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.width(1.dp))
                                    }
                                    if (item.contentTypeTag.isNotBlank()) {
                                        Text(
                                            text = item.contentTypeTag.uppercase(),
                                            fontFamily = OutfitFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 8.sp,
                                            color = Color(0xFFFFB300)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            Text(
                                text = item.title,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuddiZoneEntryCard(
    icon: ImageVector,
    title: String,
    badgeText: String,
    subtitle: String,
    ctaText: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF2B0A0C),
                        Color(0xFF140B0C),
                        Color(0xFF0E0E10)
                    )
                )
            )
            .border(1.dp, GuddiRedPrimary.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(GuddiRedPrimary, Color(0xFF7F0000))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 17.sp,
                    letterSpacing = 0.6.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(GuddiRedPrimary)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badgeText,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
            Text(
                text = subtitle,
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = GuddiTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0x33FFFFFF))
                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = ctaText,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = Color.White
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

