package com.example.admin

import com.google.firebase.auth.FirebaseUser
import java.util.Locale

/**
 * Single source of truth for GUDDI Owner Gmail accounts.
 * Preserves the primary Owner account (`emadchowdhury420@gmail.com`) intact
 * while independently authorizing the second Owner account (`emadchowdhury2824@gmail.com`).
 */
object OwnerAccounts {
    const val PRIMARY_OWNER_EMAIL = "emadchowdhury420@gmail.com"
    const val SECONDARY_OWNER_EMAIL = "emadchowdhury2824@gmail.com"

    val OWNER_EMAILS: Set<String> = linkedSetOf(
        PRIMARY_OWNER_EMAIL,
        SECONDARY_OWNER_EMAIL
    )

    fun normalizeEmail(email: String?): String =
        email?.trim()?.lowercase(Locale.US).orEmpty()

    fun isOwnerEmail(email: String?): Boolean =
        normalizeEmail(email) in OWNER_EMAILS

    fun isVerifiedOwner(email: String?, isEmailVerified: Boolean): Boolean =
        isEmailVerified && isOwnerEmail(email)

    fun isVerifiedOwner(user: FirebaseUser?): Boolean {
        if (user == null) return false
        val hasGoogleProvider = user.providerData.any {
            it.providerId == com.google.firebase.auth.GoogleAuthProvider.PROVIDER_ID
        }
        val isVerified = user.isEmailVerified || hasGoogleProvider
        val candidateEmails = (listOfNotNull(user.email) + user.providerData.mapNotNull { it.email }).distinct()
        return candidateEmails.any { isVerifiedOwner(it, isVerified) }
    }

    fun resolveActorEmail(user: FirebaseUser?): String {
        if (user == null) return PRIMARY_OWNER_EMAIL
        val direct = user.email?.trim()?.takeIf { it.isNotBlank() }
        if (direct != null && isOwnerEmail(direct)) return direct
        val providerEmail = user.providerData.mapNotNull { it.email?.trim() }.firstOrNull { isOwnerEmail(it) }
        return providerEmail ?: direct ?: PRIMARY_OWNER_EMAIL
    }
}
