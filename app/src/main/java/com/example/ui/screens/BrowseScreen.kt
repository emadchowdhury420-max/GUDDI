package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ads.AdEligibilityState
import com.example.ads.AdPlacement
import com.example.ads.AdSettingsConfig
import com.example.ads.GuddiBannerAdSlot
import com.example.data.GuddiCatalogRepository
import com.example.model.MediaItem
import com.example.ui.components.PortraitMediaCard
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBackground
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiBorderRed
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextPrimary
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

object BrowseCatalogHelper {
    fun mergeCatalog(publishedContent: List<MediaItem>): List<MediaItem> {
        return (publishedContent.filter { !it.isAdult18Plus && !it.isUpcoming } + GuddiCatalogRepository.getAllMediaItems())
            .distinctBy { it.id }
    }
}

@Composable
fun BrowseScreen(
    onMediaClick: (MediaItem) -> Unit,
    adSettings: AdSettingsConfig = AdSettingsConfig(),
    adEligibility: AdEligibilityState = AdEligibilityState(),
    publishedContent: List<MediaItem> = emptyList(),
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf("All") }
    var onlyOriginals by remember { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current
    val allItems = remember(publishedContent) { BrowseCatalogHelper.mergeCatalog(publishedContent) }
    val genres = listOf("All", "Action", "Thriller", "Sci-Fi", "Drama", "Fantasy", "Mystery", "Cyberpunk")

    val filteredItems = remember(allItems, searchQuery, selectedGenre, onlyOriginals) {
        allItems.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                    item.title.contains(searchQuery, ignoreCase = true) ||
                    item.synopsis.contains(searchQuery, ignoreCase = true) ||
                    item.genres.any { it.contains(searchQuery, ignoreCase = true) } ||
                    item.cast.any { it.contains(searchQuery, ignoreCase = true) }

            val matchesGenre = selectedGenre == "All" || item.genres.contains(selectedGenre)
            val matchesOriginal = !onlyOriginals || item.isGuddiOriginal

            matchesQuery && matchesGenre && matchesOriginal
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GuddiBackground)
            .padding(top = 16.dp)
            .testTag("browse_screen_container")
    ) {
        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = "Search movies, shows, actors, genres...",
                    fontFamily = OutfitFontFamily,
                    fontSize = 13.sp,
                    color = GuddiTextMuted
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = GuddiRedPrimary,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Clear",
                            tint = GuddiTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = GuddiSurfaceVariant,
                unfocusedContainerColor = GuddiSurface,
                focusedBorderColor = GuddiRedPrimary,
                unfocusedBorderColor = GuddiBorder,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("browse_search_input")
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Genre Filter Pills
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(genres) { genre ->
                val isSelected = genre == selectedGenre
                Surface(
                    onClick = { selectedGenre = genre },
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) GuddiRedPrimary else GuddiSurfaceVariant,
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(
                            1.dp,
                            if (isSelected) GuddiBorderRed else GuddiBorder,
                            RoundedCornerShape(20.dp)
                        )
                        .testTag("genre_pill_$genre")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    ) {
                        Text(
                            text = genre,
                            fontFamily = OutfitFontFamily,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            fontSize = 12.sp,
                            color = if (isSelected) Color.White else GuddiTextSecondary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Result count & Originals toggle row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${filteredItems.size} TITLES AVAILABLE",
                fontFamily = BebasNeueFontFamily,
                fontSize = 15.sp,
                letterSpacing = 1.sp,
                color = GuddiTextMuted
            )

            // GUDDI Originals toggle chip
            Surface(
                onClick = { onlyOriginals = !onlyOriginals },
                shape = RoundedCornerShape(12.dp),
                color = if (onlyOriginals) GuddiRedPrimary.copy(alpha = 0.2f) else Color.Transparent,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .border(
                        1.dp,
                        if (onlyOriginals) GuddiRedPrimary else GuddiBorder,
                        RoundedCornerShape(12.dp)
                    )
                    .testTag("filter_originals_toggle")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "GUDDI Originals Only",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        fontWeight = if (onlyOriginals) FontWeight.Bold else FontWeight.Normal,
                        color = if (onlyOriginals) GuddiRedPrimary else GuddiTextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        GuddiBannerAdSlot(
            placement = AdPlacement.BROWSE_BANNER,
            adSettings = adSettings,
            eligibility = adEligibility,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Grid of results (Adaptive 3 columns or responsive spacing)
        if (filteredItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = "Empty",
                        tint = GuddiRedPrimary,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No Titles Found",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 22.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Try adjusting your search terms or genre filter.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextMuted
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 110.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 90.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredItems) { item ->
                    PortraitMediaCard(
                        item = item,
                        onClick = onMediaClick,
                        cardWidth = 115,
                        cardHeight = 175
                    )
                }
            }
        }
    }
}
