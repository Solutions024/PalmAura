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
    private var _binding: FragmentRegistrationBinding? = null
    private val binding get() = _binding!!

    private lateinit var deviceController: DeviceController

    private var state = State()
    private val mainHandler = Handler(Looper.getMainLooper())

    private data class State(
        var isScanning: Boolean = false,
        var isStarting: Boolean = false,
        var hasNavigated: Boolean = false,
        var captureState: CaptureState = CaptureState.IDLE,
        var capturedLeftPalm: Palm? = null,
        var capturedRightPalm: Palm? = null,
        var lastClickTime: Long = 0L
    )

    private enum class CaptureState { IDLE, CAPTURING_LEFT_PALM, CAPTURING_RIGHT_PALM, COMPLETE }

    companion object {
        private const val TAG = "RegistrationFragment"
        private const val DEBOUNCE_MS = 2000L
        private const val TIMEOUT_MS = 30000L
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentRegistrationBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        initDeviceController()
        setupScanButton()
        updateUI(R.string.ready_to_start_scan, R.string.start_scan_button_text)
    }

    private fun setupScanButton() {
        binding.scanButton.setOnClickListener {
            if (SystemClock.elapsedRealtime() - state.lastClickTime < DEBOUNCE_MS || state.isStarting) return@setOnClickListener
            state.lastClickTime = SystemClock.elapsedRealtime()

            state.isScanning = !state.isScanning
            if (state.isScanning) startScan() else stopScan()
        }
    }

    private fun startScan() {
        state.isStarting = true
        binding.scanButton.isEnabled = false
        updateUI(R.string.place_left_palm_on_scanner, R.string.starting_scan_button_text)

        deviceController.openDevice(object : DeviceController.DeviceOpenCallback {
            override fun onDeviceOpenSuccess() {
                if (!validateDevice()) return resetScanState()
                deviceController.startScan()
                state.captureState = CaptureState.CAPTURING_LEFT_PALM
                startTimeout()
                binding.cardView.startShimmer()
                updateUI(R.string.place_left_palm_on_scanner, R.string.stop_scan_button_text)
                binding.scanButton.isEnabled = true
                state.isStarting = false
            }

            override fun onDeviceOpenFailed() = resetWithError("Device open failed!")
            override fun onDeviceOpenStarting() = updateUI(buttonText = R.string.starting_scan_button_text)
        })
    }

    private fun stopScan() {
        deviceController.stopScan()
        resetTimeout()
        state = State()
        binding.cardView.stopShimmer()
        updateUI(R.string.ready_to_start_scan, R.string.start_scan_button_text)
    }

    private fun validateDevice(): Boolean {
        return when {
            deviceController.getAlgorithmStatus() != DeviceController.AlgorithmStatus.ENABLED ->
                errorAndReturnFalse("Algorithm failed to initialize.")
            !deviceController.isPalmClientCreated() -> errorAndReturnFalse("Palm server not connected.")
            !deviceController.isDeviceDefined() -> errorAndReturnFalse("No scanner detected.")
            else -> true
        }
    }

    private fun errorAndReturnFalse(msg: String): Boolean {
        showError(msg)
        return false
    }

    private fun startTimeout() {
        mainHandler.postDelayed(::onTimeout, TIMEOUT_MS)
    }

    private fun resetTimeout() {
        mainHandler.removeCallbacksAndMessages(null)
    }

    private fun onTimeout() {
        showError("Capture timed out. Please try again.")
        stopScan()
    }

    override fun onPalmCaptured(frame: CaptureFrame) {
        when (state.captureState) {
            CaptureState.CAPTURING_LEFT_PALM -> {
                if (frame.palmType != Palm.LEFT_PALM) return updateUI(R.string.place_left_palm_on_scanner)
                state.capturedLeftPalm = Palm.fromCaptureFrame(frame)
                state.captureState = CaptureState.CAPTURING_RIGHT_PALM
                updateUI(R.string.place_right_palm_on_scanner)
                startTimeout()
            }

            CaptureState.CAPTURING_RIGHT_PALM -> {
                if (frame.palmType != Palm.RIGHT_PALM) return updateUI(R.string.place_right_palm_on_scanner)
                state.capturedRightPalm = Palm.fromCaptureFrame(frame)
                lifecycleScope.launch { completeRegistration() }
            }

            else -> Log.w(TAG, "Unexpected capture state: ${state.captureState}")
        }
    }

    private suspend fun completeRegistration() {
        try {
            val user = User.create("user", state.capturedLeftPalm!!, state.capturedRightPalm!!)
            userRepository.setUser(user)
            updateUI(R.string.registration_complete, R.string.start_scan_button_text)
            stopScan()
            releaseResources()
            navigateNext()
        } catch (e: Exception) {
            Log.e(TAG, "Registration failed", e)
            showError("Registration failed. Try again.")
            state.captureState = CaptureState.IDLE
        }
    }

    private fun navigateNext() {
        if (state.hasNavigated) return
        state.hasNavigated = true
        findNavController().navigate(RegistrationFragmentDirections.actionRegistrationToLoading())
    }

    private fun resetScanState() {
        stopScan()
        binding.scanButton.isEnabled = true
    }

    private fun resetWithError(message: String) {
        showError(message)
        resetScanState()
    }

    private fun updateUI(infoText: Int? = null, buttonText: Int? = null) {
        infoText?.let { binding.scanInfo.setText(it) }
        buttonText?.let { binding.scanButton.setText(it) }
    }

    private fun showError(msg: String) {
        binding.scanInfo.text = msg
    }

    private fun initDeviceController() {
        val modelPath = "${requireContext().filesDir}/models/"
        val palmServer = PalmServerFactory.fromResources(this)

        deviceController = DeviceController(mainHandler, palmServer, modelPath, requireContext()).apply {
            setActiveStreamType(StreamType.IR)
            setPalmCaptureListener(this@RegistrationFragment)
        }
    }

    private fun releaseResources() {
        try {
            if (::deviceController.isInitialized) {
                deviceController.stopScan()
                deviceController.release()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing device", e)
        }
    }

    override fun onPalmHint(hint: Hint) {
        // Optionally handle hints
    }

    override fun onPause() {
        if (state.isScanning) stopScan()
        super.onPause()
    }

    override fun onDestroyView() {
        resetTimeout()
        _binding = null
        super.onDestroyView()
    }

    override fun onDestroy() {
        releaseResources()
        super.onDestroy()
    }
}
