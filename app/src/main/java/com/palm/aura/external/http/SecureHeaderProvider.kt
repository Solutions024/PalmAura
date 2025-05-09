package com.palm.aura.external.http

import android.content.Context
import com.palm.aura.encryption.EncryptionResult
import com.palm.aura.encryption.SecureSecretProvider
import com.palm.aura.encryption.SignatureGenerator
import com.palm.aura.managers.SecretManager
import com.palm.aura.managers.TokenManager
import com.palm.aura.utils.getAndroidId

object SecureHeaderProvider {

    suspend fun generate(context: Context, payload: String): Result<Map<String, String>> {
        val signatureGenerator = SignatureGenerator(
            SecureSecretProvider(SecretManager.getInstance(context))
        )

        val xSignResult = signatureGenerator.sign(context, payload)
        val xIdResult = signatureGenerator.sign(context, getAndroidId(context))
        val accessToken = TokenManager.getInstance(context).getAccessToken()

        if (xSignResult !is EncryptionResult.Success
            || xIdResult !is EncryptionResult.Success
            || accessToken.isFailure || accessToken.getOrNull().isNullOrEmpty()
        ) {
            return Result.failure(Exception("Signature or token generation failed"))
        }

        return Result.success(
            mapOf(
                "x-sign" to xSignResult.signature,
                "x-id" to xIdResult.signature,
                "Authorization" to "Bearer ${accessToken.getOrNull()}"
            )
        )
    }
}
