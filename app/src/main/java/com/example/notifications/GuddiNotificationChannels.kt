package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object GuddiNotificationChannels {
    const val CHANNEL_CONTENT = "guddi_content_updates"
    const val CHANNEL_ACCOUNT = "guddi_account_security"
    const val CHANNEL_SUBSCRIPTION = "guddi_subscription_payment"
    const val CHANNEL_REFERRAL = "guddi_referral_wallet"
    const val CHANNEL_DOWNLOADS = "guddi_downloads"
    const val CHANNEL_SUPPORT = "guddi_support"
    const val CHANNEL_ANNOUNCEMENTS = "guddi_announcements"

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

            val channels = listOf(
                NotificationChannel(
                    CHANNEL_CONTENT,
                    "Content Updates (কন্টেন্ট আপডেট)",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts about new movies, dramas, series, and episode releases."
                    enableLights(true)
                },
                NotificationChannel(
                    CHANNEL_ACCOUNT,
                    "Account & Security (অ্যাকাউন্ট ও নিরাপত্তা)",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Important notifications regarding login, security, and account status."
                    enableLights(true)
                },
                NotificationChannel(
                    CHANNEL_SUBSCRIPTION,
                    "Subscription & Payments (সাবস্ক্রিপশন ও পেমেন্ট)",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Updates on subscription activation, bKash/Nagad verification, and expiry."
                    enableLights(true)
                },
                NotificationChannel(
                    CHANNEL_REFERRAL,
                    "Referral & Wallet (রেফারেল ও ওয়ালেট)",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Updates when new referrals register and rewards are approved."
                },
                NotificationChannel(
                    CHANNEL_DOWNLOADS,
                    "Download Updates (ডাউনলোড আপডেট)",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Status alerts when offline content downloads complete or fail."
                },
                NotificationChannel(
                    CHANNEL_SUPPORT,
                    "Help & Support (হেল্প ও সাপোর্ট)",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Replies and updates to your customer support tickets."
                    enableLights(true)
                },
                NotificationChannel(
                    CHANNEL_ANNOUNCEMENTS,
                    "GUDDI Announcements (ঘোষণা)",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "General announcements and news from GUDDI OTT."
                }
            )

            channels.forEach { manager.createNotificationChannel(it) }
        }
    }

    fun getChannelForCategory(category: NotificationCategory): String {
        return when (category) {
            NotificationCategory.CONTENT_UPDATES -> CHANNEL_CONTENT
            NotificationCategory.ACCOUNT_SECURITY -> CHANNEL_ACCOUNT
            NotificationCategory.SUBSCRIPTION_PAYMENT -> CHANNEL_SUBSCRIPTION
            NotificationCategory.REFERRAL_WALLET -> CHANNEL_REFERRAL
            NotificationCategory.DOWNLOAD_UPDATES -> CHANNEL_DOWNLOADS
            NotificationCategory.SUPPORT_UPDATES -> CHANNEL_SUPPORT
        }
    }
}
