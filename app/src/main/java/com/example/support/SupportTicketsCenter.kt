package com.example.support

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.profile.SupportCategory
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
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SupportTicketsTabContent(
    userId: String,
    userDisplayName: String,
    userContact: String,
    enabledCategories: List<String>,
    initialCategory: SupportCategory,
    tickets: List<SupportTicketRecord>,
    notifications: List<SupportNotificationRecord>,
    supportRepository: SupportRepository,
    onSelectTicket: (SupportTicketRecord) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showCreateForm by remember { mutableStateOf(tickets.isEmpty()) }
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory.title) }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var encodedAttachment by remember { mutableStateOf<EncodedSupportAttachment?>(null) }
    var attachmentPreview by remember { mutableStateOf<Bitmap?>(null) }
    var isEncodingImage by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }

    val availableCategories = remember(enabledCategories) {
        val allTitles = SupportCategory.entries.map { it.title }
        enabledCategories.filter { it.isNotBlank() }.ifEmpty { allTitles }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isEncodingImage = true
            scope.launch {
                SupportImageHelper.encodeScreenshotUri(context, uri)
                    .onSuccess { encoded ->
                        encodedAttachment = encoded
                        attachmentPreview = SupportImageHelper.decodeBase64ToBitmap(encoded.base64Data)
                    }
                    .onFailure { err ->
                        onShowMessage(err.localizedMessage ?: "Failed to attach screenshot.")
                    }
                isEncodingImage = false
            }
        }
    }

    val unreadNotifications = remember(notifications) { notifications.filter { !it.isRead } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("user_support_tickets_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Unread Support Notifications Banner
        if (unreadNotifications.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuddiRedPrimary.copy(alpha = 0.14f))
                        .border(1.dp, GuddiRedPrimary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Support Alerts",
                            tint = GuddiRedPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "SUPPORT UPDATES (${unreadNotifications.size})",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                    }
                    unreadNotifications.take(3).forEach { notif ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(GuddiSurface)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = notif.title,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = notif.message,
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = GuddiTextSecondary
                                )
                            }
                            TextButton(
                                onClick = {
                                    scope.launch { supportRepository.markNotificationRead(notif.notificationId, userId) }
                                    tickets.firstOrNull { it.ticketId == notif.ticketId }?.let(onSelectTicket)
                                }
                            ) {
                                Text("OPEN", fontFamily = BebasNeueFontFamily, color = GuddiRedPrimary)
                            }
                        }
                    }
                }
            }
        }

        // 2. Toggle Button for New Ticket Submission
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MY SUPPORT TICKETS (${tickets.size})",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 18.sp,
                    color = Color.White
                )
                Button(
                    onClick = { showCreateForm = !showCreateForm },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (showCreateForm) GuddiSurfaceVariant else GuddiRedPrimary
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("toggle_new_ticket_btn")
                ) {
                    Text(
                        text = if (showCreateForm) "HIDE FORM" else "+ NEW TICKET",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 14.sp
                    )
                }
            }
        }

        // 3. Ticket Submission Form
        if (showCreateForm) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                        .testTag("support_ticket_form"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "SUBMIT A SUPPORT TICKET",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Category",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextMuted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableCategories.forEach { catTitle ->
                            FilterChip(
                                selected = selectedCategory == catTitle,
                                onClick = { selectedCategory = catTitle },
                                label = { Text(catTitle, fontFamily = OutfitFontFamily, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GuddiRedPrimary,
                                    selectedLabelColor = Color.White,
                                    containerColor = GuddiSurfaceVariant,
                                    labelColor = GuddiTextSecondary
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = subject,
                        onValueChange = { if (it.length <= 160) subject = it },
                        label = { Text("Subject (e.g., Video playback buffering on Wi-Fi)", fontFamily = OutfitFontFamily) },
                        singleLine = true,
                        colors = supportFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ticket_subject_input")
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { if (it.length <= 4000) description = it },
                        label = { Text("Describe your issue clearly", fontFamily = OutfitFontFamily) },
                        minLines = 3,
                        maxLines = 6,
                        colors = supportFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ticket_description_input")
                    )

                    // Optional Screenshot Picker (Android Photo Picker - zero permissions)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isEncodingImage && !isSubmitting,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GuddiBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("attach_screenshot_btn")
                        ) {
                            if (isEncodingImage) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = GuddiRedPrimary)
                            } else {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Attach Screenshot", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (encodedAttachment == null) "ATTACH SCREENSHOT" else "CHANGE IMAGE",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                        }

                        if (encodedAttachment != null) {
                            IconButton(
                                onClick = {
                                    encodedAttachment = null
                                    attachmentPreview = null
                                }
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove attachment", tint = Color(0xFFFF5252))
                            }
                        }
                    }

                    encodedAttachment?.let { att ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(GuddiSurfaceVariant)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            attachmentPreview?.let { bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Screenshot preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(att.fileName, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${(att.byteSize / 1024).coerceAtLeast(1)} KB • Ready to attach", fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiGreen)
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (isSubmitting) return@Button
                            isSubmitting = true
                            scope.launch {
                                supportRepository.createTicket(
                                    userDisplayName = userDisplayName,
                                    userContact = userContact,
                                    category = selectedCategory,
                                    subject = subject,
                                    description = description,
                                    attachment = encodedAttachment,
                                    requesterUserId = userId
                                ).onSuccess { newTicketId ->
                                    subject = ""
                                    description = ""
                                    encodedAttachment = null
                                    attachmentPreview = null
                                    showCreateForm = false
                                    onShowMessage("Ticket $newTicketId submitted successfully.")
                                }.onFailure { err ->
                                    onShowMessage(err.localizedMessage ?: "Failed to submit ticket.")
                                }
                                isSubmitting = false
                            }
                        },
                        enabled = !isSubmitting && !isEncodingImage && subject.isNotBlank() && description.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("submit_support_ticket_btn")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Submit Ticket", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("SUBMIT SUPPORT TICKET", fontFamily = BebasNeueFontFamily, fontSize = 16.sp)
                        }
                    }
                }
            }
        }

        // 4. Ticket History List
        if (tickets.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.ConfirmationNumber, contentDescription = null, tint = GuddiTextMuted, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("No Support Tickets Yet", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                    Text("Use the form above anytime you need streaming, download, or technical assistance.", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
                }
            }
        } else {
            items(tickets, key = { it.ticketId }) { ticket ->
                TicketListItemCard(
                    ticket = ticket,
                    onClick = { onSelectTicket(ticket) }
                )
            }
        }
    }
}

@Composable
private fun TicketListItemCard(
    ticket: SupportTicketRecord,
    onClick: () -> Unit
) {
    val dateLabel = remember(ticket.updatedAtMillis, ticket.createdAtMillis) {
        val ts = if (ticket.updatedAtMillis > 0L) ticket.updatedAtMillis else ticket.createdAtMillis
        if (ts > 0L) SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(ts)) else "Just now"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GuddiSurface)
            .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("ticket_card_${ticket.ticketId}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = ticket.ticketId,
                fontFamily = BebasNeueFontFamily,
                fontSize = 14.sp,
                color = GuddiTextMuted
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(ticket.status.badgeColor.copy(alpha = 0.2f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = ticket.status.label.uppercase(),
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = ticket.status.badgeColor
                )
            }
        }
        Text(
            text = ticket.subject,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = ticket.lastMessagePreview.ifBlank { ticket.description },
            fontFamily = OutfitFontFamily,
            fontSize = 12.sp,
            color = GuddiTextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${ticket.category}${if (ticket.hasAttachment) " • 📎 Attachment" else ""}",
                fontFamily = OutfitFontFamily,
                fontSize = 10.sp,
                color = GuddiTextMuted
            )
            Text(
                text = dateLabel,
                fontFamily = OutfitFontFamily,
                fontSize = 10.sp,
                color = GuddiTextMuted
            )
        }
    }
}

@Composable
fun UserTicketDetailView(
    ticket: SupportTicketRecord,
    userId: String,
    userDisplayName: String,
    supportRepository: SupportRepository,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val scope = rememberCoroutineScope()

    val messages by supportRepository.observeTicketMessages(ticket.ticketId, userId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val attachments by supportRepository.observeTicketAttachments(ticket.ticketId, userId)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var followUpText by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GuddiBlack)
            .testTag("user_ticket_detail_view")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GuddiSurface)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Tickets", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(ticket.ticketId, fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = GuddiRedPrimary)
                Text(ticket.subject, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ticket.status.badgeColor.copy(alpha = 0.22f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(ticket.status.label.uppercase(), fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = ticket.status.badgeColor)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GuddiSurfaceVariant)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Category: ${ticket.category}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
                    if (ticket.assignedStaffName.isNotBlank()) {
                        Text("Assigned Agent: ${ticket.assignedStaffName}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiGreen)
                    }
                    Text("Original Description:", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White)
                    Text(ticket.description, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextSecondary)
                }
            }

            if (attachments.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AttachFile, contentDescription = null, tint = GuddiTextMuted, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("ATTACHMENTS (${attachments.size})", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color.White)
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            attachments.forEach { att ->
                                val bmp = remember(att.attachmentId, att.imageDataBase64) {
                                    SupportImageHelper.decodeBase64ToBitmap(att.imageDataBase64)
                                }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = att.fileName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(110.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text("CONVERSATION", fontFamily = BebasNeueFontFamily, fontSize = 15.sp, color = GuddiTextMuted)
            }

            items(messages, key = { it.messageId }) { msg ->
                TicketConversationBubble(msg = msg)
            }
        }

        // Follow-up input bar (blocked cleanly when CLOSED or REJECTED)
        if (ticket.status.allowsUserFollowUp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GuddiSurface)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = followUpText,
                    onValueChange = { if (it.length <= 3000) followUpText = it },
                    placeholder = { Text("Write a follow-up reply...", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                    colors = supportFieldColors(),
                    maxLines = 3,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ticket_followup_input")
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (followUpText.isBlank() || isSending) return@IconButton
                        isSending = true
                        val textToSend = followUpText
                        scope.launch {
                            supportRepository.sendUserFollowUpMessage(ticket, userDisplayName, textToSend, requesterUserId = userId)
                                .onSuccess { followUpText = "" }
                                .onFailure { err -> onShowMessage(err.localizedMessage ?: "Unable to send reply.") }
                            isSending = false
                        }
                    },
                    enabled = followUpText.isNotBlank() && !isSending,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(GuddiRedPrimary)
                        .testTag("ticket_followup_send_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Reply", tint = Color.White)
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GuddiSurface)
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "This ticket is ${ticket.status.label}. Submit a new ticket if you need further assistance.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = GuddiTextMuted
                )
            }
        }
    }
}

@Composable
fun TicketConversationBubble(msg: SupportMessageRecord) {
    val isStaff = msg.isFromStaff
    val timeLabel = remember(msg.createdAtMillis) {
        if (msg.createdAtMillis > 0L) SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(msg.createdAtMillis)) else ""
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (isStaff) 0.dp else 28.dp,
                end = if (isStaff) 28.dp else 0.dp
            )
            .clip(RoundedCornerShape(12.dp))
            .background(if (isStaff) GuddiSurfaceVariant else GuddiRedPrimary.copy(alpha = 0.16f))
            .border(
                width = 1.dp,
                color = if (isStaff) GuddiGreen.copy(alpha = 0.45f) else GuddiRedPrimary.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isStaff) {
                    Icon(Icons.Default.SupportAgent, contentDescription = null, tint = GuddiGreen, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = if (isStaff) "${msg.senderName} (${msg.senderRole})" else "${msg.senderName} (You)",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = if (isStaff) GuddiGreen else Color.White
                )
            }
            if (timeLabel.isNotBlank()) {
                Text(timeLabel, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
            }
        }
        Text(
            text = msg.body,
            fontFamily = OutfitFontFamily,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = Color.White
        )
    }
}

@Composable
fun supportFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = GuddiRedPrimary,
    unfocusedBorderColor = GuddiBorder,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedLabelColor = GuddiRedPrimary,
    unfocusedLabelColor = GuddiTextMuted,
    cursorColor = GuddiRedPrimary
)
