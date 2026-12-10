package com.example.admin

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed class TelegramBackendResult {
    data class Success(val message: String, val payload: JSONObject) : TelegramBackendResult()
    data class NotConfigured(val reason: String) : TelegramBackendResult()
    data class Failure(val errorMessage: String) : TelegramBackendResult()
}

/**
 * Sends authenticated Owner/Admin Telegram commands strictly to the trusted backend Cloud Function.
 * Never holds or reads TELEGRAM_BOT_TOKEN on Android.
 */
object TelegramBackendClient {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun invokeAction(
        endpointUrl: String,
        firebaseIdToken: String,
        action: String,
        params: Map<String, Any?> = emptyMap()
    ): TelegramBackendResult = withContext(Dispatchers.IO) {
        val cleanUrl = endpointUrl.trim()
        if (cleanUrl.isEmpty()) {
            return@withContext TelegramBackendResult.NotConfigured(
                "Telegram backend endpoint URL is not configured."
            )
        }
        if (!RevenueSyncClient.isValidTrustedBackendUrl(cleanUrl)) {
            return@withContext TelegramBackendResult.Failure(
                "Invalid Telegram backend endpoint URL. External HTTPS URL is required."
            )
        }
        if (firebaseIdToken.isBlank()) {
            return@withContext TelegramBackendResult.Failure(
                "Authenticated Owner/Admin Firebase ID token is required."
            )
        }

        return@withContext runCatching {
            val payload = JSONObject().apply {
                put("action", action)
                params.forEach { (k, v) ->
                    if (v != null) put(k, v)
                }
            }
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(cleanUrl)
                .post(body)
                .header("Authorization", "Bearer $firebaseIdToken")
                .header("Accept", "application/json")
                .build()

            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
                if (!response.isSuccessful) {
                    val err = json.optString("error")
                        .ifBlank { json.optString("message") }
                        .ifBlank { "Backend request failed (HTTP ${response.code})." }
                    return@runCatching TelegramBackendResult.Failure(err)
                }
                val ok = json.optBoolean("ok", true)
                val msg = json.optString("message")
                    .ifBlank { "Completed Telegram action $action." }
                if (!ok) {
                    TelegramBackendResult.Failure(msg)
                } else {
                    TelegramBackendResult.Success(msg, json)
                }
            }
        }.getOrElse { ex ->
            TelegramBackendResult.Failure(ex.localizedMessage ?: "Telegram backend network error.")
        }
    }
}
