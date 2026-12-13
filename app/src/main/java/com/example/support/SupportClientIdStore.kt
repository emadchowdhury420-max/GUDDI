package com.example.support

import android.content.Context
import java.util.UUID

/**
 * Generates and persists a stable device-scoped guest viewer ID for login-free
 * Help & Support usage (tickets, screenshots, replies, and support notifications).
 */
class SupportClientIdStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "guddi_support_prefs",
        Context.MODE_PRIVATE
    )

    fun getOrCreateClientId(): String {
        val existing = prefs.getString(KEY_SUPPORT_CLIENT_ID, null)?.trim()
        if (!existing.isNullOrBlank() && existing.startsWith("guest_")) {
            return existing
        }
        val generated = "guest_" + UUID.randomUUID().toString().replace("-", "").take(24)
        prefs.edit().putString(KEY_SUPPORT_CLIENT_ID, generated).apply()
        return generated
    }

    companion object {
        private const val KEY_SUPPORT_CLIENT_ID = "support_guest_client_id"
    }
}
