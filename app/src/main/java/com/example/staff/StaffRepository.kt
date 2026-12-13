package com.example.staff

import android.content.Context
import com.example.data.FirestoreProvider
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StaffRepository(
    val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

    companion object {
        fun seedDefaultStaffMembers(): List<StaffMember> = listOf(
            StaffMember(
                staffId = "staff_manager_01",
                name = "Rahim Chowdhury (Manager)",
                email = "manager.guddi@chowdhuryshaheb.com",
                role = StaffRole.MANAGER,
                gender = StaffGender.MALE,
                workingHours = "4 PM – 8 PM",
                active = true,
                weeklySalaryAmount = 5000.0
            ),
            StaffMember(
                staffId = "staff_movie_02",
                name = "Tanvir Ahmed (Movie & Series)",
                email = "movie.guddi@chowdhuryshaheb.com",
                role = StaffRole.MOVIE_SERIES,
                gender = StaffGender.MALE,
                workingHours = "2 PM – 6 PM",
                active = true,
                weeklySalaryAmount = 3500.0
            ),
            StaffMember(
                staffId = "staff_drama_03",
                name = "Sakib Hasan (Drama Content)",
                email = "audio.guddi@chowdhuryshaheb.com",
                role = StaffRole.DRAMA_AUDIO,
                gender = StaffGender.MALE,
                workingHours = "4 PM – 8 PM",
                active = true,
                weeklySalaryAmount = 3500.0
            ),
            StaffMember(
                staffId = "staff_support_04",
                name = "Nusrat Jahan (Customer Support)",
                email = "support.guddi@chowdhuryshaheb.com",
                role = StaffRole.CUSTOMER_SUPPORT,
                gender = StaffGender.FEMALE,
                workingHours = "5 PM – 9 PM",
                active = true,
                weeklySalaryAmount = 3500.0
            ),
            StaffMember(
                staffId = "staff_social_05",
                name = "Farzana Akter (Social Media & Growth)",
                email = "social.guddi@chowdhuryshaheb.com",
                role = StaffRole.SOCIAL_MEDIA,
                gender = StaffGender.FEMALE,
                workingHours = "6 PM – 10 PM",
                active = true,
                weeklySalaryAmount = 3500.0
            )
        )
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authenticated user required.")

    private fun sanitizeId(raw: String, prefix: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return if (cleaned.isNotEmpty()) cleaned.take(128) else "${prefix}_${System.currentTimeMillis()}"
    }

    fun observeStaffMembers(): Flow<List<StaffMember>> =
        db.collection("staff_members")
            .snapshots()
            .map { snap ->
                val list = snap.documents.map { doc ->
                    StaffMember(
                        staffId = doc.getString("staffId") ?: doc.id,
                        name = doc.getString("name") ?: "",
                        email = doc.getString("email") ?: "",
                        role = runCatching { StaffRole.valueOf(doc.getString("role") ?: "MOVIE_SERIES") }.getOrDefault(StaffRole.MOVIE_SERIES),
                        gender = runCatching { StaffGender.valueOf(doc.getString("gender") ?: "MALE") }.getOrDefault(StaffGender.MALE),
                        workingHours = doc.getString("workingHours") ?: "2 PM – 6 PM",
                        active = doc.getBoolean("active") ?: true,
                        weeklySalaryAmount = (doc.get("weeklySalaryAmount") as? Number)?.toDouble() ?: 3500.0
                    )
                }
                if (list.isEmpty()) seedDefaultStaffMembers() else list
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is kotlinx.coroutines.CancellationException) throw error
                if (auth.currentUser != null) {
                    com.example.data.handleFirestoreError(firestoreError ?: error, com.example.data.OperationType.LIST, "staff_members")
                }
                emit(seedDefaultStaffMembers())
            }

    fun observeTasks(): Flow<List<StaffTask>> =
        db.collection("staff_tasks")
            .snapshots()
            .map { snap ->
                snap.documents.map { doc ->
                    StaffTask(
                        taskId = doc.getString("taskId") ?: doc.id,
                        title = doc.getString("title") ?: "",
                        assignedStaffId = doc.getString("assignedStaffId") ?: "",
                        assignedStaffName = doc.getString("assignedStaffName") ?: "",
                        description = doc.getString("description") ?: "",
                        startDate = doc.getString("startDate") ?: "",
                        deadline = doc.getString("deadline") ?: "",
                        priority = runCatching { TaskPriority.valueOf(doc.getString("priority") ?: "MEDIUM") }.getOrDefault(TaskPriority.MEDIUM),
                        targetQuantity = (doc.get("targetQuantity") as? Number)?.toInt() ?: 1,
                        submittedQuantity = (doc.get("submittedQuantity") as? Number)?.toInt() ?: 0,
                        proofAttachmentUrl = doc.getString("proofAttachmentUrl") ?: "",
                        reviewStatus = runCatching { TaskReviewStatus.valueOf(doc.getString("reviewStatus") ?: "ASSIGNED") }.getOrDefault(TaskReviewStatus.ASSIGNED),
                        updatedAtMillis = (doc.get("updatedAtMillis") as? Number)?.toLong() ?: System.currentTimeMillis()
                    )
                }.sortedByDescending { it.updatedAtMillis }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is kotlinx.coroutines.CancellationException) throw error
                if (auth.currentUser != null) {
                    com.example.data.handleFirestoreError(firestoreError ?: error, com.example.data.OperationType.LIST, "staff_tasks")
                }
                emit(emptyList())
            }

    fun observeSubmissions(): Flow<List<ContentSubmissionRecord>> =
        db.collection("staff_submissions")
            .snapshots()
            .map { snap ->
                snap.documents.map { doc ->
                    ContentSubmissionRecord(
                        submissionId = doc.getString("submissionId") ?: doc.id,
                        staffId = doc.getString("staffId") ?: "",
                        staffName = doc.getString("staffName") ?: "",
                        contentTitle = doc.getString("contentTitle") ?: "",
                        contentType = runCatching { ContentSubmissionType.valueOf(doc.getString("contentType") ?: "MOVIE") }.getOrDefault(ContentSubmissionType.MOVIE),
                        description = doc.getString("description") ?: "",
                        genre = doc.getString("genre") ?: "Horror",
                        posterUrl = doc.getString("posterUrl") ?: "",
                        thumbnailUrl = doc.getString("thumbnailUrl") ?: "",
                        releaseYear = doc.getString("releaseYear") ?: "2026",
                        castInfo = doc.getString("castInfo") ?: "",
                        runtimeMinutes = (doc.get("runtimeMinutes") as? Number)?.toInt() ?: 120,
                        seasonEpisodeInfo = doc.getString("seasonEpisodeInfo") ?: "Season 1, Episode 1",
                        sourceInfo = doc.getString("sourceInfo") ?: "",
                        reviewStatus = runCatching { ContentSubmissionStatus.valueOf(doc.getString("reviewStatus") ?: "SUBMITTED") }.getOrDefault(ContentSubmissionStatus.SUBMITTED),
                        managerComment = doc.getString("managerComment") ?: "",
                        createdAtMillis = (doc.get("createdAtMillis") as? Number)?.toLong() ?: System.currentTimeMillis()
                    )
                }.sortedByDescending { it.createdAtMillis }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is kotlinx.coroutines.CancellationException) throw error
                if (auth.currentUser != null) {
                    com.example.data.handleFirestoreError(firestoreError ?: error, com.example.data.OperationType.LIST, "staff_submissions")
                }
                emit(emptyList())
            }

    fun observeSupportTickets(): Flow<List<SupportTicketRecord>> =
        db.collection("staff_tickets")
            .snapshots()
            .map { snap ->
                snap.documents.map { doc ->
                    SupportTicketRecord(
                        ticketId = doc.getString("ticketId") ?: doc.id,
                        userId = doc.getString("userId") ?: "",
                        userName = doc.getString("userName") ?: "",
                        category = runCatching { TicketCategory.valueOf(doc.getString("category") ?: "GENERAL") }.getOrDefault(TicketCategory.GENERAL),
                        subject = doc.getString("subject") ?: "",
                        message = doc.getString("message") ?: "",
                        status = runCatching { TicketStatus.valueOf(doc.getString("status") ?: "NEW") }.getOrDefault(TicketStatus.NEW),
                        assignedStaffId = doc.getString("assignedStaffId") ?: "",
                        adminNote = doc.getString("adminNote") ?: "",
                        createdAtMillis = (doc.get("createdAtMillis") as? Number)?.toLong() ?: System.currentTimeMillis()
                    )
                }.sortedByDescending { it.createdAtMillis }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is kotlinx.coroutines.CancellationException) throw error
                if (auth.currentUser != null) {
                    com.example.data.handleFirestoreError(firestoreError ?: error, com.example.data.OperationType.LIST, "staff_tickets")
                }
                emit(emptyList())
            }

    fun observeAttendance(): Flow<List<AttendanceRecord>> =
        db.collection("staff_attendance")
            .snapshots()
            .map { snap ->
                snap.documents.map { doc ->
                    AttendanceRecord(
                        attendanceId = doc.getString("attendanceId") ?: doc.id,
                        staffId = doc.getString("staffId") ?: "",
                        staffName = doc.getString("staffName") ?: "",
                        dateLabel = doc.getString("dateLabel") ?: "Today",
                        checkInTime = doc.getString("checkInTime") ?: "04:00 PM",
                        checkOutTime = doc.getString("checkOutTime") ?: "08:00 PM",
                        status = runCatching { AttendanceStatus.valueOf(doc.getString("status") ?: "PRESENT") }.getOrDefault(AttendanceStatus.PRESENT),
                        hoursWorked = (doc.get("hoursWorked") as? Number)?.toDouble() ?: 4.0
                    )
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is kotlinx.coroutines.CancellationException) throw error
                if (auth.currentUser != null) {
                    com.example.data.handleFirestoreError(firestoreError ?: error, com.example.data.OperationType.LIST, "staff_attendance")
                }
                emit(emptyList())
            }

    fun observeSalaries(): Flow<List<WeeklySalaryRecord>> =
        db.collection("staff_salaries")
            .snapshots()
            .map { snap ->
                snap.documents.map { doc ->
                    WeeklySalaryRecord(
                        salaryId = doc.getString("salaryId") ?: doc.id,
                        staffId = doc.getString("staffId") ?: "",
                        staffName = doc.getString("staffName") ?: "",
                        periodLabel = doc.getString("periodLabel") ?: "Week 1",
                        approvedAmountBdt = (doc.get("approvedAmountBdt") as? Number)?.toDouble() ?: 3500.0,
                        paymentMethod = doc.getString("paymentMethod") ?: "Direct Transfer",
                        transactionId = doc.getString("transactionId") ?: "",
                        paymentStatus = runCatching { SalaryPaymentStatus.valueOf(doc.getString("paymentStatus") ?: "PENDING") }.getOrDefault(SalaryPaymentStatus.PENDING),
                        managerRecommended = doc.getBoolean("managerRecommended") ?: true,
                        paymentDateMillis = (doc.get("paymentDateMillis") as? Number)?.toLong()
                    )
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is kotlinx.coroutines.CancellationException) throw error
                if (auth.currentUser != null) {
                    com.example.data.handleFirestoreError(firestoreError ?: error, com.example.data.OperationType.LIST, "staff_salaries")
                }
                emit(emptyList())
            }

    fun observeAuditLogs(): Flow<List<StaffAuditLog>> =
        db.collection("staff_audit_logs")
            .snapshots()
            .map { snap ->
                snap.documents.map { doc ->
                    StaffAuditLog(
                        logId = doc.getString("logId") ?: doc.id,
                        actorId = doc.getString("actorId") ?: "",
                        actorName = doc.getString("actorName") ?: "",
                        action = doc.getString("action") ?: "",
                        details = doc.getString("details") ?: "",
                        timestampMillis = (doc.get("timestampMillis") as? Number)?.toLong() ?: System.currentTimeMillis()
                    )
                }.sortedByDescending { it.timestampMillis }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is kotlinx.coroutines.CancellationException) throw error
                if (auth.currentUser != null) {
                    com.example.data.handleFirestoreError(firestoreError ?: error, com.example.data.OperationType.LIST, "staff_audit_logs")
                }
                emit(emptyList())
            }

    suspend fun saveTask(task: StaffTask): Result<Unit> {
        var path = "staff_tasks"
        return try {
            val uid = requireUserId()
            val id = sanitizeId(task.taskId.ifBlank { db.collection("staff_tasks").document().id }, "task")
            path = "staff_tasks/$id"
            val docRef = db.collection("staff_tasks").document(id)
            val now = FieldValue.serverTimestamp()
            val existing = docRef.get().await()
            val payload = mutableMapOf<String, Any>(
                "taskId" to id,
                "title" to task.title.trim().take(200),
                "assignedStaffId" to task.assignedStaffId.trim().take(128),
                "assignedStaffName" to task.assignedStaffName.trim().take(120),
                "description" to task.description.trim().take(2000),
                "startDate" to task.startDate.trim().take(40),
                "deadline" to task.deadline.trim().take(40),
                "priority" to task.priority.name,
                "targetQuantity" to task.targetQuantity.coerceIn(1, 1000),
                "submittedQuantity" to task.submittedQuantity.coerceAtLeast(0),
                "proofAttachmentUrl" to task.proofAttachmentUrl.trim().take(1000),
                "reviewStatus" to task.reviewStatus.name,
                "actorUid" to uid,
                "updatedAtMillis" to System.currentTimeMillis(),
                "updatedAt" to now
            )
            if (existing.exists()) {
                docRef.update(payload).await()
            } else {
                payload["createdAt"] = now
                docRef.set(payload).await()
            }
            logAudit("ASSIGN_TASK", "Task '${task.title}' assigned to ${task.assignedStaffName}")
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.data.handleFirestoreError(e, com.example.data.OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitContent(sub: ContentSubmissionRecord): Result<Unit> {
        var path = "staff_submissions"
        return try {
            val uid = requireUserId()
            val id = sanitizeId(sub.submissionId.ifBlank { db.collection("staff_submissions").document().id }, "sub")
            path = "staff_submissions/$id"
            val now = FieldValue.serverTimestamp()
            val payload = mapOf(
                "submissionId" to id,
                "staffId" to sub.staffId.trim().take(128),
                "staffName" to sub.staffName.trim().take(120),
                "actorUid" to uid,
                "contentTitle" to sub.contentTitle.trim().take(200),
                "contentType" to sub.contentType.name,
                "description" to sub.description.trim().take(4000),
                "genre" to sub.genre.trim().take(60),
                "posterUrl" to sub.posterUrl.trim().take(1000),
                "thumbnailUrl" to sub.thumbnailUrl.trim().take(1000),
                "releaseYear" to sub.releaseYear.trim().take(20),
                "castInfo" to sub.castInfo.trim().take(500),
                "runtimeMinutes" to sub.runtimeMinutes.coerceIn(1, 10000),
                "seasonEpisodeInfo" to sub.seasonEpisodeInfo.trim().take(120),
                "sourceInfo" to sub.sourceInfo.trim().take(500),
                "reviewStatus" to sub.reviewStatus.name,
                "managerComment" to sub.managerComment.trim().take(1000),
                "createdAtMillis" to System.currentTimeMillis(),
                "createdAt" to now,
                "updatedAt" to now
            )
            db.collection("staff_submissions").document(id).set(payload).await()
            logAudit("SUBMIT_CONTENT", "Staff ${sub.staffName} submitted content '${sub.contentTitle}'")
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.data.handleFirestoreError(e, com.example.data.OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSubmissionStatus(subId: String, status: ContentSubmissionStatus, comment: String): Result<Unit> {
        val cleanId = sanitizeId(subId, "sub")
        val path = "staff_submissions/$cleanId"
        return try {
            val uid = requireUserId()
            db.collection("staff_submissions").document(cleanId).update(
                mapOf(
                    "reviewStatus" to status.name,
                    "managerComment" to comment.trim().take(1000),
                    "reviewedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit("UPDATE_SUBMISSION", "Submission $cleanId updated to $status ($comment)")
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.data.handleFirestoreError(e, com.example.data.OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun checkInAttendance(staffId: String, staffName: String): Result<Unit> {
        var path = "staff_attendance"
        return try {
            val uid = requireUserId()
            val cleanStaffId = sanitizeId(staffId, "staff")
            val id = "att_${cleanStaffId}_${System.currentTimeMillis()}"
            path = "staff_attendance/$id"
            val now = FieldValue.serverTimestamp()
            val payload = mapOf(
                "attendanceId" to id,
                "staffId" to cleanStaffId,
                "staffName" to staffName.trim().take(120),
                "actorUid" to uid,
                "dateLabel" to "Today",
                "checkInTime" to "04:12 PM",
                "checkOutTime" to "Active",
                "status" to AttendanceStatus.PRESENT.name,
                "hoursWorked" to 4.0,
                "createdAt" to now,
                "updatedAt" to now
            )
            db.collection("staff_attendance").document(id).set(payload).await()
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.data.handleFirestoreError(e, com.example.data.OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun paySalary(
        salaryId: String,
        staffId: String,
        staffName: String,
        amountBdt: Double,
        trxId: String
    ): Result<Unit> {
        val cleanSalaryId = sanitizeId(salaryId, "sal")
        val path = "staff_salaries/$cleanSalaryId"
        return try {
            requireUserId()
            val cleanTrx = trxId.trim().take(120)
            require(cleanTrx.isNotEmpty()) { "Payment Reference ID is required." }
            val docRef = db.collection("staff_salaries").document(cleanSalaryId)
            val now = FieldValue.serverTimestamp()
            val paidMillis = System.currentTimeMillis()
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "paymentStatus" to SalaryPaymentStatus.PAID.name,
                        "transactionId" to cleanTrx,
                        "paymentDateMillis" to paidMillis,
                        "updatedAt" to now
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "salaryId" to cleanSalaryId,
                        "staffId" to sanitizeId(staffId, "staff"),
                        "staffName" to staffName.trim().take(120),
                        "periodLabel" to "Week 1",
                        "approvedAmountBdt" to amountBdt.coerceAtLeast(0.0),
                        "paymentMethod" to "Direct Transfer",
                        "transactionId" to cleanTrx,
                        "paymentStatus" to SalaryPaymentStatus.PAID.name,
                        "managerRecommended" to true,
                        "paymentDateMillis" to paidMillis,
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                ).await()
            }
            logAudit("PAY_SALARY", "Owner paid salary $cleanSalaryId for $staffName via Direct Transfer (Ref: $cleanTrx)")
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.data.handleFirestoreError(e, com.example.data.OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun seedDefaultStaffRoster(): Result<Unit> {
        return try {
            requireUserId()
            val now = FieldValue.serverTimestamp()
            for (staff in seedDefaultStaffMembers()) {
                val docRef = db.collection("staff_members").document(staff.staffId)
                val existing = docRef.get().await()
                val payload = mutableMapOf<String, Any>(
                    "staffId" to staff.staffId,
                    "name" to staff.name,
                    "email" to staff.email,
                    "role" to staff.role.name,
                    "gender" to staff.gender.name,
                    "workingHours" to staff.workingHours,
                    "active" to staff.active,
                    "weeklySalaryAmount" to staff.weeklySalaryAmount,
                    "updatedAt" to now
                )
                if (existing.exists()) {
                    docRef.update(payload).await()
                } else {
                    payload["createdAt"] = now
                    docRef.set(payload).await()
                }
            }
            logAudit("SEED_STAFF_ROSTER", "Owner synced 5 official GUDDI part-time staff accounts to Firestore")
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.data.handleFirestoreError(e, com.example.data.OperationType.WRITE, "staff_members")
            Result.failure(e)
        }
    }

    suspend fun saveSupportTicket(ticket: SupportTicketRecord): Result<Unit> {
        var path = "staff_tickets"
        return try {
            val uid = requireUserId()
            val id = sanitizeId(ticket.ticketId.ifBlank { db.collection("staff_tickets").document().id }, "tkt")
            path = "staff_tickets/$id"
            val docRef = db.collection("staff_tickets").document(id)
            val now = FieldValue.serverTimestamp()
            val existing = docRef.get().await()
            val payload = mutableMapOf<String, Any>(
                "ticketId" to id,
                "userId" to ticket.userId.ifBlank { uid }.trim().take(128),
                "userName" to ticket.userName.ifBlank { "GUDDI User" }.trim().take(120),
                "category" to ticket.category.name,
                "subject" to ticket.subject.trim().take(200),
                "message" to ticket.message.trim().take(4000),
                "status" to ticket.status.name,
                "assignedStaffId" to ticket.assignedStaffId.trim().take(128),
                "adminNote" to ticket.adminNote.trim().take(1000),
                "createdAtMillis" to ticket.createdAtMillis,
                "updatedAt" to now
            )
            if (existing.exists()) {
                docRef.update(payload).await()
            } else {
                payload["createdAt"] = now
                docRef.set(payload).await()
            }
            logAudit("CREATE_SUPPORT_TICKET", "Support ticket $id (${ticket.subject.take(60)}) saved")
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.data.handleFirestoreError(e, com.example.data.OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTicketStatus(
        ticketId: String,
        status: TicketStatus,
        assignedStaffId: String,
        adminNote: String
    ): Result<Unit> {
        val cleanId = sanitizeId(ticketId, "tkt")
        val path = "staff_tickets/$cleanId"
        return try {
            requireUserId()
            db.collection("staff_tickets").document(cleanId).update(
                mapOf(
                    "status" to status.name,
                    "assignedStaffId" to assignedStaffId.trim().take(128),
                    "adminNote" to adminNote.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit("UPDATE_SUPPORT_TICKET", "Ticket $cleanId updated to ${status.name}")
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.data.handleFirestoreError(e, com.example.data.OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun logAudit(action: String, details: String) {
        val user = auth.currentUser ?: return
        val id = db.collection("staff_audit_logs").document().id
        val payload = mapOf(
            "logId" to id,
            "actorId" to user.uid,
            "actorName" to (user.email ?: user.uid).take(160),
            "action" to action.trim().take(80),
            "details" to details.trim().take(1000),
            "timestampMillis" to System.currentTimeMillis(),
            "createdAt" to FieldValue.serverTimestamp()
        )
        try {
            db.collection("staff_audit_logs").document(id).set(payload).await()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.data.handleFirestoreError(e, com.example.data.OperationType.CREATE, "staff_audit_logs/$id")
        }
    }
}
