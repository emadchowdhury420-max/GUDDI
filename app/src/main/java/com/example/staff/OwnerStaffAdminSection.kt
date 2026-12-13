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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
fun OwnerStaffAdminSection(
    state: StaffUiState,
    onPaySalary: (salaryId: String, staffId: String, staffName: String, amountBdt: Double, trxId: String) -> Unit,
    onUpdateSubmission: (subId: String, status: ContentSubmissionStatus, comment: String) -> Unit = { _, _, _ -> },
    onUpdateTicketStatus: (ticketId: String, status: TicketStatus, assignedStaffId: String, adminNote: String) -> Unit = { _, _, _, _ -> },
    onSeedStaffRoster: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val trxByStaffId = remember { mutableStateMapOf<String, String>() }
    var selectedSectionTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "Roster (${state.staffList.size})",
        "Approvals (${state.submissions.size})",
        "Tasks & Tickets (${state.tasks.size + state.tickets.size})",
        "Payroll & Salaries",
        "Audit Trail (${state.auditLogs.size})"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(GuddiSurface)
            .padding(16.dp)
            .testTag("owner_staff_admin_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 36.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = GuddiRedPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "OWNER / ADMIN STAFF & SALARY CONTROL PANEL",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 18.sp,
                    color = Color.White
                )
            }
            Text(
                text = "Supreme authority over staff accounts, content approval, support escalations, weekly staff salaries, and audit trail.",
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = GuddiTextMuted
            )
            state.errorMessage?.let { err ->
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF330C10),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = Color(0xFFFFCDD2),
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            state.successMessage?.let { msg ->
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF0F2E1E),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = Color(0xFFC8E6C9),
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEachIndexed { idx, title ->
                    FilterChip(
                        selected = selectedSectionTab == idx,
                        onClick = { selectedSectionTab = idx },
                        label = {
                            Text(
                                text = title,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GuddiRedPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = GuddiSurfaceVariant,
                            labelColor = GuddiTextSecondary
                        ),
                        modifier = Modifier.testTag("owner_staff_tab_$idx")
                    )
                }
            }
        }

        when (selectedSectionTab) {
            0 -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PART-TIME STAFF ROSTER (${state.staffList.size})",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 16.sp,
                            color = Color.White
                        )
                        Button(
                            onClick = onSeedStaffRoster,
                            colors = ButtonDefaults.buttonColors(containerColor = GuddiSurfaceVariant),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("owner_sync_staff_roster_btn")
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = "Sync Staff Roster", tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text("Sync 5 Official Staff", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = Color.White)
                        }
                    }
                }
                items(state.staffList, key = { it.staffId }) { staff ->
                    val attLabel = StaffDashboardHelper.formatAttendanceSummary(staff.staffId, state.attendance)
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
                                Text(text = staff.name, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                Text(text = staff.role.title, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiRedPrimary)
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(text = "Email: ${staff.email} • BST Shift: ${staff.workingHours}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = "Weekly Salary: ৳${staff.weeklySalaryAmount.toInt()} BDT", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiGreen)
                                Text(text = "Shift Status: $attLabel", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = Color(0xFF64B5F6))
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    Text(
                        text = "OWNER CONTENT PUBLISHING APPROVALS (${state.submissions.size})",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Manager-approved items require final Owner/Admin approval before publishing to GUDDI.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextMuted
                    )
                }
                if (state.submissions.isEmpty()) {
                    item {
                        Text("No content submissions yet.", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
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
                                    Text(
                                        text = sub.reviewStatus.label,
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 11.sp,
                                        color = if (sub.reviewStatus == ContentSubmissionStatus.OWNER_APPROVED) GuddiGreen else GuddiRedPrimary
                                    )
                                }
                                Text(
                                    text = "By ${sub.staffName} • Type: ${sub.contentType.label}",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = GuddiTextSecondary
                                )
                                if (sub.description.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(text = sub.description, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                                }
                                if (sub.managerComment.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(text = "Note: ${sub.managerComment}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = Color(0xFF64B5F6))
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            onUpdateSubmission(
                                                sub.submissionId,
                                                ContentSubmissionStatus.OWNER_APPROVED,
                                                "Owner Approved for GUDDI Publishing"
                                            )
                                        },
                                        enabled = sub.reviewStatus != ContentSubmissionStatus.OWNER_APPROVED,
                                        colors = ButtonDefaults.buttonColors(containerColor = GuddiGreen),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Final Approve", fontSize = 11.sp, color = Color.Black)
                                    }
                                    Button(
                                        onClick = {
                                            onUpdateSubmission(
                                                sub.submissionId,
                                                ContentSubmissionStatus.REJECTED,
                                                "Rejected by Owner"
                                            )
                                        },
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

            2 -> {
                item {
                    Text(
                        text = "STAFF TASKS OVERVIEW (${state.tasks.size})",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                }
                if (state.tasks.isEmpty()) {
                    item {
                        Text("No tasks recorded yet.", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
                    }
                } else {
                    items(state.tasks, key = { it.taskId }) { task ->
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
                                Text(
                                    text = "Assigned: ${task.assignedStaffName} • Progress: ${task.submittedQuantity}/${task.targetQuantity}",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = GuddiTextSecondary
                                )
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "STAFF SUPPORT ESCALATIONS (${state.tickets.size})",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                }
                if (state.tickets.isEmpty()) {
                    item {
                        Text("No staff support tickets recorded.", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = ticket.subject, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                    Text(text = ticket.status.label, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = Color(0xFFFFB300))
                                }
                                Text(
                                    text = "${ticket.userName} • ${ticket.category.label}",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = GuddiTextSecondary
                                )
                                Text(text = ticket.message, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        onUpdateTicketStatus(
                                            ticket.ticketId,
                                            TicketStatus.RESOLVED,
                                            ticket.assignedStaffId,
                                            "Resolved by Owner/Admin"
                                        )
                                    },
                                    enabled = ticket.status != TicketStatus.RESOLVED && ticket.status != TicketStatus.CLOSED,
                                    colors = ButtonDefaults.buttonColors(containerColor = GuddiGreen),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Mark Resolved", fontSize = 11.sp, color = Color.Black)
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                item {
                    Text(
                        text = "WEEKLY SALARY DISBURSEMENT",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Owner enters Payment Reference ID to disburse approved weekly salary.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextMuted
                    )
                }

                items(state.staffList, key = { it.staffId }) { staff ->
                    val existingSal = StaffDashboardHelper.latestSalaryForStaff(staff.staffId, state.salaries)
                    val trxValue = trxByStaffId[staff.staffId] ?: ""
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = GuddiSurfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, GuddiBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(text = staff.name, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                    Text(text = "Amount: ৳${staff.weeklySalaryAmount.toInt()} BDT", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiGreen)
                                }
                                val status = existingSal?.paymentStatus ?: SalaryPaymentStatus.PENDING
                                Text(
                                    text = status.label,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    color = if (status == SalaryPaymentStatus.PAID) GuddiGreen else Color(0xFFFFB300)
                                )
                            }

                            if (existingSal?.paymentStatus != SalaryPaymentStatus.PAID) {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = trxValue,
                                        onValueChange = { trxByStaffId[staff.staffId] = it },
                                        label = { Text("Payment Ref ID") },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedBorderColor = GuddiRedPrimary,
                                            unfocusedBorderColor = GuddiBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("salary_trx_input_${staff.staffId}")
                                    )
                                    Button(
                                        onClick = {
                                            if (trxValue.isNotBlank()) {
                                                val salId = existingSal?.salaryId ?: "sal_${staff.staffId}_1"
                                                onPaySalary(salId, staff.staffId, staff.name, staff.weeklySalaryAmount, trxValue)
                                                trxByStaffId.remove(staff.staffId)
                                            }
                                        },
                                        enabled = trxValue.isNotBlank(),
                                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("salary_pay_btn_${staff.staffId}")
                                    ) {
                                        Text("Mark Paid")
                                    }
                                }
                            } else {
                                Spacer(Modifier.height(4.dp))
                                Text(text = "Paid via Direct Transfer • Ref: ${existingSal.transactionId}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiGreen)
                            }
                        }
                    }
                }
            }

            else -> {
                item {
                    Text(
                        text = "STAFF AUDIT LOGS (${state.auditLogs.size})",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Immutable Owner/Admin audit trail across tasks, submissions, attendance, support, and payroll.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextMuted
                    )
                }
                if (state.auditLogs.isEmpty()) {
                    item {
                        Text("No staff audit logs recorded yet.", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
                    }
                } else {
                    items(state.auditLogs, key = { it.logId }) { log ->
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
                                    Text(text = log.action, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = GuddiRedPrimary)
                                    Text(text = log.actorName, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(text = log.details, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
