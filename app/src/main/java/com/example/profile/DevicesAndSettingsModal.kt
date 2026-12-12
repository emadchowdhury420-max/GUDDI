package com.example.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBackground
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.OutfitFontFamily

@Composable
fun DevicesAndSettingsModal(
    @Suppress("UNUSED_PARAMETER") initialTab: Int = 0,
    @Suppress("UNUSED_PARAMETER") deviceSession: DeviceSessionInfo? = null,
    preferences: UserProfilePreferences,
    @Suppress("UNUSED_PARAMETER") isAdminSession: Boolean = false,
    @Suppress("UNUSED_PARAMETER") onRefreshSession: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onSignOutThisDevice: () -> Unit = {},
    onUpdatePreferences: (UserProfilePreferences) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    var activePickerTitle by remember { mutableStateOf<String?>(null) }
    var activePickerOptions by remember { mutableStateOf<List<String>>(emptyList()) }
    var activePickerSelected by remember { mutableStateOf("") }
    var onPickerConfirm by remember { mutableStateOf<(String) -> Unit>({}) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GuddiBackground)
            .statusBarsPadding()
            .testTag("devices_and_settings_modal")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GuddiBlack)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "NOTIFICATIONS & PREFERENCES",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 24.sp,
                    letterSpacing = 1.sp,
                    color = Color.White
                )
                Text(
                    text = "Personal streaming, playback & appearance preferences",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Notification Controls
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.NotificationsActive, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "NOTIFICATION CONTROLS",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 18.sp,
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    PreferenceToggleRow(
                        title = "Push & New Release Alerts",
                        subtitle = "Notify about new movies, dramas, and web series",
                        checked = preferences.pushNotificationsEnabled,
                        onCheckedChange = { enabled ->
                            onUpdatePreferences(preferences.copy(pushNotificationsEnabled = enabled))
                        }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    PreferenceToggleRow(
                        title = "App & Service Updates",
                        subtitle = "Important announcements and streaming player updates",
                        checked = preferences.accountNotificationsEnabled,
                        onCheckedChange = { enabled ->
                            onUpdatePreferences(preferences.copy(accountNotificationsEnabled = enabled))
                        }
                    )
                }
            }

            // Playback, Downloads & Appearance
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = "PLAYBACK, DOWNLOADS & APPEARANCE",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 17.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )

                    PreferenceSelectRow(
                        icon = Icons.Default.Language,
                        title = "Preferred App & Audio Language",
                        value = preferences.preferredLanguage,
                        onClick = {
                            activePickerTitle = "PREFERRED LANGUAGE"
                            activePickerOptions = listOf("Bangla / English", "Bangla", "English", "Hindi", "Dual Audio")
                            activePickerSelected = preferences.preferredLanguage
                            onPickerConfirm = { chosen ->
                                onUpdatePreferences(preferences.copy(preferredLanguage = chosen))
                            }
                        }
                    )

                    PreferenceSelectRow(
                        icon = Icons.Default.HighQuality,
                        title = "Default Video Streaming Quality",
                        value = preferences.videoQualityPreference,
                        onClick = {
                            activePickerTitle = "STREAMING VIDEO QUALITY"
                            activePickerOptions = listOf("Auto (Up to 4K)", "1080p Full HD", "720p HD", "480p Data Saver")
                            activePickerSelected = preferences.videoQualityPreference
                            onPickerConfirm = { chosen ->
                                onUpdatePreferences(preferences.copy(videoQualityPreference = chosen))
                            }
                        }
                    )

                    PreferenceSelectRow(
                        icon = Icons.Default.DownloadForOffline,
                        title = "Default Offline Download Quality",
                        value = preferences.downloadQuality,
                        onClick = {
                            activePickerTitle = "OFFLINE DOWNLOAD QUALITY"
                            activePickerOptions = listOf("1080p Full HD", "720p HD", "480p Data Saver")
                            activePickerSelected = preferences.downloadQuality
                            onPickerConfirm = { chosen ->
                                onUpdatePreferences(preferences.copy(downloadQuality = chosen))
                            }
                        }
                    )

                    PreferenceSelectRow(
                        icon = Icons.Default.Palette,
                        title = "Personal Appearance Preference",
                        value = preferences.appearancePreference.label,
                        onClick = {
                            activePickerTitle = "PERSONAL APPEARANCE"
                            activePickerOptions = GuddiAppearancePreference.entries.map { it.label }
                            activePickerSelected = preferences.appearancePreference.label
                            onPickerConfirm = { chosenLabel ->
                                val chosenEnum = GuddiAppearancePreference.entries.firstOrNull {
                                    it.label == chosenLabel
                                } ?: GuddiAppearancePreference.OBSIDIAN_DARK
                                onUpdatePreferences(preferences.copy(appearancePreference = chosenEnum))
                            }
                        }
                    )
                }
            }
        }
    }

    activePickerTitle?.let { pickerTitle ->
        AlertDialog(
            onDismissRequest = { activePickerTitle = null },
            containerColor = GuddiSurface,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(pickerTitle, fontFamily = BebasNeueFontFamily, fontSize = 20.sp, color = Color.White)
            },
            text = {
                Column {
                    activePickerOptions.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onPickerConfirm(option)
                                    activePickerTitle = null
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = option == activePickerSelected,
                                onClick = {
                                    onPickerConfirm(option)
                                    activePickerTitle = null
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = GuddiRedPrimary)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(option, fontFamily = OutfitFontFamily, fontSize = 13.sp, color = Color.White)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activePickerTitle = null }) {
                    Text("CLOSE", fontFamily = OutfitFontFamily, color = GuddiTextMuted)
                }
            }
        )
    }
}

@Composable
private fun PreferenceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GuddiSurfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
            Text(text = subtitle, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = GuddiRedPrimary,
                uncheckedTrackColor = GuddiSurface
            )
        )
    }
}

@Composable
private fun PreferenceSelectRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = title, tint = GuddiRedPrimary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = Color.White)
            Text(text = value, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
        }
    }
}
