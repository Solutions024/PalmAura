package com.palm.aura.ui.payment

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import com.api.stream.StreamType
import com.api.stream.bean.CaptureFrame
import com.api.stream.enumclass.Hint
import com.google.android.material.button.MaterialButton
import com.palm.aura.R
import com.palm.aura.data.Palm
import com.palm.aura.device.DeviceController
import com.palm.aura.utils.PalmServer
import com.palm.aura.utils.ShimmerBorderCardView
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.*

/**
 * Fragment responsible for scanning palm biometrics for payment processing.
 */
class PaymentScanFragment : Fragment(), DeviceController.PalmCaptureListener {

    companion object {
        private const val TAG = "PaymentScanFragment"
        public const val ARG_AMOUNT = "payment_amount"
    }

    // UI Components
    private lateinit var shimmerCardView: ShimmerBorderCardView
    private lateinit var scanButton: MaterialButton
    private lateinit var statusText: TextView

    // Core components
    private lateinit var mainHandler: Handler
    private lateinit var deviceController: DeviceController
    private lateinit var paymentAmount: BigDecimal

    // State tracking
    private var hasNavigatedToLoading = false
    private var isScanning = false
    private var isStarting = false

    // Captured data
    private var capturedPalm: Palm? = null

    private val debounceInterval: Long = 2000
    private var lastClickTime: Long = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        extractArguments()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_payment_scan, container, false).also { view ->
            mainHandler = Handler(Looper.getMainLooper())
            initUI(view)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initDeviceController()
    }

    private fun extractArguments() {
        arguments?.let { args ->
            if (args.containsKey(ARG_AMOUNT)) {
                paymentAmount = args.getSerializable(ARG_AMOUNT) as BigDecimal
            } else {
                Log.e(TAG, "Required payment amount argument missing")
                navigateBack()
            }
        } ?: run {
            Log.e(TAG, "No arguments provided to fragment")
            navigateBack()
        }
    }

    private fun navigateBack() {
        NavHostFragment.findNavController(this).popBackStack()
    }

    private fun initUI(view: View) {
        // Initialize UI components
        shimmerCardView = view.findViewById(R.id.cardView)
        scanButton = view.findViewById(R.id.scan_button)
        statusText = view.findViewById(R.id.instructions_text)

        // Set up payment amount display
        val formattedAmount = String.format(Locale.US, "%.2f", paymentAmount)
        statusText.text = getString(R.string.payment_amount_instructions, formattedAmount)

        // Set up scan button behavior with debounce
        scanButton.setOnClickListener {
            val currentTime = SystemClock.elapsedRealtime()
            if (currentTime - lastClickTime < debounceInterval) {
                // Ignore the click as it's within the debounce interval
                return@setOnClickListener
            }
            lastClickTime = currentTime
            toggleScan()
        }
    }

    private fun toggleScan() {
        when {
            isStarting -> {
                // Ignore click if already starting
                return
            }
            isScanning -> {
                stopScan()
                scanButton.setText(R.string.start_scan_button_text)
            }
            else -> {
                startScan()
                scanButton.setText(R.string.stop_scan_button_text)
            }
        }
        isScanning = !isScanning
    }

    private fun initDeviceController() {
        Log.d(TAG, "Initializing device controller")

        val palmServer = createPalmServer()
        deviceController = createDeviceController(palmServer)

        deviceController.setActiveStreamType(StreamType.IR)
        deviceController.setPalmCaptureListener(this)
    }

    private fun createPalmServer(): PalmServer {
        return PalmServer.Companion.Builder(
            getString(R.string.PALM_SERVER_COMPANY_ID),
            getString(R.string.PALM_SERVER_SN),
            getString(R.string.PALM_SERVER_IP),
            getString(R.string.PALM_SERVER_PORT),
            getString(R.string.PALM_SERVER_HOSTNAME)
        ).build()
    }

    private fun createDeviceController(palmServer: PalmServer): DeviceController {
        val modelPath = requireContext().filesDir.toString() + "/models/"
        return DeviceController(
            mainHandler,
            palmServer,
            modelPath,
            requireContext()
        )
    }

    private fun startScan() {
        Log.d(TAG, "Starting palm scan for amount: $paymentAmount")
        scanButton.isEnabled = false
        isStarting = true
        scanButton.setText(R.string.starting_scan_button_text)

        deviceController.openDevice(object : DeviceController.DeviceOpenCallback {
            override fun onDeviceOpenSuccess() {
                if (!validateDeviceStatus()) return
                beginScanning()
            }

            override fun onDeviceOpenFailed() {
                Log.e(TAG, "Failed to open device.")
                showErrorMessage("Device open failed!")
                isStarting = false
                scanButton.isEnabled = true
                scanButton.setText(R.string.start_scan_button_text)
            }
        })
    }

    private fun beginScanning() {
        deviceController.startScan()
        shimmerCardView.startShimmer()
        Log.d(TAG, "Device opened successfully, scanning started.")
        isStarting = false
        scanButton.isEnabled = true
    }

    private fun validateDeviceStatus(): Boolean {
        when {
            deviceController.getAlgorithmStatus() != DeviceController.AlgorithmStatus.ENABLED -> {
                showErrorMessage("Algorithm initialization failed!")
                return false
            }
            !deviceController.isPalmClientCreated() -> {
                showErrorMessage("Server connection failed!")
                return false
            }
            !deviceController.isDeviceDefined() -> {
                showErrorMessage("No device detected!")
                return false
            }
        }
        return true
    }

    private fun stopScan() {
        deviceController.stopScan()
        shimmerCardView.stopShimmer()
        Log.d(TAG, "Scan stopped.")
    }

    private fun showErrorMessage(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    }

    override fun onPalmCaptured(captureFrame: CaptureFrame) {
        Log.d(TAG, "Palm captured: ${captureFrame.palmType}")

        // Use the factory method from our secure Palm class
        capturedPalm = Palm.fromCaptureFrame(captureFrame)
        lifecycleScope.launch {
            stopScan()
            releaseResources()
        }
        navigateToPaymentLoading()
    }

    override fun onPalmHint(hint: Hint) {
        Log.d(TAG, "Palm hint: $hint")
        // Update UI with hints (could add this functionality)
    }

    private fun navigateToPaymentLoading() {
        if (hasNavigatedToLoading) return
        hasNavigatedToLoading = true

        mainHandler.post {
            val navController: NavController = NavHostFragment.findNavController(this)

            capturedPalm?.let { palm ->
                val args = Bundle().apply {
                    putString(PaymentLoadingFragment.ARG_AMOUNT, paymentAmount.toString())
                    putString(PaymentLoadingFragment.ARG_CURRENCY, "BDT")
                    putSerializable(PaymentLoadingFragment.ARG_PALM, palm)
                }

                navController.navigate(
                    R.id.action_paymentScanFragment_to_paymentLoadingFragment,
                    args
                )
            } ?: run {
                Log.e(TAG, "Cannot navigate: No palm captured")
                showErrorMessage("Scan failed, please try again")
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        releaseResources()
    }

    private fun releaseResources() {
        deviceController.release()
        Log.d(TAG, "Device resources released")
    }
}
