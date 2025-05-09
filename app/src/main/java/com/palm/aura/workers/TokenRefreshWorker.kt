package com.palm.aura.workers

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.palm.aura.external.http.ApiClient
import com.palm.aura.external.http.ApiResult
import com.palm.aura.factory.MwServerFactory
import com.palm.aura.managers.TokenManager
import com.palm.aura.schedulers.TokenRefreshScheduler
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

@HiltWorker
class TokenRefreshWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted private val params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val logTag = "TokenRefreshWorker"
        Log.d(logTag, "Starting token refresh work...")

        val tokenManager = TokenManager.getInstance(context)
        val refreshTokenResult = tokenManager.getRefreshToken()

        if (refreshTokenResult.isFailure || refreshTokenResult.getOrNull().isNullOrEmpty()) {
            Log.e(logTag, "No refresh token available or failed to retrieve.")
            return@withContext Result.failure()
        }

        val refreshToken = refreshTokenResult.getOrNull()!!
        Log.d(logTag, "Refresh token acquired, preparing request...")

        val payload = JSONObject().apply {
            put("refresh_token", refreshToken)
        }

        val baseUrl = MwServerFactory.fromResources(context).baseRestUrl
        val url = "$baseUrl/api/v1/terminal/token/refresh"

        Log.d(logTag, "Sending refresh request to: $url")

        when (val apiResult = ApiClient.post(url, headers = emptyMap(), payload = payload.toString())) {
            is ApiResult.Success -> {
                if (!apiResult.json.optBoolean("success")) {
                    Log.e(logTag, "API returned success=false: ${apiResult.json.optString("message")}")
                    return@withContext Result.failure()
                }

                val data = apiResult.json.optJSONObject("data") ?: run {
                    Log.e(logTag, "Missing 'data' object in successful response.")
                    return@withContext Result.failure()
                }

                val accessToken = data.optString("access_token")
                val newRefreshToken = data.optString("refresh_token", refreshToken)
                val accessTokenExpiresAt = data.optLong("access_token_expires_at")
                val refreshTokenExpiresAt = data.optLong("refresh_token_expires_at")

                val saveResult = tokenManager.saveTokens(
                    accessToken,
                    newRefreshToken,
                    accessTokenExpiresAt,
                    refreshTokenExpiresAt
                )

                return@withContext if (saveResult.isSuccess) {
                    Log.d(logTag, "Token refreshed and saved successfully.")
                    TokenRefreshScheduler.schedule(context, accessTokenExpiresAt)
                    Result.success()
                } else {
                    Log.e(logTag, "Token refreshed but failed to save to storage.")
                    Result.failure()
                }
            }

            is ApiResult.HttpError -> {
                Log.e(logTag, "HTTP error (${apiResult.code}): ${apiResult.json?.optString("message")}")
                Result.retry()
            }

            is ApiResult.NetworkError -> {
                Log.e(logTag, "Network error: ${apiResult.message}", apiResult.cause)
                Result.retry()
            }
        }
    }
}
