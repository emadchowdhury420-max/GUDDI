package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
    const val ITEMS_PER_PAGE = 6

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
    modifier: Modifier = Modifier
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

        // 2. Section Header: Bar + RECENTLY UPDATED + dynamic count + Controls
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
                    text = "RECENTLY UPDATED",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 20.sp,
                    letterSpacing = 1.sp,
                    color = Color.White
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
                Button(
                    onClick = {
                        selectedFilterTab = "All"
                        sortByPopular = false
                        topRatedOnly = false
                        currentPage = 1
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Reset Section Filters", fontFamily = OutfitFontFamily, fontSize = 12.sp)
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
                verticalArrangement = Arrangement.spacedBy(16.dp)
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
                Text(
                    text = item.qualityTag,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    color = Color(0xFF64B5F6)
                )
                Text(
                    text = "★ ${item.imdbRating}",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = Color(0xFFFFC107)
                )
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
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${item.languageTag} • ${item.viewCount} views • ${item.timeAgo}",
                fontFamily = OutfitFontFamily,
                fontSize = 10.sp,
                color = GuddiTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.seriesEpisodeInfo != null) {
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
            .background(GuddiSurface)
            .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
            .clickable { onClick(item) }
            .testTag("recently_updated_card_${item.id}")
    ) {
        // Poster with badges
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(205.dp)
                .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
        ) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Gradient at bottom of image
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0x33000000),
                                Color(0xEE0D0D14)
                            )
                        )
                    )
            )

            // Top-Left Badge: PINNED
            if (item.isPinned) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFFFFB300))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "PINNED",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = Color.Black
                    )
                }
            }

            // Top-Right Badge: 4K WEB-DL / WEB-DL
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF0D47A1))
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

            // Bottom-Left Badges: [CC E-Sub] and [Eye Icon View Count]
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.hasSubtitle) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFFD81B60))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "CC  E-Sub",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            color = Color.White
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0x99000000))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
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
                        fontWeight = FontWeight.Medium,
                        fontSize = 9.sp,
                        color = Color.White
                    )
                }
            }
        }

        // Details Section Below Poster
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF00C853))
                        .padding(horizontal = 5.dp, vertical = 1.5.dp)
                ) {
                    Text(
                        text = item.languageTag,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = Color.Black,
                        maxLines = 1
                    )
                }

                val typeColor = if (item.contentTypeTag == "MOVIE") Color(0xFFD50000) else Color(0xFF2979FF)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(typeColor)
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
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = item.timeAgo,
                fontFamily = OutfitFontFamily,
                fontSize = 10.sp,
                color = GuddiTextMuted
            )

            if (item.seriesEpisodeInfo != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF141A29))
                        .border(0.5.dp, Color(0xFF2E3D5C), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.seriesEpisodeInfo,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = Color(0xFF64B5F6),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = item.title,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
