package com.palm.aura.ui.registration

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.api.stream.StreamType
import com.api.stream.bean.CaptureFrame
import com.api.stream.enumclass.Hint
import com.palm.aura.R
import com.palm.aura.data.Palm
import com.palm.aura.data.User
import com.palm.aura.databinding.FragmentRegistrationBinding
import com.palm.aura.device.DeviceController
import com.palm.aura.factory.PalmServerFactory
import com.palm.aura.repository.UserRepository
import com.palm.aura.utils.PalmServer
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class RegistrationFragment : Fragment(), DeviceController.PalmCaptureListener {

    @Inject lateinit var userRepository: UserRepository
    private lateinit var deviceController: DeviceController
    private lateinit var mainHandler: Handler

    private var _binding: FragmentRegistrationBinding? = null
    private val binding get() = _binding!!

    private enum class CaptureState {
        IDLE,
        CAPTURING_LEFT_PALM,
        CAPTURING_RIGHT_PALM,
        COMPLETE
    }

    private var captureState = CaptureState.IDLE
    private var capturedLeftPalm: Palm? = null
    private var capturedRightPalm: Palm? = null
    private var isScanning = false
    private var isStarting = false
    private var hasNavigatedToVerification = false

    private val debounceInterval: Long = 2000
    private var lastClickTime: Long = 0

    companion object {
        private const val TAG = "RegistrationFragment"
        private const val CAPTURE_TIMEOUT = 30000L // 30 seconds timeout
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRegistrationBinding.inflate(inflater, container, false)
        mainHandler = Handler(Looper.getMainLooper())
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initDeviceController()
        setupViews()
    }

    // region UI Setup
    private fun setupViews() {
        setupScanButton()
        updateScanInfoText(R.string.ready_to_start_scan)
        binding.scanButton.isEnabled = true
    }

    private fun updateButtonText(textResId: Int) {
        mainHandler.post {
            binding.scanButton.setText(textResId)
        }
    }

    private fun updateScanInfoText(textResId: Int) {
        mainHandler.post {
            binding.scanInfo.setText(textResId)
        }
    }

    private fun setupScanButton() {
        binding.scanButton.setOnClickListener {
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
            resetCaptureState()
            updateButtonText(R.string.start_scan_button_text)
            updateScanInfoText(R.string.ready_to_start_scan)
        } else {
            startScan()
            updateButtonText(R.string.stop_scan_button_text)
            updateScanInfoText(R.string.place_left_palm_on_scanner)
            captureState = CaptureState.CAPTURING_LEFT_PALM
            startCaptureTimeout()
        }
        isScanning = !isScanning
    }

    private fun startCaptureTimeout() {
        mainHandler.removeCallbacks(captureTimeoutRunnable)
        mainHandler.postDelayed(captureTimeoutRunnable, CAPTURE_TIMEOUT)
    }

    private val captureTimeoutRunnable = Runnable {
        if (captureState != CaptureState.COMPLETE) {
            showErrorMessage("Capture timed out. Please try again.")
            stopScan()
            resetCaptureState()
            updateButtonText(R.string.start_scan_button_text)
            updateScanInfoText(R.string.ready_to_start_scan)
        }
    }

    private fun resetCaptureState() {
        captureState = CaptureState.IDLE
        capturedLeftPalm = null
        capturedRightPalm = null
        mainHandler.removeCallbacks(captureTimeoutRunnable)
    }

    private fun startScan() {
        Log.d(TAG, "Starting palm scan")
        binding.scanButton.isEnabled = false
        isStarting = true

        deviceController.openDevice(object : DeviceController.DeviceOpenCallback {
            override fun onDeviceOpenSuccess() {
                if (validateDeviceStatus()) {
                    beginScanning()
                }
                isStarting = false
                binding.scanButton.isEnabled = true
            }

            override fun onDeviceOpenFailed() {
                Log.e(TAG, "Failed to open device.")
                showErrorMessage("Device open failed!")
                resetScanState()
            }

            override fun onDeviceOpenStarting() {
                updateButtonText(R.string.starting_scan_button_text)
            }
        })
    }

    private fun beginScanning() {
        deviceController.startScan()
        binding.cardView.startShimmer()
        Log.d(TAG, "Scanning started")
    }

    private fun stopScan() {
        deviceController.stopScan()
        binding.cardView.stopShimmer()
        Log.d(TAG, "Scan stopped")
    }

    private fun resetScanState() {
        isStarting = false
        isScanning = false
        binding.scanButton.isEnabled = true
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
            setPalmCaptureListener(this@RegistrationFragment)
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
        // Use a safeguard to prevent multiple release calls
        try {
            if (this::deviceController.isInitialized) {
                Log.d(TAG, "Releasing device resources")
                deviceController.stopScan()
                deviceController.release()
                Log.d(TAG, "Device resources released")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing resources", e)
        }
    }
    // endregion

    // region Palm Capture Callbacks
    override fun onPalmCaptured(captureFrame: CaptureFrame) {
        Log.d(TAG, "Palm captured. Type: ${captureFrame.palmType}, Timestamp: ${System.currentTimeMillis()}")

        when (captureState) {
            CaptureState.CAPTURING_LEFT_PALM -> handleLeftPalmCapture(captureFrame)
            CaptureState.CAPTURING_RIGHT_PALM -> handleRightPalmCapture(captureFrame)
            CaptureState.COMPLETE -> {
                Log.d(TAG, "Both palms already captured. Ignoring additional captures.")
                return
            }
            else -> {
                Log.w(TAG, "Received palm capture in unexpected state: $captureState")
                return
            }
        }
    }

    private fun handleLeftPalmCapture(captureFrame: CaptureFrame) {
        if (captureFrame.palmType != Palm.LEFT_PALM) {
            Log.d(TAG, "Waiting for left palm. Ignoring right palm capture.")
            updateScanInfoText(R.string.place_left_palm_on_scanner)
            return
        }

        capturedLeftPalm = Palm.fromCaptureFrame(captureFrame)
        Log.d(TAG, "Successfully captured LEFT palm: ${capturedLeftPalm?.summaryString()}")

        // Transition to right palm capture
        captureState = CaptureState.CAPTURING_RIGHT_PALM
        updateScanInfoText(R.string.place_right_palm_on_scanner)
        startCaptureTimeout() // Reset timeout for right palm
    }

    private fun handleRightPalmCapture(captureFrame: CaptureFrame) {
        if (captureFrame.palmType != Palm.RIGHT_PALM) {
            Log.d(TAG, "Waiting for right palm. Ignoring left palm capture.")
            updateScanInfoText(R.string.place_right_palm_on_scanner)
            return
        }

        capturedRightPalm = Palm.fromCaptureFrame(captureFrame)
        Log.d(TAG, "Successfully captured RIGHT palm: ${capturedRightPalm?.summaryString()}")

        // Both palms captured
        captureState = CaptureState.COMPLETE
        processCompleteRegistration()
    }

    private fun processCompleteRegistration() {
        try {
            val user = User.create(
                username = "user",
                leftPalm = capturedLeftPalm!!,
                rightPalm = capturedRightPalm!!
            )
            userRepository.setUser(user)
            Log.i(TAG, "User successfully created and stored: $user")

            // Update UI
            updateScanInfoText(R.string.registration_complete)
            isScanning = false
            updateButtonText(R.string.start_scan_button_text)
            mainHandler.removeCallbacks(captureTimeoutRunnable)

            // Use lifecycle-scoped coroutine for clean resource handling
            lifecycleScope.launch {
                stopScan()
                releaseResources()
                navigateToVerification()
            }
        } catch (e: Exception) {
            Log.e(TAG, "User creation failed", e)
            showErrorMessage("Registration failed. Please try again.")
            resetCaptureState()
            updateScanInfoText(R.string.ready_to_start_scan)
        }
    }
    // endregion

    // region Navigation
    private fun navigateToVerification() {
        if (hasNavigatedToVerification) return
        hasNavigatedToVerification = true

        mainHandler.post {
            findNavController().navigate(
                RegistrationFragmentDirections.actionRegistrationToLoading()
            )
            Log.d(TAG, "navigate to registration loading fragment")
        }
    }
    // endregion

    // region Palm Hint Handling
    override fun onPalmHint(hint: Hint) {
        Log.d(TAG, "Palm hint: $hint")
        handlePalmHint(hint)
    }

    private fun handlePalmHint(hint: Hint) {
//        val (messageResId, shouldContinue) = when (hint) {
//            Hint.BIG_POSE -> Pair(R.string.big_pose, false)
//            Hint.QUALITY_ERROR -> Pair(R.string.face_palm_towards_camera, false)
//            Hint.REGISTER_QUALITY_ERROR -> Pair(R.string.open_straighten_palms, false)
//            Hint.LIVENESS_ERROR -> Pair(R.string.face_palm_towards_camera, false)
//            Hint.IR_DARKNESS -> Pair(R.string.palm_slightly_closer, true)
//            Hint.IR_OVER_EXPOSE -> Pair(R.string.palm_slightly_away, true)
//            Hint.RGB_DARKNESS -> Pair(R.string.palm_slightly_closer, true)
//            Hint.RGB_OVER_EXPOSE -> Pair(R.string.palm_slightly_away, true)
//            Hint.REGISTER_IR_DARKNESS -> Pair(R.string.palm_slightly_closer, true)
//            Hint.REGISTER_IR_OVER_EXPOSE -> Pair(R.string.palm_slightly_away, true)
//            Hint.REGISTER_RGB_DARKNESS -> Pair(R.string.palm_slightly_closer, true)
//            Hint.REGISTER_RGB_OVER_EXPOSE -> Pair(R.string.palm_slightly_away, true)
//            Hint.LIVENESS_COLOR_GRAY_ERROR -> Pair(R.string.face_palm_towards_camera, false)
//            Hint.RELIABILITY_IR_ERROR -> Pair(R.string.palm_clear_no_abnormalities, false)
//            Hint.RELIABILITY_RGB_ERROR -> Pair(R.string.palm_clear_no_abnormalities, false)
//            Hint.REGISTER_RELIABILITY_IR_ERROR -> Pair(R.string.palm_clear_no_abnormalities, false)
//            Hint.REGISTER_RELIABILITY_RGB_ERROR -> Pair(R.string.palm_clear_no_abnormalities, false)
//            Hint.UNEXPECTED_CENTER_BOX_POS -> Pair(R.string.palm_center_screen, false)
//            Hint.PALM_IS_MOVING -> Pair(R.string.keep_palm_still, false)
//            else -> Pair(R.string.unknown_hint, true)
//        }
//
//        showErrorMessage(getString(messageResId))
    }
    // endregion

    // region Helpers
    private fun showErrorMessage(message: String) {
        mainHandler.post {
            binding.scanInfo.text = message
        }
    }

    // Helper extension for logging
    private fun Palm.summaryString(): String {
        return "Palm(type=$palmType, id=${hashCode()}, features=...)"
    }
    // endregion

    // region Lifecycle Methods
    override fun onPause() {
        super.onPause()
        // Stop scanning if fragment is paused
        if (isScanning) {
            stopScan()
            isScanning = false
            updateButtonText(R.string.start_scan_button_text)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // Clear callbacks
        mainHandler.removeCallbacksAndMessages(null)
        _binding = null
    }

    override fun onDestroy() {
        // Ensure resources are properly released
        releaseResources()
        super.onDestroy()
    }
    // endregion
}