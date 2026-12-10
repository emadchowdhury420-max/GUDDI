package com.example.admin

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Server-side Owner Admin PIN verifier.
 * Never embeds or checks any plaintext PIN inside the Android APK.
 * Calls the `verifyAdminPin` Cloud Function (`asia-southeast1`), receives a
 * Firebase custom auth token with `{ admin: true, role: "OWNER" }`, and signs in.
 */
object AdminPinAuthClient {
    const val VERIFY_ADMIN_PIN_URL =
        "https://asia-southeast1-ai-studio-android-guddi-0bdd6c31-2e55-4606-a3ed-6d083b49b403.cloudfunctions.net/verifyAdminPin"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun verifyPinAndSignIn(pin: String): Result<String> {
        val cleanPin = pin.trim()
        if (cleanPin.length < 4 || cleanPin.length > 32) {
            return Result.failure(IllegalArgumentException("Enter your Owner Admin PIN."))
        }

        return try {
            val responseJson = withContext(Dispatchers.IO) {
                val payload = JSONObject().apply {
                    put("pin", cleanPin)
                }.toString()

                val request = Request.Builder()
                    .url(VERIFY_ADMIN_PIN_URL)
                    .post(payload.toRequestBody(jsonMediaType))
                    .header("Accept", "application/json")
                    .build()

                client.newCall(request).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    val parsed = runCatching { JSONObject(rawBody) }.getOrNull()
                    if (!response.isSuccessful) {
                        val serverErr = parsed?.optString("error")?.takeIf { it.isNotBlank() }
                        val fallbackMsg = when (response.code) {
                            401 -> "Incorrect Admin PIN. Access denied."
                            429 -> "Too many failed attempts. Try again later."
                            503 -> "Admin PIN verification service is not configured yet."
                            else -> "Admin verification failed (HTTP ${response.code})."
                        }
                        throw IllegalStateException(serverErr ?: fallbackMsg)
                    }
                    parsed ?: throw IllegalStateException("Invalid server response from verifyAdminPin.")
                }
            }

            val customToken = responseJson.optString("customToken").trim()
            if (customToken.isBlank()) {
                return Result.failure(IllegalStateException("Backend did not issue an admin session token."))
            }

            val auth = FirebaseAuth.getInstance()
            val authResult = auth.signInWithCustomToken(customToken).await()
            val firebaseUser = authResult.user
                ?: return Result.failure(IllegalStateException("Admin token sign-in returned no user."))
            firebaseUser.getIdToken(true).await()

            val resolvedEmail = responseJson.optString("email").takeIf { it.isNotBlank() }
                ?: firebaseUser.email
                ?: "Owner Admin"
            Result.success(resolvedEmail)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
