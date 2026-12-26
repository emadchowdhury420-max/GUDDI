package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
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
    val agreedToTerms: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw: Map<String, Any?> = mapOf(
            "userId" to userId,
            "phoneNumber" to phoneNumber.takeIf { it.isNotBlank() },
            "email" to email?.takeIf { it.isNotBlank() },
            "displayName" to displayName.ifBlank { "GUDDI Streamer" }.take(100),
            "countryCode" to countryCode.ifBlank { "+880" }.take(12),
            "agreedToTerms" to agreedToTerms,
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
                agreedToTerms = doc.getBoolean("agreedToTerms") ?: true,
                createdAt = createdTs,
                updatedAt = updatedTs
            )
        }
    }
}
