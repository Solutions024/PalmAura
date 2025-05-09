package com.palm.aura.external.http

import android.content.Context
import android.util.Log

suspend fun makeSecurePostRequest(
    context: Context,
    url: String,
    payloadJson: String
): ApiResult {
    val headerResult = SecureHeaderProvider.generate(context, payloadJson)

    if (headerResult.isFailure) {
        Log.e("API", "Header generation failed: ${headerResult.exceptionOrNull()?.message}")
        return return ApiResult.NetworkError("Header generation failed", null)
    }

    val headers = headerResult.getOrThrow()
    return ApiClient.post(url = url, headers = headers, payload = payloadJson)
}
