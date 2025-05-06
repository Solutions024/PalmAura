package com.palm.aura.encryption

import android.annotation.SuppressLint
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

sealed class EncryptionResult {
    data class Success(val encryptedData: String, val signature: String) : EncryptionResult()
    data class Failure(val error: EncryptionError) : EncryptionResult()
}

sealed class EncryptionError(val message: String, open val cause: Throwable? = null) {
    data object InvalidSecret : EncryptionError("Invalid secret key")
    data object EncryptionFailed : EncryptionError("Data encryption failed")
    data object KeyGenerationFailed : EncryptionError("Key derivation failed")
    data class HmacError(override val cause: Throwable?) : EncryptionError("HMAC calculation failed", cause)
}

interface SecretProvider {
    suspend fun getSecret(): Result<String?>
}

interface TimeSource {
    fun currentTimeSeconds(): Long
}

class TokenRequestEncryptionManager(
    private val secretProvider: SecretProvider,
    private val timeSource: TimeSource,
    private val merchantId: String,
    private val terminalId: String,
    private val deviceId: String
) {
    companion object {
        private const val TAG = "TokenEncryption"
        private const val IV_SIZE = 16
        private const val GCM_TAG_LENGTH = 128
        private const val HMAC_ALGORITHM = "HmacSHA256"
        private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    }

    private val secureRandom = SecureRandom()

    @SuppressLint("SimpleDateFormat")
    suspend fun encryptPayload(id: String, passkey: String): EncryptionResult = withContext(Dispatchers.IO) {
        Log.d(TAG, "Encrypting payload for merchant and terminal...")

        val secret = secretProvider.getSecret().getOrElse {
            Log.w(TAG, "Failed to retrieve secret: ${it.message}")
            return@withContext EncryptionResult.Failure(EncryptionError.InvalidSecret)
        } ?: return@withContext EncryptionResult.Failure(EncryptionError.InvalidSecret)

        val timestamp = timeSource.currentTimeSeconds()
        Log.d(TAG, "Timestamp used: $timestamp (${SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(timestamp * 1000))})")

        val timeSegment = try {
            generateTimeSegment(timestamp, secret)
        } catch (e: Exception) {
            Log.e(TAG, "Time segment generation failed", e)
            return@withContext EncryptionResult.Failure(EncryptionError.HmacError(e))
        }

        val aesKey = deriveKey(timeSegment, deviceId, secret) ?: return@withContext EncryptionResult.Failure(EncryptionError.KeyGenerationFailed)

        val payload = buildJsonPayload(merchantId, terminalId, passkey, id)

        val encrypted = encryptWithAesGcm(payload.toByteArray(), aesKey) ?: return@withContext EncryptionResult.Failure(EncryptionError.EncryptionFailed)

        val signature = "$timestamp" + "T$terminalId"

        EncryptionResult.Success(encrypted, signature)
    }

    private fun generateTimeSegment(timestamp: Long, secret: String): String {
        val calendar = java.util.Calendar.getInstance().apply {
            time = Date(timestamp * 1000)
        }

        val hours = calendar.get(java.util.Calendar.HOUR_OF_DAY)
        val minutes = calendar.get(java.util.Calendar.MINUTE)
        val segmentId = (hours * 60 + minutes) / 5 + 1

        val mac = Mac.getInstance(HMAC_ALGORITHM).apply {
            init(SecretKeySpec(secret.toByteArray(), HMAC_ALGORITHM))
        }

        val hmac = mac.doFinal(segmentId.toString().toByteArray())
        val hex = hmac.joinToString("") { "%02x".format(it) }

        return hex.take(16) + hex.takeLast(16)
    }

    private fun deriveKey(segmentId: String, deviceId: String, secret: String): ByteArray? = runCatching {
        val xorInput = xorStrings(segmentId, deviceId)

        val mac = Mac.getInstance(HMAC_ALGORITHM).apply {
            init(SecretKeySpec(secret.toByteArray(), HMAC_ALGORITHM))
        }

        mac.doFinal(xorInput)
    }.getOrElse {
        Log.e(TAG, "Key derivation failed", it)
        null
    }

    private fun xorStrings(str1: String, str2: String): ByteArray {
        val b1 = str1.toByteArray()
        val b2 = str2.toByteArray()
        val max = maxOf(b1.size, b2.size)

        return ByteArray(max) { i ->
            (b1[i % b1.size].toInt() xor b2[i % b2.size].toInt()).toByte()
        }
    }

    private fun buildJsonPayload(merchantId: String, terminalId: String, passkey: String, id: String): String {
        return """
            {
                "merchant_id":"$merchantId",
                "terminal_id":"$terminalId",
                "passkey":"$passkey",
                "id":"$id"
            }
        """.trimIndent()
    }

    private fun encryptWithAesGcm(data: ByteArray, key: ByteArray): String? = runCatching {
        val nonce = ByteArray(IV_SIZE).apply { secureRandom.nextBytes(this) }

        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_LENGTH, nonce))
        }

        val encrypted = cipher.doFinal(data)

        val authTag = encrypted.takeLast(16).toByteArray()
        val cipherText = encrypted.dropLast(16).toByteArray()
        val finalOutput = nonce + authTag + cipherText

        Base64.encodeToString(finalOutput, Base64.NO_WRAP)
    }.getOrElse {
        Log.e(TAG, "Encryption failed", it)
        null
    }
}
