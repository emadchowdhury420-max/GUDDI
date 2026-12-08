package com.example.notifications

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GuddiFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    companion object {
        private const val TAG = "GuddiFCMService"
        private const val PREFS_NAME = "guddi_fcm_prefs"
        private const val KEY_CACHED_TOKEN = "cached_fcm_token"

        fun getCachedToken(context: Context): String? {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_CACHED_TOKEN, null)
        }

        fun saveCachedToken(context: Context, token: String) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CACHED_TOKEN, token)
                .apply()
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "New FCM Token received: ${token.take(15)}...")
        saveCachedToken(applicationContext, token)

        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser != null) {
            serviceScope.launch {
                val repository = NotificationRepository(applicationContext)
                repository.registerDeviceToken(
                    userId = currentUser.uid,
                    token = token,
                    deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}"
                )
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d(TAG, "FCM message received from: ${remoteMessage.from}")

        val data = remoteMessage.data
        val title = remoteMessage.notification?.title
            ?: data["title"]
            ?: "GUDDI Stream"

        val body = remoteMessage.notification?.body
            ?: data["body"]
            ?: data["message"]
            ?: ""

        if (title.isBlank() && body.isBlank()) return

        val categoryKey = data["category"]
        val category = NotificationCategory.fromKey(categoryKey)
        val deepLink = data["deepLink"] ?: data["targetRoute"]
        val contentId = data["contentId"]
        val ticketId = data["ticketId"]

        GuddiNotificationChannels.createNotificationChannels(applicationContext)
        val channelId = GuddiNotificationChannels.getChannelForCategory(category)

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!deepLink.isNullOrBlank()) putExtra("EXTRA_DEEP_LINK", deepLink)
            if (!contentId.isNullOrBlank()) putExtra("EXTRA_CONTENT_ID", contentId)
            if (!ticketId.isNullOrBlank()) putExtra("EXTRA_TICKET_ID", ticketId)
            putExtra("EXTRA_NOTIFICATION_CATEGORY", category.key)
        }

        val requestCode = (System.currentTimeMillis() % 100000).toInt()
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(
                when (category) {
                    NotificationCategory.ACCOUNT_SECURITY,
                    NotificationCategory.SUBSCRIPTION_PAYMENT,
                    NotificationCategory.SUPPORT_UPDATES -> NotificationCompat.PRIORITY_HIGH
                    NotificationCategory.DOWNLOAD_UPDATES -> NotificationCompat.PRIORITY_LOW
                    else -> NotificationCompat.PRIORITY_DEFAULT
                }
            )
            .setAutoCancel(true)
            .setColor(0xFFE50914.toInt())
            .setContentIntent(pendingIntent)
            .build()

        try {
            val notificationManager = NotificationManagerCompat.from(applicationContext)
            if (notificationManager.areNotificationsEnabled()) {
                notificationManager.notify(requestCode, notification)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission not granted: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "Error displaying notification: ${e.message}", e)
        }
    }
}
