package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.MediaItem
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiBorderRed
import com.example.ui.theme.GuddiHeroFadeGradient
import com.example.ui.theme.GuddiRedDark
import com.example.ui.theme.GuddiRedGradient
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextPrimary
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.delay

@Composable
fun GuddiHeroCarouselBanner(
    items: List<MediaItem>,
    onPlayClick: (MediaItem) -> Unit,
    onAddToListClick: (MediaItem) -> Unit,
    onShareClick: (MediaItem) -> Unit,
    onItemClick: (MediaItem) -> Unit,
    watchlist: Set<String>,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    var currentIndex by remember { mutableIntStateOf(0) }
    val currentItem = items[currentIndex.coerceIn(0, items.size - 1)]

    // Auto-advance carousel gently
    LaunchedEffect(currentIndex) {
        delay(6000)
        currentIndex = (currentIndex + 1) % items.size
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(520.dp)
            .pointerInput(items.size) {
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
                    onDragEnd = {
                        if (totalDrag > 50f && currentIndex > 0) {
                            currentIndex -= 1
                        } else if (totalDrag < -50f && currentIndex < items.size - 1) {
                            currentIndex += 1
                        }
                    }
                )
            }
            .testTag("hero_carousel_container")
    ) {
        // 1. Crossfading cinematic backdrop
        AnimatedContent(
            targetState = currentItem,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "carousel_bg_fade"
        ) { item ->
            AsyncImage(
                model = item.backdropUrl.ifEmpty { item.posterUrl },
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onItemClick(item) }
            )
        }

        // 2. Cinematic vertical fade into black canvas
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(GuddiHeroFadeGradient)
        )

        // 3. Top subtle shadow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            GuddiBlack.copy(alpha = 0.85f),
                            Color.Transparent
                        )
                    )
                )
        )

        // 4. Foreground Content (Centered title, Action buttons, Carousel indicators)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // GUDDI Original Flag
            if (currentItem.isGuddiOriginal) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(GuddiRedDark.copy(alpha = 0.9f))
                        .border(1.dp, GuddiBorderRed, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.guddi_logo_mark),
                        contentDescription = "GUDDI Original",
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "GUDDI ORIGINAL",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        color = Color.White
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Title in prominent stylized font (matching Screenshot 6)
            Text(
                text = currentItem.originalTitle.ifEmpty { currentItem.title },
                fontFamily = BebasNeueFontFamily,
                fontSize = 38.sp,
                lineHeight = 40.sp,
                letterSpacing = 1.2.sp,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            // Subtitle / Genres / Metadata
            Text(
                text = "${currentItem.genres.joinToString(" • ")} • ${currentItem.qualityTag}",
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = GuddiTextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
            )

            // Action Buttons: [+] Add to List, [Play] Pill, [Share] (matching Screenshot 6)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                val isWatchlisted = watchlist.contains(currentItem.id)

                // 1. Add to List [+] Square Button
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(GuddiSurface.copy(alpha = 0.85f))
                        .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                        .clickable { onAddToListClick(currentItem) }
                        .testTag("hero_add_list_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isWatchlisted) Icons.Default.Check else Icons.Default.Add,
                        contentDescription = "Add to List",
                        tint = if (isWatchlisted) GuddiRedPrimary else Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                // 2. Play Button (Solid Red Pill)
                Button(
                    onClick = { onPlayClick(currentItem) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    modifier = Modifier
                        .width(135.dp)
                        .height(46.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(GuddiRedGradient)
                        .testTag("hero_play_btn")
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
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Play",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                // 3. Share Button Square
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(GuddiSurface.copy(alpha = 0.85f))
                        .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                        .clickable { onShareClick(currentItem) }
                        .testTag("hero_share_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Carousel Dot Indicators (as shown in Screenshot 6)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, _ ->
                    val isSelected = index == currentIndex
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) GuddiRedPrimary else Color(0xFF5A5A68)
                            )
                            .clickable { currentIndex = index }
                            .testTag("carousel_dot_$index")
                    )
                }
            }
        }
    }
}
