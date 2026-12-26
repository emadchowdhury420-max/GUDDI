package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import com.example.BuildConfig
import com.example.data.FirestoreProvider
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.example.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Provides profile preference updates and Owner/Admin FirebaseAuth session utilities.
 * Normal user login, registration, Google Sign-In, and verification flows have been removed.
 */
class AuthRepository(
    private val context: Context,
    private val firestore: FirebaseFirestore = FirestoreProvider.getDatabase(context),
    val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    val currentUser: FirebaseUser?
        get() = auth.currentUser

    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun getUserProfile(userId: String): UserProfile? {
        val path = "users/$userId"
        return try {
            val doc = firestore.collection("users").document(userId).get().await()
            UserProfile.fromSnapshot(doc)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            null
        }
    }

    suspend fun updateDisplayName(userId: String, displayName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val trimmed = displayName.trim().take(100)
            require(trimmed.isNotEmpty()) { "Display name cannot be empty" }
            firestore.collection("users").document(userId)
                .update(mapOf("displayName" to trimmed, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayNameAndProfile(
        userId: String,
        displayName: String,
        avatarUrl: String,
        bio: String
    ): Result<Unit> {
        val usersPath = "users/$userId"
        val profilePath = "user_profiles/$userId"
        return try {
            val trimmedName = displayName.trim().take(100)
            require(trimmedName.isNotEmpty()) { "Display name cannot be empty." }
            val trimmedAvatar = avatarUrl.trim().take(500)
            val trimmedBio = bio.trim().take(240)

            val userRef = firestore.collection("users").document(userId)
            val userDoc = userRef.get().await()
            if (userDoc.exists()) {
                userRef.update(
                    mapOf(
                        "displayName" to trimmedName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            auth.currentUser?.let { firebaseUser ->
                runCatching {
                    val req = UserProfileChangeRequest.Builder()
                        .setDisplayName(trimmedName)
                        .build()
                    firebaseUser.updateProfile(req).await()
                }
            }

            val profileRef = firestore.collection("user_profiles").document(userId)
            val profileDoc = profileRef.get().await()
            if (profileDoc.exists()) {
                profileRef.update(
                    mapOf(
                        "avatarUrl" to trimmedAvatar,
                        "bio" to trimmedBio,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                profileRef.set(
                    mapOf(
                        "userId" to userId,
                        "avatarUrl" to trimmedAvatar,
                        "bio" to trimmedBio,
                        "preferredLanguage" to "Bangla / English",
                        "videoQualityPreference" to "Auto (Up to 4K)",
                        "downloadQuality" to "1080p Full HD",
                        "pushNotificationsEnabled" to true,
                        "accountNotificationsEnabled" to true,
                        "appearancePreference" to "OBSIDIAN_DARK",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$usersPath / $profilePath")
            Result.failure(e)
        }
    }

    fun getDeviceSessionInfo(): com.example.profile.DeviceSessionInfo {
        val user = auth.currentUser
        val hasGoogleProvider = user?.providerData?.any {
            it.providerId == GoogleAuthProvider.PROVIDER_ID
        } == true
        val providerLabel = when {
            user == null -> "Instant Login-Free Viewer"
            hasGoogleProvider -> "Owner Gmail Auth"
            else -> "Owner Admin Auth"
        }
        return com.example.profile.DeviceSessionInfo(
            deviceManufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            deviceModel = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE ?: "Android",
            sdkInt = Build.VERSION.SDK_INT,
            appVersionName = BuildConfig.VERSION_NAME,
            appVersionCode = BuildConfig.VERSION_CODE,
            authProviderLabel = providerLabel,
            userIdShort = user?.uid?.take(12) ?: "guest_viewer",
            accountCreatedAtMillis = user?.metadata?.creationTimestamp,
            lastSignInAtMillis = user?.metadata?.lastSignInTimestamp
        )
    }

    suspend fun refreshAuthSession(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        return try {
            user.getIdToken(true).await()
            user.reload().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthInvalidUserException) {
            signOut()
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signOut() {
        withContext(NonCancellable) {
            auth.signOut()
        }
    }
}

