package com.palm.aura.encryption

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import androidx.core.content.edit

class SecretManager private constructor(context: Context) {
    companion object {
        private const val KEY_ALIAS = "one"
        private const val PREFS_NAME = "secure_prefs"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val GCM_TAG_LENGTH = 128
        private const val KEY_SIZE = 256
        private const val IV_SEPARATOR = ":"

        @Volatile
        private var instance: SecretManager? = null

        fun getInstance(context: Context): SecretManager =
            instance ?: synchronized(this) {
                instance ?: SecretManager(context.applicationContext).also { instance = it }
            }
    }

    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val mutex = Mutex()
    private val keyStore: KeyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply {
        load(null)
        if (!containsAlias(KEY_ALIAS)) {
            generateKey()
        }
    }

    private fun generateKey() {
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val parameterSpec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).apply {
            setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            setKeySize(KEY_SIZE)
        }.build()

        keyGenerator.init(parameterSpec)
        keyGenerator.generateKey()
    }

    private fun getSecretKey(): SecretKey {
        return (keyStore.getEntry(KEY_ALIAS, null) as KeyStore.SecretKeyEntry).secretKey
    }

    suspend fun storeEncryptedData(key: String, value: String): Result<Unit> = mutex.withLock {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, getSecretKey())
            }

            val iv = cipher.iv
            val encrypted = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))

            val encoded = listOf(
                Base64.encodeToString(iv, Base64.NO_WRAP),
                Base64.encodeToString(encrypted, Base64.NO_WRAP)
            ).joinToString(IV_SEPARATOR)

            sharedPreferences.edit() { putString(key, encoded) }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(SecurityException("Encryption failed", e))
        }
    }

    suspend fun getDecryptedData(key: String): Result<String?> = mutex.withLock {
        return try {
            val stored = sharedPreferences.getString(key, null) ?: return Result.success(null)
            val parts = stored.split(IV_SEPARATOR)

            if (parts.size != 2) {
                return Result.failure(IllegalArgumentException("Invalid encrypted format"))
            }

            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val encryptedData = Base64.decode(parts[1], Base64.NO_WRAP)

            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, getSecretKey(), GCMParameterSpec(GCM_TAG_LENGTH, iv))
            }

            val decrypted = cipher.doFinal(encryptedData)
            Result.success(String(decrypted, StandardCharsets.UTF_8))
        } catch (e: Exception) {
            Result.failure(SecurityException("Decryption failed", e))
        }
    }

    suspend fun clearData(key: String): Result<Unit> = mutex.withLock {
        return try {
            sharedPreferences.edit(commit = true) { remove(key) }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(SecurityException("Failed to clear secure data", e))
        }
    }

    suspend fun resetEncryptionKey(): Result<Unit> = mutex.withLock {
        return try {
            keyStore.deleteEntry(KEY_ALIAS)
            generateKey()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(SecurityException("Failed to reset encryption key", e))
        }
    }
}
