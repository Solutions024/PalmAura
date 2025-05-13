package com.palm.aura.ui.registration

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.api.stream.bean.ClientPalmOutput
import com.palm.aura.databinding.FragmentRegistrationLoadingBinding
import com.palm.aura.device.DeviceController
import com.palm.aura.external.http.ApiResult
import com.palm.aura.external.http.makeSecurePostRequest
import com.palm.aura.factory.ApiEndpoint
import com.palm.aura.factory.ApiEndpointFactory
import com.palm.aura.factory.PalmServerFactory
import com.palm.aura.repository.UserRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import javax.inject.Inject

@AndroidEntryPoint
class RegistrationLoadingFragment : Fragment() {

    @Inject lateinit var userRepository: UserRepository

    private var _binding: FragmentRegistrationLoadingBinding? = null
    private val binding get() = _binding!!
    private lateinit var deviceController: DeviceController
    private val mainHandler = Handler(Looper.getMainLooper())

    private var callbackUrl: String? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        Log.d(TAG, "onCreateView() - Initializing view")
        _binding = FragmentRegistrationLoadingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Log.d(TAG, "onViewCreated() - Starting registration process")
        initializePalmScanner()
        playScanAnimation()
    }

    private fun initializePalmScanner() {
        Log.d(TAG, "initializePalmScanner() - Creating palm scanner instance")
        val palmServer = PalmServerFactory.fromResources(this)
        val modelPath = requireContext().filesDir.toString() + "/models/"
        Log.d(TAG, "Model path: $modelPath")

        deviceController = DeviceController(mainHandler, palmServer, modelPath, requireContext())
        deviceController.openDevice(object : DeviceController.DeviceOpenCallback {
            override fun onDeviceOpenSuccess() {
                Log.d(TAG, "onDeviceOpenSuccess() - Device opened successfully")
                if (isDeviceReady()) {
                    Log.d(TAG, "Device is ready, starting palm processing")
                    lifecycleScope.launch {
                        binding.statusText.text = "Processing registration..."
                        handlePalmProcessing()
                    }
                } else {
                    Log.e(TAG, "Device check failed - AlgorithmStatus: ${deviceController.getAlgorithmStatus()}, " +
                            "PalmClientCreated: ${deviceController.isPalmClientCreated()}, " +
                            "DeviceDefined: ${deviceController.isDeviceDefined()}")
                    handleFailure("Device check failed")
                }
            }

            override fun onDeviceOpenFailed() {
                Log.e(TAG, "onDeviceOpenFailed() - Failed to open device")
                handleFailure("Failed to open device")
            }

            override fun onDeviceOpenStarting() {
                Log.d(TAG, "onDeviceOpenStarting() - Attempting to open device")
            }
        })
    }

    private fun isDeviceReady(): Boolean {
        val isReady = deviceController.getAlgorithmStatus() == DeviceController.AlgorithmStatus.ENABLED &&
                deviceController.isPalmClientCreated() &&
                deviceController.isDeviceDefined()
        Log.d(TAG, "isDeviceReady(): $isReady")
        return isReady
    }

    private fun playScanAnimation() {
        Log.d(TAG, "playScanAnimation() - Starting palm scan animation")
        binding.scanningAnimation.run {
            setAnimation(com.palm.aura.R.raw.palm_scan_animation)
            playAnimation()
        }
    }

    private suspend fun handlePalmProcessing() {
        Log.d(TAG, "handlePalmProcessing() - Starting palm registration process")
        val user = userRepository.getUser() ?: run {
            Log.e(TAG, "User data is null in repository")
            return handleFailure("User data is missing.")
        }

        Log.d(TAG, "Retrieving feature IDs for user: ${user.customerId}")
        val (leftMatch, rightMatch) = retrieveVsFeatureID() ?: run {
            Log.e(TAG, "Couldn't retrieve feature IDs for both palms")
            return handleFailure("Palm data incomplete.")
        }

        Log.d(TAG, "Feature ID check results - Left: ${leftMatch.resultCode}, Right: ${rightMatch.resultCode}")
        if (leftMatch.resultCode != 0 || rightMatch.resultCode != 0) {
            Log.d(TAG, "Registering new palm templates as one or both palms not found")
            var (leftPalm, rightPalm) = registerUserPalms() ?: run {
                Log.e(TAG, "Failed to register palm data")
                return handleFailure("Could not register palm data.")
            }
            registerUser(leftPalm.featureId.toString(), rightPalm.featureId.toString(), user.customerId)
            return
        }

        Log.d(TAG, "Checking palm features against server")
        when (val status = sendFeatureCheckApiRequest(leftMatch, rightMatch)) {
            "00" -> {
                Log.d(TAG, "Feature check successful - proceeding with registration")
                registerUser(leftMatch.featureId.toString(), rightMatch.featureId.toString(), user.customerId)
            }
            "01" -> {
                Log.w(TAG, "User already registered")
                handleFailure("User already registered")
            }
            "02" -> {
                Log.w(TAG, "Temporary server issue")
                handleFailure("Temporary issue. Try again later.")
            }
            null -> {
                Log.e(TAG, "Null response from feature check API")
                handleFailure("Server error. Try again later.")
            }
            else -> {
                Log.e(TAG, "Unexpected server response: $status")
                handleFailure("Unexpected server response.")
            }
        }
    }

    private suspend fun registerUser(leftFeatureId: String, rightFeatureId: String, customerId: String) {
        Log.d(TAG, "registerUser() - Sending token API request for customer: $customerId")
        callbackUrl = sendTokenApiRequest(leftFeatureId, rightFeatureId)
        callbackUrl?.let {
            Log.d(TAG, "Received callback URL: $it")
            navigateToQrScan(it, customerId)
        } ?: run {
            Log.e(TAG, "Failed to receive QR URL")
            handleFailure("Failed to receive QR URL")
        }
    }

    private fun registerUserPalms(): Pair<ClientPalmOutput, ClientPalmOutput>? {
        Log.d(TAG, "registerUserPalms() - Registering new palm templates")
        val user = userRepository.getUser() ?: run {
            Log.e(TAG, "User not found in repository")
            return null
        }

        val leftPalm = user.getLeftPalm()
        val rightPalm = user.getRightPalm()
        Log.d(TAG, "Registering left and right palms")

        val leftResult = deviceController.registerPalm(leftPalm)
        val rightResult = deviceController.registerPalm(rightPalm)

        return if (leftResult != null && isRegistrationSuccessful(leftResult) && rightResult != null && isRegistrationSuccessful(rightResult)) {
            Log.d(TAG, "Successfully registered both palms")
            leftResult to rightResult
        } else {
            Log.e(TAG, "Failed to register one or both palms - Left: ${leftResult != null}, Right: ${rightResult != null}")
            null
        }
    }

    private fun isRegistrationSuccessful(output: ClientPalmOutput): Boolean {
        return output != null && output.resultCode == 0 && output.featureId != 0
    }

    private fun retrieveVsFeatureID(): Pair<ClientPalmOutput, ClientPalmOutput>? {
        Log.d(TAG, "retrieveVsFeatureID() - Checking for existing palm features")
        val user = userRepository.getUser() ?: run {
            Log.e(TAG, "User not found in repository")
            return null
        }

        val leftPalm = user.getLeftPalm().frameData
        val rightPalm = user.getRightPalm().frameData
        if (leftPalm == null || rightPalm == null) {
            Log.e(TAG, "Missing frame data - Left: ${leftPalm != null}, Right: ${rightPalm != null}")
            return null
        }

        val leftMatch = deviceController.findMatchingFeatureId(leftPalm)
        val rightMatch = deviceController.findMatchingFeatureId(rightPalm)

        return if (leftMatch != null && rightMatch != null) {
            Log.d(TAG, "Found matching features for both palms")
            leftMatch to rightMatch
        } else {
            Log.e(TAG, "Missing feature matches - Left: ${leftMatch != null}, Right: ${rightMatch != null}")
            null
        }
    }

    private suspend fun sendFeatureCheckApiRequest(leftMatch: ClientPalmOutput, rightMatch: ClientPalmOutput): String? {
        val url = ApiEndpointFactory.getUrl(requireContext(), ApiEndpoint.FEATURE_CHECK)
        Log.d(TAG, "sendFeatureCheckApiRequest() - URL: $url")

        val payload = JSONObject().apply {
            put("left_feature_id", leftMatch.featureId.toString())
            put("right_feature_id", rightMatch.featureId.toString())
        }.toString()
        Log.d(TAG, "Feature check payload: $payload")

        return when (val result = makeSecurePostRequest(requireContext(), url, payload)) {
            is ApiResult.Success -> {
                Log.d(TAG, "Feature check API success - Response: ${result.json}")
                result.json.optJSONObject("data")?.optString("status")
            }
            is ApiResult.HttpError -> {
//                Log.e(TAG, "Feature check HTTP error: ${result.code} - ${result.message}")
                logAndReturnNull("HTTP error: ${result.code}")
            }
            is ApiResult.NetworkError -> {
                Log.e(TAG, "Feature check network error: ${result.message}")
                logAndReturnNull("Network error: ${result.message}")
            }
        }
    }

    private suspend fun sendTokenApiRequest(leftFeatureId: String, rightFeatureId: String): String? {
        val user = userRepository.getUser() ?: run {
            Log.e(TAG, "User not found for token API request")
            return null
        }

        val url = ApiEndpointFactory.getUrl(requireContext(), ApiEndpoint.REGISTRATION_INIT)
        Log.d(TAG, "sendTokenApiRequest() - URL: $url")

        val payload = JSONObject().apply {
            put("customer_id", user.customerId)
            put("customer_name", user.username)
            put("left_feature_id", leftFeatureId)
            put("right_feature_id", rightFeatureId)
        }.toString()
        Log.d(TAG, "Token API payload: $payload")

        return when (val result = makeSecurePostRequest(requireContext(), url, payload)) {
            is ApiResult.Success -> {
                Log.d(TAG, "Token API success - Response: ${result.json}")
                result.json.optJSONObject("data")?.optString("callBackUrl")
            }
            is ApiResult.HttpError -> {
//                Log.e(TAG, "Token API HTTP error: ${result.code} - ${result.message}")
                handleFailure("HTTP error: ${result.code}").let { null }
            }
            is ApiResult.NetworkError -> {
                Log.e(TAG, "Token API network error: ${result.message}")
                handleFailure("Network error: ${result.message}").let { null }
            }
        }
    }

    private fun navigateToQrScan(callbackUrl: String, customerId: String) {
        Log.d(TAG, "navigateToQrScan() - Proceeding to QR scan with callback URL")
        navigate(RegistrationLoadingFragmentDirections.actionLoadingToQrScan(callbackUrl, customerId))
    }

    private fun navigate(direction: androidx.navigation.NavDirections) {
        Log.d(TAG, "navigate() - Executing navigation")
        lifecycleScope.launch(Dispatchers.Main) {
            try {
                findNavController().navigate(direction)
            } catch (e: Exception) {
                Log.e(TAG, "Navigation failed: ${e.message}")
            }
        }
    }

    private fun handleFailure(message: String) {
        Log.e(TAG, "handleFailure() - $message")
        binding.statusText.text = "Registration failed"
        binding.helpText.text = message
        binding.progressIndicator.hide()
        navigate(RegistrationLoadingFragmentDirections.actionLoadingToFailure(message))
    }

    private fun logAndReturnNull(message: String): String? {
        Log.e(TAG, message)
        return null
    }

    override fun onDestroyView() {
        super.onDestroyView()
        Log.d(TAG, "onDestroyView() - Cleaning up resources")
        binding.scanningAnimation.cancelAnimation()
        _binding = null
        deviceController.release()
        Log.d(TAG, "Device released in onDestroyView")
    }

    companion object {
        private const val TAG = "RegistrationLoadingFragment"
    }
}
