package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.OttPlatform
import com.example.model.ShortcutTile
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiBorderRed
import com.example.ui.theme.GuddiRedDark
import com.example.ui.theme.GuddiRedGradient
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceHighlight
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextPrimary
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuddiShortcutsAndSearch(
    selectedFilter: String,
    onFilterSelected: (String) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: (String) -> Unit,
    shortcutTiles: List<ShortcutTile>,
    onShortcutClick: (ShortcutTile) -> Unit,
    ottPlatforms: List<OttPlatform>,
    onOttPlatformClick: (OttPlatform) -> Unit,
    specialZones: List<ShortcutTile>,
    onSpecialZoneClick: (ShortcutTile) -> Unit,
    onAdultSectionClick: () -> Unit,
    activeOttFilter: String? = null,
    onAllOttClick: () -> Unit = {},
    activeLanguageFilter: String? = null,
    onQuickGenreFilter: (String?) -> Unit = {},
    onQuickLanguageFilter: (String?) -> Unit = {},
    onClearAllFilters: () -> Unit = {},
    onAudioClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val contentTypes = listOf("All", "Movies", "Series", "Free", "Audio")
    var showFilterDropdown by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("shortcuts_and_search_container")
    ) {
        // 1. Content Type Filter Pills (Screenshot 6 visual guide)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            contentTypes.forEach { type ->
                val isSelected = type == selectedFilter
                val isAudioPill = type == "Audio"
                Surface(
                    onClick = {
                        if (isAudioPill) onAudioClick() else onFilterSelected(type)
                    },
                    shape = RoundedCornerShape(20.dp),
                    color = when {
                        isSelected -> Color.White
                        isAudioPill -> GuddiRedPrimary.copy(alpha = 0.2f)
                        else -> GuddiSurfaceVariant
                    },
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(
                            1.dp,
                            when {
                                isSelected -> Color.White
                                isAudioPill -> GuddiRedPrimary
                                else -> GuddiBorder
                            },
                            RoundedCornerShape(20.dp)
                        )
                        .testTag("content_type_pill_$type")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = type,
                            fontFamily = OutfitFontFamily,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp,
                            color = when {
                                isSelected -> GuddiBlack
                                isAudioPill -> Color.White
                                else -> GuddiTextSecondary
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2. Category Shortcuts 3-Column Grid (Screenshot 3 visual guide)
        Column(modifier = Modifier.padding(horizontal = 14.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                maxItemsInEachRow = 3
            ) {
                shortcutTiles.forEach { tile ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFFBA0B15), // Vibrant Red
                                        Color(0xFF900007)  // Deep Crimson
                                    )
                                )
                            )
                            .border(0.75.dp, Color(0x44FF4444), RoundedCornerShape(8.dp))
                            .clickable { onShortcutClick(tile) }
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = tile.emoji,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = tile.label,
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 12.sp,
                                letterSpacing = 0.5.sp,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 3. WATCH BY OTT Section (Screenshot 3 visual guide)
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(16.dp)
                            .background(Color(0xFF00E5FF), RoundedCornerShape(2.dp))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "WATCH BY OTT",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 17.sp,
                        letterSpacing = 0.8.sp,
                        color = Color.White
                    )
                }

                Text(
                    text = if (activeOttFilter != null) "Clear filter ✕" else "All platforms →",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = if (activeOttFilter != null) GuddiRedPrimary else GuddiTextMuted,
                    modifier = Modifier
                        .clickable { onAllOttClick() }
                        .testTag("ott_all_platforms_button")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(ottPlatforms) { platform ->
                    val isSelected = activeOttFilter.equals(platform.name, ignoreCase = true)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { onOttPlatformClick(platform) }
                            .testTag("ott_platform_${platform.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 62.dp, height = 66.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(platform.logoBgColor),
                                border = BorderStroke(
                                    width = if (isSelected) 3.dp else 2.dp,
                                    color = if (isSelected) Color(0xFF00E5FF) else Color(platform.borderColor)
                                ),
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                            ) {
                                if (platform.logoRes != null) {
                                    val innerPadding = when (platform.id) {
                                        "ott-netflix" -> 6.dp
                                        "ott-prime" -> 5.dp
                                        "ott-bongo" -> 6.dp
                                        "ott-sonyliv" -> 3.dp
                                        "ott-zee5" -> 3.dp
                                        "ott-chorki" -> 2.dp
                                        "ott-hoichoi" -> 2.dp
                                        "ott-hotstar" -> 0.dp
                                        else -> 4.dp
                                    }
                                    Image(
                                        painter = painterResource(id = platform.logoRes),
                                        contentDescription = "${platform.name} Official Original Logo",
                                        contentScale = if (platform.id == "ott-hotstar") ContentScale.Crop else ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(innerPadding)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = platform.logoText.take(2),
                                            fontFamily = BebasNeueFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp,
                                            color = GuddiRedPrimary
                                        )
                                    }
                                }
                            }

                            // Red "NEW [count]" badge attached at bottom overlapping the circle
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(GuddiRedPrimary)
                                    .border(1.dp, Color.Black.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "NEW ${platform.newCount}",
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.5.sp,
                                    color = Color.White
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = platform.name,
                            fontFamily = OutfitFontFamily,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp,
                            color = if (isSelected) Color.White else GuddiTextSecondary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // 4. Search Bar with Filter Dropdown (Screenshot 3 visual guide)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF161922))
                .border(1.dp, Color(0xFF2A2E3D), RoundedCornerShape(12.dp))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Filter dropdown trigger on left
                val hasActiveQuickFilter = selectedFilter != "All" || activeOttFilter != null || activeLanguageFilter != null
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { showFilterDropdown = true }
                            .padding(start = 12.dp, end = 6.dp)
                            .testTag("search_filter_dropdown_trigger")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = "Filters",
                            tint = if (hasActiveQuickFilter) GuddiRedPrimary else Color(0xFFFFC107),
                            modifier = Modifier.size(20.dp)
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select Filter",
                            tint = if (hasActiveQuickFilter) Color.White else GuddiTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showFilterDropdown,
                        onDismissRequest = { showFilterDropdown = false },
                        modifier = Modifier.background(GuddiSurfaceVariant)
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "All Content",
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = if (selectedFilter == "All" && activeOttFilter == null && activeLanguageFilter == null) FontWeight.Bold else FontWeight.Normal,
                                    color = Color.White
                                )
                            },
                            onClick = {
                                showFilterDropdown = false
                                onClearAllFilters()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (selectedFilter == "Movies") "✓ Movies Only" else "Movies Only",
                                    fontFamily = OutfitFontFamily,
                                    color = if (selectedFilter == "Movies") GuddiRedPrimary else Color.White
                                )
                            },
                            onClick = {
                                showFilterDropdown = false
                                onFilterSelected(if (selectedFilter == "Movies") "All" else "Movies")
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (selectedFilter == "Series") "✓ Web Series & Drama" else "Web Series & Drama",
                                    fontFamily = OutfitFontFamily,
                                    color = if (selectedFilter == "Series") GuddiRedPrimary else Color.White
                                )
                            },
                            onClick = {
                                showFilterDropdown = false
                                onFilterSelected(if (selectedFilter == "Series") "All" else "Series")
                            }
                        )
                        HorizontalDivider(color = GuddiBorder)
                        listOf("Action", "Thriller", "Horror", "Drama", "Sci-Fi").forEach { genre ->
                            val isSelected = activeOttFilter.equals(genre, ignoreCase = true)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isSelected) "✓ Genre: $genre" else "Genre: $genre",
                                        fontFamily = OutfitFontFamily,
                                        color = if (isSelected) Color(0xFFFFC107) else GuddiTextSecondary
                                    )
                                },
                                onClick = {
                                    showFilterDropdown = false
                                    onQuickGenreFilter(genre)
                                }
                            )
                        }
                        HorizontalDivider(color = GuddiBorder)
                        listOf("BANGLA", "HINDI", "ENGLISH", "KOREAN").forEach { lang ->
                            val isSelected = activeLanguageFilter.equals(lang, ignoreCase = true)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isSelected) "✓ Language: $lang" else "Language: $lang",
                                        fontFamily = OutfitFontFamily,
                                        color = if (isSelected) Color(0xFF00E5FF) else GuddiTextSecondary
                                    )
                                },
                                onClick = {
                                    showFilterDropdown = false
                                    onQuickLanguageFilter(lang)
                                }
                            )
                        }
                    }
                }

                // Vertical Divider
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(24.dp)
                        .background(Color(0xFF2E3344))
                )

                // Search Input Field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = "Search movies, series, cast...",
                            fontFamily = OutfitFontFamily,
                            fontSize = 13.sp,
                            color = GuddiTextMuted
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        focusManager.clearFocus()
                        onSearchSubmit(searchQuery)
                    }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_search_input")
                )

                // Clear Icon if text is present
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Clear",
                            tint = GuddiTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Cyan Search Button on the right (as seen in Screenshot 3)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp))
                        .background(Color(0xFF00BCD4)) // Bright Cyan/Teal
                        .clickable {
                            focusManager.clearFocus()
                            onSearchSubmit(searchQuery)
                        }
                        .testTag("home_search_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = GuddiBlack,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // 5. Special Collection Tiles (2 columns as in Screenshot 3)
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Row 1: ANIME ZONE & 18+ ADULT
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpecialTile(
                    title = "ANIME ZONE",
                    emoji = "🍥",
                    badge = "FRESH",
                    bgColor = Color(0xFF281C3D),
                    accentColor = Color(0xFFAB47BC),
                    onClick = { onSpecialZoneClick(specialZones[0]) },
                    modifier = Modifier.weight(1f)
                )

                // 18+ ADULT Tile (triggers age gate verification)
                SpecialTile(
                    title = "18+ ADULT",
                    emoji = "🔞",
                    badge = "HOT NOW",
                    bgColor = Color(0xFF381418),
                    accentColor = Color(0xFFE50914),
                    onClick = onAdultSectionClick,
                    modifier = Modifier.weight(1f)
                )
            }

            // Row 2: ONGOING SERIES & K/J/C-DRAMA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpecialTile(
                    title = "ONGOING SERIES",
                    emoji = "⏳",
                    badge = "NEW",
                    bgColor = Color(0xFF332612),
                    accentColor = Color(0xFFFFA000),
                    onClick = { onSpecialZoneClick(specialZones[1]) },
                    modifier = Modifier.weight(1f)
                )

                SpecialTile(
                    title = "K/J/C-DRAMA",
                    emoji = "🇰🇷",
                    badge = "ALL DRAMA",
                    bgColor = Color(0xFF13233D),
                    accentColor = Color(0xFF2979FF),
                    onClick = { onSpecialZoneClick(specialZones[2]) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Row 3: SOUTH INDIAN & ANIMATION
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpecialTile(
                    title = "SOUTH INDIAN",
                    emoji = "🔥",
                    badge = "BEST",
                    bgColor = Color(0xFF142B28),
                    accentColor = Color(0xFF00BFA5),
                    onClick = { onSpecialZoneClick(specialZones[3]) },
                    modifier = Modifier.weight(1f)
                )

                SpecialTile(
                    title = "ANIMATION",
                    emoji = "🎨",
                    badge = "CARTOONS",
                    bgColor = Color(0xFF351A2E),
                    accentColor = Color(0xFFEC407A),
                    onClick = { onSpecialZoneClick(specialZones[4]) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun SpecialTile(
    title: String,
    emoji: String,
    badge: String,
    bgColor: Color,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = emoji, fontSize = 14.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 12.sp,
                    letterSpacing = 0.6.sp,
                    color = Color.White
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(accentColor)
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badge,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    color = Color.White
                )
            }
        }
    }
}
