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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class SupportRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val appContext: Context? = null
) {
    constructor(context: Context) : this(
        db = FirestoreProvider.getDatabase(context),
        auth = FirebaseAuth.getInstance(),
        appContext = context.applicationContext
    )

    private val localPrefs by lazy {
        appContext?.applicationContext?.getSharedPreferences("guddi_support_local_cache", Context.MODE_PRIVATE)
    }
    private val localCacheTrigger = MutableStateFlow(0L)

    private fun resolveActiveUserId(requesterUserId: String = ""): String {
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }?.let { return it }
        val candidate = requesterUserId.trim()
        if (isValidGuestSupportId(candidate)) {
            return candidate
        }
        appContext?.let {
            val stored = SupportClientIdStore(it).getOrCreateClientId()
            if (isValidGuestSupportId(stored)) return stored
        }
        throw IllegalStateException("Unable to establish support session ID.")
    }

    private fun isAuthorizedSupportIdentity(userId: String): Boolean {
        if (userId.isBlank() || userId == "guest_viewer") return false
        return auth.currentUser?.uid == userId || isValidGuestSupportId(userId)
    }

    fun observeMyTickets(userId: String): Flow<List<SupportTicketRecord>> {
        if (!isAuthorizedSupportIdentity(userId)) {
            return flowOf(emptyList())
        }
        val remoteFlow = db.collection("support_tickets")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { docToTicket(it) }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Support tickets listener fallback for $userId: ${(firestoreError ?: error).message}")
                emit(emptyList())
            }

        return combine(remoteFlow, localCacheTrigger) { remoteTickets, _ ->
            val merged = LinkedHashMap<String, SupportTicketRecord>()
            loadLocalTickets(userId).forEach { merged[it.ticketId] = it }
            remoteTickets.forEach { merged[it.ticketId] = it }
            merged.values.sortedByDescending { maxOf(it.updatedAtMillis, it.createdAtMillis) }
        }
    }

    fun observeTicketMessages(ticketId: String, ticketOwnerId: String): Flow<List<SupportMessageRecord>> {
        if (ticketId.isBlank() || !isAuthorizedSupportIdentity(ticketOwnerId)) {
            return flowOf(emptyList())
        }
        val remoteFlow = db.collection("support_messages")
            .whereEqualTo("ticketId", ticketId)
            .whereEqualTo("ticketOwnerId", ticketOwnerId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { docToMessage(it) }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Support messages listener fallback for $ticketId: ${(firestoreError ?: error).message}")
                emit(emptyList())
            }

        return combine(remoteFlow, localCacheTrigger) { remoteMessages, _ ->
            val merged = LinkedHashMap<String, SupportMessageRecord>()
            loadLocalMessages(ticketId, ticketOwnerId).forEach { merged[it.messageId] = it }
            remoteMessages.forEach { merged[it.messageId] = it }
            merged.values.sortedBy { it.createdAtMillis }
        }
    }

    fun observeTicketAttachments(ticketId: String, userId: String): Flow<List<SupportAttachmentRecord>> {
        if (ticketId.isBlank() || !isAuthorizedSupportIdentity(userId)) {
            return flowOf(emptyList())
        }
        val remoteFlow = db.collection("support_attachments")
            .whereEqualTo("ticketId", ticketId)
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { docToAttachment(it) }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Support attachments listener fallback for $ticketId: ${(firestoreError ?: error).message}")
                emit(emptyList())
            }

        return combine(remoteFlow, localCacheTrigger) { remoteAtts, _ ->
            val merged = LinkedHashMap<String, SupportAttachmentRecord>()
            loadLocalAttachments(ticketId, userId).forEach { merged[it.attachmentId] = it }
            remoteAtts.forEach { merged[it.attachmentId] = it }
            merged.values.sortedBy { it.createdAtMillis }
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
        if (!isAuthorizedSupportIdentity(userId)) {
            return flowOf(emptyList())
        }
        val remoteFlow = db.collection("support_notifications")
            .whereEqualTo("audience", "USER")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { docToNotification(it) }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Support notifications listener fallback for $userId: ${(firestoreError ?: error).message}")
                emit(emptyList())
            }

        return combine(remoteFlow, localCacheTrigger) { remoteNotifs, _ ->
            val merged = LinkedHashMap<String, SupportNotificationRecord>()
            loadLocalNotifications(userId).forEach { merged[it.notificationId] = it }
            remoteNotifs.forEach { merged[it.notificationId] = it }
            merged.values.sortedByDescending { it.createdAtMillis }
        }
    }

    suspend fun createTicket(
        userDisplayName: String,
        userContact: String,
        category: String,
        subject: String,
        description: String,
        attachment: EncodedSupportAttachment?,
        requesterUserId: String = ""
    ): Result<String> {
        var path = "support_tickets"
        return try {
            val uid = resolveActiveUserId(requesterUserId)
            val cleanSubject = subject.trim().take(160)
            val cleanDescription = description.trim().take(4000)
            require(cleanSubject.isNotEmpty()) { "Please enter a ticket subject." }
            require(cleanDescription.isNotEmpty()) { "Please describe your issue or question." }

            val now = System.currentTimeMillis()
            val ticketId = TicketIdGenerator.generateSecureTicketId(now)
            path = "support_tickets/$ticketId"

            val safeName = userDisplayName.trim().ifBlank { "GUDDI Viewer" }.take(120)
            val safeContact = userContact.trim().take(160)
            val safeCategory = category.trim().ifBlank { "General Inquiries" }.take(80)

            val localTicket = SupportTicketRecord(
                ticketId = ticketId,
                userId = uid,
                userDisplayName = safeName,
                userContact = safeContact,
                category = safeCategory,
                subject = cleanSubject,
                description = cleanDescription,
                status = SupportTicketStatus.OPEN,
                hasAttachment = attachment != null,
                attachmentCount = if (attachment != null) 1 else 0,
                lastMessagePreview = cleanDescription.take(280),
                createdAtMillis = now,
                updatedAtMillis = now
            )
            val msgId = "msg_${ticketId}_1"
            val localMessage = SupportMessageRecord(
                messageId = msgId,
                ticketId = ticketId,
                ticketOwnerId = uid,
                senderId = uid,
                senderName = safeName,
                senderRole = "USER",
                body = cleanDescription.take(3000),
                createdAtMillis = now
            )
            val attId = "att_${ticketId}_1"
            val localAttachment = attachment?.let {
                SupportAttachmentRecord(
                    attachmentId = attId,
                    ticketId = ticketId,
                    userId = uid,
                    fileName = it.fileName.take(160),
                    mimeType = it.mimeType.take(80),
                    byteSize = it.byteSize,
                    imageDataBase64 = it.base64Data,
                    storagePath = "support_attachments/$uid/$ticketId/$attId",
                    createdAtMillis = now
                )
            }
            val userNotifId = "tkt_user_$ticketId"
            val localUserNotif = SupportNotificationRecord(
                notificationId = userNotifId,
                userId = uid,
                ticketId = ticketId,
                audience = "USER",
                type = "TICKET_SUBMITTED",
                title = "Support Ticket Submitted ($ticketId)",
                message = "Your request in '$safeCategory' has been received. Status: OPEN.",
                ticketStatus = SupportTicketStatus.OPEN.name,
                isRead = false,
                createdAtMillis = now
            )

            // Save locally immediately so ticket history and conversation always render even offline
            saveLocalTicketBundle(localTicket, localMessage, localAttachment, localUserNotif)

            try {
                val ticketPayload = mutableMapOf<String, Any>(
                    "ticketId" to ticketId,
                    "userId" to uid,
                    "userDisplayName" to safeName,
                    "userContact" to safeContact,
                    "category" to safeCategory,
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

                db.collection("support_messages").document(msgId).set(
                    mapOf(
                        "messageId" to msgId,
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
                    db.collection("support_attachments").document(attId).set(
                        mapOf(
                            "attachmentId" to attId,
                            "ticketId" to ticketId,
                            "userId" to uid,
                            "fileName" to attachment.fileName.take(160),
                            "mimeType" to attachment.mimeType.take(80),
                            "byteSize" to attachment.byteSize,
                            "imageDataBase64" to attachment.base64Data,
                            "storagePath" to "support_attachments/$uid/$ticketId/$attId",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }

                runCatching {
                    db.collection("support_notifications").document(userNotifId).set(
                        mapOf(
                            "notificationId" to userNotifId,
                            "userId" to uid,
                            "ticketId" to ticketId,
                            "audience" to "USER",
                            "type" to "TICKET_SUBMITTED",
                            "title" to "Support Ticket Submitted ($ticketId)",
                            "message" to "Your request in '$safeCategory' has been received. Status: OPEN.",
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
                            "message" to "$safeName opened '$cleanSubject' ($safeCategory).",
                            "ticketStatus" to SupportTicketStatus.OPEN.name,
                            "isRead" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }.onFailure { err ->
                    Log.w(TAG, "Support notifications skipped or failed", err)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (localPrefs == null) {
                    throw e
                }
                Log.w(TAG, "Saved ticket $ticketId locally; remote sync deferred: ${e.message}")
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
        body: String,
        requesterUserId: String = ""
    ): Result<Unit> {
        var path = "support_messages"
        return try {
            val uid = resolveActiveUserId(requesterUserId.ifBlank { ticket.userId })
            if (ticket.userId != uid) {
                return Result.failure(SecurityException("You can only reply to your own tickets."))
            }
            if (!ticket.status.allowsUserFollowUp) {
                return Result.failure(IllegalStateException("This ticket is ${ticket.status.label} and no longer accepts replies."))
            }
            val cleanBody = body.trim().take(3000)
            require(cleanBody.isNotEmpty()) { "Please write a message before sending." }

            val now = System.currentTimeMillis()
            val safeSender = senderName.trim().ifBlank { "GUDDI Viewer" }.take(120)
            val msgId = "msg_${ticket.ticketId}_$now"
            val localMsg = SupportMessageRecord(
                messageId = msgId,
                ticketId = ticket.ticketId,
                ticketOwnerId = uid,
                senderId = uid,
                senderName = safeSender,
                senderRole = "USER",
                body = cleanBody,
                createdAtMillis = now
            )
            saveLocalFollowUp(ticket, localMsg)

            try {
                path = "support_messages/$msgId"
                db.collection("support_messages").document(msgId).set(
                    mapOf(
                        "messageId" to msgId,
                        "ticketId" to ticket.ticketId,
                        "ticketOwnerId" to uid,
                        "senderId" to uid,
                        "senderName" to safeSender,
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (localPrefs == null) {
                    throw e
                }
                Log.w(TAG, "Saved follow-up locally for ${ticket.ticketId}; remote sync deferred: ${e.message}")
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String, userId: String = "") {
        if (notificationId.isBlank()) return
        val resolvedUid = runCatching { resolveActiveUserId(userId) }.getOrNull()
        if (!resolvedUid.isNullOrBlank()) {
            markLocalNotificationRead(resolvedUid, notificationId)
        }
        if (auth.currentUser == null && !isValidGuestSupportId(resolvedUid ?: "")) return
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

    private fun saveLocalTicketBundle(
        ticket: SupportTicketRecord,
        message: SupportMessageRecord,
        attachment: SupportAttachmentRecord?,
        notification: SupportNotificationRecord
    ) {
        val prefs = localPrefs ?: return
        val ticketArr = loadJsonArray(prefs.getString(keyTickets(ticket.userId), null))
        ticketArr.put(JSONObject().apply {
            put("ticketId", ticket.ticketId)
            put("userId", ticket.userId)
            put("userDisplayName", ticket.userDisplayName)
            put("userContact", ticket.userContact)
            put("category", ticket.category)
            put("subject", ticket.subject)
            put("description", ticket.description)
            put("status", ticket.status.name)
            put("hasAttachment", ticket.hasAttachment)
            put("attachmentCount", ticket.attachmentCount)
            put("assignedStaffEmail", ticket.assignedStaffEmail)
            put("assignedStaffName", ticket.assignedStaffName)
            put("lastMessagePreview", ticket.lastMessagePreview)
            put("createdAtMillis", ticket.createdAtMillis)
            put("updatedAtMillis", ticket.updatedAtMillis)
        })

        val msgArr = loadJsonArray(prefs.getString(keyMessages(ticket.ticketId), null))
        msgArr.put(JSONObject().apply {
            put("messageId", message.messageId)
            put("ticketId", message.ticketId)
            put("ticketOwnerId", message.ticketOwnerId)
            put("senderId", message.senderId)
            put("senderName", message.senderName)
            put("senderRole", message.senderRole)
            put("body", message.body)
            put("createdAtMillis", message.createdAtMillis)
        })

        val editor = prefs.edit()
            .putString(keyTickets(ticket.userId), ticketArr.toString())
            .putString(keyMessages(ticket.ticketId), msgArr.toString())

        if (attachment != null) {
            val attArr = loadJsonArray(prefs.getString(keyAttachments(ticket.ticketId), null))
            attArr.put(JSONObject().apply {
                put("attachmentId", attachment.attachmentId)
                put("ticketId", attachment.ticketId)
                put("userId", attachment.userId)
                put("fileName", attachment.fileName)
                put("mimeType", attachment.mimeType)
                put("byteSize", attachment.byteSize)
                put("imageDataBase64", attachment.imageDataBase64)
                put("storagePath", attachment.storagePath)
                put("createdAtMillis", attachment.createdAtMillis)
            })
            editor.putString(keyAttachments(ticket.ticketId), attArr.toString())
        }

        val notifArr = loadJsonArray(prefs.getString(keyNotifications(ticket.userId), null))
        notifArr.put(JSONObject().apply {
            put("notificationId", notification.notificationId)
            put("userId", notification.userId)
            put("ticketId", notification.ticketId)
            put("audience", notification.audience)
            put("type", notification.type)
            put("title", notification.title)
            put("message", notification.message)
            put("ticketStatus", notification.ticketStatus)
            put("isRead", notification.isRead)
            put("createdAtMillis", notification.createdAtMillis)
        })
        editor.putString(keyNotifications(ticket.userId), notifArr.toString())
        editor.apply()
        localCacheTrigger.value = System.currentTimeMillis()
    }

    private fun saveLocalFollowUp(ticket: SupportTicketRecord, message: SupportMessageRecord) {
        val prefs = localPrefs ?: return
        val msgArr = loadJsonArray(prefs.getString(keyMessages(ticket.ticketId), null))
        msgArr.put(JSONObject().apply {
            put("messageId", message.messageId)
            put("ticketId", message.ticketId)
            put("ticketOwnerId", message.ticketOwnerId)
            put("senderId", message.senderId)
            put("senderName", message.senderName)
            put("senderRole", message.senderRole)
            put("body", message.body)
            put("createdAtMillis", message.createdAtMillis)
        })

        val ticketArr = loadJsonArray(prefs.getString(keyTickets(ticket.userId), null))
        for (i in 0 until ticketArr.length()) {
            val obj = ticketArr.optJSONObject(i) ?: continue
            if (obj.optString("ticketId") == ticket.ticketId) {
                obj.put("lastMessagePreview", message.body.take(280))
                obj.put("updatedAtMillis", message.createdAtMillis)
            }
        }
        prefs.edit()
            .putString(keyMessages(ticket.ticketId), msgArr.toString())
            .putString(keyTickets(ticket.userId), ticketArr.toString())
            .apply()
        localCacheTrigger.value = System.currentTimeMillis()
    }

    private fun markLocalNotificationRead(userId: String, notificationId: String) {
        val prefs = localPrefs ?: return
        val arr = loadJsonArray(prefs.getString(keyNotifications(userId), null))
        var changed = false
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (obj.optString("notificationId") == notificationId) {
                obj.put("isRead", true)
                changed = true
            }
        }
        if (changed) {
            prefs.edit().putString(keyNotifications(userId), arr.toString()).apply()
            localCacheTrigger.value = System.currentTimeMillis()
        }
    }

    private fun loadLocalTickets(userId: String): List<SupportTicketRecord> {
        val prefs = localPrefs ?: return emptyList()
        val arr = loadJsonArray(prefs.getString(keyTickets(userId), null))
        return (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val tid = obj.optString("ticketId")
            val subject = obj.optString("subject")
            if (tid.isBlank() || subject.isBlank()) return@mapNotNull null
            SupportTicketRecord(
                ticketId = tid,
                userId = obj.optString("userId", userId),
                userDisplayName = obj.optString("userDisplayName", "GUDDI Viewer"),
                userContact = obj.optString("userContact", ""),
                category = obj.optString("category", "General Inquiries"),
                subject = subject,
                description = obj.optString("description", ""),
                status = SupportTicketStatus.fromRaw(obj.optString("status")),
                hasAttachment = obj.optBoolean("hasAttachment", false),
                attachmentCount = obj.optInt("attachmentCount", 0),
                assignedStaffEmail = obj.optString("assignedStaffEmail", ""),
                assignedStaffName = obj.optString("assignedStaffName", ""),
                lastMessagePreview = obj.optString("lastMessagePreview", ""),
                createdAtMillis = obj.optLong("createdAtMillis", 0L),
                updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
            )
        }
    }

    private fun loadLocalMessages(ticketId: String, ownerId: String): List<SupportMessageRecord> {
        val prefs = localPrefs ?: return emptyList()
        val arr = loadJsonArray(prefs.getString(keyMessages(ticketId), null))
        return (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            if (obj.optString("ticketOwnerId") != ownerId) return@mapNotNull null
            val body = obj.optString("body")
            if (body.isBlank()) return@mapNotNull null
            SupportMessageRecord(
                messageId = obj.optString("messageId"),
                ticketId = ticketId,
                ticketOwnerId = ownerId,
                senderId = obj.optString("senderId"),
                senderName = obj.optString("senderName", "GUDDI Viewer"),
                senderRole = obj.optString("senderRole", "USER"),
                body = body,
                createdAtMillis = obj.optLong("createdAtMillis", 0L)
            )
        }
    }

    private fun loadLocalAttachments(ticketId: String, userId: String): List<SupportAttachmentRecord> {
        val prefs = localPrefs ?: return emptyList()
        val arr = loadJsonArray(prefs.getString(keyAttachments(ticketId), null))
        return (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            if (obj.optString("userId") != userId) return@mapNotNull null
            SupportAttachmentRecord(
                attachmentId = obj.optString("attachmentId"),
                ticketId = ticketId,
                userId = userId,
                fileName = obj.optString("fileName", "screenshot.jpg"),
                mimeType = obj.optString("mimeType", "image/jpeg"),
                byteSize = obj.optInt("byteSize", 0),
                imageDataBase64 = obj.optString("imageDataBase64", ""),
                storagePath = obj.optString("storagePath", ""),
                createdAtMillis = obj.optLong("createdAtMillis", 0L)
            )
        }
    }

    private fun loadLocalNotifications(userId: String): List<SupportNotificationRecord> {
        val prefs = localPrefs ?: return emptyList()
        val arr = loadJsonArray(prefs.getString(keyNotifications(userId), null))
        return (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val title = obj.optString("title")
            if (title.isBlank()) return@mapNotNull null
            SupportNotificationRecord(
                notificationId = obj.optString("notificationId"),
                userId = userId,
                ticketId = obj.optString("ticketId"),
                audience = obj.optString("audience", "USER"),
                type = obj.optString("type", "TICKET_SUBMITTED"),
                title = title,
                message = obj.optString("message", ""),
                ticketStatus = obj.optString("ticketStatus", ""),
                isRead = obj.optBoolean("isRead", false),
                createdAtMillis = obj.optLong("createdAtMillis", 0L)
            )
        }
    }

    private fun loadJsonArray(raw: String?): JSONArray {
        if (raw.isNullOrBlank()) return JSONArray()
        return runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
    }

    private fun keyTickets(userId: String) = "tickets_$userId"
    private fun keyMessages(ticketId: String) = "messages_$ticketId"
    private fun keyAttachments(ticketId: String) = "attachments_$ticketId"
    private fun keyNotifications(userId: String) = "notifications_$userId"

    companion object {
        private const val TAG = "SupportRepository"
        private val GUEST_SUPPORT_ID_REGEX = Regex("^guest_[A-Za-z0-9]{12,48}$")

        fun isValidGuestSupportId(userId: String): Boolean =
            GUEST_SUPPORT_ID_REGEX.matches(userId.trim())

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
