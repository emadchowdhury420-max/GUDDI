package com.example.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.profile.SupportCategory
import com.example.profile.SupportSettingsConfig
import com.example.support.SupportAttachmentRecord
import com.example.support.SupportDateWindow
import com.example.support.SupportFaqRecord
import com.example.support.SupportImageHelper
import com.example.support.SupportInternalNoteRecord
import com.example.support.SupportMessageRecord
import com.example.support.SupportTicketFilterHelper
import com.example.support.SupportTicketRecord
import com.example.support.SupportTicketStatus
import com.example.support.TicketConversationBubble
import com.example.support.supportFieldColors
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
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
fun AdminSupportSection(
    state: AdminUiState,
    onRefresh: () -> Unit,
    onSelectTicket: (SupportTicketRecord?) -> Unit,
    onUpdateTicketStatus: (SupportTicketRecord, SupportTicketStatus) -> Unit,
    onAssignStaff: (SupportTicketRecord, String, String) -> Unit,
    onSendReply: (SupportTicketRecord, String, SupportTicketStatus?) -> Unit,
    onAddInternalNote: (String, String) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onSaveFaq: (SupportFaqRecord) -> Unit,
    onDeleteFaq: (String) -> Unit,
    onSeedOfficialFaqs: () -> Unit,
    onSaveSupportSettings: (SupportSettingsConfig) -> Unit
) {
    var activeSubTab by remember { mutableIntStateOf(0) } // 0 = Tickets, 1 = FAQs, 2 = Settings
    var editingFaq by remember { mutableStateOf<SupportFaqRecord?>(null) }

    val selectedTicket = remember(state.selectedSupportTicketId, state.supportTickets) {
        state.selectedSupportTicketId?.let { id ->
            state.supportTickets.firstOrNull { it.ticketId == id }
        }
    }

    if (selectedTicket != null) {
        AdminTicketDetailPane(
            ticket = selectedTicket,
            messages = state.selectedTicketMessages,
            attachments = state.selectedTicketAttachments,
            internalNotes = state.selectedTicketInternalNotes,
            staffList = state.authorizedSupportStaff,
            onBack = { onSelectTicket(null) },
            onUpdateStatus = { newStatus -> onUpdateTicketStatus(selectedTicket, newStatus) },
            onAssignStaff = { email, name -> onAssignStaff(selectedTicket, email, name) },
            onSendReply = { body, nextStatus -> onSendReply(selectedTicket, body, nextStatus) },
            onAddInternalNote = { note -> onAddInternalNote(selectedTicket.ticketId, note) }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_support_section")
    ) {
        val unreadAdminAlerts = remember(state.adminSupportNotifications) {
            state.adminSupportNotifications.count { !it.isRead }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GuddiSurface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                0 to if (unreadAdminAlerts > 0) "Tickets ($unreadAdminAlerts new)" else "Tickets (${state.supportTickets.size})",
                1 to "FAQs (${state.supportFaqs.size})",
                2 to "Settings"
            ).forEach { (idx, label) ->
                FilterChip(
                    selected = activeSubTab == idx,
                    onClick = { activeSubTab = idx },
                    label = { Text(label, fontFamily = OutfitFontFamily, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GuddiRedPrimary,
                        selectedLabelColor = Color.White,
                        containerColor = GuddiSurfaceVariant,
                        labelColor = GuddiTextSecondary
                    )
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh Support", tint = Color.White)
            }
        }

        when (activeSubTab) {
            0 -> AdminTicketsListPane(
                state = state,
                onSelectTicket = onSelectTicket,
                onMarkNotificationRead = onMarkNotificationRead
            )
            1 -> AdminFaqsManagerPane(
                faqs = state.supportFaqs,
                onAddFaq = { editingFaq = SupportFaqRecord(displayOrder = state.supportFaqs.size + 1) },
                onEditFaq = { editingFaq = it },
                onTogglePublish = { faq -> onSaveFaq(faq.copy(isPublished = !faq.isPublished)) },
                onDeleteFaq = onDeleteFaq,
                onSeedOfficialFaqs = onSeedOfficialFaqs
            )
            else -> AdminSupportSettingsPane(
                savedConfig = state.supportSettings,
                onSave = onSaveSupportSettings
            )
        }
    }

    editingFaq?.let { faq ->
        AdminFaqEditorDialog(
            existing = faq,
            onDismiss = { editingFaq = null },
            onSave = { updated ->
                editingFaq = null
                onSaveFaq(updated)
            }
        )
    }
}

@Composable
private fun AdminTicketsListPane(
    state: AdminUiState,
    onSelectTicket: (SupportTicketRecord) -> Unit,
    onMarkNotificationRead: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<SupportTicketStatus?>(null) }
    var categoryFilter by remember { mutableStateOf<String?>(null) }
    var dateWindow by remember { mutableStateOf(SupportDateWindow.ALL) }

    val filtered = remember(state.supportTickets, searchQuery, statusFilter, categoryFilter, dateWindow) {
        SupportTicketFilterHelper.filterTickets(
            tickets = state.supportTickets,
            query = searchQuery,
            statusFilter = statusFilter,
            categoryFilter = categoryFilter,
            dateWindow = dateWindow
        )
    }
    val unreadAlerts = remember(state.adminSupportNotifications) {
        state.adminSupportNotifications.filter { !it.isRead }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (unreadAlerts.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GuddiRedPrimary.copy(alpha = 0.14f))
                        .border(1.dp, GuddiRedPrimary.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("NEW TICKET ALERTS (${unreadAlerts.size})", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color.White)
                    }
                    unreadAlerts.take(3).forEach { alert ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(GuddiSurface)
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(alert.title, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White)
                                Text(alert.message, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            TextButton(onClick = {
                                onMarkNotificationRead(alert.notificationId)
                                state.supportTickets.firstOrNull { it.ticketId == alert.ticketId }?.let(onSelectTicket)
                            }) {
                                Text("OPEN", fontFamily = BebasNeueFontFamily, color = GuddiRedPrimary)
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GuddiTextMuted) },
                placeholder = { Text("Search Ticket ID, User Name, Contact, or Subject", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                singleLine = true,
                colors = supportFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_support_search_input")
            )
        }

        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("All Statuses", fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                )
                SupportTicketStatus.entries.forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = if (statusFilter == st) null else st },
                        label = { Text(st.label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SupportDateWindow.entries.forEach { win ->
                    FilterChip(
                        selected = dateWindow == win,
                        onClick = { dateWindow = win },
                        label = { Text(win.label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                    )
                }
                FilterChip(
                    selected = categoryFilter == null,
                    onClick = { categoryFilter = null },
                    label = { Text("All Categories", fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                )
                SupportCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat.title,
                        onClick = { categoryFilter = if (categoryFilter == cat.title) null else cat.title },
                        label = { Text(cat.title, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                    )
                }
            }
        }

        items(filtered, key = { it.ticketId }) { ticket ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .clickable { onSelectTicket(ticket) }
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(ticket.ticketId, fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = GuddiRedPrimary)
                    Text(
                        text = ticket.status.label.uppercase(),
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = ticket.status.badgeColor
                    )
                }
                Text(ticket.subject, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${ticket.userDisplayName} (${ticket.userContact.ifBlank { ticket.userId.take(10) }}) • ${ticket.category}",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextSecondary
                )
                if (ticket.assignedStaffEmail.isNotBlank()) {
                    Text("Assigned: ${ticket.assignedStaffEmail}", fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiGreen)
                }
            }
        }
    }
}

@Composable
private fun AdminTicketDetailPane(
    ticket: SupportTicketRecord,
    messages: List<SupportMessageRecord>,
    attachments: List<SupportAttachmentRecord>,
    internalNotes: List<SupportInternalNoteRecord>,
    staffList: List<Pair<String, String>>,
    onBack: () -> Unit,
    onUpdateStatus: (SupportTicketStatus) -> Unit,
    onAssignStaff: (String, String) -> Unit,
    onSendReply: (String, SupportTicketStatus?) -> Unit,
    onAddInternalNote: (String) -> Unit
) {
    var replyText by remember { mutableStateOf("") }
    var internalNoteText by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(GuddiBlack)) {
        Row(
            modifier = Modifier.fillMaxWidth().background(GuddiSurface).padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("${ticket.ticketId} • ${ticket.status.label}", fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = ticket.status.badgeColor)
                Text(ticket.subject, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (ticket.status != SupportTicketStatus.CLOSED) {
                OutlinedButton(
                    onClick = { onUpdateStatus(SupportTicketStatus.CLOSED) },
                    border = BorderStroke(1.dp, GuddiRedPrimary),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("CLOSE", fontFamily = BebasNeueFontFamily, fontSize = 12.sp, color = GuddiRedPrimary)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(GuddiSurface).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("User: ${ticket.userDisplayName} (${ticket.userContact.ifBlank { ticket.userId }})", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                    Text("Category: ${ticket.category}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
                    Text("Description: ${ticket.description}", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextSecondary)

                    Spacer(Modifier.height(4.dp))
                    Text("STATUS", fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = GuddiTextMuted)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SupportTicketStatus.entries.forEach { st ->
                            FilterChip(
                                selected = ticket.status == st,
                                onClick = { onUpdateStatus(st) },
                                label = { Text(st.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                            )
                        }
                    }

                    Text("ASSIGN STAFF", fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = GuddiTextMuted)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        staffList.forEach { (email, role) ->
                            FilterChip(
                                selected = ticket.assignedStaffEmail.equals(email, ignoreCase = true),
                                onClick = { onAssignStaff(email, "$role ($email)") },
                                label = { Text(email, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiGreen, selectedLabelColor = Color.Black)
                            )
                        }
                    }
                }
            }

            if (attachments.isNotEmpty()) {
                item {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        attachments.forEach { att ->
                            val bmp = remember(att.attachmentId) { SupportImageHelper.decodeBase64ToBitmap(att.imageDataBase64) }
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = att.fileName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(120.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
                                )
                            }
                        }
                    }
                }
            }

            item { Text("TICKET CONVERSATION (${messages.size})", fontFamily = BebasNeueFontFamily, fontSize = 15.sp, color = Color.White) }
            items(messages, key = { it.messageId }) { msg -> TicketConversationBubble(msg = msg) }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(GuddiSurface).border(1.dp, GuddiBorder, RoundedCornerShape(12.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("POST OFFICIAL REPLY", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color.White)
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { if (it.length <= 3000) replyText = it },
                        label = { Text("Write reply visible to user", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                        minLines = 2,
                        colors = supportFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val text = replyText
                                replyText = ""
                                onSendReply(text, null)
                            },
                            enabled = replyText.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("SEND REPLY", fontFamily = BebasNeueFontFamily, fontSize = 13.sp)
                        }
                        Button(
                            onClick = {
                                val text = replyText
                                replyText = ""
                                onSendReply(text, SupportTicketStatus.RESOLVED)
                            },
                            enabled = replyText.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = GuddiGreen),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("REPLY & RESOLVE", fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = Color.Black)
                        }
                    }
                }
            }

            // Internal Notes Section (Admin-only, hidden from users by Firestore rules + UI)
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF1F160A)).border(1.dp, Color(0xFFFFB300).copy(alpha = 0.5f), RoundedCornerShape(12.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFFFFB300), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("INTERNAL ADMIN NOTES (HIDDEN FROM USER)", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color(0xFFFFB300))
                    }
                    internalNotes.forEach { note ->
                        val ts = if (note.createdAtMillis > 0L) SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(note.createdAtMillis)) else ""
                        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(GuddiSurface).padding(8.dp)) {
                            Text("${note.adminEmail} • $ts", fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
                            Text(note.noteText, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color.White)
                        }
                    }
                    OutlinedTextField(
                        value = internalNoteText,
                        onValueChange = { if (it.length <= 2000) internalNoteText = it },
                        label = { Text("Add private staff note", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                        colors = supportFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val note = internalNoteText
                            internalNoteText = ""
                            onAddInternalNote(note)
                        },
                        enabled = internalNoteText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFB300))
                    ) {
                        Text("SAVE INTERNAL NOTE", fontFamily = BebasNeueFontFamily, color = Color.Black)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminFaqsManagerPane(
    faqs: List<SupportFaqRecord>,
    onAddFaq: () -> Unit,
    onEditFaq: (SupportFaqRecord) -> Unit,
    onTogglePublish: (SupportFaqRecord) -> Unit,
    onDeleteFaq: (String) -> Unit,
    onSeedOfficialFaqs: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAddFaq, colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ADD FAQ", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                }
                OutlinedButton(onClick = onSeedOfficialFaqs, border = BorderStroke(1.dp, GuddiGreen), modifier = Modifier.weight(1f)) {
                    Text("SEED 11 OFFICIAL FAQS", fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = GuddiGreen)
                }
            }
        }

        items(faqs, key = { it.faqId }) { faq ->
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(GuddiSurface).border(1.dp, GuddiBorder, RoundedCornerShape(12.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${faq.category} • #${faq.displayOrder}", fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiRedPrimary)
                    Text(faq.question, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                    Text(faq.answer, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Switch(
                    checked = faq.isPublished,
                    onCheckedChange = { onTogglePublish(faq) },
                    colors = SwitchDefaults.colors(checkedThumbColor = GuddiGreen)
                )
                IconButton(onClick = { onEditFaq(faq) }) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color.White) }
                IconButton(onClick = { onDeleteFaq(faq.faqId) }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF5252)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminSupportSettingsPane(
    savedConfig: SupportSettingsConfig,
    onSave: (SupportSettingsConfig) -> Unit
) {
    var supportEmail by remember(savedConfig) { mutableStateOf(savedConfig.supportEmail) }
    var whatsappLink by remember(savedConfig) { mutableStateOf(savedConfig.whatsappLink) }
    var telegramLink by remember(savedConfig) { mutableStateOf(savedConfig.telegramLink) }
    var availabilityInfo by remember(savedConfig) { mutableStateOf(savedConfig.availabilityInfo) }
    var enabledCategories by remember(savedConfig) { mutableStateOf(savedConfig.enabledCategories.toSet()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(GuddiSurface).border(1.dp, GuddiBorder, RoundedCornerShape(14.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("OFFICIAL SUPPORT CHANNELS CONFIG", fontFamily = BebasNeueFontFamily, fontSize = 17.sp, color = Color.White)
                Text("WhatsApp & Telegram buttons remain hidden in the app until valid https:// channel URLs are saved here. Private phone numbers are strictly blocked.", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)

                OutlinedTextField(
                    value = supportEmail,
                    onValueChange = { supportEmail = it },
                    label = { Text("Support Email", fontFamily = OutfitFontFamily) },
                    singleLine = true,
                    colors = supportFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = whatsappLink,
                    onValueChange = { whatsappLink = it },
                    label = { Text("Official WhatsApp Channel/Support URL (https://...)", fontFamily = OutfitFontFamily) },
                    singleLine = true,
                    colors = supportFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = telegramLink,
                    onValueChange = { telegramLink = it },
                    label = { Text("Official Telegram Channel URL (https://t.me/...)", fontFamily = OutfitFontFamily) },
                    singleLine = true,
                    colors = supportFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = availabilityInfo,
                    onValueChange = { if (it.length <= 240) availabilityInfo = it },
                    label = { Text("Support Availability Hours Info", fontFamily = OutfitFontFamily) },
                    colors = supportFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("ENABLED SUPPORT CATEGORIES", fontFamily = BebasNeueFontFamily, fontSize = 15.sp, color = Color.White)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SupportCategory.entries.forEach { cat ->
                        val active = enabledCategories.contains(cat.title)
                        FilterChip(
                            selected = active,
                            onClick = {
                                enabledCategories = if (active && enabledCategories.size > 1) {
                                    enabledCategories - cat.title
                                } else {
                                    enabledCategories + cat.title
                                }
                            },
                            label = { Text(cat.title, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                        )
                    }
                }

                Button(
                    onClick = {
                        onSave(
                            savedConfig.copy(
                                supportEmail = supportEmail.trim(),
                                whatsappLink = whatsappLink.trim(),
                                telegramLink = telegramLink.trim(),
                                availabilityInfo = availabilityInfo.trim(),
                                enabledCategories = SupportCategory.entries.map { it.title }.filter { enabledCategories.contains(it) }
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("SAVE SUPPORT SETTINGS", fontFamily = BebasNeueFontFamily, fontSize = 15.sp)
                }
            }
        }
    }
}
