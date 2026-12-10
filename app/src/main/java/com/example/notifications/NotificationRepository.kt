package com.example.notifications

import android.content.Context
import android.util.Log
import com.example.data.FirestoreProvider
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

class NotificationRepository(
    private val firestore: FirebaseFirestore
) {
    constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

    companion object {
        private const val TAG = "NotificationRepo"
    }

    private fun hasSignedInSessionFor(userId: String): Boolean {
        if (userId.isBlank() || userId == "guest_viewer") return false
        return FirebaseAuth.getInstance().currentUser?.uid == userId
    }

    /**
     * Observes real-time notifications for the given authenticated user.
     */
    fun observeUserNotifications(userId: String): Flow<List<GuddiNotificationItem>> = callbackFlow {
        if (!hasSignedInSessionFor(userId)) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = firestore.collection("notifications")
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Error listening to notifications for $userId: ${error.message}")
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val list = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        val id = doc.id
                        val title = doc.getString("title").orEmpty()
                        val message = doc.getString("message").orEmpty()
                        val catStr = doc.getString("category")
                        val category = NotificationCategory.fromKey(catStr)
                        val type = doc.getString("type").orEmpty()
                        val targetRoute = doc.getString("targetRoute")
                        val contentId = doc.getString("contentId")
                        val ticketId = doc.getString("ticketId")
                        val referralId = doc.getString("referralId")
                        val status = doc.getString("status").orEmpty()
                        val amountBdt = (doc.get("amountBdt") as? Number)?.toInt()
                        val isRead = doc.getBoolean("isRead") ?: false
                        val createdTs = doc.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()
                        val updatedTs = doc.getTimestamp("updatedAt")?.toDate()?.time ?: createdTs

                        GuddiNotificationItem(
                            id = id,
                            userId = userId,
                            title = title,
                            message = message,
                            category = category,
                            type = type,
                            targetRoute = targetRoute,
                            contentId = contentId,
                            ticketId = ticketId,
                            referralId = referralId,
                            status = status,
                            amountBdt = amountBdt,
                            isRead = isRead,
                            createdAt = createdTs,
                            updatedAt = updatedTs
                        )
                    } catch (e: Exception) {
                        Log.w(TAG, "Error parsing notification ${doc.id}: ${e.message}")
                        null
                    }
                }?.sortedByDescending { it.createdAt }.orEmpty()

                trySend(list)
            }

        awaitClose { listener.remove() }
    }

    /**
     * Observes notification preferences for the user.
     */
    fun observeNotificationPreferences(userId: String): Flow<NotificationPreferenceRecord> = callbackFlow {
        if (!hasSignedInSessionFor(userId)) {
            trySend(NotificationPreferenceRecord(userId = userId))
            close()
            return@callbackFlow
        }

        val listener = firestore.collection("notification_preferences").document(userId)
            .addSnapshotListener { doc, error ->
                if (error != null) {
                    Log.w(TAG, "Error listening to notification preferences for $userId: ${error.message}")
                    trySend(NotificationPreferenceRecord(userId = userId))
                    return@addSnapshotListener
                }

                if (doc != null && doc.exists()) {
                    val record = NotificationPreferenceRecord(
                        userId = userId,
                        contentUpdates = doc.getBoolean("contentUpdates") ?: true,
                        promotionalAnnouncements = doc.getBoolean("promotionalAnnouncements") ?: true,
                        downloadUpdates = doc.getBoolean("downloadUpdates") ?: true,
                        referralUpdates = doc.getBoolean("referralUpdates") ?: true,
                        updatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: System.currentTimeMillis()
                    )
                    trySend(record)
                } else {
                    trySend(NotificationPreferenceRecord(userId = userId))
                }
            }

        awaitClose { listener.remove() }
    }

    /**
     * Saves or updates notification preferences for the user.
     */
    suspend fun saveNotificationPreferences(
        userId: String,
        prefs: NotificationPreferenceRecord
    ): Result<Unit> {
        if (!hasSignedInSessionFor(userId)) {
            return Result.failure(IllegalStateException("Authenticated session required to save preferences"))
        }
        return try {
            val docRef = firestore.collection("notification_preferences").document(userId)
            val snap = docRef.get().await()
            val now = Timestamp.now()
            val data = mutableMapOf<String, Any>(
                "userId" to userId,
                "contentUpdates" to prefs.contentUpdates,
                "promotionalAnnouncements" to prefs.promotionalAnnouncements,
                "downloadUpdates" to prefs.downloadUpdates,
                "referralUpdates" to prefs.referralUpdates,
                "updatedAt" to now
            )
            if (!snap.exists()) {
                data["createdAt"] = now
                docRef.set(data).await()
            } else {
                docRef.update(data).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error saving notification preferences for $userId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Marks an in-app notification as read.
     */
    suspend fun markAsRead(notificationId: String): Result<Unit> {
        if (notificationId.isBlank() || FirebaseAuth.getInstance().currentUser == null) {
            return Result.failure(IllegalStateException("Authenticated session required"))
        }
        return try {
            firestore.collection("notifications").document(notificationId)
                .update(
                    mapOf(
                        "isRead" to true,
                        "updatedAt" to Timestamp.now()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error marking notification $notificationId as read: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Marks all specified notifications as read.
     */
    suspend fun markAllAsRead(userId: String, notificationIds: List<String>): Result<Unit> {
        if (!hasSignedInSessionFor(userId) || notificationIds.isEmpty()) return Result.success(Unit)
        return try {
            val batch = firestore.batch()
            val now = Timestamp.now()
            notificationIds.take(500).forEach { id ->
                val ref = firestore.collection("notifications").document(id)
                batch.update(ref, mapOf("isRead" to true, "updatedAt" to now))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error marking all as read for $userId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Deletes / dismisses an in-app notification.
     */
    suspend fun deleteNotification(notificationId: String): Result<Unit> {
        if (notificationId.isBlank() || FirebaseAuth.getInstance().currentUser == null) {
            return Result.failure(IllegalStateException("Authenticated session required"))
        }
        return try {
            firestore.collection("notifications").document(notificationId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting notification $notificationId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Registers an FCM device token in `notification_tokens/{tokenId}`.
     */
    suspend fun registerDeviceToken(userId: String, token: String, deviceModel: String): Result<Unit> {
        val cleanToken = token.trim()
        if (!hasSignedInSessionFor(userId) || cleanToken.length !in 10..500) {
            return Result.failure(IllegalArgumentException("Authenticated user ID and valid token required"))
        }
        return try {
            val tokenHash = MessageDigest.getInstance("SHA-256")
                .digest(cleanToken.toByteArray())
                .take(8)
                .joinToString("") { "%02x".format(it) }
            val safeUserPrefix = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(20)
            val tokenId = "tok_${safeUserPrefix}_$tokenHash"

            val docRef = firestore.collection("notification_tokens").document(tokenId)
            val existing = docRef.get().await()
            val now = Timestamp.now()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "fcmToken" to cleanToken,
                        "deviceModel" to deviceModel.take(100),
                        "platform" to "ANDROID",
                        "updatedAt" to now
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "tokenId" to tokenId,
                        "userId" to userId,
                        "fcmToken" to cleanToken,
                        "deviceModel" to deviceModel.take(100),
                        "platform" to "ANDROID",
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error registering FCM token: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Creates an authorized in-app notification (for local alerts, downloads, security).
     */
    suspend fun createLocalInAppNotification(notification: GuddiNotificationItem): Result<Unit> {
        if (!hasSignedInSessionFor(notification.userId)) {
            return Result.failure(IllegalStateException("Authenticated session required"))
        }
        return try {
            val docId = if (notification.id.isNotBlank()) notification.id else "notif_${System.currentTimeMillis()}_${notification.userId.take(8)}"
            val now = Timestamp.now()
            val data = mutableMapOf<String, Any>(
                "notificationId" to docId,
                "userId" to notification.userId,
                "title" to notification.title.take(160),
                "message" to notification.message.take(1000),
                "category" to notification.category.key,
                "type" to if (notification.type.isNotBlank()) notification.type else "LOCAL_ALERT",
                "isRead" to notification.isRead,
                "createdAt" to now,
                "updatedAt" to now
            )
            if (!notification.targetRoute.isNullOrBlank()) data["targetRoute"] = notification.targetRoute.take(300)
            if (!notification.contentId.isNullOrBlank()) data["contentId"] = notification.contentId.take(128)
            if (!notification.ticketId.isNullOrBlank()) data["ticketId"] = notification.ticketId.take(128)
            if (!notification.referralId.isNullOrBlank()) data["referralId"] = notification.referralId.take(128)

            firestore.collection("notifications").document(docId).set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error creating in-app notification: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Observes published announcements for all users.
     */
    fun observePublishedAnnouncements(): Flow<List<AnnouncementRecord>> = callbackFlow {
        val listener = firestore.collection("announcements")
            .whereEqualTo("isPublished", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Error listening to announcements: ${error.message}")
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val list = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        val id = doc.id
                        val title = doc.getString("title").orEmpty()
                        val message = doc.getString("message").orEmpty()
                        val catStr = doc.getString("category")
                        val category = NotificationCategory.fromKey(catStr)
                        val targetGroup = AnnouncementTargetGroup.fromKey(doc.getString("targetGroup"))
                        val targetUserId = doc.getString("targetUserId")
                        val deepLink = doc.getString("deepLink")
                        val isPublished = doc.getBoolean("isPublished") ?: false
                        val scheduledAt = doc.getTimestamp("scheduledAt")?.toDate()?.time
                        val publishedAt = doc.getTimestamp("publishedAt")?.toDate()?.time
                        val createdBy = doc.getString("createdBy").orEmpty()
                        val createdTs = doc.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()
                        val updatedTs = doc.getTimestamp("updatedAt")?.toDate()?.time ?: createdTs

                        AnnouncementRecord(
                            announcementId = id,
                            title = title,
                            message = message,
                            category = category,
                            targetGroup = targetGroup,
                            targetUserId = targetUserId,
                            deepLink = deepLink,
                            isPublished = isPublished,
                            scheduledAt = scheduledAt,
                            publishedAt = publishedAt,
                            createdBy = createdBy,
                            createdAt = createdTs,
                            updatedAt = updatedTs
                        )
                    } catch (e: Exception) {
                        Log.w(TAG, "Error parsing announcement ${doc.id}: ${e.message}")
                        null
                    }
                }?.sortedByDescending { it.publishedAt ?: it.createdAt }.orEmpty()

                trySend(list)
            }

        awaitClose { listener.remove() }
    }
}
