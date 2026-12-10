package com.example.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

private enum class TelegramSubTab(val label: String) {
    COMPOSE("Publish & Preview"),
    QUEUE("Queue & Status"),
    POSTS("Published Posts"),
    LOGS("Publish Logs"),
    POLICY("Templates & Policy")
}

@Composable
fun AdminTelegramSection(
    state: AdminUiState,
    onRefresh: () -> Unit,
    onLoadSeasonsAndEpisodes: (String) -> Unit,
    onSaveSettings: (TelegramSettingsConfig) -> Unit,
    onTestConnection: (String) -> Unit,
    onProcessQueueNow: () -> Unit,
    onPublishNow: (TelegramEntityType, AdminContentModel, AdminSeasonModel?, AdminEpisodeModel?) -> Unit,
    onSchedulePublish: (TelegramEntityType, AdminContentModel, AdminSeasonModel?, AdminEpisodeModel?, String, String) -> Unit,
    onSyncUpdate: (TelegramEntityType, AdminContentModel, AdminSeasonModel?, AdminEpisodeModel?) -> Unit,
    onRetryQueueItem: (String) -> Unit,
    onCancelQueueItem: (String) -> Unit,
    onRescheduleQueueItem: (String, String, String) -> Unit,
    onManualDeletePost: (TelegramPostRecord) -> Unit
) {
    var activeSubTab by remember { mutableStateOf(TelegramSubTab.COMPOSE) }
    var draftSettings by remember(state.telegramSettings) { mutableStateOf(state.telegramSettings) }

    var selectedEntityType by remember { mutableStateOf(TelegramEntityType.MOVIE) }
    var selectedContentId by remember(state.contentList) {
        mutableStateOf(state.contentList.firstOrNull()?.contentId.orEmpty())
    }
    var selectedSeasonId by remember { mutableStateOf("") }
    var selectedEpisodeId by remember { mutableStateOf("") }

    val defaultBstSchedule = remember { TelegramBstTimeHelper.defaultScheduleInputs(30L) }
    var scheduleDateBst by remember { mutableStateOf(defaultBstSchedule.first) }
    var scheduleTimeBst by remember { mutableStateOf(defaultBstSchedule.second) }

    var statusFilter by remember { mutableStateOf("ALL") }
    var rescheduleTarget by remember { mutableStateOf<TelegramQueueItem?>(null) }
    var rescheduleDateInput by remember { mutableStateOf(defaultBstSchedule.first) }
    var rescheduleTimeInput by remember { mutableStateOf(defaultBstSchedule.second) }
    var confirmDeletePost by remember { mutableStateOf<TelegramPostRecord?>(null) }

    val selectedContent = remember(state.contentList, selectedContentId) {
        state.contentList.firstOrNull { it.contentId == selectedContentId }
            ?: state.contentList.firstOrNull()
    }

    LaunchedEffect(selectedContent?.contentId) {
        selectedContent?.contentId?.let { id ->
            onLoadSeasonsAndEpisodes(id)
        }
    }

    LaunchedEffect(state.telegramPreviewSeasons) {
        if (state.telegramPreviewSeasons.none { it.seasonId == selectedSeasonId }) {
            selectedSeasonId = state.telegramPreviewSeasons.firstOrNull()?.seasonId.orEmpty()
        }
    }

    LaunchedEffect(state.telegramPreviewEpisodes) {
        if (state.telegramPreviewEpisodes.none { it.episodeId == selectedEpisodeId }) {
            selectedEpisodeId = state.telegramPreviewEpisodes.firstOrNull()?.episodeId.orEmpty()
        }
    }

    val selectedSeason = state.telegramPreviewSeasons.firstOrNull { it.seasonId == selectedSeasonId }
    val selectedEpisode = state.telegramPreviewEpisodes.firstOrNull { it.episodeId == selectedEpisodeId }

    val preview = remember(selectedEntityType, selectedContent, selectedSeason, selectedEpisode, draftSettings) {
        selectedContent?.let {
            TelegramPreviewFormatter.formatPreview(
                entityType = selectedEntityType,
                content = it,
                season = selectedSeason,
                episode = selectedEpisode,
                settings = draftSettings
            )
        }
    }

    confirmDeletePost?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeletePost = null },
            containerColor = GuddiSurface,
            title = {
                Text(
                    text = "Remove Telegram Post?",
                    fontFamily = BebasNeueFontFamily,
                    color = Color.White
                )
            },
            text = {
                Text(
                    text = "This will delete Telegram message #${target.telegramMessageId ?: "-"} for '${target.title}' from ${target.telegramChatId}. Unpublishing in CMS never deletes posts automatically; only this explicit Owner action removes it.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 13.sp,
                    color = GuddiTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeletePost = null
                        onManualDeletePost(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    modifier = Modifier.testTag("telegram_confirm_delete_post_btn")
                ) {
                    Text("REMOVE POST", fontFamily = BebasNeueFontFamily)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeletePost = null }) {
                    Text("CANCEL", color = GuddiTextMuted)
                }
            }
        )
    }

    rescheduleTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { rescheduleTarget = null },
            containerColor = GuddiSurface,
            title = {
                Text(
                    text = "Reschedule (BST UTC+6)",
                    fontFamily = BebasNeueFontFamily,
                    color = Color.White
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Queue Job: ${target.title}",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextSecondary
                    )
                    TelegramOutlinedField(
                        value = rescheduleDateInput,
                        onValueChange = { rescheduleDateInput = it },
                        label = "BST Date (YYYY-MM-DD)"
                    )
                    TelegramOutlinedField(
                        value = rescheduleTimeInput,
                        onValueChange = { rescheduleTimeInput = it },
                        label = "BST Time 24h (HH:mm)"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = target.eventId
                        rescheduleTarget = null
                        onRescheduleQueueItem(id, rescheduleDateInput, rescheduleTimeInput)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                ) {
                    Text("SAVE SCHEDULE", fontFamily = BebasNeueFontFamily)
                }
            },
            dismissButton = {
                TextButton(onClick = { rescheduleTarget = null }) {
                    Text("CANCEL", color = GuddiTextMuted)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_telegram_section"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header & Connection Status Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_telegram_official),
                            contentDescription = "Telegram Automation",
                            tint = Color.Unspecified,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "TELEGRAM CHANNEL AUTOMATION",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 20.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Channel: ${draftSettings.channelUsername} • Support: @GUDDIOfficial_Community",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                color = GuddiTextSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("telegram_refresh_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Telegram Dashboard", tint = Color.White)
                    }
                }

                // Connection status pill + security notice
                val connOk = draftSettings.lastConnectionStatus.equals("CONNECTED", ignoreCase = true)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GuddiSurfaceVariant)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (connOk) Icons.Default.CheckCircle else Icons.Default.Security,
                            contentDescription = null,
                            tint = if (connOk) GuddiGreen else Color(0xFFFFB300),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Bot Status: ${draftSettings.lastConnectionStatus}" +
                                if (draftSettings.lastConnectionBotUsername.isNotBlank()) " (@${draftSettings.lastConnectionBotUsername})" else "",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                    }
                    val statusMsg = state.telegramConnectionMessage
                        ?: draftSettings.lastConnectionMessage.ifBlank {
                            "Bot token is stored only in Firebase Cloud Functions Secret Manager (TELEGRAM_BOT_TOKEN)."
                        }
                    Text(
                        text = statusMsg,
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextSecondary
                    )
                    if (draftSettings.lastConnectionCheckedAtMs > 0L) {
                        Text(
                            text = "Checked: ${TelegramBstTimeHelper.formatBst(draftSettings.lastConnectionCheckedAtMs)}",
                            fontFamily = OutfitFontFamily,
                            fontSize = 10.sp,
                            color = GuddiTextMuted
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onTestConnection(draftSettings.backendEndpointUrl) },
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("telegram_test_connection_btn")
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("TEST BOT", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                    }
                    OutlinedButton(
                        onClick = onProcessQueueNow,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("telegram_process_queue_btn")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PROCESS QUEUE", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color.White)
                    }
                }
            }
        }

        // Analytics Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelegramMetricCard("Published", "${state.telegramAnalytics.totalPublished}", GuddiGreen, Modifier.weight(1f))
                    TelegramMetricCard("Updated", "${state.telegramAnalytics.totalUpdated}", Color(0xFF4FC3F7), Modifier.weight(1f))
                    TelegramMetricCard("Scheduled", "${state.telegramAnalytics.scheduledCount}", Color(0xFFFFB300), Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelegramMetricCard("Pending", "${state.telegramAnalytics.pendingCount}", Color.White, Modifier.weight(1f))
                    TelegramMetricCard("Failed", "${state.telegramAnalytics.failedCount}", Color(0xFFFF5252), Modifier.weight(1f))
                    TelegramMetricCard("Cancelled", "${state.telegramAnalytics.cancelledCount}", GuddiTextMuted, Modifier.weight(1f))
                }
                if (state.telegramAnalytics.lastSuccessfulPublishMs > 0L || state.telegramAnalytics.lastFailedPublishMs > 0L) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(GuddiSurfaceVariant)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Last Success (BST): ${TelegramBstTimeHelper.formatBst(state.telegramAnalytics.lastSuccessfulPublishMs)}" +
                                if (state.telegramAnalytics.lastPublishedTitle.isNotBlank()) " • ${state.telegramAnalytics.lastPublishedTitle}" else "",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextSecondary
                        )
                        if (state.telegramAnalytics.lastFailedPublishMs > 0L) {
                            Text(
                                text = "Last Failure (BST): ${TelegramBstTimeHelper.formatBst(state.telegramAnalytics.lastFailedPublishMs)} • ${state.telegramAnalytics.lastErrorSummary}",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                color = Color(0xFFFF8A80)
                            )
                        }
                    }
                }
            }
        }

        // Quick Automation Toggles
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("AUTOMATION CONTROLS", fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = Color.White)
                TelegramToggleRow(
                    label = "Auto Publish on CMS Release",
                    checked = draftSettings.autoPublishEnabled,
                    testTag = "telegram_auto_publish_switch",
                    onCheckedChange = { draftSettings = draftSettings.copy(autoPublishEnabled = it) }
                )
                TelegramToggleRow(
                    label = "Auto Sync Edits to Existing Post",
                    checked = draftSettings.autoUpdateEnabled,
                    testTag = "telegram_auto_update_switch",
                    onCheckedChange = { draftSettings = draftSettings.copy(autoUpdateEnabled = it) }
                )
                TelegramToggleRow(
                    label = "Attach Poster Artwork When Available",
                    checked = draftSettings.includePoster,
                    testTag = "telegram_include_poster_switch",
                    onCheckedChange = { draftSettings = draftSettings.copy(includePoster = it) }
                )
                TelegramToggleRow(
                    label = "Include Action Inline Buttons",
                    checked = draftSettings.includeInlineButtons,
                    testTag = "telegram_include_buttons_switch",
                    onCheckedChange = { draftSettings = draftSettings.copy(includeInlineButtons = it) }
                )
                Button(
                    onClick = { onSaveSettings(draftSettings) },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("telegram_save_settings_btn")
                ) {
                    Text("SAVE TELEGRAM SETTINGS", fontFamily = BebasNeueFontFamily, fontSize = 15.sp)
                }
            }
        }

        // Sub-Tab Switcher
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelegramSubTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeSubTab == tab,
                        onClick = { activeSubTab = tab },
                        label = { Text(tab.label, fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GuddiRedPrimary,
                            selectedLabelColor = Color.White,
                            labelColor = GuddiTextSecondary
                        ),
                        modifier = Modifier.testTag("telegram_subtab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        // Sub-Tab Content
        when (activeSubTab) {
            TelegramSubTab.COMPOSE -> {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(GuddiSurface)
                            .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("SELECT CONTENT & ENTITY", fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = Color.White)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TelegramEntityType.entries.forEach { type ->
                                FilterChip(
                                    selected = selectedEntityType == type,
                                    onClick = { selectedEntityType = type },
                                    label = { Text(type.label, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = GuddiRedPrimary,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("telegram_entity_${type.name.lowercase()}")
                                )
                            }
                        }

                        if (state.contentList.isEmpty()) {
                            Text(
                                text = "No catalog titles found yet. Add a Movie or Web Series in Content tab first.",
                                fontFamily = OutfitFontFamily,
                                fontSize = 12.sp,
                                color = GuddiTextMuted
                            )
                        } else {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                state.contentList.forEach { content ->
                                    FilterChip(
                                        selected = selectedContent?.contentId == content.contentId,
                                        onClick = { selectedContentId = content.contentId },
                                        label = {
                                            Text(
                                                "${content.title} (${content.contentType})",
                                                fontSize = 12.sp
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = GuddiRedPrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }

                        if ((selectedEntityType == TelegramEntityType.SEASON || selectedEntityType == TelegramEntityType.EPISODE) &&
                            state.telegramPreviewSeasons.isNotEmpty()
                        ) {
                            Text("Season:", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                state.telegramPreviewSeasons.forEach { s ->
                                    FilterChip(
                                        selected = selectedSeasonId == s.seasonId,
                                        onClick = { selectedSeasonId = s.seasonId },
                                        label = { Text("S${s.seasonNumber}: ${s.title}", fontSize = 12.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = GuddiRedPrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }

                        if (selectedEntityType == TelegramEntityType.EPISODE && state.telegramPreviewEpisodes.isNotEmpty()) {
                            Text("Episode:", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                state.telegramPreviewEpisodes.forEach { ep ->
                                    FilterChip(
                                        selected = selectedEpisodeId == ep.episodeId,
                                        onClick = { selectedEpisodeId = ep.episodeId },
                                        label = { Text("Ep ${ep.episodeNumber}: ${ep.title}", fontSize = 12.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = GuddiRedPrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }

                        // Live Post Preview
                        if (preview != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(GuddiSurfaceVariant)
                                    .border(1.dp, Color(0xFF24A1DE).copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "LIVE TELEGRAM POST PREVIEW (${preview.mediaType})",
                                    fontFamily = BebasNeueFontFamily,
                                    fontSize = 14.sp,
                                    color = Color(0xFF4FC3F7)
                                )
                                Text(
                                    text = if (preview.posterUrl.isNotBlank()) "Poster: ${preview.posterUrl}" else "Poster: Omitted (no valid HTTPS image URL)",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 10.sp,
                                    color = GuddiTextMuted
                                )
                                Text(
                                    text = preview.captionReadable,
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 12.sp,
                                    color = Color.White,
                                    modifier = Modifier.testTag("telegram_live_preview_text")
                                )
                                if (preview.buttons.isNotEmpty()) {
                                    Text(
                                        text = "Inline Buttons: " + preview.buttons.joinToString(" | ") { "[${it.label}]" },
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 11.sp,
                                        color = Color(0xFF81D4FA)
                                    )
                                }
                            }
                        }

                        // Manual Publish & Sync Update
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    selectedContent?.let {
                                        onPublishNow(selectedEntityType, it, selectedSeason, selectedEpisode)
                                    }
                                },
                                enabled = selectedContent != null,
                                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("telegram_publish_now_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("PUBLISH NOW", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    selectedContent?.let {
                                        onSyncUpdate(selectedEntityType, it, selectedSeason, selectedEpisode)
                                    }
                                },
                                enabled = selectedContent != null,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("telegram_sync_update_btn")
                            ) {
                                Icon(Icons.Default.Sync, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("SYNC UPDATE", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color.White)
                            }
                        }

                        // Scheduled BST Section
                        Text("SCHEDULE FOR LATER (BST / UTC+6 / Asia/Dhaka)", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color.White)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TelegramOutlinedField(
                                value = scheduleDateBst,
                                onValueChange = { scheduleDateBst = it },
                                label = "Date (YYYY-MM-DD)",
                                modifier = Modifier.weight(1f)
                            )
                            TelegramOutlinedField(
                                value = scheduleTimeBst,
                                onValueChange = { scheduleTimeBst = it },
                                label = "Time 24h (HH:mm)",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Button(
                            onClick = {
                                selectedContent?.let {
                                    onSchedulePublish(
                                        selectedEntityType,
                                        it,
                                        selectedSeason,
                                        selectedEpisode,
                                        scheduleDateBst,
                                        scheduleTimeBst
                                    )
                                }
                            },
                            enabled = selectedContent != null,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("telegram_schedule_btn")
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("SCHEDULE TELEGRAM POST (BST)", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                        }
                    }
                }
            }

            TelegramSubTab.QUEUE -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val filters = listOf("ALL", "PENDING", "SCHEDULED", "PUBLISHING", "PUBLISHED", "UPDATED", "FAILED", "CANCELLED")
                        filters.forEach { st ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = st },
                                label = { Text(st, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GuddiRedPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }

                val filteredQueue = if (statusFilter == "ALL") {
                    state.telegramQueue
                } else {
                    state.telegramQueue.filter { it.status.name == statusFilter }
                }

                if (filteredQueue.isEmpty()) {
                    item {
                        Text(
                            text = "No Telegram queue items matching '$statusFilter'.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiTextMuted
                        )
                    }
                } else {
                    items(filteredQueue, key = { it.eventId }) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(GuddiSurface)
                                .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${item.entityType.label} • ${item.title}",
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                TelegramStatusBadge(item.status)
                            }
                            Text(
                                text = "Action: ${item.actionType} • Retries: ${item.retryCount}/${item.maxRetries}",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                color = GuddiTextSecondary
                            )
                            item.scheduledAtMs?.let { schedMs ->
                                Text(
                                    text = "Scheduled (BST): ${TelegramBstTimeHelper.formatBst(schedMs)}",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = Color(0xFFFFD54F)
                                )
                            }
                            if (item.lastError.isNotBlank()) {
                                Text(
                                    text = "Error: ${item.lastError}",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = Color(0xFFFF8A80)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (item.status in listOf(TelegramPublishStatus.FAILED, TelegramPublishStatus.CANCELLED, TelegramPublishStatus.PENDING)) {
                                    OutlinedButton(
                                        onClick = { onRetryQueueItem(item.eventId) },
                                        modifier = Modifier.testTag("telegram_retry_btn_${item.eventId}")
                                    ) {
                                        Text("RETRY", fontFamily = BebasNeueFontFamily, fontSize = 12.sp, color = Color.White)
                                    }
                                }
                                if (item.status in listOf(TelegramPublishStatus.PENDING, TelegramPublishStatus.SCHEDULED, TelegramPublishStatus.FAILED)) {
                                    OutlinedButton(
                                        onClick = {
                                            rescheduleTarget = item
                                            val defaults = TelegramBstTimeHelper.defaultScheduleInputs(30L)
                                            rescheduleDateInput = defaults.first
                                            rescheduleTimeInput = defaults.second
                                        }
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("RESCHEDULE", fontFamily = BebasNeueFontFamily, fontSize = 12.sp, color = Color.White)
                                    }
                                    OutlinedButton(
                                        onClick = { onCancelQueueItem(item.eventId) },
                                        modifier = Modifier.testTag("telegram_cancel_btn_${item.eventId}")
                                    ) {
                                        Icon(Icons.Default.Cancel, contentDescription = null, tint = Color(0xFFFF8A80), modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("CANCEL", fontFamily = BebasNeueFontFamily, fontSize = 12.sp, color = Color(0xFFFF8A80))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            TelegramSubTab.POSTS -> {
                val filteredPosts = if (statusFilter == "ALL") {
                    state.telegramPosts
                } else {
                    state.telegramPosts.filter { it.publishingStatus.name == statusFilter }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("ALL", "PUBLISHED", "UPDATED", "SCHEDULED", "FAILED", "UNAVAILABLE_MARKED", "DELETED_MANUALLY").forEach { st ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = st },
                                label = { Text(st, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GuddiRedPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }

                if (filteredPosts.isEmpty()) {
                    item {
                        Text("No Telegram post records yet.", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
                    }
                } else {
                    items(filteredPosts, key = { it.postRecordId }) { post ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(GuddiSurface)
                                .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${post.entityType.label} • ${post.title}",
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                TelegramStatusBadge(post.publishingStatus)
                            }
                            Text(
                                text = "Chat: ${post.telegramChatId} • Msg ID: ${post.telegramMessageId ?: "Pending"} • Media: ${post.mediaType}",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                color = GuddiTextSecondary
                            )
                            if (post.lastPublishedAtMs > 0L) {
                                Text(
                                    text = "Published: ${TelegramBstTimeHelper.formatBst(post.lastPublishedAtMs)}",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 10.sp,
                                    color = GuddiTextMuted
                                )
                            }
                            if (post.lastUpdatedAtMs > 0L) {
                                Text(
                                    text = "Synced Update: ${TelegramBstTimeHelper.formatBst(post.lastUpdatedAtMs)}",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 10.sp,
                                    color = GuddiTextMuted
                                )
                            }
                            if (post.lastError.isNotBlank()) {
                                Text(
                                    text = "Last Error: ${post.lastError}",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = Color(0xFFFF8A80)
                                )
                            }
                            if (post.telegramMessageId != null && post.publishingStatus != TelegramPublishStatus.DELETED_MANUALLY) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { confirmDeletePost = post },
                                        modifier = Modifier.testTag("telegram_delete_post_btn_${post.postRecordId}")
                                    ) {
                                        Icon(Icons.Default.DeleteForever, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("REMOVE POST", fontFamily = BebasNeueFontFamily, fontSize = 12.sp, color = Color(0xFFFF5252))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            TelegramSubTab.LOGS -> {
                if (state.telegramLogs.isEmpty()) {
                    item {
                        Text("No Telegram publish logs recorded yet.", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
                    }
                } else {
                    items(state.telegramLogs, key = { it.logId }) { log ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(GuddiSurfaceVariant)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${log.actionType} (${log.status.label})", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = GuddiRedPrimary)
                                Text(TelegramBstTimeHelper.formatBst(log.createdAtMs), fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
                            }
                            Text(log.title, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color.White)
                            if (log.details.isNotBlank()) {
                                Text(log.details, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
                            }
                            if (log.errorMessage.isNotBlank()) {
                                Text("Error: ${log.errorMessage}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = Color(0xFFFF8A80))
                            }
                            Text("Actor: ${log.actorEmail} • Attempt #${log.attemptNumber}", fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
                        }
                    }
                }
            }

            TelegramSubTab.POLICY -> {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(GuddiSurface)
                            .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("CHANNEL & COMMUNITY ENDPOINTS", fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = Color.White)
                        TelegramOutlinedField(
                            value = draftSettings.channelUsername,
                            onValueChange = { draftSettings = draftSettings.copy(channelUsername = it) },
                            label = "Official Content Channel (@GUDDIOfficial)"
                        )
                        TelegramOutlinedField(
                            value = draftSettings.channelUrl,
                            onValueChange = { draftSettings = draftSettings.copy(channelUrl = it) },
                            label = "Channel URL (https://t.me/GUDDIOfficial)"
                        )
                        TelegramOutlinedField(
                            value = draftSettings.communityUrl,
                            onValueChange = { draftSettings = draftSettings.copy(communityUrl = it) },
                            label = "Official User Community URL (Support)"
                        )
                        TelegramOutlinedField(
                            value = draftSettings.backendEndpointUrl,
                            onValueChange = { draftSettings = draftSettings.copy(backendEndpointUrl = it) },
                            label = "Cloud Function Endpoint (telegramManage)"
                        )

                        Text("UNPUBLISH POLICY (NEVER AUTO-DELETES)", fontFamily = BebasNeueFontFamily, fontSize = 15.sp, color = Color.White)
                        TelegramUnpublishPolicy.entries.forEach { policy ->
                            FilterChip(
                                selected = draftSettings.unpublishPolicy == policy,
                                onClick = { draftSettings = draftSettings.copy(unpublishPolicy = policy) },
                                label = { Text("${policy.label}: ${policy.description}", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GuddiRedPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }

                        Text("EDIT FALLBACK POLICY", fontFamily = BebasNeueFontFamily, fontSize = 15.sp, color = Color.White)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TelegramEditFallbackPolicy.entries.forEach { policy ->
                                FilterChip(
                                    selected = draftSettings.editFallbackPolicy == policy,
                                    onClick = { draftSettings = draftSettings.copy(editFallbackPolicy = policy) },
                                    label = { Text(policy.label, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = GuddiRedPrimary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        Text("POST TEMPLATES (ZERO-GUESSING PLACEHOLDERS)", fontFamily = BebasNeueFontFamily, fontSize = 15.sp, color = Color.White)
                        Text(
                            text = "Placeholders: {{HEADER}}, {{TITLE}}, {{SERIES_TITLE}}, {{SEASON_TITLE}}, {{EPISODE_LABEL}}, {{BADGE}}, {{META_LINES}}, {{DESCRIPTION}}, {{FOOTER}}",
                            fontFamily = OutfitFontFamily,
                            fontSize = 10.sp,
                            color = GuddiTextMuted
                        )
                        TelegramOutlinedField(
                            value = draftSettings.brandHeader,
                            onValueChange = { draftSettings = draftSettings.copy(brandHeader = it) },
                            label = "Brand Header"
                        )
                        TelegramOutlinedField(
                            value = draftSettings.brandFooter,
                            onValueChange = { draftSettings = draftSettings.copy(brandFooter = it) },
                            label = "Brand Footer",
                            singleLine = false
                        )
                        TelegramOutlinedField(
                            value = draftSettings.movieTemplate,
                            onValueChange = { draftSettings = draftSettings.copy(movieTemplate = it) },
                            label = "Movie Template",
                            singleLine = false
                        )
                        TelegramOutlinedField(
                            value = draftSettings.seriesTemplate,
                            onValueChange = { draftSettings = draftSettings.copy(seriesTemplate = it) },
                            label = "Web Series Template",
                            singleLine = false
                        )
                        TelegramOutlinedField(
                            value = draftSettings.seasonTemplate,
                            onValueChange = { draftSettings = draftSettings.copy(seasonTemplate = it) },
                            label = "Season Template",
                            singleLine = false
                        )
                        TelegramOutlinedField(
                            value = draftSettings.episodeTemplate,
                            onValueChange = { draftSettings = draftSettings.copy(episodeTemplate = it) },
                            label = "Episode Template",
                            singleLine = false
                        )

                        Text("INLINE BUTTON LABELS & OPTIONAL URL TEMPLATES", fontFamily = BebasNeueFontFamily, fontSize = 15.sp, color = Color.White)
                        TelegramOutlinedField(
                            value = draftSettings.watchButtonLabel,
                            onValueChange = { draftSettings = draftSettings.copy(watchButtonLabel = it) },
                            label = "Watch Button Label"
                        )
                        TelegramOutlinedField(
                            value = draftSettings.watchUrlTemplate,
                            onValueChange = { draftSettings = draftSettings.copy(watchUrlTemplate = it) },
                            label = "Watch URL Template (e.g. https://.../{{CONTENT_ID}})"
                        )
                        TelegramOutlinedField(
                            value = draftSettings.detailsButtonLabel,
                            onValueChange = { draftSettings = draftSettings.copy(detailsButtonLabel = it) },
                            label = "Details Button Label"
                        )
                        TelegramOutlinedField(
                            value = draftSettings.detailsUrlTemplate,
                            onValueChange = { draftSettings = draftSettings.copy(detailsUrlTemplate = it) },
                            label = "Details URL Template"
                        )
                        TelegramOutlinedField(
                            value = draftSettings.appButtonLabel,
                            onValueChange = { draftSettings = draftSettings.copy(appButtonLabel = it) },
                            label = "App Button Label"
                        )
                        TelegramOutlinedField(
                            value = draftSettings.openAppUrl,
                            onValueChange = { draftSettings = draftSettings.copy(openAppUrl = it) },
                            label = "Open GUDDI App HTTPS URL"
                        )
                        TelegramOutlinedField(
                            value = draftSettings.communityButtonLabel,
                            onValueChange = { draftSettings = draftSettings.copy(communityButtonLabel = it) },
                            label = "Community Button Label"
                        )

                        Button(
                            onClick = { onSaveSettings(draftSettings) },
                            colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("SAVE TEMPLATES & POLICY", fontFamily = BebasNeueFontFamily, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelegramMetricCard(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(GuddiSurface)
            .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontFamily = BebasNeueFontFamily, fontSize = 22.sp, color = accentColor)
        Text(label, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
    }
}

@Composable
private fun TelegramToggleRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontSize = 12.sp,
            color = Color.White,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = GuddiRedPrimary
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun TelegramStatusBadge(status: TelegramPublishStatus) {
    val bg = when (status) {
        TelegramPublishStatus.PUBLISHED, TelegramPublishStatus.UPDATED -> Color(0xFF0E3A24)
        TelegramPublishStatus.SCHEDULED -> Color(0xFF153459)
        TelegramPublishStatus.FAILED -> Color(0xFF4A1216)
        TelegramPublishStatus.CANCELLED, TelegramPublishStatus.DELETED_MANUALLY -> Color(0xFF2B2B2B)
        else -> Color(0xFF3A2E0E)
    }
    val fg = when (status) {
        TelegramPublishStatus.PUBLISHED, TelegramPublishStatus.UPDATED -> Color(0xFF00E676)
        TelegramPublishStatus.SCHEDULED -> Color(0xFF82B1FF)
        TelegramPublishStatus.FAILED -> Color(0xFFFF8A80)
        TelegramPublishStatus.CANCELLED, TelegramPublishStatus.DELETED_MANUALLY -> GuddiTextMuted
        else -> Color(0xFFFFD54F)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(status.label, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = fg)
    }
}

@Composable
private fun TelegramOutlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontFamily = OutfitFontFamily, fontSize = 11.sp) },
        singleLine = singleLine,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = GuddiRedPrimary,
            unfocusedBorderColor = GuddiBorder,
            focusedLabelColor = GuddiRedPrimary,
            unfocusedLabelColor = GuddiTextMuted
        ),
        modifier = modifier.fillMaxWidth()
    )
}
