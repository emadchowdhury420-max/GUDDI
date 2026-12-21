package com.example.admin

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AdminSessionInfo(
    val sessionToken: String,
    val firebaseCustomToken: String = "",
    val expiresAtMs: Long,
    val passwordVersion: Int,
    val requiresPasswordChange: Boolean = false
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        expiresAtMs <= nowMs
}

sealed class AdminAuthResult<out T> {
    data class Success<T>(val data: T) : AdminAuthResult<T>()
    data class Failure(val message: String, val httpCode: Int = 0) : AdminAuthResult<Nothing>()
}

/**
 * In-memory client for the centralized GUDDI password-based Owner Admin authentication backend.
 * Never hardcodes, stores, or logs admin passwords or session tokens on disk.
 */
object AdminAuthClient {
    const val DEFAULT_ADMIN_AUTH_URL =
        "https://asia-southeast1-ai-studio-android-guddi-0bdd6c31-2e55-4606-a3ed-6d083b49b403.cloudfunctions.net/adminAuth"

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var overrideEndpointUrl: String = ""

    @Volatile
    var currentSession: AdminSessionInfo? = null
        private set

    fun setEndpointOverride(url: String) {
        overrideEndpointUrl = url.trim()
    }

    fun resolveEndpointUrl(): String =
        overrideEndpointUrl.ifBlank { DEFAULT_ADMIN_AUTH_URL }

    fun clearSession() {
        currentSession = null
    }

    private suspend fun postJson(
        payload: JSONObject,
        bearerToken: String? = null
    ): AdminAuthResult<JSONObject> = withContext(Dispatchers.IO) {
        val endpointUrl = resolveEndpointUrl()
        if (!RevenueSyncClient.isValidTrustedBackendUrl(endpointUrl)) {
            return@withContext AdminAuthResult.Failure(
                "Invalid admin authentication endpoint configuration. HTTPS backend URL is required."
            )
        }

        return@withContext runCatching {
            val body = payload.toString().toRequestBody(jsonMediaType)
            val requestBuilder = Request.Builder()
                .url(endpointUrl)
                .post(body)
                .header("Accept", "application/json")
                .header("Cache-Control", "no-store")
            if (!bearerToken.isNullOrBlank()) {
                requestBuilder.header("Authorization", "Bearer $bearerToken")
            }

            httpClient.newCall(requestBuilder.build()).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
                if (!response.isSuccessful || !json.optBoolean("ok", response.isSuccessful)) {
                    val errorMsg = json.optString("error")
                        .ifBlank {
                            when (response.code) {
                                401 -> "Authentication failed. Please check your password."
                                429 -> "Too many failed login attempts. Please wait and try again."
                                503 -> "Admin password backend is not configured yet."
                                else -> "Unable to reach admin authentication service (HTTP ${response.code})."
                            }
                        }
                    return@runCatching AdminAuthResult.Failure(errorMsg, response.code)
                }
                AdminAuthResult.Success(json)
            }
        }.getOrElse {
            AdminAuthResult.Failure(
                "Unable to connect to admin authentication service. Check your internet connection."
            )
        }
    }

    suspend fun checkStatus(): AdminAuthResult<Pair<Boolean, Boolean>> {
        val payload = JSONObject().apply {
            put("action", "STATUS")
            put("platform", "ANDROID")
        }
        return when (val res = postJson(payload)) {
            is AdminAuthResult.Success -> AdminAuthResult.Success(
                res.data.optBoolean("configured", false) to
                    res.data.optBoolean("requiresPasswordChange", false)
            )
            is AdminAuthResult.Failure -> res
        }
    }

    suspend fun login(password: String): AdminAuthResult<AdminSessionInfo> {
        if (password.isEmpty()) {
            return AdminAuthResult.Failure("Please enter the admin password.")
        }
        val payload = JSONObject().apply {
            put("action", "LOGIN")
            put("platform", "ANDROID")
            put("password", password)
        }
        return when (val res = postJson(payload)) {
            is AdminAuthResult.Success -> {
                val sessionToken = res.data.optString("sessionToken")
                val customToken = res.data.optString("firebaseCustomToken")
                val expiresAtMs = res.data.optLong("expiresAtMs", 0L)
                val passwordVersion = res.data.optInt("passwordVersion", 0)
                val requiresChange = res.data.optBoolean("requiresPasswordChange", false)
                if (sessionToken.isBlank() || customToken.isBlank() || expiresAtMs <= 0L) {
                    return AdminAuthResult.Failure("Invalid authentication response from server.")
                }
                val info = AdminSessionInfo(
                    sessionToken = sessionToken,
                    firebaseCustomToken = customToken,
                    expiresAtMs = expiresAtMs,
                    passwordVersion = passwordVersion,
                    requiresPasswordChange = requiresChange
                )
                currentSession = info
                AdminAuthResult.Success(info)
            }
            is AdminAuthResult.Failure -> res
        }
    }

    suspend fun verifySession(sessionToken: String? = currentSession?.sessionToken): AdminAuthResult<Boolean> {
        val token = sessionToken?.trim().orEmpty()
        if (token.isEmpty()) {
            return AdminAuthResult.Failure("No active admin session.", 401)
        }
        val payload = JSONObject().apply {
            put("action", "VERIFY_SESSION")
            put("platform", "ANDROID")
        }
        return when (val res = postJson(payload, bearerToken = token)) {
            is AdminAuthResult.Success -> {
                val valid = res.data.optBoolean("valid", false)
                val expiresAtMs = res.data.optLong("expiresAtMs", 0L)
                if (valid && expiresAtMs > System.currentTimeMillis()) {
                    currentSession = currentSession?.copy(
                        expiresAtMs = expiresAtMs,
                        passwordVersion = res.data.optInt("passwordVersion", currentSession?.passwordVersion ?: 0)
                    )
                    AdminAuthResult.Success(true)
                } else {
                    clearSession()
                    AdminAuthResult.Failure("Admin session expired. Please sign in again.", 401)
                }
            }
            is AdminAuthResult.Failure -> {
                if (res.httpCode == 401) {
                    clearSession()
                }
                res
            }
        }
    }

    suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
        sessionToken: String? = currentSession?.sessionToken
    ): AdminAuthResult<String> {
        val token = sessionToken?.trim().orEmpty()
        if (token.isEmpty()) {
            return AdminAuthResult.Failure("Admin session expired. Please sign in again.", 401)
        }
        if (currentPassword.isEmpty()) {
            return AdminAuthResult.Failure("Current password is required.")
        }
        if (newPassword.length < 8) {
            return AdminAuthResult.Failure("New password must be at least 8 characters long.")
        }
        if (newPassword.length > 128) {
            return AdminAuthResult.Failure("New password must be 128 characters or fewer.")
        }
        if (newPassword != confirmPassword) {
            return AdminAuthResult.Failure("New password and confirmation do not match.")
        }
        if (newPassword == currentPassword) {
            return AdminAuthResult.Failure("New password must be different from the current password.")
        }

        val payload = JSONObject().apply {
            put("action", "CHANGE_PASSWORD")
            put("platform", "ANDROID")
            put("currentPassword", currentPassword)
            put("newPassword", newPassword)
            put("confirmPassword", confirmPassword)
        }
        return when (val res = postJson(payload, bearerToken = token)) {
            is AdminAuthResult.Success -> {
                clearSession()
                AdminAuthResult.Success(
                    res.data.optString("message")
                        .ifBlank { "Admin password updated. Please sign in with your new password." }
                )
            }
            is AdminAuthResult.Failure -> {
                if (res.httpCode == 401 && res.message.contains("session", ignoreCase = true)) {
                    clearSession()
                }
                res
            }
        }
    }

    suspend fun logout(sessionToken: String? = currentSession?.sessionToken) {
        val token = sessionToken?.trim().orEmpty()
        clearSession()
        if (token.isNotEmpty()) {
            val payload = JSONObject().apply {
                put("action", "LOGOUT")
                put("platform", "ANDROID")
            }
            runCatching { postJson(payload, bearerToken = token) }
        }
    }
}
