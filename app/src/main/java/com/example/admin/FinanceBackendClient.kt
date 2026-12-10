package com.example.admin

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ProfitRewardCalculationOutcome(
    val periodKey: String,
    val actualNetProfitBdt: Double,
    val totalPoolBdt: Double,
    val stagedCount: Int,
    val skippedDuplicates: Int
)

/**
 * Trusted HTTPS backend client for server-enforced financial profit reward calculations.
 */
object FinanceBackendClient {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun triggerProfitRewardCalculation(
        endpointUrl: String,
        firebaseIdToken: String,
        period: FinancePeriod
    ): Result<ProfitRewardCalculationOutcome> = withContext(Dispatchers.IO) {
        val trimmedUrl = endpointUrl.trim()
        if (trimmedUrl.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Backend Finance Endpoint URL is not configured. Deploy backend/functions (`calculateReferralProfitRewards`) and enter its HTTPS URL in Finance Settings."
                )
            )
        }
        if (!RevenueSyncClient.isValidTrustedBackendUrl(trimmedUrl)) {
            return@withContext Result.failure(
                IllegalArgumentException("Backend Finance Endpoint must be a valid external HTTPS URL.")
            )
        }
        if (firebaseIdToken.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Authenticated Admin Firebase ID token is required.")
            )
        }

        return@withContext runCatching {
            val payload = JSONObject().put("periodType", period.backendKey).toString()
            val body = payload.toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(trimmedUrl)
                .post(body)
                .header("Authorization", "Bearer $firebaseIdToken")
                .header("Accept", "application/json")
                .build()

            httpClient.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val err = runCatching { JSONObject(text).optString("error") }.getOrNull()
                    throw IllegalStateException(err?.takeIf { it.isNotBlank() } ?: "Profit calculation failed (HTTP ${response.code}).")
                }
                val json = JSONObject(text)
                val summary = json.optJSONObject("summary") ?: JSONObject()
                ProfitRewardCalculationOutcome(
                    periodKey = summary.optString("periodKey", period.buildPeriodKey()),
                    actualNetProfitBdt = summary.optDouble("actualNetProfitBdt", 0.0),
                    totalPoolBdt = json.optDouble("totalPoolBdt", 0.0),
                    stagedCount = json.optInt("stagedCount", 0),
                    skippedDuplicates = json.optInt("skippedDuplicates", 0)
                )
            }
        }
    }
}
