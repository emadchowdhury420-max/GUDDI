package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiRedDark
import com.example.ui.theme.GuddiRedGlow
import com.example.ui.theme.GuddiRedGradient
import com.example.ui.theme.GuddiRedLight
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    modifier: Modifier = Modifier,
    onSplashFinished: () -> Unit
) {
    val logoScale = remember { Animatable(0.82f) }
    val logoAlpha = remember { Animatable(0f) }
    val glowAlpha = remember { Animatable(0f) }
    val taglineAlpha = remember { Animatable(0f) }
    val progressAnim = remember { Animatable(0f) }

    // Ambient pulsing light behind logo
    val infiniteTransition = rememberInfiniteTransition(label = "splash_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    LaunchedEffect(Unit) {
        // Step 1: Ambient background crimson glow fade in
        glowAlpha.animateTo(0.9f, tween(600))
        // Step 2: Dramatic logo scale-in & cinema reveal
        logoAlpha.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
        logoScale.animateTo(1.0f, tween(800, easing = FastOutSlowInEasing))
        // Step 3: Tagline reveal
        taglineAlpha.animateTo(1f, tween(500))
        // Step 4: Red cinema loading line
        progressAnim.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        delay(400)
        onSplashFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GuddiBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("splash_screen_container")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                // Allow instant skip on tap
                onSplashFinished()
            },
        contentAlignment = Alignment.Center
    ) {
        // 1. Ambient Cinematic Glow
        Box(
            modifier = Modifier
                .size(340.dp)
                .scale(pulseScale)
                .alpha(glowAlpha.value)
                .blur(72.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            GuddiRedPrimary.copy(alpha = 0.55f),
                            GuddiRedDark.copy(alpha = 0.35f),
                            Color.Transparent
                        )
                    ),
                    shape = RoundedCornerShape(200.dp)
                )
        )

        // 2. Center Brand Presentation
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .scale(logoScale.value)
                .alpha(logoAlpha.value)
        ) {
            // Official GUDDI Logo (Using exact supplied logo asset)
            Image(
                painter = painterResource(id = R.drawable.guddi_logo_full),
                contentDescription = "GUDDI Official Logo",
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(220.dp)
                    .testTag("splash_logo_image")
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Cinematic Tagline
            Text(
                text = "STREAM PREMIUM ENTERTAINMENT",
                fontFamily = BebasNeueFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 20.sp,
                letterSpacing = 3.sp,
                color = GuddiTextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(taglineAlpha.value)
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "CINEMATIC 4K HDR • DOLBY ATMOS • GUDDI ORIGINALS",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                color = GuddiRedPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(taglineAlpha.value)
            )
        }

        // 3. Bottom Cinema Loading Indicator
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 42.dp)
        ) {
            // Progress line track
            Box(
                modifier = Modifier
                    .width(180.dp)
                    .height(3.dp)
                    .background(Color(0xFF1E1E28), RoundedCornerShape(2.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressAnim.value)
                        .height(3.dp)
                        .background(GuddiRedGradient, RoundedCornerShape(2.dp))
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Tap anywhere to enter",
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = GuddiTextMuted,
                letterSpacing = 0.5.sp
            )
        }
    }
}
