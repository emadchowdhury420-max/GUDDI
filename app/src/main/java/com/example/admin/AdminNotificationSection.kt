package com.example.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.notifications.AnnouncementRecord
import com.example.notifications.AnnouncementTargetGroup
import com.example.notifications.DeliveryStatus
import com.example.notifications.NotificationCategory
import com.example.notifications.NotificationDeliveryLogRecord
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiBorderRed
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminNotificationSection(
    uiState: AdminUiState,
    onRefresh: () -> Unit,
    onSaveAnnouncement: (AnnouncementRecord) -> Unit,
    onDeleteAnnouncement: (String) -> Unit,
    onPublishAnnouncement: (String) -> Unit
) {
    var activeSubTab by remember { mutableStateOf(0) } // 0 = Announcements, 1 = Delivery Logs
    var showComposer by remember { mutableStateOf(false) }

    // Composer form state
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(NotificationCategory.CONTENT_UPDATES) }
    var targetGroup by remember { mutableStateOf(AnnouncementTargetGroup.ALL) }
    var targetUserId by remember { mutableStateOf("") }
    var deepLink by remember { mutableStateOf("") }

    var announcementToDelete by remember { mutableStateOf<AnnouncementRecord?>(null) }
    var announcementToPublish by remember { mutableStateOf<AnnouncementRecord?>(null) }

    // Confirm Delete Dialog
    if (announcementToDelete != null) {
        val target = announcementToDelete!!
        AlertDialog(
            onDismissRequest = { announcementToDelete = null },
            title = {
                Text(
                    text = "Delete Announcement?",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to permanently delete \"${target.title}\"?",
                    fontFamily = OutfitFontFamily,
                    fontSize = 13.sp,
                    color = GuddiTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAnnouncement(target.announcementId)
                        announcementToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { announcementToDelete = null }) {
                    Text("Cancel", color = GuddiTextSecondary)
                }
            },
            containerColor = GuddiSurface
        )
    }

    // Confirm Publish Dialog
    if (announcementToPublish != null) {
        val target = announcementToPublish!!
        AlertDialog(
            onDismissRequest = { announcementToPublish = null },
            title = {
                Text(
                    text = "Publish Announcement?",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            },
            text = {
                Text(
                    text = "Publish and dispatch \"${target.title}\" to ${target.targetGroup.label}? This will record delivery logs and send in-app notices.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 13.sp,
                    color = GuddiTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onPublishAnnouncement(target.announcementId)
                        announcementToPublish = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiGreen)
                ) {
                    Text("Publish Now", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { announcementToPublish = null }) {
                    Text("Cancel", color = GuddiTextSecondary)
                }
            },
            containerColor = GuddiSurface
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_notifications_section"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "NOTIFICATIONS & ANNOUNCEMENTS",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 24.sp,
                        letterSpacing = 1.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Broadcast announcements, manage categories, and inspect delivery logs.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 13.sp,
                        color = GuddiTextSecondary
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("admin_notifications_refresh")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh",
                        tint = GuddiRedPrimary
                    )
                }
            }
        }

        // Stats Overview Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    title = "REGISTERED TOKENS",
                    value = "${uiState.registeredTokensCount}",
                    icon = Icons.Default.Devices,
                    accentColor = Color(0xFF2196F3),
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "ANNOUNCEMENTS",
                    value = "${uiState.announcements.size}",
                    icon = Icons.Default.Campaign,
                    accentColor = GuddiRedPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "DELIVERY LOGS",
                    value = "${uiState.notificationDeliveryLogs.size}",
                    icon = Icons.Default.History,
                    accentColor = GuddiGreen,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Sub-tabs row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TabPill(
                    label = "Announcements (${uiState.announcements.size})",
                    selected = activeSubTab == 0,
                    onClick = { activeSubTab = 0 },
                    tag = "admin_tab_announcements"
                )
                TabPill(
                    label = "Delivery Logs (${uiState.notificationDeliveryLogs.size})",
                    selected = activeSubTab == 1,
                    onClick = { activeSubTab = 1 },
                    tag = "admin_tab_delivery_logs"
                )
            }
        }

        if (activeSubTab == 0) {
            // Composer toggle button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ANNOUNCEMENT BROADCASTS",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                    Button(
                        onClick = { showComposer = !showComposer },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (showComposer) GuddiSurfaceVariant else GuddiRedPrimary
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("admin_compose_announcement_button")
                    ) {
                        Icon(
                            imageVector = if (showComposer) Icons.Default.Campaign else Icons.Default.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (showComposer) "Hide Composer" else "+ Compose New",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                    }
                }
            }

            // Composer Card
            if (showComposer) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = GuddiSurface),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GuddiBorderRed, RoundedCornerShape(14.dp))
                            .testTag("announcement_composer_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "COMPOSE NEW BROADCAST ANNOUNCEMENT",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 18.sp,
                                letterSpacing = 1.sp,
                                color = GuddiRedPrimary
                            )

                            // Title
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Announcement Title (max 160 chars)") },
                                placeholder = { Text("e.g. New Drama Series 'Maya' Released!") },
                                singleLine = true,
                                colors = adminTextFieldColors(),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("announcement_title_input")
                            )

                            // Message
                            OutlinedTextField(
                                value = message,
                                onValueChange = { message = it },
                                label = { Text("Message Body (max 4000 chars)") },
                                placeholder = { Text("Write the notification description here...") },
                                minLines = 3,
                                colors = adminTextFieldColors(),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("announcement_message_input")
                            )

                            // Category selector
                            Text(
                                text = "Category:",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(NotificationCategory.entries) { cat ->
                                    val isSelected = category == cat
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSelected) cat.badgeColor else GuddiBlack)
                                            .border(1.dp, if (isSelected) cat.badgeColor else GuddiBorder, RoundedCornerShape(8.dp))
                                            .clickable { category = cat }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = cat.titleEn,
                                            fontFamily = OutfitFontFamily,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 11.sp,
                                            color = if (isSelected) Color.White else GuddiTextSecondary
                                        )
                                    }
                                }
                            }

                            // Target Group selector
                            Text(
                                text = "Audience Target:",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AnnouncementTargetGroup.entries.forEach { group ->
                                    val isSelected = targetGroup == group
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSelected) GuddiSurfaceVariant else GuddiBlack)
                                            .border(1.dp, if (isSelected) GuddiRedPrimary else GuddiBorder, RoundedCornerShape(8.dp))
                                            .clickable { targetGroup = group }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(if (isSelected) GuddiRedPrimary else Color.Transparent)
                                                .border(1.dp, if (isSelected) GuddiRedPrimary else GuddiTextMuted, RoundedCornerShape(7.dp))
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = group.label,
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 13.sp,
                                            color = if (isSelected) Color.White else GuddiTextSecondary
                                        )
                                    }
                                }
                            }

                            if (targetGroup == AnnouncementTargetGroup.SELECTED_USER) {
                                OutlinedTextField(
                                    value = targetUserId,
                                    onValueChange = { targetUserId = it },
                                    label = { Text("Specific User ID") },
                                    placeholder = { Text("Enter Firebase User UID") },
                                    singleLine = true,
                                    colors = adminTextFieldColors(),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("announcement_target_user_input")
                                )
                            }

                            // Deep Link
                            OutlinedTextField(
                                value = deepLink,
                                onValueChange = { deepLink = it },
                                label = { Text("Deep Link (Optional)") },
                                placeholder = { Text("e.g. guddi://content/movie_1 or guddi://wallet/subscription") },
                                singleLine = true,
                                colors = adminTextFieldColors(),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("announcement_deeplink_input")
                            )

                            // Quick Deep Link Shortcuts
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ShortcutButton("Content") { deepLink = "guddi://content/" }
                                ShortcutButton("Wallet") { deepLink = "guddi://wallet/subscription" }
                                ShortcutButton("Referral") { deepLink = "guddi://referral" }
                                ShortcutButton("Downloads") { deepLink = "guddi://downloads" }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            // Action buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (title.isNotBlank() && message.isNotBlank()) {
                                            onSaveAnnouncement(
                                                AnnouncementRecord(
                                                    title = title.trim(),
                                                    message = message.trim(),
                                                    category = category,
                                                    targetGroup = targetGroup,
                                                    targetUserId = targetUserId.takeIf { targetGroup == AnnouncementTargetGroup.SELECTED_USER },
                                                    deepLink = deepLink.takeIf { it.isNotBlank() },
                                                    isPublished = false
                                                )
                                            )
                                            title = ""
                                            message = ""
                                            deepLink = ""
                                            targetUserId = ""
                                            showComposer = false
                                        }
                                    },
                                    enabled = title.isNotBlank() && message.isNotBlank(),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("announcement_save_draft_button")
                                ) {
                                    Text("Save Draft", fontFamily = OutfitFontFamily, color = Color.White)
                                }

                                Button(
                                    onClick = {
                                        if (title.isNotBlank() && message.isNotBlank()) {
                                            onSaveAnnouncement(
                                                AnnouncementRecord(
                                                    title = title.trim(),
                                                    message = message.trim(),
                                                    category = category,
                                                    targetGroup = targetGroup,
                                                    targetUserId = targetUserId.takeIf { targetGroup == AnnouncementTargetGroup.SELECTED_USER },
                                                    deepLink = deepLink.takeIf { it.isNotBlank() },
                                                    isPublished = true,
                                                    publishedAt = System.currentTimeMillis()
                                                )
                                            )
                                            title = ""
                                            message = ""
                                            deepLink = ""
                                            targetUserId = ""
                                            showComposer = false
                                        }
                                    },
                                    enabled = title.isNotBlank() && message.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("announcement_publish_now_button")
                                ) {
                                    Icon(imageVector = Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Publish Now", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            // Announcements list
            if (uiState.announcements.isEmpty()) {
                item {
                    EmptyAdminPlaceholder(
                        title = "NO ANNOUNCEMENTS CREATED",
                        subtitle = "Use the '+ Compose New' button above to create broadcast notices."
                    )
                }
            } else {
                items(uiState.announcements, key = { it.announcementId }) { ann ->
                    AnnouncementAdminCard(
                        announcement = ann,
                        onPublish = { announcementToPublish = ann },
                        onDelete = { announcementToDelete = ann }
                    )
                }
            }
        } else {
            // Delivery Logs Sub-tab
            if (uiState.notificationDeliveryLogs.isEmpty()) {
                item {
                    EmptyAdminPlaceholder(
                        title = "NO DELIVERY LOGS FOUND",
                        subtitle = "Logs will appear here once announcements are published and dispatched."
                    )
                }
            } else {
                items(uiState.notificationDeliveryLogs, key = { it.logId }) { log ->
                    DeliveryLogCard(log = log)
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = GuddiSurface),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    color = GuddiTextMuted
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                fontFamily = BebasNeueFontFamily,
                fontSize = 24.sp,
                color = Color.White
            )
        }
    }
}

@Composable
private fun TabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) GuddiRedPrimary else GuddiSurface)
            .border(1.dp, if (selected) GuddiRedPrimary else GuddiBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(tag)
    ) {
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            fontSize = 13.sp,
            color = if (selected) Color.White else GuddiTextSecondary
        )
    }
}

@Composable
private fun ShortcutButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(GuddiBlack)
            .border(1.dp, GuddiBorder, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = "+ $label",
            fontFamily = OutfitFontFamily,
            fontSize = 11.sp,
            color = GuddiTextSecondary
        )
    }
}

@Composable
private fun AnnouncementAdminCard(
    announcement: AnnouncementRecord,
    onPublish: () -> Unit,
    onDelete: () -> Unit
) {
    val dateStr = remember(announcement.createdAt) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(announcement.createdAt))
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = GuddiSurface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (announcement.isPublished) GuddiBorder else GuddiBorderRed, RoundedCornerShape(12.dp))
            .testTag("admin_announcement_item_${announcement.announcementId}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(announcement.category.badgeColor.copy(alpha = 0.2f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = announcement.category.titleEn.uppercase(),
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = announcement.category.badgeColor
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (announcement.isPublished) GuddiGreen.copy(alpha = 0.2f) else Color(0xFFFF9800).copy(alpha = 0.2f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (announcement.isPublished) "PUBLISHED" else "DRAFT",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (announcement.isPublished) GuddiGreen else Color(0xFFFF9800)
                        )
                    }
                }

                Text(
                    text = dateStr,
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = announcement.title,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = announcement.message,
                fontFamily = OutfitFontFamily,
                fontSize = 13.sp,
                color = GuddiTextSecondary,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Audience: ${announcement.targetGroup.label}",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!announcement.isPublished) {
                        Button(
                            onClick = onPublish,
                            colors = ButtonDefaults.buttonColors(containerColor = GuddiGreen),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .height(32.dp)
                                .testTag("publish_announcement_${announcement.announcementId}")
                        ) {
                            Text("Publish", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = Color.White)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = GuddiTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeliveryLogCard(log: NotificationDeliveryLogRecord) {
    val dateStr = remember(log.deliveredAt) {
        SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault()).format(Date(log.deliveredAt))
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = GuddiSurface),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ANNOUNCEMENT: ${log.announcementId}",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color.White
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(GuddiGreen.copy(alpha = 0.2f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = log.status.label.uppercase(),
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = GuddiGreen
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Recipients: ${log.recipientCount} (Success: ${log.successCount})",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = GuddiTextSecondary
                )
                Text(
                    text = dateStr,
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
            }
        }
    }
}

@Composable
private fun EmptyAdminPlaceholder(title: String, subtitle: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Notifications,
                contentDescription = null,
                tint = GuddiTextMuted,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                fontFamily = BebasNeueFontFamily,
                fontSize = 18.sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                color = GuddiTextSecondary
            )
        }
    }
}

@Composable
private fun adminTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = GuddiRedPrimary,
    unfocusedBorderColor = GuddiBorder,
    focusedContainerColor = GuddiBlack,
    unfocusedContainerColor = GuddiBlack,
    focusedLabelColor = GuddiRedPrimary,
    unfocusedLabelColor = GuddiTextSecondary
)
