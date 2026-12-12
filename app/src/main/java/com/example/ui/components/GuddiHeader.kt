package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiTextPrimary
import com.example.ui.theme.OutfitFontFamily

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

@Composable
fun GuddiHeader(
    onLogoClick: () -> Unit,
    onCastClick: () -> Unit,
    onNotificationClick: () -> Unit = {},
    unreadNotificationCount: Int = 0,
    onSecretLogoTap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var logoTapCount by remember { mutableStateOf(0) }
    var lastLogoTapTime by remember { mutableStateOf(0L) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        GuddiBlack.copy(alpha = 0.95f),
                        GuddiBlack.copy(alpha = 0.70f),
                        Color.Transparent
                    )
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("guddi_header_container")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. GUDDI Official Logo (Mark + Wordmark)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clickable(onClick = onLogoClick)
                    .testTag("header_logo_button")
            ) {
                // Official G Mark icon with 5-tap hidden admin entry gesture
                Image(
                    painter = painterResource(id = R.drawable.guddi_logo_mark),
                    contentDescription = "GUDDI Logo Mark",
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable {
                            val now = System.currentTimeMillis()
                            if (now - lastLogoTapTime > 2500L) {
                                logoTapCount = 1
                            } else {
                                logoTapCount++
                            }
                            lastLogoTapTime = now
                            if (logoTapCount >= 5) {
                                logoTapCount = 0
                                onSecretLogoTap()
                            }
                        },
                    contentScale = ContentScale.Fit
                )

                Spacer(modifier = Modifier.width(8.dp))

                // Official GUDDI Wordmark
                Image(
                    painter = painterResource(id = R.drawable.guddi_logo_wordmark),
                    contentDescription = "GUDDI Wordmark",
                    modifier = Modifier
                        .height(24.dp)
                        .width(82.dp),
                    contentScale = ContentScale.Fit
                )
            }

            // 2. Right Controls: Notification Bell + Cast
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Notification Bell with Badge
                Box(contentAlignment = Alignment.TopEnd) {
                    IconButton(
                        onClick = onNotificationClick,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("header_notification_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Notifications",
                            tint = GuddiTextPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    if (unreadNotificationCount > 0) {
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp, end = 4.dp)
                                .size(if (unreadNotificationCount > 9) 18.dp else 16.dp)
                                .clip(CircleShape)
                                .background(GuddiRedPrimary)
                                .testTag("header_notification_badge"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (unreadNotificationCount > 99) "99+" else "$unreadNotificationCount",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = Color.White
                            )
                        }
                    }
                }

                // Cast Option
                IconButton(
                    onClick = onCastClick,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("header_cast_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Cast,
                        contentDescription = "Cast to TV",
                        tint = GuddiTextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}
