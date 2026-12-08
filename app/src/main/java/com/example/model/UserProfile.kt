package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val phoneNumber: String = "",
    val email: String? = null,
    val displayName: String = "",
    val countryCode: String = "+880",
    @get:PropertyName("isPhoneVerified")
    @PropertyName("isPhoneVerified")
    val isPhoneVerified: Boolean = false,
    val agreedToTerms: Boolean = true,
    val subscriptionTier: String = "FREE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isAdFree: Boolean
        get() = subscriptionTier.equals("VIP_AD_FREE", ignoreCase = true) ||
            subscriptionTier.equals("Ultra VIP", ignoreCase = true)

    fun toCreateMap(): Map<String, Any> {
        val raw: Map<String, Any?> = mapOf(
            "userId" to userId,
            "phoneNumber" to phoneNumber.takeIf { it.isNotBlank() },
            "email" to email?.takeIf { it.isNotBlank() },
            "displayName" to displayName.ifBlank { "GUDDI Streamer" }.take(100),
            "countryCode" to countryCode.ifBlank { "+880" }.take(12),
            "isPhoneVerified" to isPhoneVerified,
            "agreedToTerms" to agreedToTerms,
            "subscriptionTier" to if (subscriptionTier == "FREE" || subscriptionTier == "VIP_AD_FREE" || subscriptionTier == "Ultra VIP") subscriptionTier else "FREE",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): UserProfile? {
            if (!doc.exists()) return null
            val createdTs = doc.get("createdAt") as? Timestamp
            val updatedTs = doc.get("updatedAt") as? Timestamp
            return UserProfile(
                id = doc.id,
                userId = doc.getString("userId")?.takeIf { it.isNotBlank() } ?: doc.id,
                phoneNumber = doc.getString("phoneNumber") ?: "",
                email = doc.getString("email"),
                displayName = doc.getString("displayName") ?: "GUDDI Streamer",
                countryCode = doc.getString("countryCode") ?: "+880",
                isPhoneVerified = doc.getBoolean("isPhoneVerified") ?: false,
                agreedToTerms = doc.getBoolean("agreedToTerms") ?: true,
                subscriptionTier = doc.getString("subscriptionTier") ?: "FREE",
                createdAt = createdTs,
                updatedAt = updatedTs
            )
        }
    }
}
