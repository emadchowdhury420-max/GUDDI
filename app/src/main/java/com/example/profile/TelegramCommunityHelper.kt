package com.example.profile

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri

object TelegramCommunityHelper {
    const val OFFICIAL_CHANNEL_USERNAME = "@GUDDIOfficial"
    const val OFFICIAL_CHANNEL_URL = "https://t.me/GUDDIOfficial"
    const val OFFICIAL_COMMUNITY_DISPLAY_NAME = "GUDDI Official Community"
    const val OFFICIAL_COMMUNITY_URL = "https://t.me/GUDDIOfficial_Community"

    private val TELEGRAM_APP_PACKAGES = listOf(
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "org.telegram.plus",
        "tw.nekomimi.nekogram"
    )

    fun sanitizeTelegramUrl(raw: String?, fallbackUrl: String = OFFICIAL_COMMUNITY_URL): String {
        val clean = raw?.trim().orEmpty()
        return if (clean.startsWith("https://t.me/", ignoreCase = true) ||
            clean.startsWith("http://t.me/", ignoreCase = true)
        ) {
            clean
        } else {
            fallbackUrl
        }
    }

    fun buildTelegramAppIntent(url: String, packageName: String): Intent {
        return Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            setPackage(packageName)
        }
    }

    fun buildBrowserFallbackIntent(url: String): Intent {
        return Intent(Intent.ACTION_VIEW, Uri.parse(url))
    }

    fun openOfficialTelegramUrl(
        context: Context,
        url: String = OFFICIAL_COMMUNITY_URL,
        onError: (String) -> Unit
    ) {
        val targetUrl = sanitizeTelegramUrl(url)
        val pm = context.packageManager

        fun launch(intent: Intent): Boolean {
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }

        // 1. Try installed official Telegram client packages first
        for (pkg in TELEGRAM_APP_PACKAGES) {
            val tgIntent = buildTelegramAppIntent(targetUrl, pkg)
            if (tgIntent.resolveActivity(pm) != null && launch(tgIntent)) {
                return
            }
        }

        // 2. Fallback to system browser / generic VIEW handler
        val browserIntent = buildBrowserFallbackIntent(targetUrl)
        if (browserIntent.resolveActivity(pm) != null && launch(browserIntent)) {
            return
        }

        // 3. Last-resort direct start in case PackageManager query is filtered on API 30+
        if (launch(browserIntent)) {
            return
        }

        onError("Unable to open Telegram or browser. Visit: $targetUrl")
    }
}
