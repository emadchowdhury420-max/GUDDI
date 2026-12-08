package com.example.bhoot

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.OutfitFontFamily

val BhootBackground = Color(0xFF0A070C)
val BhootSurface = Color(0xFF140D17)
val BhootSurfaceVariant = Color(0xFF1E1324)
val BhootBloodRed = Color(0xFFC62828)
val BhootDarkRed = Color(0xFF8E0000)
val BhootGhostGray = Color(0xFFB0BEC5)

@Composable
fun BhootEntryBanner(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BhootSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BhootBloodRed.copy(alpha = 0.6f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("bhoot_entry_banner")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            BhootDarkRed.copy(alpha = 0.4f),
                            BhootBackground
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(BhootBloodRed)
                            .border(2.dp, Color.Red, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Headphones,
                            contentDescription = "Bhoot.com",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "BHOOT.COM",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 20.sp,
                                letterSpacing = 1.5.sp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = BhootBloodRed
                            ) {
                                Text(
                                    text = "LIVE AUDIO",
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.sp,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "ভয়ের আদিম রাত • Bengali Horror Audio Stories",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = BhootGhostGray
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.15f),
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(
                        text = "Listen →",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun BhootHomeScreen(
    onBack: () -> Unit,
    onStoryClick: (BhootAudioStory) -> Unit,
    stories: List<BhootAudioStory>,
    artists: List<BhootArtist>,
    activePlayingStory: BhootAudioStory?,
    isPlaying: Boolean,
    playbackProgress: Float,
    onTogglePlayPause: () -> Unit,
    onSeek: (Float) -> Unit,
    onOpenPlayerModal: (BhootAudioStory) -> Unit,
    adSettings: AdSettingsConfig = AdSettingsConfig(),
    adEligibility: AdEligibilityState = AdEligibilityState(),
    isBuffering: Boolean = false,
    audioError: String? = null,
    onRetryAudio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedArtistName by remember { mutableStateOf<String?>(null) }
    val featuredStories = remember(stories) { BhootAudioHelper.featuredStories(stories) }
    val latestStories = remember(stories, selectedArtistName) {
        BhootAudioHelper.latestStories(stories, selectedArtistName)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BhootBackground)
            .testTag("bhoot_home_screen")
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("bhoot_home_scroll"),
            contentPadding = PaddingValues(bottom = if (activePlayingStory != null) 130.dp else 80.dp)
        ) {
            // Top App Bar Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("bhoot_back_button")
                        ) {
                            Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Text(
                                text = "BHOOT.COM",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 24.sp,
                                letterSpacing = 2.sp,
                                color = BhootBloodRed
                            )
                            Text(
                                text = "Bengali Horror Audio Platform",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                color = BhootGhostGray
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = BhootSurfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(1.dp, BhootBloodRed)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = "Horror",
                            tint = BhootBloodRed,
                            modifier = Modifier.padding(10.dp).size(20.dp)
                        )
                    }
                }
            }

            // In-Flow Banner
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = BhootSurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BhootDarkRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        BhootDarkRed.copy(alpha = 0.5f),
                                        BhootSurface
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Text(
                            text = "💀 প্রতি রাতে একটি নতুন ভয়",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 18.sp,
                            letterSpacing = 1.sp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "হেডফোন কানে গুঁজে একা শুনুন বাংলার সেরা সব লোমহর্ষক ভৌতিক কাহিনী ও সাসপেন্স অডিওড্রামা।",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = BhootGhostGray,
                            lineHeight = 16.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Phase 10 Placement 4: Bhoot.com Audio & Downloads Slot (suppressed for subscribers)
            item {
                GuddiBannerAdSlot(
                    placement = AdPlacement.DOWNLOADS_AUDIO_SLOT,
                    adSettings = adSettings,
                    eligibility = adEligibility,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Featured Horror Audio Carousel
            if (featuredStories.isNotEmpty()) {
                item {
                    Text(
                        text = "FEATURED HORROR AUDIO",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 18.sp,
                        letterSpacing = 1.2.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(featuredStories, key = { it.storyId }) { story ->
                            BhootFeaturedCard(
                                story = story,
                                onClick = { onOpenPlayerModal(story) },
                                modifier = Modifier.testTag("bhoot_featured_card_${story.storyId}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }

            // Popular Narrators / Artists Library
            if (artists.isNotEmpty()) {
                item {
                    Text(
                        text = "POPULAR HORROR NARRATORS",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 18.sp,
                        letterSpacing = 1.2.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(artists, key = { it.artistId }) { artist ->
                            val isSelected = selectedArtistName.equals(artist.name, ignoreCase = true)
                            BhootArtistCard(
                                artist = artist,
                                isSelected = isSelected,
                                onClick = {
                                    selectedArtistName = if (isSelected) null else artist.name
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }

            // Latest Bengali Horror Stories List
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "LATEST BENGALI HORROR STORIES",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 18.sp,
                        letterSpacing = 1.2.sp,
                        color = Color.White
                    )
                    if (!selectedArtistName.isNullOrBlank()) {
                        Surface(
                            onClick = { selectedArtistName = null },
                            shape = RoundedCornerShape(16.dp),
                            color = BhootDarkRed.copy(alpha = 0.45f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, BhootBloodRed)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedArtistName ?: "",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 10.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear Narrator Filter",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (latestStories.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = BhootSurface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BhootSurfaceVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (!selectedArtistName.isNullOrBlank()) {
                                    "এই শিল্পীর কোনো অডিও গল্প পাওয়া যায়নি"
                                } else {
                                    "কোনো অডিও গল্প পাওয়া যায়নি"
                                },
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                            if (!selectedArtistName.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    onClick = { selectedArtistName = null },
                                    shape = RoundedCornerShape(8.dp),
                                    color = BhootBloodRed
                                ) {
                                    Text(
                                        text = "সব গল্প দেখুন",
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                items(latestStories, key = { it.storyId }) { story ->
                    val isThisActive = activePlayingStory?.storyId == story.storyId
                    BhootStoryListItem(
                        story = story,
                        isActiveStory = isThisActive,
                        isPlaying = isThisActive && isPlaying,
                        isBuffering = isThisActive && isBuffering,
                        onPlayPauseClick = {
                            if (isThisActive) {
                                onTogglePlayPause()
                            } else {
                                onStoryClick(story)
                            }
                        },
                        onClick = { onOpenPlayerModal(story) },
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .testTag("bhoot_story_card_${story.storyId}")
                    )
                }
            }
        }

        // Mini Audio Player Bar at bottom if a story is active
        if (activePlayingStory != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .clickable { onOpenPlayerModal(activePlayingStory) }
                    .testTag("bhoot_mini_player_bar"),
                shape = RoundedCornerShape(14.dp),
                color = BhootSurfaceVariant,
                border = androidx.compose.foundation.BorderStroke(1.dp, BhootBloodRed)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Slider(
                        value = playbackProgress.coerceIn(0f, 1f),
                        onValueChange = onSeek,
                        colors = SliderDefaults.colors(
                            thumbColor = BhootBloodRed,
                            activeTrackColor = BhootBloodRed,
                            inactiveTrackColor = BhootSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .padding(horizontal = 10.dp)
                            .testTag("bhoot_mini_player_slider")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 8.dp, bottom = 10.dp, top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            AsyncImage(
                                model = activePlayingStory.coverUrl,
                                contentDescription = activePlayingStory.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activePlayingStory.title,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        !audioError.isNullOrBlank() -> audioError
                                        isBuffering -> "অডিও লোড হচ্ছে..."
                                        else -> activePlayingStory.artistName
                                    },
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 10.sp,
                                    color = if (!audioError.isNullOrBlank()) Color(0xFFFF8A80) else BhootGhostGray,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (audioError.isNullOrBlank()) {
                                val stepFraction = if (activePlayingStory.durationSeconds > 0) {
                                    10f / activePlayingStory.durationSeconds.toFloat()
                                } else {
                                    0.05f
                                }
                                IconButton(
                                    onClick = { onSeek((playbackProgress - stepFraction).coerceIn(0f, 1f)) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("bhoot_mini_rewind_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Replay10,
                                        contentDescription = "Rewind 10 seconds",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            if (!audioError.isNullOrBlank()) {
                                IconButton(onClick = onRetryAudio, modifier = Modifier.size(48.dp)) {
                                    Surface(shape = CircleShape, color = BhootBloodRed) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Retry Audio",
                                            tint = Color.White,
                                            modifier = Modifier.padding(8.dp).size(20.dp)
                                        )
                                    }
                                }
                            } else {
                                IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(48.dp)) {
                                    Surface(
                                        shape = CircleShape,
                                        color = BhootBloodRed
                                    ) {
                                        if (isBuffering) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.padding(8.dp).size(20.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                contentDescription = if (isPlaying) "Pause" else "Play",
                                                tint = Color.White,
                                                modifier = Modifier.padding(8.dp).size(20.dp)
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
}

@Composable
fun BhootFeaturedCard(
    story: BhootAudioStory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = BhootSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, BhootSurfaceVariant),
        modifier = modifier.width(160.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
            ) {
                AsyncImage(
                    model = story.coverUrl,
                    contentDescription = story.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = BhootBloodRed,
                    modifier = Modifier.padding(6.dp).align(Alignment.TopEnd)
                ) {
                    Text(
                        text = "${(story.durationSeconds / 60).coerceAtLeast(1)}m",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = story.title,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = story.artistName,
                    fontFamily = OutfitFontFamily,
                    fontSize = 10.sp,
                    color = BhootGhostGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun BhootArtistCard(
    artist: BhootArtist,
    isSelected: Boolean = false,
    onClick: () -> Unit = {}
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(84.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        AsyncImage(
            model = artist.imageUrl,
            contentDescription = artist.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .border(if (isSelected) 3.dp else 2.dp, if (isSelected) Color.White else BhootBloodRed, CircleShape)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = artist.name,
            fontFamily = OutfitFontFamily,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 11.sp,
            color = if (isSelected) BhootBloodRed else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
fun BhootStoryListItem(
    story: BhootAudioStory,
    onClick: () -> Unit,
    isActiveStory: Boolean = false,
    isPlaying: Boolean = false,
    isBuffering: Boolean = false,
    onPlayPauseClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = if (isActiveStory) BhootSurfaceVariant else BhootSurface),
        border = androidx.compose.foundation.BorderStroke(
            if (isActiveStory) 1.5.dp else 1.dp,
            if (isActiveStory) BhootBloodRed else BhootSurfaceVariant
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = story.coverUrl,
                contentDescription = story.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = story.title,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "নাবিক/শিল্পী: ${story.artistName}",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = BhootBloodRed,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Schedule, contentDescription = "Duration", tint = BhootGhostGray, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${story.durationSeconds / 60} মিনিট",
                        fontFamily = OutfitFontFamily,
                        fontSize = 10.sp,
                        color = BhootGhostGray
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Icon(imageVector = Icons.Default.Visibility, contentDescription = "Views", tint = BhootGhostGray, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = story.viewCount,
                        fontFamily = OutfitFontFamily,
                        fontSize = 10.sp,
                        color = BhootGhostGray
                    )
                }
            }
            IconButton(
                onClick = { onPlayPauseClick?.invoke() ?: onClick() },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("bhoot_story_play_btn_${story.storyId}")
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isActiveStory) BhootBloodRed else BhootBloodRed.copy(alpha = 0.2f)
                ) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.padding(10.dp).size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause ${story.title}" else "Play ${story.title}",
                            tint = if (isActiveStory) Color.White else BhootBloodRed,
                            modifier = Modifier.padding(10.dp).size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
