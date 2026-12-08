package com.example.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@Composable
fun StaffDashboardScreen(
    state: StaffUiState,
    onCheckIn: () -> Unit,
    onSubmitContent: (title: String, type: ContentSubmissionType, desc: String, poster: String) -> Unit,
    onUpdateTaskStatus: (task: StaffTask, newStatus: TaskReviewStatus, submittedQty: Int) -> Unit = { _, _, _ -> },
    onCreateTicket: (userName: String, category: TicketCategory, subject: String, message: String) -> Unit = { _, _, _, _ -> },
    onUpdateTicketStatus: (ticketId: String, status: TicketStatus, assignedStaffId: String, adminNote: String) -> Unit = { _, _, _, _ -> },
    onSubmitSocialReport: (platform: String, postTitle: String, metrics: String, newUsersAcquired: Int) -> Unit = { _, _, _, _ -> },
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentStaff = state.staffList.firstOrNull { it.staffId == state.currentStaffId } ?: state.staffList.firstOrNull()
    val myTasks = state.tasks.filter { it.assignedStaffId == currentStaff?.staffId || currentStaff?.staffId.isNullOrBlank() }
    val mySubs = state.submissions.filter { it.staffId == currentStaff?.staffId || currentStaff?.staffId.isNullOrBlank() }

    val initialTab = when (currentStaff?.role) {
        StaffRole.CUSTOMER_SUPPORT -> 1
        StaffRole.SOCIAL_MEDIA -> 2
        else -> 0
    }
    var activeStaffTab by remember(currentStaff?.staffId) { mutableIntStateOf(initialTab) }

    var showSubmitDialog by remember { mutableStateOf(false) }
    var titleInput by remember { mutableStateOf("") }
    var descInput by remember { mutableStateOf("") }
    var typeInput by remember(currentStaff?.role) {
        mutableStateOf(
            if (currentStaff?.role == StaffRole.DRAMA_AUDIO) ContentSubmissionType.HORROR_AUDIO else ContentSubmissionType.MOVIE
        )
    }

    var showNewTicketDialog by remember { mutableStateOf(false) }
    var ticketUserInput by remember { mutableStateOf("") }
    var ticketSubjectInput by remember { mutableStateOf("") }
    var ticketMsgInput by remember { mutableStateOf("") }
    var ticketCategoryInput by remember { mutableStateOf(TicketCategory.STREAMING) }

    var showSocialReportDialog by remember { mutableStateOf(false) }
    var socialPlatformInput by remember { mutableStateOf("Telegram") }
    var socialTitleInput by remember { mutableStateOf("") }
    var socialMetricsInput by remember { mutableStateOf("") }
    var socialUsersInput by remember { mutableStateOf("25") }

    val staffAttSummary = currentStaff?.let { StaffDashboardHelper.formatAttendanceSummary(it.staffId, state.attendance) } ?: "Not Checked In"
    val staffSalarySummary = currentStaff?.let { StaffDashboardHelper.formatSalaryStatusLabel(it.staffId, state.salaries) } ?: "Pending"

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GuddiSurface)
            .padding(16.dp)
            .testTag("staff_dashboard_screen")
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currentStaff?.name?.uppercase() ?: "STAFF MEMBER",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 20.sp,
                    color = Color.White
                )
                Text(
                    text = "${currentStaff?.role?.title ?: "Executive"} • Hours: ${currentStaff?.workingHours ?: "2 PM – 6 PM"}",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiRedPrimary
                )
                Text(
                    text = "Shift: $staffAttSummary • Salary: $staffSalarySummary",
                    fontFamily = OutfitFontFamily,
                    fontSize = 10.sp,
                    color = GuddiTextSecondary
                )
            }
            IconButton(onClick = onLogout) {
                Icon(Icons.Default.ExitToApp, contentDescription = "Logout", tint = Color.White)
            }
        }

        state.errorMessage?.let { err ->
            Spacer(Modifier.height(8.dp))
            Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF330C10), modifier = Modifier.fillMaxWidth()) {
                Text(err, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color(0xFFFFCDD2), modifier = Modifier.padding(10.dp))
            }
        }
        state.successMessage?.let { msg ->
            Spacer(Modifier.height(8.dp))
            Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF0F2E1E), modifier = Modifier.fillMaxWidth()) {
                Text(msg, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color(0xFFC8E6C9), modifier = Modifier.padding(10.dp))
            }
        }

        Spacer(Modifier.height(12.dp))

        // Check-in and Role Primary Action Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onCheckIn,
                colors = ButtonDefaults.buttonColors(containerColor = GuddiGreen),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("DAILY CHECK-IN", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color.Black)
            }

            when (currentStaff?.role) {
                StaffRole.CUSTOMER_SUPPORT -> {
                    Button(
                        onClick = { showNewTicketDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.SupportAgent, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("LOG TICKET", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color.White)
                    }
                }
                StaffRole.SOCIAL_MEDIA -> {
                    Button(
                        onClick = { showSocialReportDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Campaign, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("LOG CAMPAIGN", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color.White)
                    }
                }
                else -> {
                    Button(
                        onClick = { showSubmitDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("SUBMIT CONTENT", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color.White)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Workspace Sub-Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                0 to "Tasks & Content (${myTasks.size})",
                1 to "Support Tickets (${state.tickets.size})",
                2 to "Social Growth"
            ).forEach { (idx, label) ->
                FilterChip(
                    selected = activeStaffTab == idx,
                    onClick = { activeStaffTab = idx },
                    label = { Text(label, fontFamily = OutfitFontFamily, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GuddiRedPrimary,
                        selectedLabelColor = Color.White,
                        containerColor = GuddiSurfaceVariant,
                        labelColor = GuddiTextSecondary
                    )
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            when (activeStaffTab) {
                0 -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "MY ASSIGNED TASKS (${myTasks.size})",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                            Button(
                                onClick = { showSubmitDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = GuddiSurfaceVariant),
                                modifier = Modifier.height(40.dp)
                            ) {
                                Text("+ Content Research", fontSize = 11.sp, color = Color.White)
                            }
                        }
                    }

                    if (myTasks.isEmpty()) {
                        item {
                            Text(
                                text = "No pending tasks assigned in this shift.",
                                fontFamily = OutfitFontFamily,
                                fontSize = 12.sp,
                                color = GuddiTextMuted
                            )
                        }
                    } else {
                        items(myTasks, key = { it.taskId }) { task ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = GuddiSurfaceVariant,
                                border = androidx.compose.foundation.BorderStroke(0.5.dp, GuddiBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(text = task.title, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                        Text(text = task.reviewStatus.label, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiRedPrimary)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(text = task.description, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (task.reviewStatus == TaskReviewStatus.ASSIGNED) {
                                            Button(
                                                onClick = { onUpdateTaskStatus(task, TaskReviewStatus.IN_PROGRESS, task.submittedQuantity) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0288D1)),
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("Start Task", fontSize = 11.sp, color = Color.White)
                                            }
                                        }
                                        if (task.reviewStatus == TaskReviewStatus.ASSIGNED || task.reviewStatus == TaskReviewStatus.IN_PROGRESS || task.reviewStatus == TaskReviewStatus.REVISION_REQUIRED) {
                                            Button(
                                                onClick = { onUpdateTaskStatus(task, TaskReviewStatus.SUBMITTED, task.targetQuantity) },
                                                colors = ButtonDefaults.buttonColors(containerColor = GuddiGreen),
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("Mark Submitted", fontSize = 11.sp, color = Color.Black)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "MY CONTENT SUBMISSIONS (${mySubs.size})",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 16.sp,
                            color = Color.White
                        )
                    }

                    items(mySubs, key = { it.submissionId }) { sub ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = GuddiSurfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, GuddiBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = sub.contentTitle, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                    Text(text = sub.reviewStatus.label, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiGreen)
                                }
                                if (sub.managerComment.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(text = "Review Note: ${sub.managerComment}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "USER SUPPORT QUEUE (${state.tickets.size})",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                            Button(
                                onClick = { showNewTicketDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("+ New Ticket", fontSize = 11.sp, color = Color.White)
                            }
                        }
                    }
                    if (state.tickets.isEmpty()) {
                        item {
                            Text("No support tickets logged yet.", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
                        }
                    } else {
                        items(state.tickets, key = { it.ticketId }) { ticket ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = GuddiSurfaceVariant,
                                border = androidx.compose.foundation.BorderStroke(0.5.dp, GuddiBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(text = ticket.subject, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                        Text(text = ticket.status.label, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = Color(0xFFFFB300))
                                    }
                                    Text(text = "${ticket.userName} • ${ticket.category.label}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
                                    Text(text = ticket.message, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                onUpdateTicketStatus(
                                                    ticket.ticketId,
                                                    TicketStatus.IN_PROGRESS,
                                                    currentStaff?.staffId ?: "staff_support_04",
                                                    "Investigating user issue"
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0288D1)),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Assist", fontSize = 11.sp, color = Color.White)
                                        }
                                        Button(
                                            onClick = {
                                                onUpdateTicketStatus(
                                                    ticket.ticketId,
                                                    TicketStatus.RESOLVED,
                                                    currentStaff?.staffId ?: "staff_support_04",
                                                    "Issue resolved by Support Executive"
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = GuddiGreen),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Resolve", fontSize = 11.sp, color = Color.Black)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SOCIAL MEDIA & ACQUISITION",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                            Button(
                                onClick = { showSocialReportDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("+ Log Campaign", fontSize = 11.sp, color = Color.White)
                            }
                        }
                        Text(
                            text = "Submit daily Telegram Channel, Facebook Page & community promo metrics.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextMuted
                        )
                    }
                    val socialReports = myTasks.filter { it.title.startsWith("[") || currentStaff?.role == StaffRole.SOCIAL_MEDIA }
                    if (socialReports.isEmpty()) {
                        item {
                            Text("No social campaign reports logged yet.", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
                        }
                    } else {
                        items(socialReports, key = { it.taskId }) { report ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = GuddiSurfaceVariant,
                                border = androidx.compose.foundation.BorderStroke(0.5.dp, GuddiBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(text = report.title, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                        Text(text = "+${report.submittedQuantity} Users", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiGreen)
                                    }
                                    Text(text = report.description, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showSubmitDialog) {
            AlertDialog(
                onDismissRequest = { showSubmitDialog = false },
                title = { Text("Submit Content for Review", fontFamily = BebasNeueFontFamily) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ContentSubmissionType.entries.forEach { t ->
                                FilterChip(
                                    selected = typeInput == t,
                                    onClick = { typeInput = t },
                                    label = { Text(t.label, fontSize = 10.sp) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                                )
                            }
                        }
                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it },
                            label = { Text("Content Title") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = descInput,
                            onValueChange = { descInput = it },
                            label = { Text("Description / Metadata / Source") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (titleInput.isNotBlank()) {
                                onSubmitContent(titleInput, typeInput, descInput, "https://images.unsplash.com/photo-1518709268805-4e9042af9f23")
                                titleInput = ""
                                descInput = ""
                                showSubmitDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                    ) {
                        Text("Submit to Manager")
                    }
                },
                dismissButton = {
                    Button(onClick = { showSubmitDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = GuddiSurfaceVariant)) {
                        Text("Cancel", color = Color.White)
                    }
                }
            )
        }

        if (showNewTicketDialog) {
            AlertDialog(
                onDismissRequest = { showNewTicketDialog = false },
                title = { Text("Log Support Ticket", fontFamily = BebasNeueFontFamily) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TicketCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = ticketCategoryInput == cat,
                                    onClick = { ticketCategoryInput = cat },
                                    label = { Text(cat.label, fontSize = 10.sp) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                                )
                            }
                        }
                        OutlinedTextField(
                            value = ticketUserInput,
                            onValueChange = { ticketUserInput = it },
                            label = { Text("User Name / Contact") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = ticketSubjectInput,
                            onValueChange = { ticketSubjectInput = it },
                            label = { Text("Subject") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = ticketMsgInput,
                            onValueChange = { ticketMsgInput = it },
                            label = { Text("Issue Details") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (ticketSubjectInput.isNotBlank() && ticketMsgInput.isNotBlank()) {
                                onCreateTicket(ticketUserInput, ticketCategoryInput, ticketSubjectInput, ticketMsgInput)
                                ticketUserInput = ""
                                ticketSubjectInput = ""
                                ticketMsgInput = ""
                                showNewTicketDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                    ) {
                        Text("Save Ticket")
                    }
                },
                dismissButton = {
                    Button(onClick = { showNewTicketDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = GuddiSurfaceVariant)) {
                        Text("Cancel", color = Color.White)
                    }
                }
            )
        }

        if (showSocialReportDialog) {
            AlertDialog(
                onDismissRequest = { showSocialReportDialog = false },
                title = { Text("Log Social Campaign Report", fontFamily = BebasNeueFontFamily) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Telegram", "Facebook", "YouTube").forEach { plat ->
                                FilterChip(
                                    selected = socialPlatformInput == plat,
                                    onClick = { socialPlatformInput = plat },
                                    label = { Text(plat, fontSize = 10.sp) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                                )
                            }
                        }
                        OutlinedTextField(
                            value = socialTitleInput,
                            onValueChange = { socialTitleInput = it },
                            label = { Text("Promo Post / Release Announcement") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = socialUsersInput,
                            onValueChange = { socialUsersInput = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Estimated New Users Acquired") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = socialMetricsInput,
                            onValueChange = { socialMetricsInput = it },
                            label = { Text("Engagement / Reach Summary") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (socialTitleInput.isNotBlank()) {
                                val acquired = socialUsersInput.toIntOrNull() ?: 1
                                onSubmitSocialReport(socialPlatformInput, socialTitleInput, socialMetricsInput, acquired)
                                socialTitleInput = ""
                                socialMetricsInput = ""
                                showSocialReportDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                    ) {
                        Text("Submit Report")
                    }
                },
                dismissButton = {
                    Button(onClick = { showSocialReportDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = GuddiSurfaceVariant)) {
                        Text("Cancel", color = Color.White)
                    }
                }
            )
        }
    }
}
