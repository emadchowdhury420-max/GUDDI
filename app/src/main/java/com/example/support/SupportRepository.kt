package com.example.support

import android.content.Context
import android.util.Log
import com.example.data.FirestoreProvider
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SupportRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in to submit or view support tickets.")
    }

    fun observeMyTickets(userId: String): Flow<List<SupportTicketRecord>> {
        if (userId.isBlank() || userId == "guest_viewer" || auth.currentUser?.uid != userId) {
            return flowOf(emptyList())
        }
        return db.collection("support_tickets")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { docToTicket(it) }
                    .sortedByDescending { maxOf(it.updatedAtMillis, it.createdAtMillis) }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "support_tickets")
                }
                emit(emptyList())
            }
    }

    fun observeTicketMessages(ticketId: String, ticketOwnerId: String): Flow<List<SupportMessageRecord>> {
        if (ticketId.isBlank() || ticketOwnerId.isBlank() || ticketOwnerId == "guest_viewer" || auth.currentUser == null) {
            return flowOf(emptyList())
        }
        return db.collection("support_messages")
            .whereEqualTo("ticketId", ticketId)
            .whereEqualTo("ticketOwnerId", ticketOwnerId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { docToMessage(it) }
                    .sortedBy { it.createdAtMillis }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == ticketOwnerId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "support_messages")
                }
                emit(emptyList())
            }
    }

    fun observeTicketAttachments(ticketId: String, userId: String): Flow<List<SupportAttachmentRecord>> {
        if (ticketId.isBlank() || userId.isBlank() || userId == "guest_viewer" || auth.currentUser == null) {
            return flowOf(emptyList())
        }
        return db.collection("support_attachments")
            .whereEqualTo("ticketId", ticketId)
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { docToAttachment(it) }
                    .sortedBy { it.createdAtMillis }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "support_attachments")
                }
                emit(emptyList())
            }
    }

    fun observePublishedFaqs(): Flow<List<SupportFaqRecord>> =
        db.collection("support_faqs")
            .whereEqualTo("isPublished", true)
            .snapshots()
            .map { snapshot ->
                val remote = snapshot.documents.mapNotNull { docToFaq(it) }
                val mergedById = LinkedHashMap<String, SupportFaqRecord>()
                SupportDefaultFaqs.INITIAL_FAQS.forEach { mergedById[it.faqId] = it }
                remote.forEach { mergedById[it.faqId] = it }
                mergedById.values.sortedWith(compareBy<SupportFaqRecord> { it.displayOrder }.thenBy { it.question })
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.LIST, "support_faqs")
                emit(SupportDefaultFaqs.INITIAL_FAQS)
            }

    fun observeUserSupportNotifications(userId: String): Flow<List<SupportNotificationRecord>> {
        if (userId.isBlank() || userId == "guest_viewer" || auth.currentUser?.uid != userId) {
            return flowOf(emptyList())
        }
        return db.collection("support_notifications")
            .whereEqualTo("audience", "USER")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { docToNotification(it) }
                    .sortedByDescending { it.createdAtMillis }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "support_notifications")
                }
                emit(emptyList())
            }
    }

    suspend fun createTicket(
        userDisplayName: String,
        userContact: String,
        category: String,
        subject: String,
        description: String,
        attachment: EncodedSupportAttachment?
    ): Result<String> {
        var path = "support_tickets"
        return try {
            val uid = requireUserId()
            val cleanSubject = subject.trim().take(160)
            val cleanDescription = description.trim().take(4000)
            require(cleanSubject.isNotEmpty()) { "Please enter a ticket subject." }
            require(cleanDescription.isNotEmpty()) { "Please describe your issue or question." }

            val ticketId = TicketIdGenerator.generateSecureTicketId()
            path = "support_tickets/$ticketId"

            val safeName = userDisplayName.trim().ifBlank { "GUDDI User" }.take(120)
            val ticketPayload = mutableMapOf<String, Any>(
                "ticketId" to ticketId,
                "userId" to uid,
                "userDisplayName" to safeName,
                "userContact" to userContact.trim().take(160),
                "category" to category.trim().ifBlank { "General Inquiries" }.take(80),
                "subject" to cleanSubject,
                "description" to cleanDescription,
                "status" to SupportTicketStatus.OPEN.name,
                "hasAttachment" to (attachment != null),
                "attachmentCount" to if (attachment != null) 1 else 0,
                "lastMessagePreview" to cleanDescription.take(280),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("support_tickets").document(ticketId).set(ticketPayload).await()

            val msgRef = db.collection("support_messages").document()
            msgRef.set(
                mapOf(
                    "messageId" to msgRef.id,
                    "ticketId" to ticketId,
                    "ticketOwnerId" to uid,
                    "senderId" to uid,
                    "senderName" to safeName,
                    "senderRole" to "USER",
                    "body" to cleanDescription.take(3000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (attachment != null) {
                val attRef = db.collection("support_attachments").document()
                attRef.set(
                    mapOf(
                        "attachmentId" to attRef.id,
                        "ticketId" to ticketId,
                        "userId" to uid,
                        "fileName" to attachment.fileName.take(160),
                        "mimeType" to attachment.mimeType.take(80),
                        "byteSize" to attachment.byteSize,
                        "imageDataBase64" to attachment.base64Data,
                        "storagePath" to "support_attachments/$uid/$ticketId/${attRef.id}",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Deterministic user confirmation notification + admin arrival alert
            runCatching {
                val userNotifId = "tkt_user_$ticketId"
                db.collection("support_notifications").document(userNotifId).set(
                    mapOf(
                        "notificationId" to userNotifId,
                        "userId" to uid,
                        "ticketId" to ticketId,
                        "audience" to "USER",
                        "type" to "TICKET_SUBMITTED",
                        "title" to "Support Ticket Submitted ($ticketId)",
                        "message" to "Your request in '$category' has been received. Status: OPEN.",
                        "ticketStatus" to SupportTicketStatus.OPEN.name,
                        "isRead" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                val adminNotifId = "tkt_admin_$ticketId"
                db.collection("support_notifications").document(adminNotifId).set(
                    mapOf(
                        "notificationId" to adminNotifId,
                        "userId" to uid,
                        "ticketId" to ticketId,
                        "audience" to "ADMIN",
                        "type" to "ADMIN_NEW_TICKET",
                        "title" to "New Support Ticket: $ticketId",
                        "message" to "$safeName opened '$cleanSubject' ($category).",
                        "ticketStatus" to SupportTicketStatus.OPEN.name,
                        "isRead" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }.onFailure { err ->
                Log.w(TAG, "Support notifications skipped or failed", err)
            }

            Result.success(ticketId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendUserFollowUpMessage(
        ticket: SupportTicketRecord,
        senderName: String,
        body: String
    ): Result<Unit> {
        var path = "support_messages"
        return try {
            val uid = requireUserId()
            if (ticket.userId != uid) {
                return Result.failure(SecurityException("You can only reply to your own tickets."))
            }
            if (!ticket.status.allowsUserFollowUp) {
                return Result.failure(IllegalStateException("This ticket is ${ticket.status.label} and no longer accepts replies."))
            }
            val cleanBody = body.trim().take(3000)
            require(cleanBody.isNotEmpty()) { "Please write a message before sending." }

            val msgRef = db.collection("support_messages").document()
            path = "support_messages/${msgRef.id}"
            msgRef.set(
                mapOf(
                    "messageId" to msgRef.id,
                    "ticketId" to ticket.ticketId,
                    "ticketOwnerId" to uid,
                    "senderId" to uid,
                    "senderName" to senderName.trim().ifBlank { "GUDDI User" }.take(120),
                    "senderRole" to "USER",
                    "body" to cleanBody,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            db.collection("support_tickets").document(ticket.ticketId)
                .update(
                    mapOf(
                        "lastMessagePreview" to cleanBody.take(280),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String) {
        if (notificationId.isBlank() || auth.currentUser == null) return
        try {
            db.collection("support_notifications").document(notificationId)
                .update(
                    mapOf(
                        "isRead" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Unable to mark support notification read", e)
        }
    }

    companion object {
        private const val TAG = "SupportRepository"

        fun docToTicket(doc: DocumentSnapshot): SupportTicketRecord? {
            val tid = doc.getString("ticketId")?.ifBlank { doc.id } ?: doc.id
            val subject = doc.getString("subject") ?: return null
            val createdTs = doc.get("createdAt") as? Timestamp
            val updatedTs = doc.get("updatedAt") as? Timestamp
            return SupportTicketRecord(
                ticketId = tid,
                userId = doc.getString("userId") ?: "",
                userDisplayName = doc.getString("userDisplayName") ?: "GUDDI User",
                userContact = doc.getString("userContact") ?: "",
                category = doc.getString("category") ?: "General Inquiries",
                subject = subject,
                description = doc.getString("description") ?: "",
                status = SupportTicketStatus.fromRaw(doc.getString("status")),
                hasAttachment = doc.getBoolean("hasAttachment") ?: false,
                attachmentCount = (doc.get("attachmentCount") as? Number)?.toInt() ?: 0,
                assignedStaffEmail = doc.getString("assignedStaffEmail") ?: "",
                assignedStaffName = doc.getString("assignedStaffName") ?: "",
                lastMessagePreview = doc.getString("lastMessagePreview") ?: "",
                createdAtMillis = createdTs?.toDate()?.time ?: 0L,
                updatedAtMillis = updatedTs?.toDate()?.time ?: 0L
            )
        }

        fun docToMessage(doc: DocumentSnapshot): SupportMessageRecord? {
            val body = doc.getString("body") ?: return null
            val ts = doc.get("createdAt") as? Timestamp
            return SupportMessageRecord(
                messageId = doc.getString("messageId")?.ifBlank { doc.id } ?: doc.id,
                ticketId = doc.getString("ticketId") ?: "",
                ticketOwnerId = doc.getString("ticketOwnerId") ?: "",
                senderId = doc.getString("senderId") ?: "",
                senderName = doc.getString("senderName") ?: "Support",
                senderRole = doc.getString("senderRole") ?: "USER",
                body = body,
                createdAtMillis = ts?.toDate()?.time ?: System.currentTimeMillis()
            )
        }

        fun docToAttachment(doc: DocumentSnapshot): SupportAttachmentRecord? {
            val ticketId = doc.getString("ticketId") ?: return null
            val ts = doc.get("createdAt") as? Timestamp
            return SupportAttachmentRecord(
                attachmentId = doc.getString("attachmentId")?.ifBlank { doc.id } ?: doc.id,
                ticketId = ticketId,
                userId = doc.getString("userId") ?: "",
                fileName = doc.getString("fileName") ?: "screenshot.jpg",
                mimeType = doc.getString("mimeType") ?: "image/jpeg",
                byteSize = (doc.get("byteSize") as? Number)?.toInt() ?: 0,
                imageDataBase64 = doc.getString("imageDataBase64") ?: "",
                storagePath = doc.getString("storagePath") ?: "",
                createdAtMillis = ts?.toDate()?.time ?: 0L
            )
        }

        fun docToInternalNote(doc: DocumentSnapshot): SupportInternalNoteRecord? {
            val text = doc.getString("noteText") ?: return null
            val ts = doc.get("createdAt") as? Timestamp
            return SupportInternalNoteRecord(
                noteId = doc.getString("noteId")?.ifBlank { doc.id } ?: doc.id,
                ticketId = doc.getString("ticketId") ?: "",
                adminId = doc.getString("adminId") ?: "",
                adminEmail = doc.getString("adminEmail") ?: "Admin",
                noteText = text,
                createdAtMillis = ts?.toDate()?.time ?: System.currentTimeMillis()
            )
        }

        fun docToFaq(doc: DocumentSnapshot): SupportFaqRecord? {
            val question = doc.getString("question") ?: return null
            val answer = doc.getString("answer") ?: return null
            val cTs = doc.get("createdAt") as? Timestamp
            val uTs = doc.get("updatedAt") as? Timestamp
            return SupportFaqRecord(
                faqId = doc.getString("faqId")?.ifBlank { doc.id } ?: doc.id,
                category = doc.getString("category") ?: "General Inquiries",
                question = question,
                answer = answer,
                displayOrder = (doc.get("displayOrder") as? Number)?.toInt() ?: 99,
                isPublished = doc.getBoolean("isPublished") ?: true,
                createdAtMillis = cTs?.toDate()?.time ?: 0L,
                updatedAtMillis = uTs?.toDate()?.time ?: 0L
            )
        }

        fun docToNotification(doc: DocumentSnapshot): SupportNotificationRecord? {
            val title = doc.getString("title") ?: return null
            val ts = (doc.get("updatedAt") as? Timestamp) ?: (doc.get("createdAt") as? Timestamp)
            return SupportNotificationRecord(
                notificationId = doc.getString("notificationId")?.ifBlank { doc.id } ?: doc.id,
                userId = doc.getString("userId") ?: "",
                ticketId = doc.getString("ticketId") ?: "",
                audience = doc.getString("audience") ?: "USER",
                type = doc.getString("type") ?: "TICKET_SUBMITTED",
                title = title,
                message = doc.getString("message") ?: "",
                ticketStatus = doc.getString("ticketStatus") ?: "",
                isRead = doc.getBoolean("isRead") ?: false,
                createdAtMillis = ts?.toDate()?.time ?: 0L
            )
        }
    }
}
