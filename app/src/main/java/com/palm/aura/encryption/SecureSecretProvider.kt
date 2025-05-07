package com.palm.aura.encryption

import com.palm.aura.managers.SecretManager

class SecureSecretProvider(private val secretManager: SecretManager) : SecretProvider {
    override suspend fun getSecret(): Result<String?> = secretManager.getDecryptedData("one")
}