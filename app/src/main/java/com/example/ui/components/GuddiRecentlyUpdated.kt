package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.MediaItem
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

object RecentlyUpdatedHelper {
    const val ITEMS_PER_PAGE = 30

    fun isNewUpload(item: MediaItem): Boolean =
        item.releaseYear >= 2025 ||
            item.timeAgo.contains("hour", ignoreCase = true) ||
            item.timeAgo.contains("min", ignoreCase = true) ||
            item.timeAgo.contains("day", ignoreCase = true) ||
            item.timeAgo.contains("just", ignoreCase = true)

    fun isRunningSeries(item: MediaItem): Boolean =
        !item.seriesEpisodeInfo.isNullOrBlank() ||
            item.contentTypeTag.equals("SERIES", ignoreCase = true) ||
            item.contentTypeTag.equals("DRAMA", ignoreCase = true)

    fun parseViewCount(raw: String): Double {
        val cleaned = raw.trim().uppercase()
        val multiplier = when {
            cleaned.endsWith("M") -> 1_000_000.0
            cleaned.endsWith("K") -> 1_000.0
            else -> 1.0
        }
        val num = cleaned.trimEnd('K', 'M', '+').replace(",", "").toDoubleOrNull() ?: 0.0
        return num * multiplier
    }

    fun filterAndSort(
        items: List<MediaItem>,
        selectedTab: String,
        sortByPopular: Boolean,
        topRatedOrPinnedOnly: Boolean
    ): List<MediaItem> {
        val tabFiltered = when (selectedTab) {
            "New Upload" -> items.filter(::isNewUpload)
            "Running" -> items.filter(::isRunningSeries)
            else -> items
        }
        val qualityFiltered = if (topRatedOrPinnedOnly) {
            tabFiltered.filter { it.isPinned || it.imdbRating >= 8.5 }
        } else {
            tabFiltered
        }
        return if (sortByPopular) {
            qualityFiltered.sortedByDescending { parseViewCount(it.viewCount) }
        } else {
            qualityFiltered
        }
    }

    fun totalPages(totalCount: Int, perPage: Int = ITEMS_PER_PAGE): Int =
        if (totalCount <= 0) 1 else ((totalCount + perPage - 1) / perPage)

    fun slicePage(
        items: List<MediaItem>,
        page: Int,
        perPage: Int = ITEMS_PER_PAGE
    ): List<MediaItem> {
        if (items.isEmpty()) return emptyList()
        val total = totalPages(items.size, perPage)
        val clampedPage = page.coerceIn(1, total)
        val fromIndex = (clampedPage - 1) * perPage
        val toIndex = (fromIndex + perPage).coerceAtMost(items.size)
        return items.subList(fromIndex, toIndex)
    }
}

@Composable
fun GuddiRecentlyUpdated(
    items: List<MediaItem>,
    onMediaClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    sectionTitle: String = "RECENTLY UPDATED",
    activeFilterSummary: String? = null,
    onClearFilter: (() -> Unit)? = null
) {
    var selectedFilterTab by remember { mutableStateOf("All") }
    var currentPage by remember { mutableIntStateOf(1) }
    var isCompactListView by remember { mutableStateOf(false) }
    var sortByPopular by remember { mutableStateOf(false) }
    var topRatedOnly by remember { mutableStateOf(false) }

    val allCount = items.size
    val newUploadCount = remember(items) { items.count(RecentlyUpdatedHelper::isNewUpload) }
    val runningCount = remember(items) { items.count(RecentlyUpdatedHelper::isRunningSeries) }
    val filterTabs = listOf(
        "All" to allCount,
        "New Upload" to newUploadCount,
        "Running" to runningCount
    )

    val processedItems = remember(items, selectedFilterTab, sortByPopular, topRatedOnly) {
        RecentlyUpdatedHelper.filterAndSort(
            items = items,
            selectedTab = selectedFilterTab,
            sortByPopular = sortByPopular,
            topRatedOrPinnedOnly = topRatedOnly
        )
    }
    val totalPages = RecentlyUpdatedHelper.totalPages(processedItems.size)
    val clampedPage = currentPage.coerceIn(1, totalPages)
    val pageItems = remember(processedItems, clampedPage) {
        RecentlyUpdatedHelper.slicePage(processedItems, clampedPage)
    }

    LaunchedEffect(selectedFilterTab, sortByPopular, topRatedOnly, items.size) {
        currentPage = 1
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("recently_updated_section")
    ) {
        // 1. Top Sub-filter Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            filterTabs.forEach { (tab, count) ->
                val isSelected = tab == selectedFilterTab
                Surface(
                    onClick = { selectedFilterTab = tab },
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) Color(0xFF00796B) else GuddiSurfaceVariant,
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(
                            1.dp,
                            if (isSelected) Color(0xFF00BFA5) else GuddiBorder,
                            RoundedCornerShape(8.dp)
                        )
                        .testTag("recently_updated_tab_${tab.lowercase().replace(" ", "_")}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Text(
                            text = tab,
                            fontFamily = OutfitFontFamily,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isSelected) Color(0xFF004D40) else Color(0xFF2C2C3A))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "$count",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Right View Option: Toggle Grid vs Compact List
            IconButton(
                onClick = { isCompactListView = !isCompactListView },
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isCompactListView) Color(0xFF00796B) else GuddiSurfaceVariant)
                    .testTag("recently_updated_layout_toggle")
            ) {
                Icon(
                    imageVector = if (isCompactListView) Icons.Default.GridView else Icons.Default.List,
                    contentDescription = if (isCompactListView) "Switch to Grid View" else "Switch to List View",
                    tint = if (isCompactListView) Color.White else GuddiTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2. Section Header: Bar + Title + dynamic count + Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(20.dp)
                        .background(Color(0xFF00BFA5), RoundedCornerShape(2.dp))
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = sectionTitle,
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 20.sp,
                    letterSpacing = 1.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                Spacer(modifier = Modifier.width(8.dp))

                // Real Update count badge
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(GuddiRedPrimary)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${processedItems.size}",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Controls on right: Sort Toggle, Featured/Top-Rated Toggle, Pagination < 1/N >
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Sort toggle (Latest vs Most Viewed)
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (sortByPopular) Color(0xFF00796B) else GuddiSurfaceVariant)
                        .border(
                            1.dp,
                            if (sortByPopular) Color(0xFF00BFA5) else Color.Transparent,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable { sortByPopular = !sortByPopular }
                        .testTag("recently_updated_sort_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AccessTime,
                        contentDescription = if (sortByPopular) "Sorted by Most Viewed" else "Sorted by Latest",
                        tint = if (sortByPopular) Color.White else GuddiTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                // Star filter toggle (Pinned & Top Rated)
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (topRatedOnly) Color(0xFF3E2D08) else GuddiSurfaceVariant)
                        .border(
                            1.dp,
                            if (topRatedOnly) Color(0xFFFFC107) else Color.Transparent,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable { topRatedOnly = !topRatedOnly }
                        .testTag("recently_updated_star_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = if (topRatedOnly) "Showing Top Rated Only" else "Filter Top Rated",
                        tint = Color(0xFFFFC107),
                        modifier = Modifier.size(16.dp)
                    )
                }

                // Prev Page Button
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(GuddiSurfaceVariant)
                        .clickable(enabled = clampedPage > 1) {
                            if (clampedPage > 1) currentPage = clampedPage - 1
                        }
                        .testTag("recently_updated_prev_page"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous Page",
                        tint = if (clampedPage > 1) Color.White else GuddiTextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Page Indicator
                Text(
                    text = "$clampedPage/$totalPages",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )

                // Next Page Button
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(GuddiSurfaceVariant)
                        .clickable(enabled = clampedPage < totalPages) {
                            if (clampedPage < totalPages) currentPage = clampedPage + 1
                        }
                        .testTag("recently_updated_next_page"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next Page",
                        tint = if (clampedPage < totalPages) Color.White else GuddiTextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Active Filter banner directly inside the Display Area when a Category/Genre/Search is active
        if (!activeFilterSummary.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF141A24))
                    .border(1.dp, Color(0xFF00BFA5).copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$activeFilterSummary (${processedItems.size} found)",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (onClearFilter != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Clear Filter ✕",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = GuddiRedPrimary,
                        modifier = Modifier
                            .clickable(onClick = onClearFilter)
                            .testTag("recently_updated_clear_filter")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3. Content Grid / Compact List or Empty State
        if (pageItems.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "No matching titles in this filter",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            selectedFilterTab = "All"
                            sortByPopular = false
                            topRatedOnly = false
                            currentPage = 1
                            onClearFilter?.invoke()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Reset Filters", fontFamily = OutfitFontFamily, fontSize = 12.sp)
                    }
                }
            }
        } else if (isCompactListView) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pageItems.forEach { media ->
                    RecentlyUpdatedCompactRow(
                        item = media,
                        onClick = onMediaClick
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val chunked = pageItems.chunked(2)
                chunked.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { media ->
                            RecentlyUpdatedCard(
                                item = media,
                                onClick = onMediaClick,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Bottom Reference Pagination Bar when more than 30 items exist
        if (totalPages > 1) {
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PaginationTile(
                    label = "‹",
                    isSelected = false,
                    enabled = clampedPage > 1,
                    onClick = { if (clampedPage > 1) currentPage = clampedPage - 1 }
                )
                Spacer(modifier = Modifier.width(6.dp))
                val visiblePages = buildList {
                    add(1)
                    if (totalPages >= 2) add(2)
                    if (totalPages >= 3) add(3)
                    if (clampedPage > 3 && clampedPage < totalPages) add(clampedPage)
                    if (totalPages > 3) add(totalPages)
                }.distinct().sorted()
                visiblePages.forEachIndexed { idx, p ->
                    if (idx > 0 && p - visiblePages[idx - 1] > 1) {
                        Text(
                            text = "...",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiTextMuted,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                    PaginationTile(
                        label = "$p",
                        isSelected = p == clampedPage,
                        enabled = true,
                        onClick = { currentPage = p }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                PaginationTile(
                    label = "›",
                    isSelected = false,
                    enabled = clampedPage < totalPages,
                    onClick = { if (clampedPage < totalPages) currentPage = clampedPage + 1 }
                )
            }
        }
    }
}

@Composable
private fun PaginationTile(
    label: String,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) Color(0xFF00C896) else Color(0xFF2B303A))
            .border(
                1.dp,
                if (isSelected) Color(0xFF00E5B0) else Color(0xFF3E4552),
                RoundedCornerShape(8.dp)
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = if (enabled) Color.White else GuddiTextMuted
        )
    }
}

@Composable
private fun RecentlyUpdatedCompactRow(
    item: MediaItem,
    onClick: (MediaItem) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GuddiSurface)
            .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
            .clickable { onClick(item) }
            .padding(10.dp)
            .testTag("recently_updated_compact_${item.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = item.posterUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width = 64.dp, height = 84.dp)
                .clip(RoundedCornerShape(8.dp))
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (item.contentTypeTag == "MOVIE") Color(0xFFD50000) else Color(0xFF2979FF))
                        .padding(horizontal = 5.dp, vertical = 1.5.dp)
                ) {
                    Text(
                        text = item.contentTypeTag,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = Color.White
                    )
                }
                if (item.qualityTag.isNotBlank()) {
                    Text(
                        text = item.qualityTag,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        color = Color(0xFF64B5F6)
                    )
                }
                if (item.imdbRating > 0.0) {
                    Text(
                        text = "★ ${item.imdbRating}",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color(0xFFFFC107)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item.title,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val metaLine = buildList {
                if (item.languageTag.isNotBlank()) add(item.languageTag)
                if (item.viewCount.isNotBlank()) add("${item.viewCount} views")
                if (item.timeAgo.isNotBlank()) add(item.timeAgo)
            }.joinToString(" • ")
            if (metaLine.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = metaLine,
                    fontFamily = OutfitFontFamily,
                    fontSize = 10.sp,
                    color = GuddiTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!item.seriesEpisodeInfo.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = item.seriesEpisodeInfo,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = Color(0xFF64B5F6),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun RecentlyUpdatedCard(
    item: MediaItem,
    onClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0A0B0F))
            .border(1.dp, Color(0xFF1F242E), RoundedCornerShape(10.dp))
            .clickable { onClick(item) }
            .testTag("recently_updated_card_${item.id}")
    ) {
        // Poster with reference aspect ratio (2:3 portrait cover) & real badges
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
        ) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Bottom subtle vignette for readability of lower badges
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x22000000),
                                Color.Transparent,
                                Color(0xCC0A0B0F)
                            )
                        )
                    )
            )

            // Top-Left Badges: PINNED and/or real IMDb Rating (★) and/or 18+ badge
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.isAdult18Plus) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFFD81B60))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "18+ ADULT",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            color = Color.White
                        )
                    }
                } else if (item.isPinned) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFFFFD600))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "PINNED",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 8.sp,
                            color = Color.Black
                        )
                    }
                }
                if (item.imdbRating > 0.0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFFF50057))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "IMDb Rating",
                            tint = Color(0xFFFFEB3B),
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "${item.imdbRating}",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = Color.White
                        )
                    }
                }
            }

            // Top-Right Badge: 4K WEB-DL / WEB-DL / Blu-Ray (real only)
            if (item.qualityTag.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF103F7F))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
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

            // Bottom Poster Overlay: [CC E-Sub] on left and [👁 View Count] on right (real only)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.hasSubtitle) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFFD81B60))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White)
                                .padding(horizontal = 3.dp, vertical = 0.5.dp)
                        ) {
                            Text(
                                text = "CC",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 7.sp,
                                color = Color(0xFFD81B60)
                            )
                        }
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "E-Sub",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            color = Color.White
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                if (item.viewCount.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xAA000000))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = "Views",
                            tint = Color.White,
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = item.viewCount,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Language Badge (Left) + Content Type Badge (Right) flush on card divider line
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp)
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.languageTag.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF00B248))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = item.languageTag,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }

            Spacer(modifier = Modifier.width(4.dp))

            if (item.contentTypeTag.isNotBlank()) {
                val typeColor = when {
                    item.contentTypeTag.equals("SERIES", true) -> Color(0xFF1E88E5)
                    item.contentTypeTag.equals("DRAMA", true) -> Color(0xFFE53935)
                    else -> Color(0xFFD50000)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(typeColor)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = item.contentTypeTag.uppercase(),
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = Color.White
                    )
                }
            }
        }

        // Card Footer: Centered Updated Time, Episode Update Info, and Title
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (item.timeAgo.isNotBlank()) {
                Text(
                    text = item.timeAgo,
                    fontFamily = OutfitFontFamily,
                    fontSize = 10.sp,
                    color = GuddiTextMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }

            if (!item.seriesEpisodeInfo.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF101920))
                        .border(0.75.dp, Color(0xFF2E5C4E), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.seriesEpisodeInfo,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = Color(0xFFE0F2F1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = item.title,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
