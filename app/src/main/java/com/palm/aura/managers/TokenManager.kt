package com.palm.aura.managers

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TokenManager private constructor(private val secretManager: SecretManager) {

    companion object {
        @Volatile
        private var instance: TokenManager? = null

        fun getInstance(context: Context): TokenManager = instance ?: synchronized(this) {
            instance ?: TokenManager(SecretManager.getInstance(context.applicationContext)).also { instance = it }
        }
    }

    suspend fun saveTokens(
        accessToken: String,
        refreshToken: String,
        accessTokenExpiresAt: Long,
        refreshTokenExpiresAt: Long
    ): Result<Unit> = withContext(Dispatchers.IO) {
        // Propagate the result directly without wrapping in another `runCatching`
        val accessTokenResult = secretManager.storeEncryptedData("access_token", accessToken)
        val refreshTokenResult = secretManager.storeEncryptedData("refresh_token", refreshToken)
        val accessTokenExpiresAtResult = secretManager.storeEncryptedData("access_token_expires_at", accessTokenExpiresAt.toString())
        val refreshTokenExpiresAtResult = secretManager.storeEncryptedData("refresh_token_expires_at", refreshTokenExpiresAt.toString())

        // Check if any operation failed and return failure if necessary
        if (accessTokenResult.isSuccess && refreshTokenResult.isSuccess && accessTokenExpiresAtResult.isSuccess && refreshTokenExpiresAtResult.isSuccess) {
            Result.success(Unit)
        } else {
            Result.failure(Exception("Failed to store token data"))
        }
    }

    suspend fun updateAccessToken(token: String, expiresAt: Long): Result<Unit> = withContext(Dispatchers.IO) {
        // Propagate the result directly without wrapping in another `runCatching`
        val tokenResult = secretManager.storeEncryptedData("access_token", token)
        val expiresAtResult = secretManager.storeEncryptedData("access_token_expires_at", expiresAt.toString())

        if (tokenResult.isSuccess && expiresAtResult.isSuccess) {
            Result.success(Unit)
        } else {
            Result.failure(Exception("Failed to update access token"))
        }
    }

    suspend fun updateRefreshToken(token: String, expiresAt: Long): Result<Unit> = withContext(Dispatchers.IO) {
        // Propagate the result directly without wrapping in another `runCatching`
        val tokenResult = secretManager.storeEncryptedData("refresh_token", token)
        val expiresAtResult = secretManager.storeEncryptedData("refresh_token_expires_at", expiresAt.toString())

        if (tokenResult.isSuccess && expiresAtResult.isSuccess) {
            Result.success(Unit)
        } else {
            Result.failure(Exception("Failed to update refresh token"))
        }
    }

    suspend fun getAccessToken(): Result<String?> = secretManager.getDecryptedData("access_token")
    suspend fun getRefreshToken(): Result<String?> = secretManager.getDecryptedData("refresh_token")

    suspend fun isAccessTokenExpired(): Boolean = isTokenExpired("access_token", "access_token_expires_at")
    suspend fun isRefreshTokenExpired(): Boolean = isTokenExpired("refresh_token", "refresh_token_expires_at")

    suspend fun clearAll(): Result<Unit> = withContext(Dispatchers.IO) {
        // Propagate the result directly without wrapping in another `runCatching`
        val accessTokenResult = secretManager.clearData("access_token")
        val refreshTokenResult = secretManager.clearData("refresh_token")
        val accessTokenExpiresAtResult = secretManager.clearData("access_token_expires_at")
        val refreshTokenExpiresAtResult = secretManager.clearData("refresh_token_expires_at")

        if (accessTokenResult.isSuccess && refreshTokenResult.isSuccess && accessTokenExpiresAtResult.isSuccess && refreshTokenExpiresAtResult.isSuccess) {
            Result.success(Unit)
        } else {
            Result.failure(Exception("Failed to clear token data"))
        }
    }

    private suspend fun isTokenExpired(tokenKey: String, expirationKey: String): Boolean {
        val expiry = secretManager.getDecryptedData(expirationKey).getOrNull()?.toLongOrNull()
        return expiry == null || System.currentTimeMillis() / 1000 >= expiry - 60
    }
}
