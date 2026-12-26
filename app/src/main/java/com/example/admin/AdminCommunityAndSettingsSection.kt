package com.example.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@Composable
fun AdminCommunitySection(
    community: CommunitySettingsConfig,
    isReadOnlyPreview: Boolean,
    onSaveCommunity: (CommunitySettingsConfig) -> Unit
) {
    var fbName by remember(community.facebookGroupName) { mutableStateOf(community.facebookGroupName) }
    var fbUrl by remember(community.facebookGroupUrl) { mutableStateOf(community.facebookGroupUrl) }
    var fbEnabled by remember(community.facebookEnabled) { mutableStateOf(community.facebookEnabled) }

    var tgName by remember(community.telegramCommunityName) { mutableStateOf(community.telegramCommunityName) }
    var tgUrl by remember(community.telegramCommunityUrl) { mutableStateOf(community.telegramCommunityUrl) }
    var tgEnabled by remember(community.telegramEnabled) { mutableStateOf(community.telegramEnabled) }

    LaunchedEffect(community) {
        fbName = community.facebookGroupName
        fbUrl = community.facebookGroupUrl
        fbEnabled = community.facebookEnabled
        tgName = community.telegramCommunityName
        tgUrl = community.telegramCommunityUrl
        tgEnabled = community.telegramEnabled
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_community_section"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("COMMUNITY MANAGEMENT", fontFamily = BebasNeueFontFamily, fontSize = 22.sp, color = Color.White)
            Text(
                "Manage official community links synced across Website and Android App.",
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                color = GuddiTextSecondary
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("FACEBOOK GROUP", fontFamily = BebasNeueFontFamily, fontSize = 17.sp, color = Color.White)
                    Switch(
                        checked = fbEnabled,
                        onCheckedChange = { fbEnabled = it },
                        enabled = !isReadOnlyPreview,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GuddiRedPrimary)
                    )
                }
                SettingsTextField("Group Name", fbName, !isReadOnlyPreview) { fbName = it }
                SettingsTextField("Facebook Group URL", fbUrl, !isReadOnlyPreview) { fbUrl = it }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("TELEGRAM COMMUNITY", fontFamily = BebasNeueFontFamily, fontSize = 17.sp, color = Color.White)
                    Switch(
                        checked = tgEnabled,
                        onCheckedChange = { tgEnabled = it },
                        enabled = !isReadOnlyPreview,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GuddiRedPrimary)
                    )
                }
                SettingsTextField("Community Name", tgName, !isReadOnlyPreview) { tgName = it }
                SettingsTextField("Telegram Community URL", tgUrl, !isReadOnlyPreview) { tgUrl = it }
            }
        }

        item {
            Button(
                onClick = {
                    onSaveCommunity(
                        CommunitySettingsConfig(
                            facebookGroupName = fbName.trim().ifBlank { "GUDDI Movie Reviews & Requests" },
                            facebookGroupUrl = fbUrl.trim(),
                            facebookEnabled = fbEnabled,
                            telegramCommunityName = tgName.trim().ifBlank { "GUDDI Official Community" },
                            telegramCommunityUrl = tgUrl.trim(),
                            telegramEnabled = tgEnabled
                        )
                    )
                },
                enabled = !isReadOnlyPreview,
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_community_settings_btn")
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("SAVE COMMUNITY LINKS", fontFamily = BebasNeueFontFamily, fontSize = 15.sp)
            }
        }
    }
}

@Composable
fun AdminPlatformSettingsSection(
    settings: PlatformSettingsConfig,
    isReadOnlyPreview: Boolean,
    onSaveSettings: (PlatformSettingsConfig) -> Unit,
    onOpenTelegramTools: () -> Unit,
    onOpenSportsTools: () -> Unit
) {
    var platformName by remember(settings.platformName) { mutableStateOf(settings.platformName) }
    var websiteName by remember(settings.websiteName) { mutableStateOf(settings.websiteName) }
    var logoUrl by remember(settings.logoUrl) { mutableStateOf(settings.logoUrl) }
    var description by remember(settings.websiteDescription) { mutableStateOf(settings.websiteDescription) }
    var appVersion by remember(settings.appVersion) { mutableStateOf(settings.appVersion) }
    var appDownloadUrl by remember(settings.appDownloadUrl) { mutableStateOf(settings.appDownloadUrl) }
    var contactInfo by remember(settings.contactInfo) { mutableStateOf(settings.contactInfo) }
    var maintenanceMode by remember(settings.maintenanceMode) { mutableStateOf(settings.maintenanceMode) }

    LaunchedEffect(settings) {
        platformName = settings.platformName
        websiteName = settings.websiteName
        logoUrl = settings.logoUrl
        description = settings.websiteDescription
        appVersion = settings.appVersion
        appDownloadUrl = settings.appDownloadUrl
        contactInfo = settings.contactInfo
        maintenanceMode = settings.maintenanceMode
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_platform_settings_section"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("WEBSITE & APP SETTINGS", fontFamily = BebasNeueFontFamily, fontSize = 22.sp, color = Color.White)
            Text(
                "All changes persist in Firestore platform_settings/global_config and sync live across Website & Android.",
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = GuddiTextMuted
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsTextField("Platform Name", platformName, !isReadOnlyPreview) { platformName = it }
                SettingsTextField("Website Name", websiteName, !isReadOnlyPreview) { websiteName = it }
                SettingsTextField("Logo URL (Optional — keeps original GUDDI logo if empty)", logoUrl, !isReadOnlyPreview) { logoUrl = it }
                SettingsTextField("Description", description, !isReadOnlyPreview, singleLine = false) { description = it }
                SettingsTextField("Android App Version", appVersion, !isReadOnlyPreview) { appVersion = it }
                SettingsTextField("App Download URL (APK / Store Link)", appDownloadUrl, !isReadOnlyPreview) { appDownloadUrl = it }
                SettingsTextField("Contact Info / Email", contactInfo, !isReadOnlyPreview) { contactInfo = it }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (maintenanceMode) Color(0xFF331111) else Color(0xFF141414))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Maintenance Mode", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
                        Text(
                            if (maintenanceMode) "Public viewers see maintenance notice" else "Platform is live for all viewers",
                            fontFamily = OutfitFontFamily,
                            color = if (maintenanceMode) Color(0xFFFF8A80) else Color(0xFF00E676),
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = maintenanceMode,
                        onCheckedChange = { maintenanceMode = it },
                        enabled = !isReadOnlyPreview,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GuddiRedPrimary)
                    )
                }
            }
        }

        item {
            Button(
                onClick = {
                    onSaveSettings(
                        settings.copy(
                            platformName = platformName.trim().ifBlank { "GUDDI Official" },
                            websiteName = websiteName.trim().ifBlank { "GUDDI Official" },
                            logoUrl = logoUrl.trim(),
                            websiteDescription = description.trim(),
                            appVersion = appVersion.trim().ifBlank { "1.0.0" },
                            appDownloadUrl = appDownloadUrl.trim(),
                            contactInfo = contactInfo.trim(),
                            maintenanceMode = maintenanceMode
                        )
                    )
                },
                enabled = !isReadOnlyPreview,
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_platform_settings_btn")
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("SAVE PLATFORM SETTINGS", fontFamily = BebasNeueFontFamily, fontSize = 15.sp)
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("PRESERVED MODULE TOOLS", fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = GuddiTextSecondary)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onOpenTelegramTools,
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiSurface),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("TELEGRAM AUTO-POST", fontFamily = BebasNeueFontFamily, color = Color.White)
                }
                Button(
                    onClick = onOpenSportsTools,
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiSurface),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("SPORTS ZONE CMS", fontFamily = BebasNeueFontFamily, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun SettingsTextField(
    label: String,
    value: String,
    enabled: Boolean,
    singleLine: Boolean = true,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        enabled = enabled,
        label = { Text(label, fontFamily = OutfitFontFamily, fontSize = 12.sp) },
        singleLine = singleLine,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GuddiRedPrimary,
            unfocusedBorderColor = GuddiBorder,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White
        ),
        modifier = Modifier.fillMaxWidth()
    )
}
