package com.example.notifications

import android.text.format.DateUtils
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiBorderRed
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@Composable
fun NotificationCenterModal(
    notifications: List<GuddiNotificationItem>,
    unreadCount: Int,
    preferences: NotificationPreferenceRecord,
    onDismiss: () -> Unit,
    onMarkAsRead: (String) -> Unit,
    onMarkAllAsRead: () -> Unit,
    onDeleteNotification: (String) -> Unit,
    onSavePreferences: (NotificationPreferenceRecord) -> Unit,
    onNavigateToTarget: (DeepLinkTarget) -> Unit
) {
    var selectedCategory by remember { mutableStateOf<NotificationCategory?>(null) }
    var unreadOnly by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showPreferencesDialog by remember { mutableStateOf(false) }

    val filteredList = remember(notifications, selectedCategory, unreadOnly, searchQuery) {
        NotificationFilterHelper.filter(
            items = notifications,
            categoryFilter = selectedCategory,
            unreadOnly = unreadOnly,
            searchQuery = searchQuery
        )
    }

    if (showPreferencesDialog) {
        NotificationPreferencesDialog(
            initialPreferences = preferences,
            onDismiss = { showPreferencesDialog = false },
            onSave = { updated ->
                onSavePreferences(updated)
                showPreferencesDialog = false
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GuddiBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("notification_center_modal")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("back_from_notifications")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "NOTIFICATIONS",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 24.sp,
                        letterSpacing = 1.sp,
                        color = Color.White
                    )
                    if (unreadCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(GuddiRedPrimary)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                .testTag("unread_count_badge")
                        ) {
                            Text(
                                text = "$unreadCount NEW",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color.White
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (unreadCount > 0) {
                        IconButton(
                            onClick = onMarkAllAsRead,
                            modifier = Modifier.testTag("mark_all_read_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = "Mark all as read",
                                tint = GuddiTextSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = { showPreferencesDialog = true },
                        modifier = Modifier.testTag("open_notification_preferences")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Notification Settings",
                            tint = GuddiTextSecondary
                        )
                    }
                }
            }

            // Search Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search notifications...",
                            fontFamily = OutfitFontFamily,
                            fontSize = 13.sp,
                            color = GuddiTextMuted
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = GuddiTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear",
                                    tint = GuddiTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = GuddiRedPrimary,
                        unfocusedBorderColor = GuddiBorder,
                        focusedContainerColor = GuddiSurface,
                        unfocusedContainerColor = GuddiSurface
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("notification_search_input")
                )
            }

            // Category Filter Chips Row
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    NotificationChip(
                        label = "All (${notifications.size})",
                        selected = selectedCategory == null && !unreadOnly,
                        onClick = {
                            selectedCategory = null
                            unreadOnly = false
                        },
                        tag = "filter_chip_all"
                    )
                }

                item {
                    NotificationChip(
                        label = "Unread (${unreadCount})",
                        selected = unreadOnly,
                        onClick = { unreadOnly = !unreadOnly },
                        accentColor = if (unreadCount > 0) GuddiRedPrimary else null,
                        tag = "filter_chip_unread"
                    )
                }

                items(NotificationCategory.entries) { category ->
                    val count = notifications.count { it.category == category }
                    NotificationChip(
                        label = "${category.titleEn} ($count)",
                        selected = selectedCategory == category,
                        accentColor = category.badgeColor,
                        onClick = {
                            selectedCategory = if (selectedCategory == category) null else category
                        },
                        tag = "filter_chip_${category.key}"
                    )
                }
            }

            // Notifications List
            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                        .testTag("notifications_empty_state"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(GuddiSurface)
                                .border(1.dp, GuddiBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsOff,
                                contentDescription = "No notifications",
                                tint = GuddiTextMuted,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "NO NOTIFICATIONS YET",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 20.sp,
                            letterSpacing = 1.sp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (searchQuery.isNotEmpty() || selectedCategory != null || unreadOnly) {
                                "No notifications match your active filters."
                            } else {
                                "You're all caught up! New content, payment, and referral updates will appear here."
                            },
                            fontFamily = OutfitFontFamily,
                            fontSize = 13.sp,
                            color = GuddiTextSecondary,
                            modifier = Modifier.padding(horizontal = 24.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("notifications_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredList, key = { it.id }) { item ->
                        NotificationCardItem(
                            item = item,
                            onItemClick = {
                                if (!item.isRead) onMarkAsRead(item.id)
                                val target = NotificationFilterHelper.resolveTarget(item)
                                if (target != null) {
                                    onNavigateToTarget(target)
                                    onDismiss()
                                }
                            },
                            onDelete = { onDeleteNotification(item.id) },
                            onMarkAsRead = { onMarkAsRead(item.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationChip(
    label: String,
    selected: Boolean,
    accentColor: Color? = null,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) (accentColor ?: GuddiRedPrimary) else GuddiSurface)
            .border(
                1.dp,
                if (selected) (accentColor ?: GuddiRedPrimary) else GuddiBorder,
                RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(tag)
    ) {
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            fontSize = 12.sp,
            color = if (selected) Color.White else GuddiTextSecondary
        )
    }
}

@Composable
private fun NotificationCardItem(
    item: GuddiNotificationItem,
    onItemClick: () -> Unit,
    onDelete: () -> Unit,
    onMarkAsRead: () -> Unit
) {
    val relativeTime = remember(item.createdAt) {
        try {
            DateUtils.getRelativeTimeSpanString(
                item.createdAt,
                System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS,
                DateUtils.FORMAT_ABBREV_RELATIVE
            ).toString()
        } catch (e: Exception) {
            ""
        }
    }

    val target = remember(item) { NotificationFilterHelper.resolveTarget(item) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (!item.isRead) GuddiSurfaceVariant else GuddiSurface)
            .border(
                1.dp,
                if (!item.isRead) GuddiBorderRed else GuddiBorder,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onItemClick)
            .padding(14.dp)
            .testTag("notification_item_${item.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Category Badge & Relative Time
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(item.category.badgeColor.copy(alpha = 0.2f))
                            .border(1.dp, item.category.badgeColor.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = item.category.titleEn.uppercase(),
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = item.category.badgeColor
                        )
                    }

                    if (!item.isRead) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(GuddiRedPrimary)
                                .testTag("unread_dot_${item.id}")
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = relativeTime,
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextMuted
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(24.dp)
                            .testTag("delete_notif_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete",
                            tint = GuddiTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Title
            Text(
                text = item.title,
                fontFamily = OutfitFontFamily,
                fontWeight = if (!item.isRead) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 15.sp,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Message Body
            Text(
                text = item.message,
                fontFamily = OutfitFontFamily,
                fontSize = 13.sp,
                color = GuddiTextSecondary,
                lineHeight = 18.sp
            )

            // Deep link action affordance pill
            if (target != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(GuddiBlack)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (target) {
                            is DeepLinkTarget.Content -> "Watch Now"
                            is DeepLinkTarget.SubscriptionWallet -> "View Subscription & Wallet"
                            is DeepLinkTarget.ReferralDashboard -> "Open Referral Dashboard"
                            is DeepLinkTarget.SupportTicket -> "View Support Ticket"
                            is DeepLinkTarget.Downloads -> "Open Downloads"
                            is DeepLinkTarget.Unknown -> "View Details"
                        },
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = GuddiRedPrimary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = GuddiRedPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}
