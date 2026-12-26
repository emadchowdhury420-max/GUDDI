package com.example.audio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBackground
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiBorderRed
import com.example.ui.theme.GuddiGold
import com.example.ui.theme.GuddiRedDark
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

/**
 * Bhoot.com Audio Stories section embedded in HomeScreen.
 * Fully open to normal users without login or registration.
 */
@Composable
fun BhootAudioHomeSection(
    stories: List<BhootAudioStory>,
    artists: List<BhootArtist>,
    playbackState: BhootPlaybackState,
    onPlayStory: (BhootAudioStory) -> Unit,
    onOpenHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("bhoot_audio_home_section")
    ) {
        // Section Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Headphones,
                    contentDescription = "GUDDI Bhoot.com Audio",
                    tint = GuddiRedPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "GUDDI BHOOT.COM AUDIO",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 20.sp,
                    letterSpacing = 1.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onOpenHub,
                modifier = Modifier.testTag("bhoot_audio_see_all_btn")
            ) {
                Text(
                    text = "OPEN HUB",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 14.sp,
                    color = GuddiRedPrimary
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Atmospheric Hero Banner Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(148.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, GuddiBorderRed, RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenHub)
                .testTag("bhoot_audio_hero_banner")
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_bhoot_audio_banner_1797816186635),
                contentDescription = "Bhoot.com Midnight Horror Audio",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xEE08080C),
                                Color(0xAA08080C),
                                Color(0x44450003)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(18.dp)
                    .fillMaxWidth(0.75f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(GuddiRedPrimary.copy(alpha = 0.2f))
                        .border(1.dp, GuddiBorderRed, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Icon(
                        Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = GuddiRedPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "FREE AUDIO • NO LOGIN REQUIRED",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = Color.White
                    )
                }
                Text(
                    text = "MIDNIGHT HORROR SESSIONS",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 24.sp,
                    lineHeight = 26.sp,
                    color = Color.White
                )
                Text(
                    text = if (stories.isNotEmpty()) {
                        "${stories.size} published stories • ${artists.size} narrators streaming live"
                    } else {
                        "Stream chilling Bengali & Hindi horror audio dramas right here"
                    },
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Narrators Row (if available)
        if (artists.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(artists, key = { it.artistId }) { artist ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(GuddiSurface)
                            .border(1.dp, GuddiBorder, RoundedCornerShape(24.dp))
                            .clickable(onClick = onOpenHub)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (artist.imageUrl.isNotBlank()) {
                            AsyncImage(
                                model = artist.imageUrl,
                                contentDescription = artist.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(GuddiRedDark),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = artist.name.take(1).uppercase(),
                                    fontFamily = BebasNeueFontFamily,
                                    fontSize = 14.sp,
                                    color = Color.White
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = artist.name,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Published Stories Carousel or Honest Empty State
        if (stories.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Headphones,
                        contentDescription = null,
                        tint = GuddiTextMuted,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "No audio stories published yet",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Published stories from the Admin Panel will appear here instantly for all listeners.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextMuted
                        )
                    }
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(stories, key = { it.storyId }) { story ->
                    val isCurrent = playbackState.currentStory?.storyId == story.storyId
                    BhootStoryCarouselCard(
                        story = story,
                        isPlayingCurrent = isCurrent && playbackState.isPlaying,
                        onClick = { onPlayStory(story) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BhootStoryCarouselCard(
    story: BhootAudioStory,
    isPlayingCurrent: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(168.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(GuddiSurface)
            .border(
                width = 1.dp,
                color = if (isPlayingCurrent) GuddiRedPrimary else GuddiBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .testTag("bhoot_story_card_${story.storyId}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
        ) {
            if (story.coverUrl.isNotBlank()) {
                AsyncImage(
                    model = story.coverUrl,
                    contentDescription = story.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_bhoot_audio_banner_1797816186635),
                    contentDescription = story.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
            )
            if (story.isFeatured) {
                Text(
                    text = "FEATURED",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 10.sp,
                    color = Color.Black,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(GuddiGold)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(GuddiRedPrimary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlayingCurrent) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlayingCurrent) "Pause ${story.title}" else "Play ${story.title}",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (story.durationSeconds > 0) {
                Text(
                    text = BhootAudioHelper.formatDurationSeconds(story.durationSeconds),
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = story.title,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = story.artistName.ifBlank { "Bhoot.com Narrator" },
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = GuddiTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Full-screen Bhoot.com Audio Hub with search, narrator filters, story list, and rich audio controls.
 */
@Composable
fun BhootAudioHubModal(
    stories: List<BhootAudioStory>,
    artists: List<BhootArtist>,
    playbackState: BhootPlaybackState,
    onPlayStory: (BhootAudioStory, List<BhootAudioStory>) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var onlyFeatured by remember { mutableStateOf(false) }
    var selectedArtist by remember { mutableStateOf<String?>(null) }

    val filteredStories = remember(stories, searchQuery, onlyFeatured, selectedArtist) {
        BhootAudioHelper.filterStories(stories, searchQuery, onlyFeatured, selectedArtist)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(GuddiBackground)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("bhoot_audio_hub_modal"),
            color = GuddiBackground
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GuddiSurface)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Headphones,
                            contentDescription = null,
                            tint = GuddiRedPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "GUDDI BHOOT.COM AUDIO HUB",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 22.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Free Horror Audio Stories • No Login Required",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                color = GuddiTextMuted
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("bhoot_audio_hub_close_btn")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close Audio Hub", tint = Color.White)
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Active Expanded Player Card
                    playbackState.currentStory?.let { active ->
                        item {
                            ExpandedBhootPlayerCard(
                                story = active,
                                state = playbackState,
                                onTogglePlayPause = onTogglePlayPause,
                                onSeekTo = onSeekTo,
                                onSeekBy = onSeekBy,
                                onSkipNext = onSkipNext,
                                onSkipPrevious = onSkipPrevious
                            )
                        }
                    }

                    // Search Bar
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search stories or narrators...", fontFamily = OutfitFontFamily) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GuddiTextMuted) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GuddiRedPrimary,
                                unfocusedBorderColor = GuddiBorder,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bhoot_audio_search_input")
                        )
                    }

                    // Filter Chips
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !onlyFeatured && selectedArtist == null,
                                onClick = {
                                    onlyFeatured = false
                                    selectedArtist = null
                                },
                                label = { Text("All (${stories.size})", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GuddiRedPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                            FilterChip(
                                selected = onlyFeatured,
                                onClick = { onlyFeatured = !onlyFeatured },
                                label = { Text("Featured", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GuddiGold,
                                    selectedLabelColor = Color.Black
                                )
                            )
                            artists.forEach { artist ->
                                val selected = selectedArtist == artist.name
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedArtist = if (selected) null else artist.name },
                                    label = { Text(artist.name, fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = GuddiRedPrimary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                    }

                    if (filteredStories.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GuddiSurface)
                                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.Headphones, contentDescription = null, tint = GuddiTextMuted, modifier = Modifier.size(36.dp))
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (stories.isEmpty()) "No published stories available yet" else "No stories match your filter",
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    } else {
                        items(filteredStories, key = { it.storyId }) { story ->
                            val isActive = playbackState.currentStory?.storyId == story.storyId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isActive) Color(0xFF1F1215) else GuddiSurface)
                                    .border(1.dp, if (isActive) GuddiRedPrimary else GuddiBorder, RoundedCornerShape(12.dp))
                                    .clickable { onPlayStory(story, filteredStories) }
                                    .padding(12.dp)
                                    .testTag("bhoot_hub_story_${story.storyId}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                ) {
                                    if (story.coverUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = story.coverUrl,
                                            contentDescription = story.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_bhoot_audio_banner_1797816186635),
                                            contentDescription = story.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = story.title,
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append(story.artistName.ifBlank { "Bhoot.com Narrator" })
                                            if (story.durationSeconds > 0) {
                                                append(" • ")
                                                append(BhootAudioHelper.formatDurationSeconds(story.durationSeconds))
                                            }
                                            if (story.releaseDate.isNotBlank()) {
                                                append(" • ")
                                                append(story.releaseDate)
                                            }
                                        },
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 11.sp,
                                        color = GuddiTextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (story.synopsis.isNotBlank()) {
                                        Text(
                                            text = story.synopsis,
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 11.sp,
                                            color = GuddiTextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onPlayStory(story, filteredStories) },
                                    modifier = Modifier.testTag("bhoot_hub_play_btn_${story.storyId}")
                                ) {
                                    if (isActive && playbackState.isBuffering) {
                                        CircularProgressIndicator(
                                            color = GuddiRedPrimary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (isActive && playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = "Play or pause",
                                            tint = GuddiRedPrimary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandedBhootPlayerCard(
    story: BhootAudioStory,
    state: BhootPlaybackState,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit
) {
    val totalMs = state.durationMs.takeIf { it > 0L } ?: (story.durationSeconds * 1000L).coerceAtLeast(1L)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF28080D), GuddiSurface)
                )
            )
            .border(1.dp, GuddiBorderRed, RoundedCornerShape(16.dp))
            .padding(16.dp)
            .testTag("bhoot_expanded_player")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(10.dp))
            ) {
                if (story.coverUrl.isNotBlank()) {
                    AsyncImage(
                        model = story.coverUrl,
                        contentDescription = story.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_bhoot_audio_banner_1797816186635),
                        contentDescription = story.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "NOW PLAYING",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 11.sp,
                    color = GuddiRedPrimary
                )
                Text(
                    text = story.title,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${story.artistName.ifBlank { "Bhoot.com Narrator" }} • ${story.copyrightInfo}",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        state.errorMessage?.let { err ->
            Spacer(Modifier.height(8.dp))
            Text(
                text = err,
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = Color(0xFFFF8A80)
            )
        }

        Spacer(Modifier.height(10.dp))
        Slider(
            value = state.positionMs.toFloat().coerceIn(0f, totalMs.toFloat()),
            onValueChange = { onSeekTo(it.toLong()) },
            valueRange = 0f..totalMs.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = GuddiRedPrimary,
                activeTrackColor = GuddiRedPrimary,
                inactiveTrackColor = GuddiSurfaceVariant
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = BhootAudioHelper.formatDurationMs(state.positionMs),
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = GuddiTextMuted
            )
            Text(
                text = BhootAudioHelper.formatDurationMs(totalMs),
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = GuddiTextMuted
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onSkipPrevious) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "Previous Story", tint = Color.White)
            }
            IconButton(onClick = { onSeekBy(-10_000L) }) {
                Icon(Icons.Default.Replay10, contentDescription = "Back 10 seconds", tint = Color.White)
            }
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(GuddiRedPrimary)
                    .clickable(onClick = onTogglePlayPause)
                    .testTag("bhoot_expanded_play_pause_btn"),
                contentAlignment = Alignment.Center
            ) {
                if (state.isBuffering) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                } else {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            IconButton(onClick = { onSeekBy(10_000L) }) {
                Icon(Icons.Default.Forward10, contentDescription = "Forward 10 seconds", tint = Color.White)
            }
            IconButton(onClick = onSkipNext) {
                Icon(Icons.Default.SkipNext, contentDescription = "Next Story", tint = Color.White)
            }
        }
    }
}

/**
 * Compact persistent mini-player bar shown above the bottom navigation bar when a story is active.
 */
@Composable
fun BhootAudioMiniPlayer(
    state: BhootPlaybackState,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenHub: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val story = state.currentStory
    AnimatedVisibility(
        visible = story != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier
    ) {
        if (story != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xF51A1014))
                    .border(1.dp, GuddiBorderRed, RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenHub)
                    .testTag("bhoot_audio_mini_player")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(GuddiRedDark),
                        contentAlignment = Alignment.Center
                    ) {
                        if (story.coverUrl.isNotBlank()) {
                            AsyncImage(
                                model = story.coverUrl,
                                contentDescription = story.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = story.title,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = state.errorMessage ?: story.artistName.ifBlank { "GUDDI Bhoot.com Audio" },
                            fontFamily = OutfitFontFamily,
                            fontSize = 10.sp,
                            color = if (state.errorMessage != null) Color(0xFFFF8A80) else GuddiTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onTogglePlayPause) {
                        if (state.isBuffering) {
                            CircularProgressIndicator(color = GuddiRedPrimary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pause Audio" else "Play Audio",
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(onClick = onSkipNext) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Next Audio", tint = GuddiTextSecondary)
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, contentDescription = "Close Audio Player", tint = GuddiTextMuted)
                    }
                }
                LinearProgressIndicator(
                    progress = { state.progressFraction },
                    color = GuddiRedPrimary,
                    trackColor = Color.White.copy(alpha = 0.1f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }
        }
    }
}
