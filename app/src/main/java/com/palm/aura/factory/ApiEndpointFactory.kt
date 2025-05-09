package com.palm.aura.factory

import android.content.Context


enum class ApiEndpoint {
    FEATURE_CHECK,
    TOKEN_OBTAIN,
    TOKEN_REFRESH,
    REGISTRATION_INIT,
    PAYMENT
    // Add more as needed
}

object ApiEndpointFactory {
    fun getUrl(context: Context, endpoint: ApiEndpoint): String {
        val baseUrl = MwServerFactory.fromResources(context).baseRestUrl
        return when (endpoint) {
            ApiEndpoint.FEATURE_CHECK -> "$baseUrl/api/v1/customer/check/feature-id"
            ApiEndpoint.TOKEN_OBTAIN -> "$baseUrl/api/v1/terminal/token/obtain"
            ApiEndpoint.TOKEN_REFRESH -> "$baseUrl/api/v1/terminal/token/refresh"
            ApiEndpoint.REGISTRATION_INIT -> "$baseUrl/api/v1/customer/registration/init"
            ApiEndpoint.PAYMENT -> "$baseUrl/api/v1/payment/process"
        }
    }
}
