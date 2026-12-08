package com.example.referral

import android.content.Context

class PendingReferralStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun savePendingCode(rawCodeOrUri: String?) {
        val extracted = ReferralCodeGenerator.extractCodeFromDeepLink(rawCodeOrUri)
            ?: ReferralCodeGenerator.normalizeCode(rawCodeOrUri).takeIf { ReferralCodeGenerator.isValidCodeFormat(it) }
        if (!extracted.isNullOrBlank()) {
            prefs.edit().putString(KEY_PENDING_CODE, extracted).apply()
        }
    }

    fun getPendingCode(): String {
        return prefs.getString(KEY_PENDING_CODE, "") ?: ""
    }

    fun clearPendingCode() {
        prefs.edit().remove(KEY_PENDING_CODE).apply()
    }

    companion object {
        private const val PREFS_NAME = "guddi_referral_prefs"
        private const val KEY_PENDING_CODE = "pending_referral_code"
    }
}
