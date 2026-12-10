package com.example.staff

import android.content.Context
import com.example.data.FirestoreProvider
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class EmployeeApplicationRepository(
    val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User authentication required to submit application.")

    fun observeUserApplication(userId: String): Flow<EmployeeApplication?> {
        if (userId.isBlank() || userId == "guest_viewer" || auth.currentUser?.uid != userId) {
            return flowOf(null)
        }
        return db.collection("employee_applications")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { EmployeeApplication.fromSnapshot(it) }
                    .maxByOrNull { it.createdAt?.seconds ?: 0L }
            }
            .catch { e ->
                handleFirestoreError(e, OperationType.GET, "employee_applications")
                emit(null)
            }
    }

    fun observeAllApplications(): Flow<List<EmployeeApplication>> {
        if (auth.currentUser == null) {
            return flowOf(emptyList())
        }
        return db.collection("employee_applications")
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { EmployeeApplication.fromSnapshot(it) }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "employee_applications")
                emit(emptyList())
            }
    }

    suspend fun submitApplication(application: EmployeeApplication): Result<String> {
        return try {
            val uid = requireUserId()
            if (application.applicantName.isBlank()) {
                return Result.failure(IllegalArgumentException("Applicant name cannot be empty."))
            }
            if (application.phoneNumber.isBlank()) {
                return Result.failure(IllegalArgumentException("Phone number cannot be empty."))
            }
            if (application.address.isBlank()) {
                return Result.failure(IllegalArgumentException("Address cannot be empty."))
            }
            if (application.education.isBlank()) {
                return Result.failure(IllegalArgumentException("Education details cannot be empty."))
            }
            if (application.experienceNote.isBlank()) {
                return Result.failure(IllegalArgumentException("Experience or motivation details cannot be empty."))
            }
            if (application.nidFrontBase64.isBlank()) {
                return Result.failure(IllegalArgumentException("NID Front image is required for identity verification."))
            }
            if (application.nidBackBase64.isBlank()) {
                return Result.failure(IllegalArgumentException("NID Back image is required for identity verification."))
            }
            if (application.liveSelfieBase64.isBlank()) {
                return Result.failure(IllegalArgumentException("Live Selfie is required to ensure applicant authenticity."))
            }
            if (!application.consentAgreed) {
                return Result.failure(IllegalArgumentException("You must consent to identity verification and privacy policy."))
            }
            val validPosition = AvailableJobPosition.ALL_POSITIONS.find { it.role.name == application.appliedRoleId }
                ?: return Result.failure(IllegalArgumentException("Invalid job position selected."))

            val safeUidPrefix = uid.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(16).ifBlank { "user" }
            val docId = "app_${safeUidPrefix}_${System.currentTimeMillis()}"

            val docRef = db.collection("employee_applications").document(docId)
            val payload = application.copy(
                applicationId = docId,
                userId = uid,
                appliedRoleId = validPosition.role.name,
                appliedRoleTitle = validPosition.title,
                status = ApplicationStatus.PENDING,
                adminNotes = "",
                reviewedBy = ""
            ).toCreateMap()

            docRef.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "employee_applications")
            Result.failure(e)
        }
    }

    suspend fun approveApplication(application: EmployeeApplication, adminEmail: String): Result<Unit> {
        return try {
            val actorUid = requireUserId()
            val position = AvailableJobPosition.ALL_POSITIONS.find { it.role.name == application.appliedRoleId }
                ?: return Result.failure(IllegalArgumentException("Invalid position role: ${application.appliedRoleId}"))

            val now = FieldValue.serverTimestamp()

            // 1. Update application status to APPROVED
            val appDocRef = db.collection("employee_applications").document(application.applicationId)
            appDocRef.update(
                mapOf(
                    "status" to ApplicationStatus.APPROVED.name,
                    "reviewedBy" to adminEmail.take(160),
                    "reviewedAt" to now,
                    "updatedAt" to now
                )
            ).await()

            // 2. Automatically create/activate Staff Member record with exact approved role
            val safeUid = application.userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(12)
            val staffId = "staff_$safeUid"
            val staffDocRef = db.collection("staff_members").document(staffId)
            val existingStaff = staffDocRef.get().await()

            val staffPayload = mutableMapOf<String, Any>(
                "staffId" to staffId,
                "name" to application.applicantName.trim().take(120),
                "email" to application.userEmail.trim().take(160),
                "role" to position.role.name,
                "gender" to position.genderRequirement.name,
                "workingHours" to position.workingHours,
                "weeklySalaryAmount" to position.weeklySalaryBdt,
                "active" to true,
                "updatedAt" to now
            )
            if (existingStaff.exists()) {
                staffDocRef.update(staffPayload).await()
            } else {
                staffPayload["createdAt"] = now
                staffDocRef.set(staffPayload).await()
            }

            // 3. Log audit event (includes required createdAt timestamp)
            val logDocRef = db.collection("staff_audit_logs").document()
            logDocRef.set(
                mapOf(
                    "logId" to logDocRef.id,
                    "actorId" to actorUid,
                    "actorName" to adminEmail.take(160),
                    "action" to "APPROVE_EMPLOYEE_APPLICATION",
                    "details" to "Approved ${application.applicantName} as ${position.title} ($staffId). Staff account activated.".take(1000),
                    "timestampMillis" to System.currentTimeMillis(),
                    "createdAt" to now
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "employee_applications/${application.applicationId}")
            Result.failure(e)
        }
    }

    suspend fun rejectApplication(applicationId: String, adminNotes: String, adminEmail: String): Result<Unit> {
        return try {
            val actorUid = requireUserId()
            val now = FieldValue.serverTimestamp()
            val appDocRef = db.collection("employee_applications").document(applicationId)
            appDocRef.update(
                mapOf(
                    "status" to ApplicationStatus.REJECTED.name,
                    "adminNotes" to adminNotes.trim().take(500),
                    "reviewedBy" to adminEmail.take(160),
                    "reviewedAt" to now,
                    "updatedAt" to now
                )
            ).await()

            // Log audit event (includes required createdAt timestamp)
            val logDocRef = db.collection("staff_audit_logs").document()
            logDocRef.set(
                mapOf(
                    "logId" to logDocRef.id,
                    "actorId" to actorUid,
                    "actorName" to adminEmail.take(160),
                    "action" to "REJECT_EMPLOYEE_APPLICATION",
                    "details" to "Rejected application $applicationId. Notes: ${adminNotes.trim()}".take(1000),
                    "timestampMillis" to System.currentTimeMillis(),
                    "createdAt" to now
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "employee_applications/$applicationId")
            Result.failure(e)
        }
    }
}
