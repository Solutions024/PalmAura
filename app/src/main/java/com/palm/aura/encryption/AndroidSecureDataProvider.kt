package com.palm.aura.encryption

import android.content.Context
import java.io.InputStreamReader

class AndroidSecureDataProvider(
    private val context: Context,
    private val resourceId: Int
) : SecureDataProvider {
    override suspend fun provideSensitiveData(): List<CharArray> {
        return context.resources.openRawResource(resourceId).use { stream ->
            InputStreamReader(stream).use { reader ->
                reader.buffered().useLines { lines ->
                    lines.map { it.toCharArray() }.toList()
                }
            }
        }
    }
}