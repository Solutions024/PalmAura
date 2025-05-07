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
import com.palm.aura.external.ApiClient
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
import com.palm.aura.external.ApiResult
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

    private fun startKeySync() {
        val merchant = merchantRepository.getMerchant()
        if (merchant == null) {
            Log.e(TAG, "startKeySync: Merchant data is missing. Aborting.")
            navigateToFailure(errorCode = 1001, errorMessage = "Merchant not found.")
            return
        }

        Log.d(TAG, "startKeySync: Merchant data loaded: ${merchant.terminalId}")

        val encryptionManager = TokenRequestEncryptionManager(
            secretProvider = SecureSecretProvider(SecretManager.getInstance(requireContext())),
            timeSource = SystemTimeSource(),
            merchantId = merchant.merchantId,
            terminalId = merchant.terminalId,
            deviceId = merchant.deviceId
        )

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val encryptionResult = encryptionManager.encryptPayload(
                    id = getAndroidId(requireContext()),
                    passkey = merchant.passkey
                )

                when (encryptionResult) {
                    is EncryptionResult.Success -> {
                        Log.d(TAG, "Encryption successful. Proceeding to send payload to server.")
                        val success = postEncryptedPayload(encryptionResult)
                        if (success) {
                            Log.d(TAG, "Token successfully obtained and stored.")
                            navigateToSuccess(syncedKeysCount = 1)
                        } else {
                            Log.e(TAG, "Failed to post encrypted payload to server.")
                            navigateToFailure(1002, "Failed to sync with server.")
                        }
                    }

                    is EncryptionResult.Failure -> {
                        Log.e(TAG, "Encryption failed with error: ${encryptionResult.error}")
                        navigateToFailure(1003, "Encryption failed.")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error during key sync: ${e.message}", e)
                navigateToFailure(1004, "Unexpected error occurred.")
            }
        }
    }

    private suspend fun postEncryptedPayload(result: EncryptionResult.Success): Boolean {
        val context = requireContext()
        val baseUrl = MwServerFactory.fromResources(context).baseRestUrl
        val tokenObtainUrl = "$baseUrl/api/v1/terminal/token/obtain"

        Log.d(TAG, "Posting encrypted payload to: $tokenObtainUrl")

        val headers = mapOf("x-signature" to result.signature)
        val payload = JSONObject().apply {
            put("encrypted_data", result.encryptedData)
        }

        val tokenManager = TokenManager.getInstance(context)

        return when (val apiResult = ApiClient.post(
            url = tokenObtainUrl,
            headers = headers,
            payload = payload.toString()
        )) {
            is ApiResult.Success -> {
                Log.d(TAG, "Server response: ${apiResult.json}")
                if (!apiResult.json.optBoolean("success", false)) {
                    Log.e(TAG, "API response returned success=false")
                    return false
                }

                val data = apiResult.json.optJSONObject("data") ?: run {
                    Log.e(TAG, "Missing 'data' object in successful response.")
                    return false
                }

                val accessToken = data.optString("access_token")
                val refreshToken = data.optString("refresh_token")
                val accessTokenExpiresAt = data.optLong("access_token_expires_at", 0L)
                val refreshTokenExpiresAt = data.optLong("refresh_token_expires_at", 0L)

                Log.d(TAG, """
                    Token received:
                    - accessToken: ${accessToken.take(10)}... (length: ${accessToken.length})
                    - refreshToken: ${refreshToken.take(10)}... (length: ${refreshToken.length})
                    - accessTokenExpiresAt: $accessTokenExpiresAt
                    - refreshTokenExpiresAt: $refreshTokenExpiresAt
                """.trimIndent())

                val saveResult = tokenManager.saveTokens(
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    accessTokenExpiresAt = accessTokenExpiresAt,
                    refreshTokenExpiresAt = refreshTokenExpiresAt
                )

                if (saveResult.isSuccess) {
                    Log.d(TAG, "Tokens saved securely. Scheduling refresh.")
                    TokenRefreshScheduler.schedule(
                        context, accessTokenExpiresAt
                    )
                    true
                } else {
                    Log.e(TAG, "Failed to save tokens: ${saveResult.exceptionOrNull()?.message}")
                    false
                }
            }

            is ApiResult.HttpError -> {
                Log.e(TAG, "HTTP error (${apiResult.code}): ${apiResult.json?.optString("message")}")
                false
            }

            is ApiResult.NetworkError -> {
                Log.e(TAG, "Network error: ${apiResult.message}", apiResult.cause)
                false
            }
        }
    }

    private fun navigateToSuccess(syncedKeysCount: Int) {
        val formattedTime = DateTimeFormatter.ofPattern("MMMM dd, yyyy hh:mm a", Locale.getDefault())
            .withZone(ZoneId.systemDefault())
            .format(Instant.now())

        Log.d(TAG, "Navigation to success screen with $syncedKeysCount key(s) synced at $formattedTime")

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.Main) {
            val direction = SyncLoadingFragmentDirections.actionSyncLoadingToSuccess(
                syncedKeysCount = syncedKeysCount,
                lastSyncTimestamp = formattedTime
            )
            findNavController().navigate(direction)
        }
    }

    private fun navigateToFailure(errorCode: Int, errorMessage: String) {
        val formattedTime = DateTimeFormatter.ofPattern("MMMM dd, yyyy hh:mm a", Locale.getDefault())
            .withZone(ZoneId.systemDefault())
            .format(Instant.now())

        Log.e(TAG, "Navigation to failure screen. Code: $errorCode, Message: $errorMessage, Time: $formattedTime")

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.Main) {
            val direction = SyncLoadingFragmentDirections.actionSyncLoadingToFailure(
                errorCode = errorCode,
                errorMessage = errorMessage,
                errorTimestamp = formattedTime
            )
            findNavController().navigate(direction)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        Log.d(TAG, "Fragment view destroyed")
        _binding = null
    }
}

