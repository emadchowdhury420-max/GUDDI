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

    fun isVerifiedOwner(user: FirebaseUser?): Boolean =
        user != null && isVerifiedOwner(user.email, user.isEmailVerified)

    fun resolveActorEmail(user: FirebaseUser?): String =
        user?.email?.trim()?.takeIf { it.isNotBlank() } ?: PRIMARY_OWNER_EMAIL
}
