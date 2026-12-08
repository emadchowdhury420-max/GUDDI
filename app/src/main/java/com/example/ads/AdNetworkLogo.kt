package com.example.ads

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R

/**
 * Renders the exact official network logo provided for GUDDI Phase 10 without altering
 * aspect ratio, shape, colors, or typography.
 */
@Composable
fun OfficialAdNetworkLogo(
    provider: AdProvider,
    modifier: Modifier = Modifier,
    width: Int = 64,
    height: Int = 34
) {
    val drawableRes = when (provider) {
        AdProvider.ADVERTICA -> R.drawable.ic_ad_advertica_official
        AdProvider.ADSTERRA -> R.drawable.ic_ad_adsterra_official
        AdProvider.START_IO -> R.drawable.ic_ad_startio_official
        AdProvider.NONE -> return
    }

    val containerBg = when (provider) {
        AdProvider.ADSTERRA -> Color(0xFFC20000)
        AdProvider.ADVERTICA, AdProvider.START_IO -> Color.White
        AdProvider.NONE -> Color.Transparent
    }

    val innerPadding = when (provider) {
        AdProvider.ADSTERRA -> 2.dp
        AdProvider.ADVERTICA -> 4.dp
        AdProvider.START_IO -> 3.dp
        AdProvider.NONE -> 0.dp
    }

    Box(
        modifier = modifier
            .size(width = width.dp, height = height.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(containerBg)
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp))
            .padding(horizontal = innerPadding, vertical = innerPadding)
            .testTag("official_logo_${provider.name.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = "${provider.displayName} Official Logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}
