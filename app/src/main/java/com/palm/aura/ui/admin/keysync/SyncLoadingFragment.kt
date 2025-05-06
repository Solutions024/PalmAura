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
import com.palm.aura.encryption.SecretManager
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

    private lateinit var baseUrl: String

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentKeySyncLoadingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        baseUrl = MwServerFactory.fromResources(this).baseRestUrl
        startKeySync()
    }

    private fun startKeySync() {
        val merchant = merchantRepository.getMerchant()
        if (merchant == null) {
            Log.e(TAG, "Merchant data not available")
            navigateToFailure(errorCode = 1001, errorMessage = "Merchant not found.")
            return
        }

        val encryptionManager = TokenRequestEncryptionManager(
            secretProvider = SecureSecretProvider(SecretManager.getInstance(requireContext())),
            timeSource = SystemTimeSource(),
            merchantId = merchant.merchantId,
            terminalId = merchant.terminalId,
            deviceId = merchant.deviceId
        )

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                when (val result = encryptionManager.encryptPayload(
                    id = getAndroidId(requireContext()),
                    passkey = merchant.passkey
                )) {
                    is EncryptionResult.Success -> {
                        val success = postEncryptedPayload(result)
                        if (success) {
                            navigateToSuccess(syncedKeysCount = 1)
                        } else {
                            navigateToFailure(1002, "Failed to sync with server.")
                        }
                    }
                    is EncryptionResult.Failure -> {
                        Log.e(TAG, "Encryption failed: ${result.error}")
                        navigateToFailure(1003, "Encryption failed.")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error during encryption: ${e.message}", e)
                navigateToFailure(1004, "Unexpected error occurred.")
            }
        }
    }

    private suspend fun postEncryptedPayload(result: EncryptionResult.Success): Boolean {
        val tokenObtainUrl = "$baseUrl/api/v1/terminal/token/obtain"
        val headers = mapOf("x-signature" to result.signature)
        val payload = JSONObject().apply {
            put("encrypted_data", result.encryptedData)
        }

        Log.d(TAG, "Payload: $payload, Signature: $headers")

        return when (val apiResult = ApiClient.post(
            url = tokenObtainUrl,
            headers = headers,
            payload = payload.toString()
        )) {
            is ApiResult.Success -> {
                val success = apiResult.json.optBoolean("success", false)
                if (success) {
                    Log.d(TAG, "Token obtained successfully")
                    true
                } else {
                    Log.e(TAG, "Server rejected request: ${apiResult.json.optString("message")}")
                    false
                }
            }

            is ApiResult.HttpError -> {
                val message = apiResult.json?.optString("message") ?: "HTTP error ${apiResult.code}"
                Log.e(TAG, "HTTP error: $message")
                false
            }

            is ApiResult.NetworkError -> {
                Log.e(TAG, "Network error: ${apiResult.message}", apiResult.cause)
                false
            }
        }
    }


    private fun navigateToSuccess(syncedKeysCount: Int) {
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.Main) {
            val formattedTime = DateTimeFormatter.ofPattern("MMMM dd, yyyy hh:mm a", Locale.getDefault())
                .withZone(ZoneId.systemDefault())
                .format(Instant.now())

            val direction = SyncLoadingFragmentDirections.actionSyncLoadingToSuccess(
                syncedKeysCount = syncedKeysCount,
                lastSyncTimestamp = formattedTime
            )
            findNavController().navigate(direction)
        }
    }

    private fun navigateToFailure(errorCode: Int, errorMessage: String) {
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.Main) {
            val direction = SyncLoadingFragmentDirections.actionSyncLoadingToFailure(
                errorCode = errorCode,
                errorMessage = errorMessage
            )
            findNavController().navigate(direction)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
