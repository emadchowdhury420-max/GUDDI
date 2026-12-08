package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBackground
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiBorderRed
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrandHubScreen(
    onReplaySplash: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(GuddiBackground)
            .testTag("brand_hub_screen_scroll"),
        contentPadding = PaddingValues(top = 16.dp, bottom = 100.dp)
    ) {
        // 1. Header & Replay Action
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "BRAND IDENTITY HUB",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 30.sp,
                            letterSpacing = 1.2.sp,
                            color = Color.White
                        )
                        Text(
                            text = "GUDDI Phase 1: Official System & Asset Standards",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiRedPrimary
                        )
                    }

                    Button(
                        onClick = onReplaySplash,
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiSurfaceVariant),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .border(1.dp, GuddiBorderRed, RoundedCornerShape(12.dp))
                            .testTag("brand_hub_replay_splash_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = "Replay Splash",
                            tint = GuddiRedPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "SPLASH",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // 2. Official Logo Family (Single Source of Truth)
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(
                    text = "1. AUTHORIZED LOGO ASSETS",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 18.sp,
                    letterSpacing = 0.8.sp,
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                // Full Lockup Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuddiBlack)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
                        .padding(16.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            painter = painterResource(id = R.drawable.guddi_logo_full),
                            contentDescription = "Full Logo Lockup",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentScale = ContentScale.Fit
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "PRIMARY BRAND LOCKUP (G-Mark + GUDDI Wordmark)",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 13.sp,
                            letterSpacing = 0.8.sp,
                            color = GuddiRedPrimary
                        )
                        Text(
                            text = "Exact authorized original asset used for Splash, Hero, and official presentations.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Split Cards: G-Mark & Wordmark
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // G-Mark Symbol
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(GuddiSurface)
                            .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(
                                painter = painterResource(id = R.drawable.guddi_logo_mark),
                                contentDescription = "G-Mark Symbol",
                                modifier = Modifier.size(72.dp),
                                contentScale = ContentScale.Fit
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "G-MARK SYMBOL",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 12.sp,
                                color = Color.White
                            )
                            Text(
                                text = "3D Ribbon G with Play Icon",
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.sp,
                                color = GuddiTextMuted
                            )
                        }
                    }

                    // Wordmark
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(GuddiSurface)
                            .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(
                                painter = painterResource(id = R.drawable.guddi_logo_wordmark),
                                contentDescription = "GUDDI Wordmark",
                                modifier = Modifier
                                    .height(48.dp)
                                    .fillMaxWidth(),
                                contentScale = ContentScale.Fit
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "WORDMARK",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 12.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Custom Condensed Sans",
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.sp,
                                color = GuddiTextMuted
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // App Icon Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(GuddiBlack)
                                .border(1.5.dp, GuddiRedPrimary, RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.guddi_launcher_src),
                                contentDescription = "Launcher Icon",
                                modifier = Modifier.size(54.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column {
                            Text(
                                text = "ADAPTIVE LAUNCHER ICON",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 14.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Strictly configured inside 66dp safe zone with solid black background layer (#000000) and round icon mask for all Android densities.",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = GuddiTextMuted
                            )
                        }
                    }
                }
            }
        }

        // 3. Brand Color Palette
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(
                    text = "2. BRAND COLOR MATRIX",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 18.sp,
                    letterSpacing = 0.8.sp,
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ColorSwatch(
                        title = "CINEMA SCARLET",
                        hex = "#E50914",
                        rgb = "229, 9, 20",
                        color = GuddiRedPrimary
                    )
                    ColorSwatch(
                        title = "HIGHLIGHT RED",
                        hex = "#FF2834",
                        rgb = "255, 40, 52",
                        color = GuddiRedLight
                    )
                    ColorSwatch(
                        title = "DEEP CRIMSON",
                        hex = "#8E0006",
                        rgb = "142, 0, 6",
                        color = GuddiRedDark
                    )
                    ColorSwatch(
                        title = "CINEMA OBSIDIAN",
                        hex = "#020203",
                        rgb = "2, 2, 3",
                        color = GuddiBlack
                    )
                    ColorSwatch(
                        title = "SURFACE DARK",
                        hex = "#121218",
                        rgb = "18, 18, 24",
                        color = GuddiSurface
                    )
                    ColorSwatch(
                        title = "PURE WHITE",
                        hex = "#FFFFFF",
                        rgb = "255, 255, 255",
                        color = Color.White
                    )
                }
            }
        }

        // 4. Typography Showcase
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(
                    text = "3. TYPOGRAPHY SYSTEM",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 18.sp,
                    letterSpacing = 0.8.sp,
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
                        .padding(16.dp)
                ) {
                    Column {
                        // Display Font: Bebas Neue
                        Text(
                            text = "DISPLAY FONT: BEBAS NEUE",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 14.sp,
                            color = GuddiRedPrimary
                        )
                        Text(
                            text = "THE FASTEST STREAMING OTT IN THE WORLD",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 24.sp,
                            color = Color.White
                        )
                        Text(
                            text = "A B C D E F G H I J K L M N O P Q R S T U V W X Y Z • 0 1 2 3 4 5 6 7 8 9",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 14.sp,
                            color = GuddiTextMuted
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Body Font: Outfit
                        Text(
                            text = "UI & BODY FONT: OUTFIT",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 14.sp,
                            color = GuddiRedPrimary
                        )
                        Text(
                            text = "Mastered in 4K HDR with Dolby Atmos immersive soundscapes.",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Clean geometric sans with exceptional legibility on OLED handheld screens and living room displays.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiTextMuted
                        )
                    }
                }
            }
        }

        // 5. Design System Checklist
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(
                    text = "4. PHASE 1 READINESS & COMPLIANCE",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 18.sp,
                    letterSpacing = 0.8.sp,
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                val complianceItems = listOf(
                    "Exact supplied official logo set as single source of truth",
                    "Official App Launcher Icon with 66dp safe zone + solid black background",
                    "Animated cinematic Splash Screen with logo reveal & glow",
                    "M3 Edge-to-Edge with statusBars & navigationBars insets protection",
                    "Bebas Neue & Outfit Google Fonts installed locally in res/font/",
                    "Consistent GUDDI Red (#E50914) & Obsidian Black (#020203) color scheme",
                    "Clean MVVM architecture prepared for Phase 2 Firebase integration"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        complianceItems.forEach { itemText ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Verified",
                                    tint = GuddiRedPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = itemText,
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 12.sp,
                                    color = GuddiTextSecondary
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
fun ColorSwatch(
    title: String,
    hex: String,
    rgb: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .width(105.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(GuddiSurface)
            .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
            .padding(8.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(color)
                    .border(0.5.dp, Color(0x33FFFFFF), RoundedCornerShape(6.dp))
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                fontFamily = BebasNeueFontFamily,
                fontSize = 11.sp,
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = hex,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = GuddiRedPrimary
            )
            Text(
                text = rgb,
                fontFamily = OutfitFontFamily,
                fontSize = 8.sp,
                color = GuddiTextMuted
            )
        }
    }
}
