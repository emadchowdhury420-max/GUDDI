package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ads.AdEligibilityState
import com.example.ads.AdPlacement
import com.example.ads.AdSettingsConfig
import com.example.ads.GuddiBannerAdSlot
import com.example.data.GuddiFirestoreRepository
import com.example.model.EpisodeItem
import com.example.model.MediaItem
import com.example.model.SeasonItem
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBackground
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiBorderRed
import com.example.ui.theme.GuddiGold
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedDark
import com.example.ui.theme.GuddiRedGradient
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaDetailModal(
    item: MediaItem?,
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onPlayClick: (MediaItem, EpisodeItem?, EpisodeItem?) -> Unit,
    onTrailerClick: (MediaItem) -> Unit,
    onDownloadRequest: (MediaItem, EpisodeItem?, String) -> Unit,
    onWatchlistToggle: (MediaItem) -> Unit,
    onShareClick: (MediaItem) -> Unit,
    onRateSubmit: (MediaItem, Int) -> Unit,
    isWatchlisted: Boolean,
    downloadedContentKeys: Set<String>,
    onRelatedItemClick: (MediaItem) -> Unit,
    relatedItems: List<MediaItem>,
    adSettings: AdSettingsConfig = AdSettingsConfig(),
    adEligibility: AdEligibilityState = AdEligibilityState(),
    modifier: Modifier = Modifier
) {
    if (item == null) return

    val context = LocalContext.current
    val firestoreRepo = remember { GuddiFirestoreRepository(context) }

    var seasons by remember(item.id) { mutableStateOf<List<SeasonItem>>(emptyList()) }
    var episodes by remember(item.id) { mutableStateOf<List<EpisodeItem>>(emptyList()) }
    var isLoadingSeriesData by remember(item.id) { mutableStateOf(false) }
    var selectedSeasonId by remember(item.id) { mutableStateOf<String?>(null) }
    var selectedTabIndex by remember(item.id) { mutableIntStateOf(0) }

    var showDownloadQualityPicker by remember { mutableStateOf<EpisodeItem?>(null) }
    var openMovieDownloadPicker by remember { mutableStateOf(false) }
    var showRateDialog by remember { mutableStateOf(false) }
    var userSelectedRating by remember(item.id) { mutableIntStateOf(item.imdbRating.toInt().coerceIn(1, 10)) }

    val isSeriesOrDrama = item.contentTypeTag.equals("SERIES", ignoreCase = true) ||
        item.contentTypeTag.equals("DRAMA", ignoreCase = true) ||
        item.seasonsCount != null ||
        seasons.isNotEmpty() ||
        episodes.isNotEmpty()

    LaunchedEffect(item.id) {
        isLoadingSeriesData = true
        val fetchedSeasons = firestoreRepo.getSeasonsForContent(item.id)
        val fetchedEpisodes = firestoreRepo.getEpisodesForContent(item.id)
        seasons = fetchedSeasons
        episodes = fetchedEpisodes
        selectedSeasonId = fetchedSeasons.firstOrNull()?.seasonId
        isLoadingSeriesData = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GuddiBackground,
        dragHandle = null,
        modifier = modifier.testTag("media_detail_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
        ) {
            // 1. Cinematic Backdrop Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(235.dp)
            ) {
                AsyncImage(
                    model = item.backdropUrl.ifEmpty { item.posterUrl },
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    GuddiBlack.copy(alpha = 0.5f),
                                    Color.Transparent,
                                    GuddiBackground
                                )
                            )
                        )
                )

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(GuddiBlack.copy(alpha = 0.72f))
                        .testTag("detail_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Floating poster inset + quick play button
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    if (item.posterUrl.isNotBlank()) {
                        AsyncImage(
                            model = item.posterUrl,
                            contentDescription = "${item.title} Poster",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 72.dp, height = 104.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, GuddiBorder, RoundedCornerShape(8.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(GuddiBlack.copy(alpha = 0.78f))
                            .border(2.dp, GuddiRedPrimary, CircleShape)
                            .clickable {
                                val firstEp = episodes.firstOrNull()
                                val nextEp = episodes.getOrNull(1)
                                onPlayClick(item, firstEp, nextEp)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Play Title",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }

            // 2. Title & Metadata
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                if (item.isGuddiOriginal) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(GuddiRedDark)
                            .border(1.dp, GuddiBorderRed, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.guddi_logo_mark),
                            contentDescription = "GUDDI Original",
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "GUDDI ORIGINAL",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 11.sp,
                            color = Color.White,
                            letterSpacing = 1.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Text(
                    text = item.title,
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 32.sp,
                    lineHeight = 34.sp,
                    color = Color.White
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    if (item.matchScore > 0) {
                        Text(
                            text = "${item.matchScore}% Match",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = GuddiGreen
                        )
                    }
                    Text(
                        text = "${item.releaseYear}",
                        fontFamily = OutfitFontFamily,
                        fontSize = 13.sp,
                        color = GuddiTextMuted
                    )
                    Box(
                        modifier = Modifier
                            .border(1.dp, GuddiTextMuted, RoundedCornerShape(3.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = item.maturityRating,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = GuddiTextSecondary
                        )
                    }
                    if (seasons.isNotEmpty() || item.seasonsCount != null || item.durationMinutes > 0) {
                        Text(
                            text = if (seasons.isNotEmpty()) "${seasons.size} Seasons" else if (item.seasonsCount != null) "${item.seasonsCount} Seasons" else "${item.durationMinutes}m",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiTextMuted
                        )
                    }
                    if (item.imdbRating > 0.0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "Rating",
                                tint = GuddiGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "${item.imdbRating}",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = GuddiGold
                            )
                        }
                    }
                }

                // Genres, Countries & Quality Chips
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (item.qualityBadges + item.genres.take(3) + item.countries.take(1)).distinct().forEach { badge ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(GuddiSurfaceVariant)
                                .border(0.5.dp, GuddiBorder, RoundedCornerShape(4.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = badge,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = GuddiTextSecondary
                            )
                        }
                    }
                }

                // Primary Play Button (Full Playback / Resume)
                Button(
                    onClick = {
                        val firstEp = episodes.firstOrNull()
                        val nextEp = episodes.getOrNull(1)
                        onPlayClick(item, firstEp, nextEp)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(GuddiRedGradient)
                        .testTag("detail_play_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Play",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (item.resumePositionMs > 5_000L) "RESUME WATCHING" else if (isSeriesOrDrama) "PLAY EPISODE 1" else "PLAY FULL TITLE",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 18.sp,
                            letterSpacing = 1.sp,
                            color = Color.White
                        )
                    }
                }

                if (item.trailerUrl.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onTrailerClick(item) },
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, GuddiBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("detail_trailer_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Theaters,
                            contentDescription = "Trailer",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "WATCH OFFICIAL TRAILER",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 16.sp,
                            letterSpacing = 1.sp,
                            color = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Action Row: My List, Download, Rate, Share
                val isMovieDownloaded = downloadedContentKeys.contains("${item.id}_movie")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    DetailActionButton(
                        icon = if (isWatchlisted) Icons.Default.Check else Icons.Default.Add,
                        label = if (isWatchlisted) "Added" else "My List",
                        tint = if (isWatchlisted) GuddiRedPrimary else Color.White,
                        testTag = "detail_watchlist_toggle",
                        onClick = { onWatchlistToggle(item) }
                    )

                    DetailActionButton(
                        icon = if (isMovieDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                        label = if (isMovieDownloaded) "Downloaded" else "Download",
                        tint = if (isMovieDownloaded) GuddiGreen else Color.White,
                        testTag = "detail_download_btn",
                        onClick = { openMovieDownloadPicker = true }
                    )

                    DetailActionButton(
                        icon = Icons.Default.Star,
                        label = "Rate",
                        tint = GuddiGold,
                        testTag = "detail_rate_btn",
                        onClick = { showRateDialog = true }
                    )

                    DetailActionButton(
                        icon = Icons.Default.Share,
                        label = "Share",
                        tint = Color.White,
                        testTag = "detail_share_btn",
                        onClick = { onShareClick(item) }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = item.synopsis,
                    fontFamily = OutfitFontFamily,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = GuddiTextSecondary
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (item.cast.isNotEmpty()) {
                    MetadataLine(label = "Starring: ", value = item.cast.joinToString(", "))
                }
                if (item.director.isNotBlank()) {
                    MetadataLine(label = "Director: ", value = item.director)
                }
                MetadataLine(
                    label = "Audio: ",
                    value = item.audioLanguages.joinToString(", ")
                )
                MetadataLine(
                    label = "Origin: ",
                    value = (item.countries + item.industries).distinct().joinToString(" • ")
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Optional non-intrusive 320x50 Details Banner (only when Admin enables detailBanner & user is eligible)
                GuddiBannerAdSlot(
                    placement = AdPlacement.DETAIL_BANNER,
                    adSettings = adSettings,
                    eligibility = adEligibility
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Tabs for Drama / Web Series ("Episodes" vs "More For You") or Related Movies
                if (isSeriesOrDrama) {
                    TabRow(
                        selectedTabIndex = selectedTabIndex,
                        containerColor = Color.Transparent,
                        contentColor = Color.White,
                        indicator = { tabPositions ->
                            TabRowDefaults.SecondaryIndicator(
                                Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                                color = GuddiRedPrimary
                            )
                        }
                    ) {
                        Tab(
                            selected = selectedTabIndex == 0,
                            onClick = { selectedTabIndex = 0 },
                            text = {
                                Text(
                                    text = "EPISODES",
                                    fontFamily = BebasNeueFontFamily,
                                    fontSize = 16.sp,
                                    letterSpacing = 1.sp
                                )
                            }
                        )
                        Tab(
                            selected = selectedTabIndex == 1,
                            onClick = { selectedTabIndex = 1 },
                            text = {
                                Text(
                                    text = "MORE FOR YOU",
                                    fontFamily = BebasNeueFontFamily,
                                    fontSize = 16.sp,
                                    letterSpacing = 1.sp
                                )
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (selectedTabIndex == 0) {
                        if (isLoadingSeriesData) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = GuddiRedPrimary, modifier = Modifier.size(28.dp))
                            }
                        } else {
                            // Season Selector Pills
                            if (seasons.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    seasons.forEach { season ->
                                        val isSelected = selectedSeasonId == season.seasonId
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { selectedSeasonId = season.seasonId },
                                            label = {
                                                Text(
                                                    text = season.title.ifBlank { "Season ${season.seasonNumber}" },
                                                    fontFamily = OutfitFontFamily,
                                                    fontSize = 12.sp
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = GuddiRedPrimary,
                                                selectedLabelColor = Color.White,
                                                containerColor = GuddiSurfaceVariant,
                                                labelColor = GuddiTextSecondary
                                            )
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                            }

                            val displayedEpisodes = remember(episodes, selectedSeasonId) {
                                if (selectedSeasonId.isNullOrBlank()) {
                                    episodes
                                } else {
                                    episodes.filter { it.seasonId == selectedSeasonId || it.seasonId.isBlank() }
                                }
                            }

                            if (displayedEpisodes.isEmpty()) {
                                Text(
                                    text = "No episodes added to this season yet. Add episodes via Admin CMS.",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 12.sp,
                                    color = GuddiTextMuted,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            } else {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(bottom = 24.dp)
                                ) {
                                    displayedEpisodes.forEachIndexed { idx, ep ->
                                        val nextEp = displayedEpisodes.getOrNull(idx + 1)
                                        val isEpDownloaded = downloadedContentKeys.contains("${item.id}_${ep.episodeId}")
                                        EpisodeCard(
                                            episode = ep,
                                            fallbackPoster = item.posterUrl,
                                            isDownloaded = isEpDownloaded,
                                            onPlay = { onPlayClick(item, ep, nextEp) },
                                            onDownload = { showDownloadQualityPicker = ep }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        RelatedRow(relatedItems = relatedItems, onRelatedItemClick = onRelatedItemClick)
                    }
                } else {
                    Text(
                        text = "MORE LIKE THIS",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 20.sp,
                        letterSpacing = 1.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    RelatedRow(relatedItems = relatedItems, onRelatedItemClick = onRelatedItemClick)
                }
            }
        }
    }

    // Quality Selection Dialog (Movie or Episode)
    val episodeTarget = showDownloadQualityPicker
    if (openMovieDownloadPicker || episodeTarget != null) {
        val qualities = listOf(
            "480p" to "Standard Data Saver (~450 MB)",
            "720p" to "HD Ready (~900 MB)",
            "1080p" to "Full HD Cinema (~1.8 GB)",
            "4K" to "Ultra HD HDR (~3.6 GB)"
        )
        var pickedQuality by remember { mutableStateOf("720p") }

        AlertDialog(
            onDismissRequest = {
                openMovieDownloadPicker = false
                showDownloadQualityPicker = null
            },
            containerColor = GuddiSurface,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = if (episodeTarget != null) "DOWNLOAD EP ${episodeTarget.episodeNumber}" else "SELECT DOWNLOAD QUALITY",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 20.sp,
                    color = Color.White
                )
            },
            text = {
                Column {
                    qualities.forEach { (q, desc) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { pickedQuality = q }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = pickedQuality == q,
                                onClick = { pickedQuality = q },
                                colors = RadioButtonDefaults.colors(selectedColor = GuddiRedPrimary)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(q, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                Text(desc, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDownloadRequest(item, episodeTarget, pickedQuality)
                        openMovieDownloadPicker = false
                        showDownloadQualityPicker = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                ) {
                    Text("START DOWNLOAD", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        openMovieDownloadPicker = false
                        showDownloadQualityPicker = null
                    }
                ) {
                    Text("CANCEL", fontFamily = OutfitFontFamily, color = GuddiTextMuted)
                }
            }
        )
    }

    // Rate Title Dialog (1-10 Stars)
    if (showRateDialog) {
        AlertDialog(
            onDismissRequest = { showRateDialog = false },
            containerColor = GuddiSurface,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "RATE '${item.title}'",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 20.sp,
                    color = Color.White
                )
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$userSelectedRating / 10",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 28.sp,
                        color = GuddiGold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        (1..5).forEach { idx ->
                            val score = idx * 2
                            IconButton(
                                onClick = { userSelectedRating = score },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Rate $score",
                                    tint = if (userSelectedRating >= score) GuddiGold else GuddiTextMuted,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRateSubmit(item, userSelectedRating)
                        showRateDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                ) {
                    Text("SUBMIT RATING", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRateDialog = false }) {
                    Text("CANCEL", fontFamily = OutfitFontFamily, color = GuddiTextMuted)
                }
            }
        )
    }
}

@Composable
private fun EpisodeCard(
    episode: EpisodeItem,
    fallbackPoster: String,
    isDownloaded: Boolean,
    onPlay: () -> Unit,
    onDownload: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GuddiSurfaceVariant)
            .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onPlay)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 110.dp, height = 64.dp)
                .clip(RoundedCornerShape(8.dp))
        ) {
            AsyncImage(
                model = episode.thumbnailUrl.ifBlank { fallbackPoster },
                contentDescription = episode.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(GuddiBlack.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Play Episode",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "E${episode.episodeNumber} • ${episode.title}",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${episode.durationMinutes}m • ${episode.releaseDate}",
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = GuddiTextMuted
            )
            if (episode.description.isNotBlank()) {
                Text(
                    text = episode.description,
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = onDownload,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = if (isDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                contentDescription = "Download Episode",
                tint = if (isDownloaded) GuddiGreen else Color.White
            )
        }
    }
}

@Composable
private fun DetailActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontSize = 11.sp,
            color = GuddiTextSecondary
        )
    }
}

@Composable
private fun MetadataLine(label: String, value: String) {
    Row(modifier = Modifier.padding(top = 4.dp)) {
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontSize = 12.sp,
            color = GuddiTextMuted
        )
        Text(
            text = value,
            fontFamily = OutfitFontFamily,
            fontSize = 12.sp,
            color = GuddiTextSecondary
        )
    }
}

@Composable
private fun RelatedRow(
    relatedItems: List<MediaItem>,
    onRelatedItemClick: (MediaItem) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(bottom = 24.dp)
    ) {
        items(relatedItems, key = { it.id }) { related ->
            PortraitMediaCard(
                item = related,
                onClick = onRelatedItemClick,
                cardWidth = 110,
                cardHeight = 160
            )
        }
    }
}
