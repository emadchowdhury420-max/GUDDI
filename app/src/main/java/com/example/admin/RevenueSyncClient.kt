package com.example.admin

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit

data class NetworkSyncOutcome(
    val network: RevenueAdNetwork,
    val apiStatus: NetworkSyncState,
    val recordsImported: Int = 0,
    val errorMessage: String? = null
)

sealed class TrustedSyncCallResult {
    data class Success(val batchId: String, val outcomes: Map<RevenueAdNetwork, NetworkSyncOutcome>) : TrustedSyncCallResult()
    data class BackendNotConfigured(val reason: String) : TrustedSyncCallResult()
    data class Failure(val errorMessage: String) : TrustedSyncCallResult()
}

/**
 * Communicates strictly with the Admin-configured HTTPS trusted backend Cloud Function
 * using the Admin's live Firebase ID Token. Zero ad-network API secrets ever reside on Android.
 */
object RevenueSyncClient {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun isValidTrustedBackendUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.length > 500) return false
        return runCatching {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.US)
            val host = uri.host?.lowercase(Locale.US).orEmpty()
            scheme == "https" &&
                host.isNotBlank() &&
                host != "localhost" &&
                host != "127.0.0.1" &&
                !host.startsWith("10.") &&
                !host.startsWith("192.168.")
        }.getOrDefault(false)
    }

    suspend fun triggerServerSync(
        endpointUrl: String,
        firebaseIdToken: String
    ): TrustedSyncCallResult = withContext(Dispatchers.IO) {
        val trimmedUrl = endpointUrl.trim()
        if (trimmedUrl.isEmpty()) {
            return@withContext TrustedSyncCallResult.BackendNotConfigured(
                "No trusted HTTPS backend sync endpoint configured. Deploy backend/functions and set its HTTPS URL in Revenue Settings."
            )
        }
        if (!isValidTrustedBackendUrl(trimmedUrl)) {
            return@withContext TrustedSyncCallResult.Failure(
                "Invalid sync endpoint URL. An external HTTPS URL is required."
            )
        }
        if (firebaseIdToken.isBlank()) {
            return@withContext TrustedSyncCallResult.Failure(
                "Authenticated Owner/Admin Firebase ID token is required."
            )
        }

        return@withContext runCatching {
            val emptyJson = "{}".toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(trimmedUrl)
                .post(emptyJson)
                .header("Authorization", "Bearer $firebaseIdToken")
                .header("Accept", "application/json")
                .build()

            httpClient.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val parsedErr = runCatching { JSONObject(bodyText).optString("error") }.getOrNull()
                    return@runCatching TrustedSyncCallResult.Failure(
                        parsedErr?.takeIf { it.isNotBlank() }
                            ?: "Backend sync failed (HTTP ${response.code})."
                    )
                }

                val root = JSONObject(bodyText)
                val batchId = root.optString("batchId", "sync")
                val resultsObj = root.optJSONObject("results") ?: JSONObject()
                val outcomes = RevenueAdNetwork.entries.associateWith { network ->
                    val netJson = resultsObj.optJSONObject(network.id)
                    if (netJson == null) {
                        NetworkSyncOutcome(
                            network = network,
                            apiStatus = NetworkSyncState.API_UNAVAILABLE,
                            recordsImported = 0,
                            errorMessage = "Network status omitted by backend response."
                        )
                    } else {
                        val errMsg = if (netJson.isNull("errorMessage")) null else netJson.optString("errorMessage").takeIf { it.isNotBlank() }
                        NetworkSyncOutcome(
                            network = network,
                            apiStatus = NetworkSyncState.fromRaw(netJson.optString("apiStatus")),
                            recordsImported = netJson.optInt("recordsImported", 0),
                            errorMessage = errMsg
                        )
                    }
                }
                TrustedSyncCallResult.Success(batchId = batchId, outcomes = outcomes)
            }
        }.getOrElse { ex ->
            TrustedSyncCallResult.Failure(ex.localizedMessage ?: "Network synchronization error.")
        }
    }
}
