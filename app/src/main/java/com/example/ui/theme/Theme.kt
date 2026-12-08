package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// GUDDI Official Cinema Color Scheme
val GuddiColorScheme = darkColorScheme(
    primary = GuddiRedPrimary,
    onPrimary = GuddiTextPrimary,
    primaryContainer = GuddiRedDark,
    onPrimaryContainer = GuddiTextPrimary,

    secondary = GuddiRedLight,
    onSecondary = GuddiTextPrimary,
    secondaryContainer = GuddiSurfaceVariant,
    onSecondaryContainer = GuddiTextSecondary,

    tertiary = GuddiGold,
    onTertiary = GuddiBlack,
    tertiaryContainer = GuddiSurfaceHighlight,
    onTertiaryContainer = GuddiTextPrimary,

    background = GuddiBackground,
    onBackground = GuddiTextPrimary,

    surface = GuddiSurface,
    onSurface = GuddiTextPrimary,
    surfaceVariant = GuddiSurfaceVariant,
    onSurfaceVariant = GuddiTextSecondary,

    outline = GuddiBorder,
    outlineVariant = GuddiDivider
)

@Composable
fun GuddiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = GuddiBlack.toArgb()
                window.navigationBarColor = GuddiBlack.toArgb()
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = GuddiColorScheme,
        typography = GuddiTypography,
        content = content
    )
}
