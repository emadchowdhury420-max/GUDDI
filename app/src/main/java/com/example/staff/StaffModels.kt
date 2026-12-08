package com.example.staff

enum class StaffRole(val key: String, val title: String, val department: String) {
    MANAGER("MANAGER", "Operations Manager", "Operations & Supervision"),
    MOVIE_SERIES("MOVIE_SERIES", "Movie & Series Executive", "Content Research"),
    DRAMA_AUDIO("DRAMA_AUDIO", "Drama & Horror Audio Executive", "Drama & Bhoot.com Audio"),
    CUSTOMER_SUPPORT("CUSTOMER_SUPPORT", "Customer Support Executive", "User Support & Tickets"),
    SOCIAL_MEDIA("SOCIAL_MEDIA", "Social Media & Acquisition Executive", "Social Media & Growth")
}

enum class StaffGender(val label: String) {
    MALE("Male"),
    FEMALE("Female")
}

data class StaffMember(
    val staffId: String = "",
    val name: String = "",
    val email: String = "",
    val role: StaffRole = StaffRole.MOVIE_SERIES,
    val gender: StaffGender = StaffGender.MALE,
    val workingHours: String = "2 PM – 6 PM",
    val active: Boolean = true,
    val weeklySalaryAmount: Double = 3500.0,
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class TaskPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    URGENT("Urgent")
}

enum class TaskReviewStatus(val label: String) {
    ASSIGNED("Assigned"),
    IN_PROGRESS("In Progress"),
    SUBMITTED("Submitted"),
    APPROVED("Approved"),
    REVISION_REQUIRED("Revision Required"),
    REJECTED("Rejected")
}

data class StaffTask(
    val taskId: String = "",
    val title: String = "",
    val assignedStaffId: String = "",
    val assignedStaffName: String = "",
    val description: String = "",
    val startDate: String = "",
    val deadline: String = "",
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val targetQuantity: Int = 1,
    val submittedQuantity: Int = 0,
    val proofAttachmentUrl: String = "",
    val reviewStatus: TaskReviewStatus = TaskReviewStatus.ASSIGNED,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

enum class ContentSubmissionType(val label: String) {
    MOVIE("Movie"),
    SERIES("Web Series"),
    DRAMA("Drama"),
    HORROR_AUDIO("Bhoot.com Audio")
}

enum class ContentSubmissionStatus(val label: String) {
    SUBMITTED("Submitted"),
    MANAGER_APPROVED("Manager Approved"),
    OWNER_APPROVED("Owner Approved (Published)"),
    REJECTED("Rejected")
}

data class ContentSubmissionRecord(
    val submissionId: String = "",
    val staffId: String = "",
    val staffName: String = "",
    val contentTitle: String = "",
    val contentType: ContentSubmissionType = ContentSubmissionType.MOVIE,
    val description: String = "",
    val genre: String = "Horror",
    val posterUrl: String = "",
    val thumbnailUrl: String = "",
    val releaseYear: String = "2026",
    val castInfo: String = "",
    val runtimeMinutes: Int = 120,
    val seasonEpisodeInfo: String = "Season 1, Episode 1",
    val sourceInfo: String = "",
    val reviewStatus: ContentSubmissionStatus = ContentSubmissionStatus.SUBMITTED,
    val managerComment: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class TicketCategory(val label: String) {
    LOGIN("Login Problem"),
    REGISTRATION("Registration Problem"),
    STREAMING("Streaming Problem"),
    DOWNLOAD("Download Problem"),
    PAYMENT("Payment Inquiry"),
    SUBSCRIPTION("Subscription Inquiry"),
    GENERAL("General Complaint")
}

enum class TicketStatus(val label: String) {
    NEW("New"),
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    WAITING_FOR_ADMIN("Waiting for Admin"),
    RESOLVED("Resolved"),
    CLOSED("Closed")
}

data class SupportTicketRecord(
    val ticketId: String = "",
    val userId: String = "",
    val userName: String = "",
    val category: TicketCategory = TicketCategory.GENERAL,
    val subject: String = "",
    val message: String = "",
    val status: TicketStatus = TicketStatus.NEW,
    val assignedStaffId: String = "",
    val adminNote: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class SocialMediaReportRecord(
    val reportId: String = "",
    val staffId: String = "",
    val staffName: String = "",
    val platform: String = "Telegram",
    val newUsersAcquired: Int = 0,
    val postTitle: String = "",
    val engagementMetrics: String = "",
    val dateLabel: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class AttendanceStatus(val label: String) {
    PRESENT("Present"),
    LATE("Late Arrival"),
    EARLY_LEAVE("Early Leave"),
    ABSENT("Absent"),
    HOLIDAY("Weekly Holiday (Friday)")
}

data class AttendanceRecord(
    val attendanceId: String = "",
    val staffId: String = "",
    val staffName: String = "",
    val dateLabel: String = "",
    val checkInTime: String = "04:00 PM",
    val checkOutTime: String = "08:00 PM",
    val status: AttendanceStatus = AttendanceStatus.PRESENT,
    val hoursWorked: Double = 4.0
)

enum class LeaveStatus(val label: String) {
    PENDING("Pending Approval"),
    APPROVED("Approved"),
    REJECTED("Rejected")
}

data class LeaveRequestRecord(
    val leaveId: String = "",
    val staffId: String = "",
    val staffName: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val reason: String = "",
    val status: LeaveStatus = LeaveStatus.PENDING,
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class SalaryPaymentStatus(val label: String) {
    PENDING("Pending Owner Approval"),
    PAID("Paid via bKash"),
    FAILED("Payment Failed")
}

data class WeeklySalaryRecord(
    val salaryId: String = "",
    val staffId: String = "",
    val staffName: String = "",
    val periodLabel: String = "Week 1 (Dec 2026)",
    val approvedAmountBdt: Double = 3500.0,
    val paymentMethod: String = "bKash",
    val transactionId: String = "",
    val paymentStatus: SalaryPaymentStatus = SalaryPaymentStatus.PENDING,
    val managerRecommended: Boolean = true,
    val paymentDateMillis: Long? = null
)

data class StaffAuditLog(
    val logId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val action: String = "",
    val details: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
)
