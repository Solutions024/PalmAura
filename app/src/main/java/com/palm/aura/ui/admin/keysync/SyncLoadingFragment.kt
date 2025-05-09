package com.palm.aura.ui.admin.keysync

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.palm.aura.databinding.FragmentKeySyncLoadingBinding
import com.palm.aura.encryption.EncryptionResult
import com.palm.aura.managers.SecretManager
import com.palm.aura.encryption.TokenRequestEncryptionManager
import com.palm.aura.external.http.ApiClient
import com.palm.aura.factory.MwServerFactory
import com.palm.aura.repository.MerchantRepository
import com.palm.aura.utils.getAndroidId
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import javax.inject.Inject
import com.palm.aura.utils.SystemTimeSource
import com.palm.aura.encryption.SecureSecretProvider
import com.palm.aura.external.http.ApiResult
import com.palm.aura.managers.TokenManager
import com.palm.aura.schedulers.TokenRefreshScheduler
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.*

@AndroidEntryPoint
class SyncLoadingFragment : Fragment() {

    private val TAG = "SyncLoadingFragment"

    @Inject lateinit var merchantRepository: MerchantRepository
    private var _binding: FragmentKeySyncLoadingBinding? = null
    private val binding get() = _binding!!

    // --- Lifecycle ---

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentKeySyncLoadingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Log.d(TAG, "onViewCreated: Starting key sync process")
        startKeySync()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        Log.d(TAG, "Fragment view destroyed")
        _binding = null
    }

    // --- Sync Process ---

    private fun startKeySync() {
        val merchant = merchantRepository.getMerchant()
        if (merchant == null) {
            handleFailure(1001, "Merchant not found.")
            return
        }

        val encryptionManager = TokenRequestEncryptionManager(
            secretProvider = SecureSecretProvider(SecretManager.getInstance(requireContext())),
            timeSource = SystemTimeSource(),
            merchantId = merchant.merchantId,
            terminalId = merchant.terminalId,
            deviceId = merchant.deviceId
        )

        lifecycleScope.launch(Dispatchers.IO) {
            runEncryption(encryptionManager, merchant.passkey)
        }
    }

    private suspend fun runEncryption(
        encryptionManager: TokenRequestEncryptionManager,
        passkey: String
    ) {
        try {
            when (val result = encryptionManager.encryptPayload(getAndroidId(requireContext()), passkey)) {
                is EncryptionResult.Success -> handleEncryptionSuccess(result)
                is EncryptionResult.Failure -> handleFailure(1003, "Encryption failed.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error during key sync: ${e.message}", e)
            handleFailure(1004, "Unexpected error occurred.")
        }
    }

    private suspend fun handleEncryptionSuccess(result: EncryptionResult.Success) {
        Log.d(TAG, "Encryption successful. Sending encrypted payload.")
        val success = postEncryptedPayload(result)
        if (success) {
            Log.d(TAG, "Token successfully obtained and stored.")
            navigateToSuccess(1)
        } else {
            handleFailure(1002, "Failed to sync with server.")
        }
    }

    // --- Networking ---

    private suspend fun postEncryptedPayload(result: EncryptionResult.Success): Boolean {
        val url = MwServerFactory.fromResources(requireContext()).baseRestUrl +
                "/api/v1/terminal/token/obtain"

        val headers = mapOf("x-signature" to result.signature)
        val payload = JSONObject().apply {
            put("encrypted_data", result.encryptedData)
        }.toString()

        return handleApiResponse(ApiClient.post(url, payload, headers))
    }

    private suspend  fun handleApiResponse(apiResult: ApiResult): Boolean {
        val context = requireContext()
        val tokenManager = TokenManager.getInstance(context)

        return when (apiResult) {
            is ApiResult.Success -> {
                val data = apiResult.json.optJSONObject("data") ?: return false
                val saved = tokenManager.saveTokens(
                    accessToken = data.optString("access_token"),
                    refreshToken = data.optString("refresh_token"),
                    accessTokenExpiresAt = data.optLong("access_token_expires_at", 0),
                    refreshTokenExpiresAt = data.optLong("refresh_token_expires_at", 0)
                )

                if (saved.isSuccess) {
                    TokenRefreshScheduler.schedule(context, data.optLong("access_token_expires_at"))
                    true
                } else {
                    Log.e(TAG, "Token saving failed: ${saved.exceptionOrNull()?.message}")
                    false
                }
            }
            is ApiResult.HttpError -> false
            is ApiResult.NetworkError -> false
        }
    }

    // --- Navigation ---

    private fun navigateToSuccess(syncedKeysCount: Int) {
        navigate(
            SyncLoadingFragmentDirections.actionSyncLoadingToSuccess(
                syncedKeysCount = syncedKeysCount,
                lastSyncTimestamp = getCurrentFormattedTime()
            )
        )
    }

    private fun handleFailure(errorCode: Int, errorMessage: String) {
        Log.e(TAG, "Failure - Code: $errorCode, Message: $errorMessage")
        navigate(
            SyncLoadingFragmentDirections.actionSyncLoadingToFailure(
                errorCode = errorCode,
                errorMessage = errorMessage,
                errorTimestamp = getCurrentFormattedTime()
            )
        )
    }

    private fun navigate(direction: androidx.navigation.NavDirections) {
        lifecycleScope.launch(Dispatchers.Main) {
            findNavController().navigate(direction)
        }
    }

    // --- Helpers ---

    private fun getCurrentFormattedTime(): String {
        return DateTimeFormatter.ofPattern("MMMM dd, yyyy hh:mm a", Locale.getDefault())
            .withZone(ZoneId.systemDefault())
            .format(Instant.now())
    }
}


