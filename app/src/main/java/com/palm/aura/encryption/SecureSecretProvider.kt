package com.palm.aura.encryption

class SecureSecretProvider(private val secretManager: SecretManager) : SecretProvider {
    override suspend fun getSecret(): Result<String?> = secretManager.getDecryptedData("one")
}