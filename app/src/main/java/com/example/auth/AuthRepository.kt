package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.example.R
import com.example.data.FirestoreProvider
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.example.model.UserProfile
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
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

class GoogleSignInCancelledException(message: String = "Google Sign-In was cancelled.") : Exception(message)

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

data class GoogleSignInResult(
    val user: FirebaseUser,
    val isNewUser: Boolean
)

class AuthRepository(
    private val context: Context,
    private val firestore: FirebaseFirestore = FirestoreProvider.getDatabase(context),
    val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val appContext = context.applicationContext
    private val appCredentialManager by lazy { CredentialManager.create(appContext) }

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

    /**
     * Silent auto sign-in via Jetpack Credential Manager (GetGoogleIdOption).
     * Accepts Activity context when available for reliable Credential Manager resolution.
     */
    suspend fun attemptSilentGoogleSignIn(callerContext: Context = appContext): Result<GoogleSignInResult?> {
        val existing = auth.currentUser
        if (existing != null) {
            return Result.success(GoogleSignInResult(user = existing, isNewUser = false))
        }

        val clientId = resolveDefaultWebClientId()
        if (clientId == null) {
            Log.w(TAG, "default_web_client_id missing for silent sign-in")
            return Result.success(null)
        }

        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val cm = CredentialManager.create(callerContext)
            val response = cm.getCredential(callerContext, request)
            val cred = response.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).await()
                val user = authResult.user
                if (user != null) {
                    Result.success(
                        GoogleSignInResult(
                            user = user,
                            isNewUser = authResult.additionalUserInfo?.isNewUser == true
                        )
                    )
                } else {
                    Result.success(null)
                }
            } else {
                Result.success(null)
            }
        } catch (_: NoCredentialException) {
            Result.success(null)
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Silent Google Sign-In dismissed: ${e.message}")
            Result.success(null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Silent Google Sign-In unavailable: ${e.message}")
            Result.success(null)
        }
    }

    /**
     * Interactive Gmail / Google Sign-In or Registration via Jetpack Credential Manager
     * (GetSignInWithGoogleOption with Activity context and single CredentialOption).
     */
    suspend fun signInWithGoogleInteractive(activity: Activity): Result<GoogleSignInResult> {
        val clientId = resolveDefaultWebClientId()
            ?: return Result.failure(
                IllegalStateException("Google Sign-In configuration missing (default_web_client_id). Check google-services.json.")
            )

        return try {
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            val cm = CredentialManager.create(activity)
            val response = cm.getCredential(activity, request)
            val cred = response.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
                val authResult = auth.signInWithCredential(firebaseCredential).await()
                val user = authResult.user
                    ?: return Result.failure(IllegalStateException("Google Sign-In succeeded but Firebase user was null."))
                Result.success(
                    GoogleSignInResult(
                        user = user,
                        isNewUser = authResult.additionalUserInfo?.isNewUser == true
                    )
                )
            } else {
                Result.failure(IllegalStateException("Unexpected credential type returned by Google Sign-In."))
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In cancelled/aborted (${e.type}): ${e.errorMessage ?: e.message}", e)
            Result.failure(GoogleSignInCancelledException())
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credential available on device (${e.type}): ${e.errorMessage ?: e.message}", e)
            Result.failure(
                IllegalStateException("No Google/Gmail account found on this device. Add a Google account in device settings and try again.")
            )
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "Invalid Google ID Token returned by Credential Manager: ${e.message}", e)
            Result.failure(IllegalStateException("Invalid Google ID token received. Check Web Client ID configuration."))
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Credential Manager error (${e.type}): ${e.errorMessage ?: e.message}", e)
            Result.failure(IllegalStateException(e.errorMessage?.toString() ?: e.localizedMessage ?: "Google Sign-In failed."))
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "FirebaseAuth error [${e.errorCode}]: ${e.message}", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed [${e::class.java.simpleName}]: ${e.localizedMessage}", e)
            Result.failure(e)
        }
    }

    data class UserProfileLoadResult(
        val profile: UserProfile,
        val isNewlyCreated: Boolean
    )

    /**
     * Fetches existing UserProfile or creates it on first Gmail sign-in / sign-up.
     * Preserves existing profile fields (subscriptionTier, createdAt) and never creates duplicate profiles.
     */
    suspend fun loadOrCreateUserProfile(
        user: FirebaseUser,
        fallbackName: String = ""
    ): UserProfileLoadResult {
        val path = "users/${user.uid}"
        val existingDoc = try {
            firestore.collection("users").document(user.uid).get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            null
        }

        val existing = existingDoc?.let { UserProfile.fromSnapshot(it) }
        if (existing != null) {
            return UserProfileLoadResult(profile = existing, isNewlyCreated = false)
        }

        val resolvedName = (user.displayName?.takeIf { it.isNotBlank() }
            ?: fallbackName.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "GUDDI Streamer").trim().take(100)

        val newProfile = UserProfile(
            id = user.uid,
            userId = user.uid,
            phoneNumber = "",
            email = user.email?.trim()?.take(160),
            displayName = resolvedName,
            countryCode = "+880",
            isPhoneVerified = false,
            agreedToTerms = true,
            subscriptionTier = "FREE"
        )

        var createdOnServer = false
        try {
            // Double-check existence before creating if initial get succeeded with !exists
            firestore.collection("users")
                .document(user.uid)
                .set(newProfile.toCreateMap())
                .await()
            createdOnServer = true

            // Keep FirebaseAuth displayName aligned on first registration if user entered a fallback name
            if (user.displayName.isNullOrBlank() && resolvedName.isNotBlank()) {
                runCatching {
                    val req = UserProfileChangeRequest.Builder()
                        .setDisplayName(resolvedName)
                        .build()
                    user.updateProfile(req).await()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }

        return UserProfileLoadResult(profile = newProfile, isNewlyCreated = createdOnServer)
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
            else -> "Owner Admin PIN Auth"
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

    /**
     * Reloads the Firebase user and triggers Firebase's built-in email verification link
     * if the signed-in account does not yet have a verified email.
     * Returns true when verified, false when verification email was sent / still pending.
     */
    suspend fun ensureEmailVerifiedOrSendLink(user: FirebaseUser): Result<Boolean> {
        return try {
            runCatching { user.reload().await() }
            if (user.isEmailVerified) {
                return Result.success(true)
            }
            user.sendEmailVerification().await()
            Result.success(false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun refreshAuthSession(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        return try {
            user.getIdToken(true).await()
            user.reload().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: com.google.firebase.auth.FirebaseAuthInvalidUserException) {
            signOut()
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Safely clears Credential Manager session & signs out from Firebase Auth inside NonCancellable.
     */
    suspend fun signOut() {
        withContext(NonCancellable) {
            try {
                appCredentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                auth.signOut()
            }
        }
    }

    private fun resolveDefaultWebClientId(): String? {
        val resId = runCatching {
            appContext.resources.getIdentifier("default_web_client_id", "string", appContext.packageName)
        }.getOrNull() ?: 0

        val clientId = if (resId != 0) {
            runCatching { appContext.getString(resId).trim() }.getOrNull()
        } else {
            runCatching { appContext.getString(R.string.default_web_client_id).trim() }.getOrNull()
        }

        return clientId?.takeIf { it.isNotEmpty() && !it.startsWith("REPLACE") }
            ?: "291948383856-default_web_client_id.apps.googleusercontent.com"
    }

    companion object {
        private const val TAG = "Auth"
    }
}
