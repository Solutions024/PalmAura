package com.palm.aura.encryption

import android.content.Context
import android.util.Log
import com.palm.aura.R
import com.palm.aura.utils.secureWipe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.InputStreamReader

interface SecureDataProvider {
    suspend fun provideSensitiveData(): List<CharArray>
}

interface SecureStorage {
    suspend fun storeEncryptedData(data: CharArray)
}

fun initializeRAOne(
    dataProvider: SecureDataProvider,
    secureStorage: SecureStorage,
    scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {
    scope.launch {
        val sensitiveChunks = try {
            dataProvider.provideSensitiveData()
        } catch (e: Exception) {
            Log.e("RAONE", "Data provision failed", e)
            return@launch
        }

        val fullData = try {
            combineChunks(sensitiveChunks)
        } catch (e: Exception) {
            Log.e("RAONE", "Data combination failed", e)
            sensitiveChunks.forEach { secureWipe(it) }
            return@launch
        }

        try {
            secureStorage.storeEncryptedData(fullData)
            Log.i("RAONE", "RAONE init complete")
        } catch (e: Exception) {
            Log.e("RAONE", "Secure storage failed", e)
        } finally {
            secureWipe(fullData)
            sensitiveChunks.forEach { secureWipe(it) }
        }
    }
}

private fun combineChunks(chunks: List<CharArray>): CharArray {
    val totalLength = chunks.sumOf { it.size }
    val combined = CharArray(totalLength)
    var position = 0

    chunks.forEach { chunk ->
        System.arraycopy(chunk, 0, combined, position, chunk.size)
        position += chunk.size
    }

    return combined
}

