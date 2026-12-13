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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExitToApp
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
fun ManagerDashboardScreen(
    state: StaffUiState,
    onUpdateSubmission: (subId: String, status: ContentSubmissionStatus, comment: String) -> Unit,
    onAssignTask: (title: String, staffId: String, desc: String, priority: TaskPriority, targetQty: Int) -> Unit,
    onUpdateTicketStatus: (ticketId: String, status: TicketStatus, assignedStaffId: String, adminNote: String) -> Unit = { _, _, _, _ -> },
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Submissions, 1: Tasks & Shifts, 2: Salary Report, 3: Support
    var showAssignTaskDialog by remember { mutableStateOf(false) }
    var taskTitle by remember { mutableStateOf("") }
    var taskDesc by remember { mutableStateOf("") }
    var selectedTaskStaffId by remember(state.staffList) {
        mutableStateOf(state.staffList.firstOrNull { it.role != StaffRole.MANAGER }?.staffId ?: "")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GuddiSurface)
            .padding(16.dp)
            .testTag("manager_dashboard_screen")
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "OPERATIONS MANAGER DASHBOARD",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 20.sp,
                    color = Color.White
                )
                Text(
                    text = "Rahim Chowdhury • Shift: 4 PM – 8 PM (BST)",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiRedPrimary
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

        // Manager Stats Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatCard("Active Staff", "${state.staffList.size}", Modifier.weight(1f))
            StatCard("Submissions", "${state.submissions.size}", Modifier.weight(1f))
            StatCard("Attendance", "${state.attendance.size} Recorded", Modifier.weight(1f))
        }

        Spacer(Modifier.height(12.dp))

        // Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ManagerTabButton("Submissions", selectedTab == 0) { selectedTab = 0 }
            ManagerTabButton("Tasks & Shifts", selectedTab == 1) { selectedTab = 1 }
            ManagerTabButton("Salary Report", selectedTab == 2) { selectedTab = 2 }
            ManagerTabButton("Support (${state.tickets.size})", selectedTab == 3) { selectedTab = 3 }
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        Text(
                            text = "CONTENT APPROVAL QUEUE",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    if (state.submissions.isEmpty()) {
                        item {
                            Text("No pending content submissions.", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
                        }
                    } else {
                        items(state.submissions, key = { it.submissionId }) { sub ->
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
                                        Text(text = sub.reviewStatus.label, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiRedPrimary)
                                    }
                                    Text(text = "Submitted by: ${sub.staffName} (${sub.contentType.label})", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onUpdateSubmission(sub.submissionId, ContentSubmissionStatus.MANAGER_APPROVED, "Manager Approved. Ready for Owner publishing.") },
                                            enabled = sub.reviewStatus != ContentSubmissionStatus.OWNER_APPROVED,
                                            colors = ButtonDefaults.buttonColors(containerColor = GuddiGreen),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Approve", fontSize = 11.sp, color = Color.Black)
                                        }
                                        Button(
                                            onClick = { onUpdateSubmission(sub.submissionId, ContentSubmissionStatus.REJECTED, "Needs Revision.") },
                                            enabled = sub.reviewStatus != ContentSubmissionStatus.OWNER_APPROVED,
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Reject", fontSize = 11.sp, color = Color.White)
                                        }
                                    }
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
                            Text(text = "TASKS & SHIFT MONITORING", fontFamily = BebasNeueFontFamily, fontSize = 15.sp, color = Color.White)
                            Button(
                                onClick = { showAssignTaskDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("+ Assign Task", fontSize = 11.sp, color = Color.White)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                    items(state.staffList, key = { it.staffId }) { staff ->
                        val attRecord = StaffDashboardHelper.latestAttendanceForStaff(staff.staffId, state.attendance)
                        val attSummary = StaffDashboardHelper.formatAttendanceSummary(staff.staffId, state.attendance)
                        val attColor = if (attRecord != null && attRecord.status == AttendanceStatus.PRESENT) {
                            GuddiGreen
                        } else if (attRecord != null) {
                            Color(0xFFFFB300)
                        } else {
                            GuddiTextMuted
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = GuddiSurfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, GuddiBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = staff.name, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                    Text(text = "${staff.role.title} • ${staff.workingHours}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                                }
                                Text(text = attSummary, fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = attColor)
                            }
                        }
                    }
                    items(state.tasks, key = { it.taskId }) { task ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = GuddiSurfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, GuddiBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(text = task.title, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                    Text(text = task.reviewStatus.label, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiRedPrimary)
                                }
                                Text(
                                    text = "Assigned to: ${task.assignedStaffName} (${task.submittedQuantity}/${task.targetQuantity})",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = GuddiTextSecondary
                                )
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        Text(text = "WEEKLY SALARY STATEMENT & RECOMMENDATIONS", fontFamily = BebasNeueFontFamily, fontSize = 15.sp, color = Color.White)
                        Spacer(Modifier.height(4.dp))
                        Text(text = "Manager recommends weekly salary payouts. Final approval & direct transfer executed by Owner/Admin.", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                        Spacer(Modifier.height(6.dp))
                    }
                    items(state.staffList, key = { it.staffId }) { staff ->
                        val salaryRecord = StaffDashboardHelper.latestSalaryForStaff(staff.staffId, state.salaries)
                        val salaryLabel = StaffDashboardHelper.formatSalaryStatusLabel(staff.staffId, state.salaries)
                        val isPaid = salaryRecord?.paymentStatus == SalaryPaymentStatus.PAID
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = GuddiSurfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, GuddiBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = staff.name, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                    Text(text = "Recommended Weekly Salary: ৳${staff.weeklySalaryAmount.toInt()} BDT", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiGreen)
                                }
                                Text(
                                    text = salaryLabel,
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = if (isPaid) GuddiGreen else Color(0xFFFFB300)
                                )
                            }
                        }
                    }
                }

                else -> {
                    item {
                        Text(text = "CUSTOMER SUPPORT SUPERVISION (${state.tickets.size})", fontFamily = BebasNeueFontFamily, fontSize = 15.sp, color = Color.White)
                        Spacer(Modifier.height(4.dp))
                    }
                    if (state.tickets.isEmpty()) {
                        item {
                            Text("No staff support tickets recorded yet.", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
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
                                                onUpdateTicketStatus(ticket.ticketId, TicketStatus.WAITING_FOR_ADMIN, ticket.assignedStaffId, "Escalated by Manager")
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFA000)),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Escalate Owner", fontSize = 11.sp, color = Color.Black)
                                        }
                                        Button(
                                            onClick = {
                                                onUpdateTicketStatus(ticket.ticketId, TicketStatus.RESOLVED, ticket.assignedStaffId, "Resolved under Manager supervision")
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
            }
        }
    }

    if (showAssignTaskDialog) {
        val assignableStaff = state.staffList.filter { it.role != StaffRole.MANAGER }
        AlertDialog(
            onDismissRequest = { showAssignTaskDialog = false },
            containerColor = GuddiSurface,
            title = { Text("Assign Staff Task", fontFamily = BebasNeueFontFamily, color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = taskTitle,
                        onValueChange = { taskTitle = it },
                        label = { Text("Task Title") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = taskDesc,
                        onValueChange = { taskDesc = it },
                        label = { Text("Instructions") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        assignableStaff.forEach { staff ->
                            FilterChip(
                                selected = selectedTaskStaffId == staff.staffId,
                                onClick = { selectedTaskStaffId = staff.staffId },
                                label = { Text(staff.name.substringBefore(" "), fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (taskTitle.isNotBlank() && selectedTaskStaffId.isNotBlank()) {
                            onAssignTask(taskTitle, selectedTaskStaffId, taskDesc, TaskPriority.MEDIUM, 1)
                            taskTitle = ""
                            taskDesc = ""
                            showAssignTaskDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                ) {
                    Text("Assign")
                }
            },
            dismissButton = {
                Button(onClick = { showAssignTaskDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = GuddiSurfaceVariant)) {
                    Text("Cancel", color = Color.White)
                }
            }
        )
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = GuddiSurfaceVariant,
        border = androidx.compose.foundation.BorderStroke(0.5.dp, GuddiBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = value, fontFamily = BebasNeueFontFamily, fontSize = 18.sp, color = Color.White)
            Text(text = label, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
        }
    }
}

@Composable
private fun ManagerTabButton(title: String, selected: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = if (selected) GuddiRedPrimary else GuddiSurfaceVariant),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.height(48.dp)
    ) {
        Text(title, fontFamily = OutfitFontFamily, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}
