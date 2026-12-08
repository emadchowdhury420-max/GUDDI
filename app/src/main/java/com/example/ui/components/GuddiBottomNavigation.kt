package com.example.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.example.model.NavigationTab
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedDark
import com.example.ui.theme.GuddiRedLight
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.OutfitFontFamily

@Composable
fun GuddiBottomNavigation(
    selectedTab: NavigationTab,
    onTabSelected: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        GuddiBlack.copy(alpha = 0.90f),
                        GuddiBlack
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag("guddi_bottom_nav_container")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(GuddiSurface.copy(alpha = 0.96f))
                .border(1.dp, GuddiBorder, RoundedCornerShape(28.dp))
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Exactly 3 navigation tabs as required: Home, Downloads, My GUDDI
            val tabs = listOf(NavigationTab.HOME, NavigationTab.DOWNLOADS, NavigationTab.MY_GUDDI)

            tabs.forEach { tab ->
                val isSelected = tab == selectedTab
                val labelColor by animateColorAsState(
                    targetValue = if (isSelected) GuddiRedPrimary else GuddiTextMuted,
                    label = "tab_color"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true, color = GuddiRedPrimary),
                            onClick = { onTabSelected(tab) }
                        )
                        .testTag(tab.testTag)
                ) {
                    when (tab) {
                        NavigationTab.HOME -> {
                            Icon(
                                imageVector = if (isSelected) Icons.Default.Home else Icons.Outlined.Home,
                                contentDescription = "Home",
                                tint = labelColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        NavigationTab.DOWNLOADS -> {
                            Icon(
                                imageVector = if (isSelected) Icons.Default.Download else Icons.Outlined.Download,
                                contentDescription = "Downloads",
                                tint = labelColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        NavigationTab.MY_GUDDI -> {
                            // Branded My GUDDI with official G mark
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) GuddiRedPrimary else Color.Transparent
                                    )
                                    .border(
                                        1.dp,
                                        if (isSelected) GuddiRedLight else Color(0xFF444455),
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.guddi_logo_mark),
                                    contentDescription = "My GUDDI",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = tab.title,
                        fontFamily = OutfitFontFamily,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp,
                        color = labelColor
                    )
                }
            }
        }
    }
}
