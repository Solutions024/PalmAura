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
import androidx.navigation.fragment.findNavController
import com.api.stream.StreamType
import com.api.stream.bean.CaptureFrame
import com.api.stream.enumclass.Hint
import com.google.android.material.button.MaterialButton
import com.palm.aura.R
import com.palm.aura.data.Palm
import com.palm.aura.device.DeviceController
import com.palm.aura.factory.PalmServerFactory
import com.palm.aura.repository.PalmRepository
import com.palm.aura.repository.TransactionDetailsRepository
import com.palm.aura.utils.PalmServer
import com.palm.aura.utils.ShimmerBorderCardView
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.math.BigDecimal
import javax.inject.Inject

@AndroidEntryPoint
class PaymentScanFragment : Fragment(), DeviceController.PalmCaptureListener {

    @Inject lateinit var transactionDetailsRepository: TransactionDetailsRepository
    @Inject lateinit var palmRepository: PalmRepository

    private lateinit var shimmerCardView: ShimmerBorderCardView
    private lateinit var scanButton: MaterialButton
    private lateinit var statusText: TextView
    private lateinit var mainHandler: Handler
    private lateinit var deviceController: DeviceController
    private lateinit var scanInfo: TextView

    private var hasNavigatedToLoading = false
    private var isScanning = false
    private var isStarting = false
    private var capturedPalm: Palm? = null

    private val debounceInterval: Long = 2000
    private var lastClickTime: Long = 0

    companion object {
        private const val TAG = "PaymentScanFragment"
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_payment_scan, container, false).also {
            mainHandler = Handler(Looper.getMainLooper())
            initViews(it)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initDeviceController()
    }

    override fun onDestroy() {
        super.onDestroy()
        releaseResources()
    }

    // region UI Initialization
    private fun initViews(view: View) {
        shimmerCardView = view.findViewById(R.id.cardView)
        scanButton = view.findViewById(R.id.scan_button)
        statusText = view.findViewById(R.id.instructions_text)
        scanInfo = view.findViewById(R.id.scan_info)

        setupPaymentAmountDisplay()
        setupScanButton()
    }

    private fun setupPaymentAmountDisplay() {
        val formattedAmount = transactionDetailsRepository.getTransaction()?.getFormattedAmount()
        statusText.text = getString(R.string.payment_amount_instructions, formattedAmount)
    }

    private fun setupScanButton() {
        scanButton.setOnClickListener {
            handleScanButtonClick()
        }
    }
    // endregion

    // region Scan Logic
    private fun handleScanButtonClick() {
        val currentTime = SystemClock.elapsedRealtime()
        if (currentTime - lastClickTime < debounceInterval) return

        lastClickTime = currentTime
        toggleScan()
    }

    private fun toggleScan() {
        if (isStarting) return

        if (isScanning) {
            stopScan()
            updateButtonText(R.string.start_scan_button_text)
        } else {
            startScan()
            updateButtonText(R.string.stop_scan_button_text)
            updateScanInfoText(R.string.place_your_palm_on_the_scanner)
        }
        isScanning = !isScanning
    }

    private fun updateButtonText(textResId: Int) {
        mainHandler.post {
            scanButton.setText(textResId)
        }
    }

    private fun updateScanInfoText(textResId: Int) {
        mainHandler.post{
            scanInfo.setText(textResId)
        }
    }

    private fun startScan() {
        Log.d(TAG, "Starting palm scan")
        scanButton.isEnabled = false
        isStarting = true
        updateButtonText(R.string.starting_scan_button_text)

        deviceController.openDevice(object : DeviceController.DeviceOpenCallback {
            override fun onDeviceOpenSuccess() {
                if (validateDeviceStatus()) {
                    beginScanning()
                }
                isStarting = false
                scanButton.isEnabled = true
            }

            override fun onDeviceOpenFailed() {
                Log.e(TAG, "Failed to open device.")
                showErrorMessage("Device open failed!")
                resetScanState()
            }

            override fun onDeviceOpenStarting() {
                Log.d(TAG, "Device opening...")
            }
        })
    }

    private fun beginScanning() {
        deviceController.startScan()
        shimmerCardView.startShimmer()
        Log.d(TAG, "Scanning started")
    }

    private fun stopScan() {
        deviceController.stopScan()
        shimmerCardView.stopShimmer()
        Log.d(TAG, "Scan stopped")
    }

    private fun resetScanState() {
        isStarting = false
        isScanning = false
        scanButton.isEnabled = true
        updateButtonText(R.string.start_scan_button_text)
    }

    private fun validateDeviceStatus(): Boolean {
        return when {
            deviceController.getAlgorithmStatus() != DeviceController.AlgorithmStatus.ENABLED -> {
                showErrorMessage("Algorithm initialization failed!")
                false
            }
            !deviceController.isPalmClientCreated() -> {
                showErrorMessage("Server connection failed!")
                false
            }
            !deviceController.isDeviceDefined() -> {
                showErrorMessage("No device detected!")
                false
            }
            else -> true
        }
    }
    // endregion

    // region Device Controller
    private fun initDeviceController() {
        Log.d(TAG, "Initializing device controller")
        val palmServer = PalmServerFactory.fromResources(this)
        deviceController = createDeviceController(palmServer).apply {
            setActiveStreamType(StreamType.IR)
            setPalmCaptureListener(this@PaymentScanFragment)
        }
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

    private fun releaseResources() {
        deviceController.release()
        Log.d(TAG, "Device resources released")
    }
    // endregion

    // region Palm Capture Callbacks
    override fun onPalmCaptured(captureFrame: CaptureFrame) {
        Log.d(TAG, "Palm captured: ${captureFrame.palmType}")

        capturedPalm = Palm.fromCaptureFrame(captureFrame)
        palmRepository.setPalm(capturedPalm!!)

        lifecycleScope.launch {
            stopScan()
            releaseResources()
            navigateToPaymentLoading()
        }
    }

    override fun onPalmHint(hint: Hint) {
        Log.d(TAG, "Palm hint: $hint")
    }
    // endregion

    // region Navigation
    private fun navigateToPaymentLoading() {
        if (hasNavigatedToLoading) return
        hasNavigatedToLoading = true

        mainHandler.post {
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
    // endregion

    // region Helpers
    private fun showErrorMessage(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    }
    // endregion
}