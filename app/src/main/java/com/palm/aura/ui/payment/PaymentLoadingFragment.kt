package com.palm.aura.ui.payment

import android.os.*
import android.util.Log
import android.view.*
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.airbnb.lottie.LottieDrawable
import com.api.stream.bean.ClientPalmOutput
import com.palm.aura.R
import com.palm.aura.data.*
import com.palm.aura.databinding.FragmentPaymentLoadingBinding
import com.palm.aura.device.DeviceController
import com.palm.aura.external.http.*
import com.palm.aura.factory.*
import com.palm.aura.repository.*
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.serialization.json.Json
import org.json.JSONObject
import java.time.LocalDateTime
import javax.inject.Inject

@AndroidEntryPoint
class PaymentLoadingFragment : Fragment() {

    @Inject lateinit var palmRepository: PalmRepository
    @Inject lateinit var transactionDetailsRepository: TransactionDetailsRepository
    @Inject lateinit var transactionDetailsHistoryRepository: TransactionDetailsHistoryRepository

    private var _binding: FragmentPaymentLoadingBinding? = null
    private val binding get() = _binding!!

    private lateinit var deviceController: DeviceController
    private lateinit var mainHandler: Handler
    private val coroutineScope = CoroutineScope(Dispatchers.Main)
    private var paymentJob: Job? = null

    private var hasNavigated = false

    companion object {
        private const val TAG = "PaymentLoadingFragment"
        private const val ANIMATION_SPEED = 1.5f
        private const val VERIFICATION_DELAY_MS = 1500L
        private const val AUTHORIZATION_DELAY_MS = 1500L
        private const val PROCESSING_DELAY_MS = 500L
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPaymentLoadingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        mainHandler = Handler(Looper.getMainLooper())
        initializeDeviceController()
        setupAnimation()
        displayTransactionDetails()
        startPaymentProcess()
    }

    private fun initializeDeviceController() {
        val palmServer = PalmServerFactory.fromResources(this)
        val modelPath = requireContext().filesDir.toString() + "/models/"

        deviceController = DeviceController(mainHandler, palmServer, modelPath, requireContext())
        deviceController.openDevice(object : DeviceController.DeviceOpenCallback {
            override fun onDeviceOpenStarting() {
                Log.d(TAG, "Opening device...")
            }

            override fun onDeviceOpenSuccess() {
                if (isDeviceReady()) {
                    Log.d(TAG, "Device ready")
                } else {
                    failWithMessage("Device not ready", null)
                }
            }

            override fun onDeviceOpenFailed() {
                failWithMessage("Failed to open device", null)
            }
        })
    }

    private fun isDeviceReady(): Boolean {
        return deviceController.getAlgorithmStatus() == DeviceController.AlgorithmStatus.ENABLED &&
                deviceController.isPalmClientCreated() &&
                deviceController.isDeviceDefined()
    }

    private fun setupAnimation() {
        binding.loadingAnimation.apply {
            setAnimation(R.raw.payment_processing_animation)
            repeatCount = LottieDrawable.INFINITE
            speed = ANIMATION_SPEED
            enableMergePathsForKitKatAndAbove(true)
            playAnimation()
        }
    }

    private fun displayTransactionDetails() {
        val transaction = transactionDetailsRepository.getTransaction()
        binding.amountValue.text = transaction?.getFormattedAmount() ?: "N/A"
        binding.dateValue.text = transaction?.getFormattedTimestamp() ?: "N/A"
    }

    private fun startPaymentProcess() {
        paymentJob = coroutineScope.launch {
            if (!verifyPalm()) return@launch
            delay(AUTHORIZATION_DELAY_MS)
            processPayment()
        }
    }

    private suspend fun verifyPalm(): Boolean {
        updateLoadingState(R.string.verifying_payment)
        delay(VERIFICATION_DELAY_MS)

        val palm = palmRepository.getPalm()
        return if (palm == null) {
            failWithMessage("Palm not authenticated", null)
            false
        } else true
    }

    private suspend fun processPayment() {
        updateLoadingState(R.string.processing_payment)
        delay(PROCESSING_DELAY_MS)

        val palm = palmRepository.getPalm()
        val frameData = palm?.frameData ?: run {
            failWithMessage("Palm data missing", null)
            return
        }

        val palmMatch = deviceController.findMatchingFeatureId(frameData)
        if (palmMatch?.resultCode != 0) {
            failWithMessage("User not Registered", null)
            return
        }

        val transaction = transactionDetailsRepository.getTransaction()
        val amount = transaction?.amount ?: "0.00"
        val palmType = palm.palmType

        val responseData = sendPaymentApiRequest(palmMatch, palmType, amount)
        if (responseData.isNullOrEmpty()) {
            return
        }

        try {
            val paymentData = Json.decodeFromString<PaymentData>(responseData)
            val isSuccess = paymentData.paymentInfo.statusCode == "00_0000_000"

            if (isSuccess) {
                transaction?.apply {
                    transactionStatus = TransactionStatus.SUCCESS
                    walletNumber = paymentData.wallet
                    transactionId = paymentData.paymentInfo.txnId
                    referenceNumber = paymentData.paymentInfo.paymentReferenceId
                    orderId = paymentData.paymentInfo.orderId
                    timestamp = LocalDateTime.now()
                    transactionDetailsHistoryRepository.addToHistory(toEntity())
                }
                navigateToSuccess()
            } else {
                failWithMessage("Payment unsuccessful", null)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse response", e)
            failWithMessage("Invalid response format", null)
        }
    }

    private suspend fun sendPaymentApiRequest(
        palmMatch: ClientPalmOutput,
        palmType: Int,
        amount: String
    ): String? {
        val url = ApiEndpointFactory.getUrl(requireContext(), ApiEndpoint.PAYMENT)

        val payload = JSONObject().apply {
            put("amount", amount.replace(",", ""))
            put("feature_id", palmMatch.featureId.toString())
            put("palm_type", palmType)
        }.toString()

        Log.d(TAG, "Sending payload: $payload")

        return when (val result = makeSecurePostRequest(requireContext(), url, payload)) {
            is ApiResult.Success -> {
                Log.d(TAG, "Response: ${result.json}")
                result.json.optJSONObject("data")?.toString()
            }
            is ApiResult.HttpError -> {
                failWithMessage("HTTP Error: ${result.code}", result.json)
                null
            }
            is ApiResult.NetworkError -> {
                failWithMessage("Network Error: ${result.message}", null)
                null
            }
        }
    }

    private fun updateLoadingState(resId: Int) {
        binding.loadingText.setText(resId)
    }

    private fun failWithMessage(defaultMessage: String, errorResponse: JSONObject? = null) {
        if (errorResponse != null) {
            val (message, reason) = parseErrorMessage(errorResponse)?: Pair("Transaction Failed", "Error code: 999_888_1111")
            Log.e(TAG, "Payment failed: $message \nError response: $errorResponse")
            navigateToFailure(message, "Error code: $reason")
        } else {
            navigateToFailure(defaultMessage, "Error code: 000_001")
        }

    }

    private fun parseErrorMessage(errorResponse: JSONObject?): Pair<String, String>? {
        return try {
            errorResponse?.let { response ->
                Log.d(TAG, "parseErrorMessage: Raw error response: ${response.toString()}")

                // FIRST check if details is an object
                val detailsObject = response.optJSONObject("details")
                if (detailsObject != null) {
                    Log.d(TAG, "parseErrorMessage: Found details object")
                    val message = detailsObject.optString("message", "Transaction Failed").takeIf { it.isNotEmpty() } ?: "Transaction Failed"
                    val reason = detailsObject.optString("reason", "Unknown").takeIf { it.isNotEmpty() } ?: "Unknown"
                    Log.d(TAG, "parseErrorMessage: Parsed message: '$message', reason: '$reason'")
                    return Pair(message, reason)
                }

                // THEN check if details is a string (only if not an object)
                val detailsString = response.optString("details", "")
                if (detailsString.isNotEmpty() && detailsString != "null") {
                    Log.d(TAG, "parseErrorMessage: Using string details: '$detailsString'")
                    return Pair(detailsString, "Unknown")
                }

                // Final fallback to top-level message
                val rootMessage = response.optString("message", "Transaction failed")
                Log.d(TAG, "parseErrorMessage: Using root message: '$rootMessage'")
                return Pair(rootMessage, "Unknown")
            }
        } catch (e: Exception) {
            Log.e(TAG, "parseErrorMessage: Error parsing error message", e)
            null
        }
    }

    private fun showError(message: String) {
        if (!isAdded || view == null) return
        binding.loadingText.text = message
    }

    private fun navigateToSuccess() {
        if (hasNavigated || !isAdded || view == null) return
        hasNavigated = true
        findNavController().navigate(
            PaymentLoadingFragmentDirections.actionPaymentLoadingFragmentToPaymentSuccessFragment()
        )
    }

    private fun navigateToFailure(message: String, reason: String) {
        if (hasNavigated || !isAdded || view == null) return
        hasNavigated = true
        findNavController().navigate(
            PaymentLoadingFragmentDirections.actionPaymentLoadingFragmentToPaymentFailureFragment(
                message, reason
            )
        )
    }

    override fun onDestroyView() {
        paymentJob?.cancel()
        binding.loadingAnimation.cancelAnimation()
        deviceController.release()
        _binding = null
        super.onDestroyView()
    }
}
