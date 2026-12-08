package com.example.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@Composable
fun NotificationPreferencesDialog(
    initialPreferences: NotificationPreferenceRecord,
    isSaving: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (NotificationPreferenceRecord) -> Unit
) {
    var contentUpdates by remember { mutableStateOf(initialPreferences.contentUpdates) }
    var promoAnnouncements by remember { mutableStateOf(initialPreferences.promotionalAnnouncements) }
    var downloadUpdates by remember { mutableStateOf(initialPreferences.downloadUpdates) }
    var referralUpdates by remember { mutableStateOf(initialPreferences.referralUpdates) }

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(GuddiSurface)
                .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                .padding(20.dp)
                .testTag("notification_preferences_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Preferences",
                            tint = GuddiRedPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Notification Settings",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.White
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_prefs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = GuddiTextMuted
                        )
                    }
                }

                Text(
                    text = "Manage push notification categories for your device.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 13.sp,
                    color = GuddiTextSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
                )

                // Mandatory alert notice
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(GuddiSurfaceVariant)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = "Security",
                        tint = Color(0xFF2196F3),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Account security and subscription payment alerts are always sent to keep your account safe.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextSecondary,
                        lineHeight = 15.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Toggle 1: Content Updates
                PreferenceToggleRow(
                    title = "New Content & Episodes",
                    subtitle = "Alerts when new movies, dramas or series are added.",
                    checked = contentUpdates,
                    onCheckedChange = { contentUpdates = it },
                    tag = "toggle_content_updates"
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Toggle 2: Promotional Announcements
                PreferenceToggleRow(
                    title = "Announcements & Special Offers",
                    subtitle = "Special event news, festival premieres, and GUDDI updates.",
                    checked = promoAnnouncements,
                    onCheckedChange = { promoAnnouncements = it },
                    tag = "toggle_promo_announcements"
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Toggle 3: Download Updates
                PreferenceToggleRow(
                    title = "Download Status",
                    subtitle = "Notifications when offline downloads finish or encounter an issue.",
                    checked = downloadUpdates,
                    onCheckedChange = { downloadUpdates = it },
                    tag = "toggle_download_updates"
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Toggle 4: Referral & Wallet Updates
                PreferenceToggleRow(
                    title = "Referral & Rewards",
                    subtitle = "Alerts when new users sign up with your code and ৳10 rewards are credited.",
                    checked = referralUpdates,
                    onCheckedChange = { referralUpdates = it },
                    tag = "toggle_referral_updates"
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Save button
                Button(
                    onClick = {
                        val updated = initialPreferences.copy(
                            contentUpdates = contentUpdates,
                            promotionalAnnouncements = promoAnnouncements,
                            downloadUpdates = downloadUpdates,
                            referralUpdates = referralUpdates,
                            updatedAt = System.currentTimeMillis()
                        )
                        onSave(updated)
                    },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GuddiRedPrimary,
                        disabledContainerColor = GuddiRedPrimary.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("save_preferences_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "Save Preferences",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreferenceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(GuddiBlack)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = Color.White
            )
            Text(
                text = subtitle,
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = GuddiTextMuted,
                lineHeight = 14.sp
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = GuddiRedPrimary,
                uncheckedThumbColor = GuddiTextMuted,
                uncheckedTrackColor = GuddiSurfaceVariant
            )
        )
    }
}
