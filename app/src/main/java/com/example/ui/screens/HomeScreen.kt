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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.bhoot.BhootEntryBanner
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
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBackground
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@Composable
fun HomeScreen(
    onMediaClick: (MediaItem) -> Unit,
    onPlayClick: (MediaItem) -> Unit,
    onWatchlistToggle: (MediaItem) -> Unit,
    onCastClick: () -> Unit,
    onSubscribeClick: () -> Unit,
    onShareClick: (MediaItem) -> Unit,
    onFacebookClick: () -> Unit,
    onTelegramClick: () -> Unit,
    onNotificationClick: () -> Unit = {},
    unreadNotificationCount: Int = 0,
    watchlist: Set<String>,
    publishedContent: List<MediaItem> = emptyList(),
    firestoreGenres: List<GenreItem> = emptyList(),
    firestoreLanguages: List<LanguageItem> = emptyList(),
    continueWatchingMap: Map<String, ContinueWatchingEntry> = emptyMap(),
    adSettings: AdSettingsConfig = AdSettingsConfig(),
    adEligibility: AdEligibilityState = AdEligibilityState(),
    onBhootClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedContentType by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var activeGenreFilter by remember { mutableStateOf<String?>(null) }
    var activeLanguageFilter by remember { mutableStateOf<String?>(null) }
    var showAgeVerification by remember { mutableStateOf(false) }
    var isAgeVerified by remember { mutableStateOf(false) }
    var showAdultContentModal by remember { mutableStateOf(false) }

    val mergedCatalog = remember(publishedContent) {
        val cmsGeneral = publishedContent.filter { !it.isAdult18Plus }
        val cmsIds = cmsGeneral.map { it.id }.toSet()
        cmsGeneral + GuddiCatalogRepository.recentlyUpdatedItems.filter { it.id !in cmsIds && !it.isAdult18Plus }
    }

    val heroItems = remember(publishedContent) {
        val cmsHero = publishedContent.filter { !it.isAdult18Plus }.take(4)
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
        mergedCatalog.filter { item ->
            val matchesType = when (selectedContentType) {
                "Movies" -> item.contentTypeTag.equals("MOVIE", ignoreCase = true)
                "Series" -> item.contentTypeTag.equals("SERIES", ignoreCase = true) ||
                    item.contentTypeTag.equals("DRAMA", ignoreCase = true)
                else -> true
            }
            val matchesSearch = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.genres.any { it.contains(searchQuery, ignoreCase = true) } ||
                item.languageTag.contains(searchQuery, ignoreCase = true) ||
                item.audioLanguages.any { it.contains(searchQuery, ignoreCase = true) }

            val genreFilter = activeGenreFilter
            val langFilter = activeLanguageFilter

            val matchesGenre = genreFilter == null ||
                item.genres.any { it.equals(genreFilter, ignoreCase = true) } ||
                item.industries.any { it.equals(genreFilter, ignoreCase = true) } ||
                item.title.contains(genreFilter, ignoreCase = true) ||
                item.synopsis.contains(genreFilter, ignoreCase = true) ||
                item.tagline.contains(genreFilter, ignoreCase = true) ||
                (genreFilter.equals("Netflix", ignoreCase = true) && (item.isGuddiOriginal || item.industries.any { it.contains("Hollywood", ignoreCase = true) || it.contains("Bollywood", ignoreCase = true) || it.contains("Netflix", ignoreCase = true) })) ||
                (genreFilter.equals("Prime", ignoreCase = true) && (item.title.contains("Panchayat", ignoreCase = true) || item.genres.any { it.contains("Comedy", ignoreCase = true) } || item.industries.any { it.contains("Prime", ignoreCase = true) })) ||
                (genreFilter.equals("Chorki", ignoreCase = true) && (item.title.contains("Palestine", ignoreCase = true) || item.title.contains("DeSu", ignoreCase = true) || item.industries.any { it.contains("Dhallywood", ignoreCase = true) || it.contains("Chorki", ignoreCase = true) })) ||
                (genreFilter.equals("Hoichoi", ignoreCase = true) && (item.title.contains("Feluda", ignoreCase = true) || item.title.contains("Byomkesh", ignoreCase = true) || item.languageTag.contains("BANGLA", ignoreCase = true) || item.industries.any { it.contains("Hoichoi", ignoreCase = true) })) ||
                (genreFilter.equals("JioHotstar", ignoreCase = true) && (item.genres.any { it.contains("Drama", ignoreCase = true) || it.contains("Action", ignoreCase = true) } || item.industries.any { it.contains("Hotstar", ignoreCase = true) })) ||
                (genreFilter.equals("SonyLiv", ignoreCase = true) && (item.genres.any { it.contains("Crime", ignoreCase = true) || it.contains("Thriller", ignoreCase = true) } || item.industries.any { it.contains("SonyLiv", ignoreCase = true) })) ||
                (genreFilter.equals("Zee5", ignoreCase = true) && (item.genres.any { it.contains("Suspense", ignoreCase = true) || it.contains("Mystery", ignoreCase = true) || it.contains("Thriller", ignoreCase = true) } || item.languageTag.contains("HINDI", ignoreCase = true) || item.industries.any { it.contains("Zee5", ignoreCase = true) })) ||
                (genreFilter.equals("Bongo", ignoreCase = true) && (item.languageTag.contains("BANGLA", ignoreCase = true) || item.industries.any { it.contains("Bongo", ignoreCase = true) }))
            val matchesLang = langFilter == null ||
                item.languageTag.contains(langFilter, ignoreCase = true) ||
                item.audioLanguages.any { it.contains(langFilter, ignoreCase = true) }

            matchesType && matchesSearch && matchesGenre && matchesLang
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GuddiBackground)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_dashboard_scroll"),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            // 1. Featured Hero Carousel Banner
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

            // 1b. Bhoot.com Bengali Horror Audio Platform Entry Point Banner
            item {
                BhootEntryBanner(onClick = onBhootClick)
            }

            // 2. Category Shortcuts, WATCH BY OTT, Search & Special Collections
            item {
                GuddiShortcutsAndSearch(
                    selectedFilter = selectedContentType,
                    onFilterSelected = { selectedContentType = it },
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    onSearchSubmit = { query -> searchQuery = query },
                    shortcutTiles = shortcutTiles,
                    onShortcutClick = { tile ->
                        activeGenreFilter = if (activeGenreFilter == tile.label) null else tile.label
                    },
                    ottPlatforms = ottPlatforms,
                    onOttPlatformClick = { platform ->
                        activeGenreFilter = if (activeGenreFilter == platform.name) null else platform.name
                    },
                    specialZones = specialZones,
                    onSpecialZoneClick = { zone ->
                        activeGenreFilter = if (activeGenreFilter == zone.label) null else zone.label
                    },
                    onAdultSectionClick = {
                        if (isAgeVerified) {
                            showAdultContentModal = true
                        } else {
                            showAgeVerification = true
                        }
                    },
                    activeOttFilter = activeGenreFilter,
                    onAllOttClick = { activeGenreFilter = null },
                    activeLanguageFilter = activeLanguageFilter,
                    onQuickGenreFilter = { genre ->
                        activeGenreFilter = if (activeGenreFilter == genre) null else genre
                    },
                    onQuickLanguageFilter = { lang ->
                        activeLanguageFilter = if (activeLanguageFilter == lang) null else lang
                    },
                    onClearAllFilters = {
                        selectedContentType = "All"
                        searchQuery = ""
                        activeGenreFilter = null
                        activeLanguageFilter = null
                    }
                )
            }

            // Active Filter Indicator Chip Bar
            if (activeGenreFilter != null || activeLanguageFilter != null) {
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

            // 2b. Approved 320x50 Home Banner Ad Slot (suppressed automatically for active subscribers)
            item {
                GuddiBannerAdSlot(
                    placement = AdPlacement.HOME_BANNER,
                    adSettings = adSettings,
                    eligibility = adEligibility
                )
            }

            // Continue Watching Row (synced from Firestore)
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

            item { Spacer(modifier = Modifier.height(24.dp)) }

            // 3. Recently Updated Section
            item {
                GuddiRecentlyUpdated(
                    items = filteredRecentlyUpdated,
                    onMediaClick = onMediaClick
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }

            // 3b. Approved 320x50 Browse Banner Ad Slot between Recently Updated & Genres
            item {
                GuddiBannerAdSlot(
                    placement = AdPlacement.BROWSE_BANNER,
                    adSettings = adSettings,
                    eligibility = adEligibility
                )
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }

            // 4. Genres Section (2-Column Grid)
            item {
                GuddiGenresSection(
                    genres = genres,
                    onGenreClick = { genre ->
                        activeGenreFilter = if (activeGenreFilter == genre.name) null else genre.name
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(28.dp)) }

            // 5. Languages Section (2-Column Grid)
            item {
                GuddiLanguagesSection(
                    languages = languages,
                    onLanguageClick = { lang ->
                        activeLanguageFilter = if (activeLanguageFilter == lang.name) null else lang.name
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(28.dp)) }

            // 6. Community Support & FAQ Section
            item {
                GuddiSupportAndFaq(
                    faqs = faqs,
                    onJoinGroupClick = onFacebookClick,
                    onTelegramClick = onTelegramClick
                )
            }

            // 7. Footer Branding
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
            onLogoClick = {
                selectedContentType = "All"
                searchQuery = ""
                activeGenreFilter = null
                activeLanguageFilter = null
            },
            onCastClick = onCastClick,
            onSubscribeClick = onSubscribeClick,
            onNotificationClick = onNotificationClick,
            unreadNotificationCount = unreadNotificationCount,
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
