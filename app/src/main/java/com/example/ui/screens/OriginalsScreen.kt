package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GuddiCatalogRepository
import com.example.model.MediaItem
import com.example.ui.components.PortraitMediaCard
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBackground
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiBorderRed
import com.example.ui.theme.GuddiRedDark
import com.example.ui.theme.GuddiRedLight
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@Composable
fun OriginalsScreen(
    onMediaClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val originals = GuddiCatalogRepository.guddiOriginals

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(GuddiBackground)
            .testTag("originals_screen_scroll"),
        contentPadding = PaddingValues(top = 16.dp, bottom = 90.dp)
    ) {
        // 1. GUDDI Originals Brand Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                GuddiRedDark.copy(alpha = 0.95f),
                                Color(0xFF1F0307),
                                GuddiBlack
                            )
                        )
                    )
                    .border(1.dp, GuddiBorderRed, RoundedCornerShape(16.dp))
                    .padding(20.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.guddi_logo_mark),
                            contentDescription = "GUDDI Mark",
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Column {
                            Text(
                                text = "GUDDI ORIGINALS",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 26.sp,
                                letterSpacing = 1.2.sp,
                                color = Color.White
                            )
                            Text(
                                text = "EXCLUSIVELY STREAMING ON GUDDI",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.8.sp,
                                color = GuddiRedLight
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Experience cinema without compromise. Every GUDDI Original is mastered in native 4K Ultra HD with Dolby Atmos audio and high dynamic range, bringing groundbreaking storytelling directly to your screen.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = GuddiTextSecondary
                    )
                }
            }
        }

        // 2. Featured Originals Row
        item {
            Column(modifier = Modifier.padding(top = 16.dp)) {
                Text(
                    text = "AWARD-WINNING SESSIONS",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 20.sp,
                    letterSpacing = 0.8.sp,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(originals) { item ->
                        PortraitMediaCard(
                            item = item,
                            onClick = onMediaClick,
                            cardWidth = 145,
                            cardHeight = 215
                        )
                    }
                }
            }
        }

        // 3. Complete Originals Series List
        item {
            Column(modifier = Modifier.padding(top = 24.dp, start = 16.dp, end = 16.dp)) {
                Text(
                    text = "ALL ORIGINAL PRODUCTIONS",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 20.sp,
                    letterSpacing = 0.8.sp,
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
        }

        items(originals) { original ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PortraitMediaCard(
                        item = original,
                        onClick = onMediaClick,
                        cardWidth = 85,
                        cardHeight = 125
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.guddi_logo_mark),
                                contentDescription = "Original mark",
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "GUDDI ORIGINAL",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 11.sp,
                                color = GuddiRedPrimary
                            )
                        }

                        Text(
                            text = original.title,
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 18.sp,
                            color = Color.White
                        )

                        Text(
                            text = original.synopsis,
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = GuddiTextMuted,
                            maxLines = 2
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        val infoParts = buildList {
                            if (original.matchScore > 0) add("${original.matchScore}% Match")
                            if (original.genres.isNotEmpty()) add(original.genres.joinToString(", "))
                        }.joinToString(" • ")
                        if (infoParts.isNotBlank()) {
                            Text(
                                text = infoParts,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                color = GuddiTextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
