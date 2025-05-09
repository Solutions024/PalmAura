package com.palm.aura.external.http

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

sealed class ApiResult {
    data class Success(val json: JSONObject, val code: Int) : ApiResult()
    data class HttpError(val json: JSONObject?, val code: Int) : ApiResult()
    data class NetworkError(val message: String, val cause: Throwable?) : ApiResult()
}


object ApiClient {
    private val TAG = ApiClient::class.simpleName
    private val JSON = "application/json; charset=utf-8".toMediaType()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .hostnameVerifier { hostname, _ -> hostname == "aura.nagad.com.bd" }
            .build()
    }

    suspend fun post(
        url: String,
        payload: String,
        headers: Map<String, String>? = null
    ): ApiResult = withContext(Dispatchers.IO) {
        val body = payload.toRequestBody(JSON)
        val requestBuilder = Request.Builder()
            .url(url)
            .post(body)
            .header("Content-Type", JSON.toString())

        headers?.forEach { (k, v) -> requestBuilder.header(k, v) }
        executeRequest(requestBuilder.build())
    }

    suspend fun get(
        url: String,
        headers: Map<String, String>? = null
    ): ApiResult = withContext(Dispatchers.IO) {
        val requestBuilder = Request.Builder()
            .url(url)
            .get()

        headers?.forEach { (k, v) -> requestBuilder.header(k, v) }
        executeRequest(requestBuilder.build())
    }

    private fun executeRequest(request: Request): ApiResult {
        return try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string()
                val json = body?.let { try { JSONObject(it) } catch (_: Exception) { null } }

                return if (response.isSuccessful && json != null) {
                    Log.d(TAG, "Response: $json")
                    ApiResult.Success(json, response.code)
                } else {
                    Log.e(TAG, "HTTP ${response.code}: $body")
                    ApiResult.HttpError(json, response.code)
                }
            }
        } catch (e: IOException) {
            Log.e(TAG, "Network request failed", e)
            ApiResult.NetworkError(mapIoException(e), e)
        }
    }

    private fun mapIoException(e: IOException): String = when (e) {
        is SocketTimeoutException -> "Request timed out. Check connection."
        is ConnectException -> "Cannot connect to server."
        is UnknownHostException -> "No internet or host unreachable."
        is SocketException -> "Network error: ${e.localizedMessage}"
        else -> "Network error: ${e.localizedMessage}"
    }
}
