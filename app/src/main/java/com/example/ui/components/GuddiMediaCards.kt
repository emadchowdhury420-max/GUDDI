package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import coil.compose.AsyncImage
import com.example.R
import com.example.model.MediaItem
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiBorderRed
import com.example.ui.theme.GuddiCinemaCardGradient
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedDark
import com.example.ui.theme.GuddiRedGradient
import com.example.ui.theme.GuddiRedLight
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextPrimary
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@Composable
fun PortraitMediaCard(
    item: MediaItem,
    onClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Int = 135,
    cardHeight: Int = 200
) {
    Column(
        modifier = modifier
            .width(cardWidth.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = GuddiRedPrimary),
                onClick = { onClick(item) }
            )
            .testTag("media_card_${item.id}")
    ) {
        Box(
            modifier = Modifier
                .width(cardWidth.dp)
                .height(cardHeight.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(GuddiSurfaceVariant)
                .border(1.dp, GuddiBorder, RoundedCornerShape(8.dp))
        ) {
            // Poster Image
            AsyncImage(
                model = item.posterUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Subtle bottom gradient
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(GuddiCinemaCardGradient)
            )

            // Official GUDDI Original Flag badge on top left
            if (item.isGuddiOriginal) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(GuddiRedDark.copy(alpha = 0.92f))
                        .border(0.75.dp, GuddiBorderRed, RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.guddi_logo_mark),
                            contentDescription = "GUDDI Original",
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "ORIGINAL",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 9.sp,
                            color = Color.White
                        )
                    }
                }
            }

            // Quality Badge top right (real item metadata only)
            if (item.qualityTag.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(GuddiBlack.copy(alpha = 0.78f))
                        .border(0.5.dp, Color(0x44FFFFFF), RoundedCornerShape(3.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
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

            // Bottom title overlay for quick scanning
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
            ) {
                Text(
                    text = item.title,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val subMeta = when {
                    item.imdbRating > 0.0 -> "★ ${item.imdbRating} • ${item.contentTypeTag}"
                    item.languageTag.isNotBlank() -> "${item.languageTag} • ${item.contentTypeTag}"
                    item.contentTypeTag.isNotBlank() -> item.contentTypeTag
                    else -> ""
                }
                if (subMeta.isNotBlank()) {
                    Text(
                        text = subMeta,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        color = GuddiGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ContinueWatchingCard(
    item: MediaItem,
    onClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(220.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = GuddiRedPrimary),
                onClick = { onClick(item) }
            )
            .testTag("continue_card_${item.id}")
    ) {
        Box(
            modifier = Modifier
                .width(220.dp)
                .height(125.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(GuddiSurfaceVariant)
                .border(1.dp, GuddiBorder, RoundedCornerShape(8.dp))
        ) {
            AsyncImage(
                model = item.backdropUrl.ifEmpty { item.posterUrl },
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Dark gradient overlay
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0x66000000),
                                GuddiBlack.copy(alpha = 0.9f)
                            )
                        )
                    )
            )

            // Center Play Button with GUDDI glow
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(GuddiBlack.copy(alpha = 0.75f))
                    .border(1.5.dp, GuddiRedPrimary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Resume",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            // GUDDI Original badge if applicable
            if (item.isGuddiOriginal) {
                Image(
                    painter = painterResource(id = R.drawable.guddi_logo_mark),
                    contentDescription = "GUDDI Original",
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(16.dp)
                )
            }

            // Progress Bar at bottom in GUDDI Red
            val progress = item.continueWatchingProgress ?: 0.5f
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color(0xFF2B2B38))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(3.dp)
                        .background(GuddiRedGradient)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = item.title,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = GuddiTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        val progressPercent = ((item.continueWatchingProgress ?: 0.5f) * 100).toInt()
        Text(
            text = "$progressPercent% completed",
            fontFamily = OutfitFontFamily,
            fontSize = 11.sp,
            color = GuddiTextMuted
        )
    }
}

@Composable
fun Top10RankedCard(
    rank: Int,
    item: MediaItem,
    onClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .padding(start = 24.dp)
            .testTag("top10_card_${rank}_${item.id}")
    ) {
        RecentlyUpdatedCard(
            item = item,
            onClick = onClick,
            modifier = Modifier.width(166.dp)
        )

        // Giant Stylized Ranking Number overlapping the bottom-left poster edge (matching reference)
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-22).dp, y = 26.dp)
        ) {
            Text(
                text = "$rank",
                fontFamily = BebasNeueFontFamily,
                fontSize = 74.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0A141C),
                modifier = Modifier.offset(x = 2.dp, y = 2.dp)
            )
            Text(
                text = "$rank",
                fontFamily = BebasNeueFontFamily,
                fontSize = 74.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF4DD0E1)
            )
        }
    }
}
