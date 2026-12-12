package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.FaqItem
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiTelegramBlue
import com.example.ui.theme.GuddiTelegramBorder
import com.example.ui.theme.GuddiTelegramCyan
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@Composable
fun GuddiSupportAndFaq(
    faqs: List<FaqItem>,
    onTelegramChannelClick: () -> Unit,
    onTelegramCommunityClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("support_and_faq_container")
    ) {
        // 1. Official Telegram Channel & Community Buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left Button: GUDDI Official Channel
            TelegramActionButton(
                label = stringResource(R.string.telegram_official_channel),
                iconContentDescription = stringResource(R.string.telegram_official_channel_desc),
                containerColor = GuddiTelegramBlue,
                onClick = onTelegramChannelClick,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("support_telegram_channel_btn")
            )

            // Right Button: GUDDI Community
            TelegramActionButton(
                label = stringResource(R.string.telegram_community),
                iconContentDescription = stringResource(R.string.telegram_community_desc),
                containerColor = GuddiTelegramCyan,
                onClick = onTelegramCommunityClick,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("support_telegram_community_btn")
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // 2. FAQ Box (Screenshot 4 visual guide)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF131826))
                .border(1.dp, Color(0xFF222B40), RoundedCornerShape(14.dp))
                .padding(18.dp)
        ) {
            Column {
                Text(
                    text = "Frequently Asked Questions",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(14.dp))

                faqs.forEachIndexed { index, faq ->
                    FaqAccordionItem(
                        faq = faq,
                        isFirst = index == 0
                    )
                    if (index < faqs.size - 1) {
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TelegramActionButton(
    label: String,
    iconContentDescription: String,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = Color.White
        ),
        border = BorderStroke(1.dp, GuddiTelegramBorder),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_telegram_official),
                contentDescription = iconContentDescription,
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                color = Color.White,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun FaqAccordionItem(
    faq: FaqItem,
    isFirst: Boolean
) {
    var isExpanded by remember { mutableStateOf(isFirst) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { isExpanded = !isExpanded }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = faq.question,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )

            Icon(
                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (isExpanded) "Collapse" else "Expand",
                tint = GuddiTextMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(visible = isExpanded) {
            Text(
                text = faq.answer,
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = GuddiTextSecondary,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
fun AgeVerificationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        shape = RoundedCornerShape(16.dp),
        icon = {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Age Verification",
                tint = GuddiRedPrimary,
                modifier = Modifier.size(36.dp)
            )
        },
        title = {
            Text(
                text = "Age Verification Required",
                fontFamily = BebasNeueFontFamily,
                fontSize = 22.sp,
                color = Color.White
            )
        },
        text = {
            Text(
                text = "This section contains content intended exclusively for mature audiences (18+). You must be 18 years or older to proceed.\n\nAll adult content is strictly isolated from the general GUDDI Home Dashboard.",
                fontFamily = OutfitFontFamily,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = GuddiTextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "I Am 18 or Older",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Exit",
                    fontFamily = OutfitFontFamily,
                    color = GuddiTextMuted
                )
            }
        }
    )
}
