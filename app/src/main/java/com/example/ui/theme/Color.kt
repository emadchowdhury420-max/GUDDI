package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// GUDDI Official Brand Colors (Derived from the Official GUDDI Logo)
val GuddiRedPrimary = Color(0xFFE50914)      // Vibrant Electric Cinema Scarlet
val GuddiRedLight = Color(0xFFFF2834)        // Dynamic Highlight Scarlet
val GuddiRedDark = Color(0xFF8E0006)         // Deep Crimson Ribbon Shadow
val GuddiRedDeep = Color(0xFF450003)         // Ambient Red Vignette
val GuddiRedGlow = Color(0x40E50914)         // Atmospheric Halo Glow

// Cinema Black Canvas & Surfaces
val GuddiBlack = Color(0xFF020203)           // Pure Cinema Black Canvas
val GuddiBackground = Color(0xFF08080C)      // Deep OTT Background
val GuddiSurface = Color(0xFF121218)         // Elevated Container & Cards
val GuddiSurfaceVariant = Color(0xFF1B1B24)  // Chips, Buttons & Dialog Surfaces
val GuddiSurfaceHighlight = Color(0xFF262634)// Hover & Focus States

// Borders & Dividers
val GuddiBorder = Color(0xFF2A2A38)          // Subtle Card Stroke
val GuddiBorderRed = Color(0x66E50914)       // Active Highlight Stroke
val GuddiDivider = Color(0xFF1C1C24)

// Text Colors
val GuddiTextPrimary = Color(0xFFFFFFFF)     // High-Contrast Pure White
val GuddiTextSecondary = Color(0xFFD6D6E0)   // Crisp Body Text
val GuddiTextMuted = Color(0xFF848496)       // Secondary Metadata & Captions

// Badges & Accents
val GuddiGold = Color(0xFFFFC107)            // IMDb/Critic Ratings & Premium Badges
val GuddiGreen = Color(0xFF00E676)           // Match % & New Release Badges
val GuddiBlue = Color(0xFF2979FF)            // 4K Ultra HD & Dolby Badges
val GuddiTelegramBlue = Color(0xFF0077B6)    // Official Telegram Channel Button Blue
val GuddiTelegramCyan = Color(0xFF0284C7)    // Official Telegram Community Button Cyan-Blue
val GuddiTelegramBorder = Color(0x7338BDF8)  // Crisp Telegram Sky-Blue Stroke

// Branded Gradients
val GuddiRedGradient = Brush.horizontalGradient(
    colors = listOf(GuddiRedLight, GuddiRedPrimary, GuddiRedDark)
)

val GuddiHeroFadeGradient = Brush.verticalGradient(
    colors = listOf(
        Color.Transparent,
        Color(0x3308080C),
        Color(0xCC08080C),
        GuddiBackground
    )
)

val GuddiCinemaCardGradient = Brush.verticalGradient(
    colors = listOf(
        Color.Transparent,
        Color(0x66000000),
        Color(0xEE08080C)
    )
)
