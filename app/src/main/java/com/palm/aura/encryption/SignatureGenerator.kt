package com.palm.aura.encryption

import android.content.Context
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class SignatureGenerator(
    private val secretProvider: SecretProvider
) {
    companion object {
        private const val TAG = "SignatureGenerator"
        private const val HMAC_ALGORITHM = "HmacSHA256"
    }

    suspend fun sign(context: Context, input: String): EncryptionResult = withContext(Dispatchers.IO) {
        Log.i(TAG, "Input Data: $input")

        try {
            val secret = secretProvider.getSecret().getOrElse {
                Log.w(TAG, "Failed to retrieve secret: ${it.message}")
                return@withContext EncryptionResult.Failure(EncryptionError.InvalidSecret)
            } ?: return@withContext EncryptionResult.Failure(EncryptionError.InvalidSecret)

            val mac = Mac.getInstance(HMAC_ALGORITHM).apply {
                init(SecretKeySpec(secret.toByteArray(), HMAC_ALGORITHM))
            }

            val hmacBytes = mac.doFinal(input.toByteArray())
            val signature = Base64.encodeToString(hmacBytes, Base64.NO_WRAP)

            EncryptionResult.Success(signature = signature, encryptedData = signature) // Assuming encrypted data is same as signature for now
        } catch (e: Exception) {
            Log.e(TAG, "Error generating signature", e)
            EncryptionResult.Failure(EncryptionError.HmacError(e))
        }
    }
}
