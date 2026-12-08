package com.example.profile

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.GuddiCatalogRepository
import com.example.model.ContinueWatchingEntry
import com.example.model.MediaItem
import com.example.referral.ReferralQualificationEvaluator
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBackground
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LibraryFilter(val label: String) {
    ALL("All Saved"),
    MOVIES("Movies"),
    DRAMAS_SERIES("Dramas & Web Series")
}

@Composable
fun MyLibraryModal(
    watchlistItems: List<WatchlistEntryItem>,
    continueWatchingMap: Map<String, ContinueWatchingEntry>,
    watchHistory: List<WatchHistoryEntryItem>,
    publishedContent: List<MediaItem>,
    onOpenMedia: (MediaItem) -> Unit,
    onRemoveWatchlist: (MediaItem) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedFilter by remember { mutableStateOf(LibraryFilter.ALL) }

    val catalogLookup = remember(publishedContent) {
        (publishedContent + GuddiCatalogRepository.getAllMediaItems())
            .associateBy { it.id }
    }

    fun resolveMediaItem(contentId: String, title: String, posterUrl: String): MediaItem {
        return catalogLookup[contentId] ?: MediaItem(
            id = contentId,
            title = title.ifBlank { "GUDDI Title" },
            synopsis = "Saved title from your personal GUDDI Library.",
            posterUrl = posterUrl,
            backdropUrl = posterUrl
        )
    }

    val filteredWatchlist = remember(watchlistItems, selectedFilter, catalogLookup) {
        watchlistItems.filter { entry ->
            val media = catalogLookup[entry.contentId]
            val isDramaSeries = if (media != null) {
                ReferralQualificationEvaluator.isDramaOrSeriesContent(
                    media.contentTypeTag,
                    media.seasonsCount,
                    null
                )
            } else {
                false
            }
            when (selectedFilter) {
                LibraryFilter.ALL -> true
                LibraryFilter.MOVIES -> !isDramaSeries
                LibraryFilter.DRAMAS_SERIES -> isDramaSeries
            }
        }
    }

    val continueList = remember(continueWatchingMap) {
        continueWatchingMap.values.sortedByDescending { it.progressPercentage }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GuddiBackground)
            .statusBarsPadding()
            .testTag("my_library_modal")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GuddiBlack)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MY GUDDI LIBRARY",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 24.sp,
                    letterSpacing = 1.sp,
                    color = Color.White
                )
                Text(
                    text = "Saved Watchlist, Continue Watching & Watch History • Always Free",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiGreen
                )
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = GuddiSurface,
            contentColor = Color.White,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = GuddiRedPrimary
                )
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = {
                    Text(
                        text = "WATCHLIST (${watchlistItems.size})",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 14.sp
                    )
                }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = {
                    Text(
                        text = "CONTINUE (${continueList.size})",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 14.sp
                    )
                }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = {
                    Text(
                        text = "HISTORY (${watchHistory.size})",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 14.sp
                    )
                }
            )
        }

        if (selectedTab == 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryFilter.entries.forEach { filter ->
                    val selected = filter == selectedFilter
                    FilterChip(
                        selected = selected,
                        onClick = { selectedFilter = filter },
                        label = {
                            Text(filter.label, fontFamily = OutfitFontFamily, fontSize = 12.sp)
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
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    if (filteredWatchlist.isEmpty()) {
                        item {
                            EmptyLibraryState(
                                title = "No Saved Titles",
                                subtitle = "Tap '+ My List' on any movie, drama, or web series to build your Watchlist."
                            )
                        }
                    } else {
                        items(filteredWatchlist, key = { it.contentId }) { entry ->
                            val item = resolveMediaItem(entry.contentId, entry.title, entry.posterUrl)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GuddiSurface)
                                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                                    .clickable { onOpenMedia(item) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = entry.posterUrl.ifBlank { item.posterUrl },
                                    contentDescription = entry.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 56.dp, height = 78.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(GuddiSurfaceVariant)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.title.ifBlank { item.title },
                                        fontFamily = BebasNeueFontFamily,
                                        fontSize = 18.sp,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.contentTypeTag} • ${item.releaseYear} • ${item.languageTag}",
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 11.sp,
                                        color = GuddiTextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveWatchlist(item) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.BookmarkRemove,
                                        contentDescription = "Remove from Watchlist",
                                        tint = GuddiRedPrimary
                                    )
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (continueList.isEmpty()) {
                        item {
                            EmptyLibraryState(
                                title = "Nothing to Resume",
                                subtitle = "Start watching any movie, drama, or series and your playback progress will sync here."
                            )
                        }
                    } else {
                        items(continueList, key = { it.contentId }) { entry ->
                            val item = resolveMediaItem(entry.contentId, entry.title, entry.posterUrl)
                            val pctInt = (entry.progressPercentage * 100f).toInt().coerceIn(0, 100)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GuddiSurface)
                                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                                    .clickable { onOpenMedia(item) }
                                    .padding(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AsyncImage(
                                        model = entry.posterUrl.ifBlank { item.posterUrl },
                                        contentDescription = entry.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(width = 56.dp, height = 78.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(GuddiSurfaceVariant)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title.ifBlank { item.title },
                                            fontFamily = BebasNeueFontFamily,
                                            fontSize = 18.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$pctInt% watched${if (!entry.episodeId.isNullOrBlank()) " • Episode saved" else ""}",
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 11.sp,
                                            color = GuddiTextSecondary
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        LinearProgressIndicator(
                                            progress = { entry.progressPercentage.coerceIn(0.05f, 1f) },
                                            color = GuddiRedPrimary,
                                            trackColor = GuddiSurfaceVariant,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                        )
                                    }
                                    IconButton(
                                        onClick = { onOpenMedia(item) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Resume Title",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    if (watchHistory.isEmpty()) {
                        item {
                            EmptyLibraryState(
                                title = "No Watch History Yet",
                                subtitle = "Titles you play on GUDDI will automatically appear in your Watch History."
                            )
                        }
                    } else {
                        items(watchHistory, key = { it.contentId }) { entry ->
                            val item = resolveMediaItem(entry.contentId, entry.title, "")
                            val dateStr = if (entry.updatedAtMillis > 0L) {
                                SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.US).format(Date(entry.updatedAtMillis))
                            } else {
                                "Recently watched"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GuddiSurface)
                                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                                    .clickable { onOpenMedia(item) }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = null,
                                    tint = GuddiRedPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.title.ifBlank { item.title },
                                        fontFamily = BebasNeueFontFamily,
                                        fontSize = 18.sp,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = dateStr,
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 11.sp,
                                        color = GuddiTextMuted
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Open Title",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.VideoLibrary,
            contentDescription = null,
            tint = GuddiTextMuted,
            modifier = Modifier.size(44.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(text = title, fontFamily = BebasNeueFontFamily, fontSize = 20.sp, color = Color.White)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            fontFamily = OutfitFontFamily,
            fontSize = 12.sp,
            color = GuddiTextMuted
        )
    }
}
