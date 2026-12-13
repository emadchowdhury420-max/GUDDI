package com.example.staff

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StaffUiState(
    val currentUserEmail: String = "",
    val currentRole: String = "OWNER", // OWNER, MANAGER, STAFF_MOVIE_SERIES, etc.
    val currentStaffId: String = "",
    val staffList: List<StaffMember> = emptyList(),
    val tasks: List<StaffTask> = emptyList(),
    val submissions: List<ContentSubmissionRecord> = emptyList(),
    val tickets: List<SupportTicketRecord> = emptyList(),
    val attendance: List<AttendanceRecord> = emptyList(),
    val salaries: List<WeeklySalaryRecord> = emptyList(),
    val auditLogs: List<StaffAuditLog> = emptyList(),
    val selectedTab: Int = 0,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

object StaffDashboardHelper {
    fun latestAttendanceForStaff(
        staffId: String,
        attendance: List<AttendanceRecord>
    ): AttendanceRecord? = attendance.lastOrNull { it.staffId == staffId }

    fun formatAttendanceSummary(
        staffId: String,
        attendance: List<AttendanceRecord>
    ): String {
        val record = latestAttendanceForStaff(staffId, attendance)
            ?: return "Not Checked In"
        val hours = if (record.hoursWorked % 1.0 == 0.0) {
            "${record.hoursWorked.toInt()}h"
        } else {
            "${record.hoursWorked}h"
        }
        return "${record.status.label} ($hours)"
    }

    fun latestSalaryForStaff(
        staffId: String,
        salaries: List<WeeklySalaryRecord>
    ): WeeklySalaryRecord? = salaries.firstOrNull { it.staffId == staffId }

    fun formatSalaryStatusLabel(
        staffId: String,
        salaries: List<WeeklySalaryRecord>
    ): String {
        val sal = latestSalaryForStaff(staffId, salaries)
            ?: return SalaryPaymentStatus.PENDING.label
        return if (sal.paymentStatus == SalaryPaymentStatus.PAID && sal.transactionId.isNotBlank()) {
            "${sal.paymentStatus.label} (${sal.transactionId})"
        } else {
            sal.paymentStatus.label
        }
    }
}

class StaffViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = StaffRepository(application)

    private val _uiState = MutableStateFlow(StaffUiState())
    val uiState: StateFlow<StaffUiState> = _uiState.asStateFlow()

    private var activeLoadedUid: String? = null
    private var auditJob: Job? = null
    private val observerJobs = mutableListOf<Job>()

    fun ensureLoaded(userId: String?, includeAdminAuditLogs: Boolean = false) {
        val signedInUid = FirebaseAuth.getInstance().currentUser?.uid
        if (userId.isNullOrBlank() || signedInUid.isNullOrBlank() || signedInUid != userId) {
            observerJobs.forEach { it.cancel() }
            observerJobs.clear()
            auditJob?.cancel()
            auditJob = null
            activeLoadedUid = null
            return
        }
        val baseRunning = activeLoadedUid == userId && observerJobs.any { it.isActive }
        if (!baseRunning) {
            observerJobs.forEach { it.cancel() }
            observerJobs.clear()
            activeLoadedUid = userId
            loadData()
        }
        if (includeAdminAuditLogs && auditJob?.isActive != true) {
            auditJob = viewModelScope.launch {
                repository.observeAuditLogs().collect { logs ->
                    _uiState.update { it.copy(auditLogs = logs) }
                }
            }
        } else if (!includeAdminAuditLogs && auditJob?.isActive == true) {
            auditJob?.cancel()
            auditJob = null
        }
    }

    private fun loadData() {
        observerJobs += viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.observeStaffMembers().collect { staff ->
                _uiState.update { it.copy(staffList = staff, isLoading = false) }
            }
        }
        observerJobs += viewModelScope.launch {
            repository.observeTasks().collect { tasks ->
                _uiState.update { it.copy(tasks = tasks) }
            }
        }
        observerJobs += viewModelScope.launch {
            repository.observeSubmissions().collect { subs ->
                _uiState.update { it.copy(submissions = subs) }
            }
        }
        observerJobs += viewModelScope.launch {
            repository.observeSupportTickets().collect { tickets ->
                _uiState.update { it.copy(tickets = tickets) }
            }
        }
        observerJobs += viewModelScope.launch {
            repository.observeAttendance().collect { att ->
                _uiState.update { it.copy(attendance = att) }
            }
        }
        observerJobs += viewModelScope.launch {
            repository.observeSalaries().collect { sal ->
                _uiState.update { it.copy(salaries = sal) }
            }
        }
    }

    fun loginAsUser(email: String, role: String, staffId: String = "") {
        _uiState.update {
            it.copy(
                currentUserEmail = email,
                currentRole = role,
                currentStaffId = staffId,
                errorMessage = null,
                successMessage = "Logged in successfully as $role"
            )
        }
    }

    fun assignTask(title: String, staffId: String, desc: String, priority: TaskPriority, targetQty: Int) {
        viewModelScope.launch {
            val staff = _uiState.value.staffList.firstOrNull { it.staffId == staffId }
            val task = StaffTask(
                title = title,
                assignedStaffId = staffId,
                assignedStaffName = staff?.name ?: "Staff",
                description = desc,
                startDate = "Today",
                deadline = "7 Days",
                priority = priority,
                targetQuantity = targetQty,
                reviewStatus = TaskReviewStatus.ASSIGNED
            )
            repository.saveTask(task)
                .onSuccess {
                    _uiState.update { it.copy(errorMessage = null, successMessage = "Task assigned successfully.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Failed to assign task.") }
                }
        }
    }

    fun updateTaskStatus(task: StaffTask, newStatus: TaskReviewStatus, submittedQty: Int = task.submittedQuantity) {
        viewModelScope.launch {
            val updated = task.copy(
                reviewStatus = newStatus,
                submittedQuantity = submittedQty.coerceAtLeast(0),
                updatedAtMillis = System.currentTimeMillis()
            )
            repository.saveTask(updated)
                .onSuccess {
                    _uiState.update { it.copy(errorMessage = null, successMessage = "Task updated to ${newStatus.label}.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Failed to update task status.") }
                }
        }
    }

    fun submitSocialCampaignReport(platform: String, postTitle: String, metrics: String, newUsersAcquired: Int) {
        viewModelScope.launch {
            val currentStaff = _uiState.value.staffList.firstOrNull { it.staffId == _uiState.value.currentStaffId }
            val staffId = currentStaff?.staffId ?: "staff_social_05"
            val staffName = currentStaff?.name ?: "Farzana Akter (Social Media & Growth)"
            val task = StaffTask(
                title = "[$platform] $postTitle",
                assignedStaffId = staffId,
                assignedStaffName = staffName,
                description = metrics.ifBlank { "Campaign post & user acquisition report on $platform" },
                startDate = "Today",
                deadline = "Daily Shift",
                priority = TaskPriority.MEDIUM,
                targetQuantity = newUsersAcquired.coerceIn(1, 1000),
                submittedQuantity = newUsersAcquired.coerceAtLeast(0),
                reviewStatus = TaskReviewStatus.SUBMITTED
            )
            repository.saveTask(task)
                .onSuccess {
                    repository.logAudit(
                        "SOCIAL_MEDIA_REPORT",
                        "$staffName logged $platform campaign '$postTitle' (+${newUsersAcquired.coerceAtLeast(0)} users)"
                    )
                    _uiState.update { it.copy(errorMessage = null, successMessage = "Campaign report submitted for $platform.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Failed to submit campaign report.") }
                }
        }
    }

    fun submitContent(title: String, type: ContentSubmissionType, desc: String, poster: String) {
        viewModelScope.launch {
            val currentStaff = _uiState.value.staffList.firstOrNull { it.staffId == _uiState.value.currentStaffId }
            val sub = ContentSubmissionRecord(
                staffId = _uiState.value.currentStaffId.ifBlank { "staff_movie_02" },
                staffName = currentStaff?.name ?: "Content Executive",
                contentTitle = title,
                contentType = type,
                description = desc,
                posterUrl = poster,
                reviewStatus = ContentSubmissionStatus.SUBMITTED
            )
            repository.submitContent(sub)
                .onSuccess {
                    _uiState.update { it.copy(errorMessage = null, successMessage = "Content submitted for Manager Review.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Failed to submit content.") }
                }
        }
    }

    fun updateSubmission(subId: String, status: ContentSubmissionStatus, comment: String) {
        viewModelScope.launch {
            repository.updateSubmissionStatus(subId, status, comment)
                .onSuccess {
                    _uiState.update { it.copy(errorMessage = null, successMessage = "Submission updated to ${status.label}.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Failed to update submission.") }
                }
        }
    }

    fun createSupportTicket(
        userName: String,
        category: TicketCategory,
        subject: String,
        message: String
    ) {
        viewModelScope.launch {
            val staffId = _uiState.value.currentStaffId.ifBlank { "staff_support_04" }
            val ticket = SupportTicketRecord(
                userName = userName.ifBlank { "GUDDI User" },
                category = category,
                subject = subject,
                message = message,
                status = TicketStatus.OPEN,
                assignedStaffId = staffId
            )
            repository.saveSupportTicket(ticket)
                .onSuccess {
                    _uiState.update { it.copy(errorMessage = null, successMessage = "Support ticket logged successfully.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Failed to create support ticket.") }
                }
        }
    }

    fun updateTicketStatus(
        ticketId: String,
        status: TicketStatus,
        assignedStaffId: String,
        adminNote: String
    ) {
        viewModelScope.launch {
            repository.updateTicketStatus(ticketId, status, assignedStaffId, adminNote)
                .onSuccess {
                    _uiState.update { it.copy(errorMessage = null, successMessage = "Ticket updated to ${status.label}.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Failed to update support ticket.") }
                }
        }
    }

    fun checkIn() {
        viewModelScope.launch {
            val currentStaff = _uiState.value.staffList.firstOrNull { it.staffId == _uiState.value.currentStaffId }
                ?: _uiState.value.staffList.firstOrNull()
            if (currentStaff != null) {
                repository.checkInAttendance(currentStaff.staffId, currentStaff.name)
                    .onSuccess {
                        _uiState.update { it.copy(errorMessage = null, successMessage = "Checked in successfully!") }
                    }
                    .onFailure { err ->
                        _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Failed to check in.") }
                    }
            }
        }
    }

    fun seedOfficialStaffRoster() {
        viewModelScope.launch {
            repository.seedDefaultStaffRoster()
                .onSuccess {
                    _uiState.update { it.copy(errorMessage = null, successMessage = "5 official GUDDI staff accounts synced to Firestore.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Failed to sync staff roster.") }
                }
        }
    }

    fun paySalary(
        salaryId: String,
        staffId: String,
        staffName: String,
        amountBdt: Double,
        trxId: String
    ) {
        viewModelScope.launch {
            repository.paySalary(salaryId, staffId, staffName, amountBdt, trxId)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            errorMessage = null,
                            successMessage = "Salary paid for $staffName via Direct Transfer (Ref: ${trxId.trim()})."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Failed to record salary payment.") }
                }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }
}
