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
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.api.stream.StreamType
import com.api.stream.bean.CaptureFrame
import com.api.stream.enumclass.Hint
import com.google.android.material.button.MaterialButton
import com.palm.aura.R
import com.palm.aura.data.Palm
import com.palm.aura.data.TransactionDetails
import com.palm.aura.device.DeviceController
import com.palm.aura.factory.PalmServerFactory
import com.palm.aura.repository.PalmRepository
import com.palm.aura.repository.TransactionDetailsRepository
import com.palm.aura.utils.PalmServer
import com.palm.aura.utils.ShimmerBorderCardView
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.Locale
import javax.inject.Inject

/**
 * Fragment responsible for scanning palm biometrics for payment processing.
 */
@AndroidEntryPoint
class PaymentScanFragment : Fragment(), DeviceController.PalmCaptureListener {

    @Inject
    lateinit var transactionDetailsRepository: TransactionDetailsRepository

    @Inject
    lateinit var palmRepository: PalmRepository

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

    companion object {
        private const val TAG = "PaymentScanFragment"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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

    private fun navigateBack() {
        NavHostFragment.findNavController(this).popBackStack()
    }

    private fun initUI(view: View) {
        // Initialize UI components
        shimmerCardView = view.findViewById(R.id.cardView)
        scanButton = view.findViewById(R.id.scan_button)
        statusText = view.findViewById(R.id.instructions_text)

        // Set up payment amount display
        val formattedAmount =
            transactionDetailsRepository.getTransaction()?.getFormattedAmount()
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

        val palmServer = PalmServerFactory.fromResources(this)
        deviceController = createDeviceController(palmServer)
        deviceController.setActiveStreamType(StreamType.IR)
        deviceController.setPalmCaptureListener(this)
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
        Log.d(TAG, "Starting palm scan for amount: ${transactionDetailsRepository.getTransaction()?.amount}")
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
        palmRepository.setPalm(capturedPalm!!)

        lifecycleScope.launch {
            stopScan()
            releaseResources()
        }
        navigateToPaymentLoading()
    }

    override fun onPalmHint(hint: Hint) {
        Log.d(TAG, "Palm hint: $hint")
    }

    private fun navigateToPaymentLoading() {
        if (hasNavigatedToLoading) return
        hasNavigatedToLoading = true

        mainHandler.post {
            NavHostFragment.findNavController(this)
            capturedPalm?.let {
                findNavController().navigate(
                    PaymentScanFragmentDirections.actionPaymentScanFragmentToPaymentLoadingFragment()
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
