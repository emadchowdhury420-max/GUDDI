package com.example.referral

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun OfficialBkashLogo(
    width: Int = 56,
    height: Int = 36,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = R.drawable.ic_bkash_official),
        contentDescription = "bKash Official Logo",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .width(width.dp)
            .height(height.dp)
            .clip(RoundedCornerShape(6.dp))
    )
}

@Composable
fun OfficialNagadLogo(
    width: Int = 56,
    height: Int = 36,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = R.drawable.ic_nagad_official),
        contentDescription = "Nagad Official Logo",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .width(width.dp)
            .height(height.dp)
            .clip(RoundedCornerShape(6.dp))
    )
}
