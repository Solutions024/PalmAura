package com.palm.aura.ui.registration

import android.animation.Animator
import android.os.*
import android.util.Log
import android.view.*
import android.widget.Toast
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.airbnb.lottie.LottieAnimationView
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
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class RegistrationFragment : Fragment(), DeviceController.PalmCaptureListener {

    @Inject lateinit var userRepository: UserRepository

    private var _binding: FragmentRegistrationBinding? = null
    private val binding get() = _binding!!

    private lateinit var deviceController: DeviceController
    private val handler = Handler(Looper.getMainLooper())

    private var isStarting = false
    private var isScanning = false
    private var lastClickTime = 0L

    private var leftPalm: Palm? = null
    private var rightPalm: Palm? = null

    private var state: CaptureState = CaptureState.SCANNING_LEFT

    companion object {
        private const val TAG = "RegistrationFragment"
        private const val DEBOUNCE_INTERVAL = 2000L
        private const val TIMEOUT_MS = 120000L
    }

    private val palmAnimation: LottieAnimationView by lazy {
        binding.palmScanAnimation.apply { progress = 0f }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentRegistrationBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupUI()
        initializeDevice()
    }

    private fun setupUI() = with(binding) {
        scanButton.setOnClickListener { onScanButtonClick() }

        palmImage.isVisible = true
        palmScanAnimation.isGone = true
        scanInfo.setText(R.string.scan_info__start_the_scanner)
        scanButton.setText(R.string.start_scan_button_text)
    }

    private fun onScanButtonClick() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastClickTime < DEBOUNCE_INTERVAL || isStarting) return

        lastClickTime = now

        if (isScanning) stopScanning()
        else startScanning()
    }

    private fun startScanning() {
        isStarting = true
        updateScanUI(starting = true)
        binding.scanButton.isEnabled = false

        deviceController.openDevice(object : DeviceController.DeviceOpenCallback {
            override fun onDeviceOpenStarting() {
                updateScanUI(starting = true)
            }

            override fun onDeviceOpenSuccess() {
                if (validateDeviceReady()) {
                    deviceController.startScan()
                    binding.cardView.startShimmer()
                    updateScanUI(scanning = true)
                    isScanning = true
                    startTimeout()
                }
                resetStartState()
            }

            override fun onDeviceOpenFailed() {
                showToast(R.string.error_device_open_failed)
                resetStartState()
            }
        })
    }

    private fun stopScanning() {
        deviceController.stopScan()
        binding.cardView.stopShimmer()
        resetTimeout()
        updateScanUI()
        isScanning = false
    }

    private fun resetStartState() {
        isStarting = false
        binding.scanButton.isEnabled = true
    }

    private fun updateScanUI(starting: Boolean = false, scanning: Boolean = false) = with(binding) {
        scanButton.setText(
            when {
                starting -> R.string.starting_scan_button_text
                scanning -> R.string.stop_scan_button_text
                else -> R.string.start_scan_button_text
            }
        )

        scanInfo.setText(
            when {
                starting -> R.string.scan_info__initializing
                scanning -> when (state) {
                    CaptureState.SCANNING_LEFT -> R.string.scan_info__place_left
                    CaptureState.SCANNING_RIGHT -> R.string.scan_info__place_right
                    else -> R.string.scan_info__place_palm
                }
                else -> R.string.scan_info__start_the_scanner
            }
        )
    }

    override fun onPalmCaptured(frame: CaptureFrame) {
        handler.post {
            viewLifecycleOwner.lifecycleScope.launch {
                handleCaptureFrame(frame)
            }
        }
    }

    private fun handleCaptureFrame(frame: CaptureFrame) {
        when (state) {
            CaptureState.SCANNING_LEFT -> handleLeftPalmCapture(frame)
            CaptureState.SCANNING_RIGHT -> handleRightPalmCapture(frame)
            else -> { /* Ignore other states */ }
        }
    }

    private fun handleLeftPalmCapture(frame: CaptureFrame) {
        if (frame.palmType == Palm.LEFT_PALM) {
            stopScanning()
            leftPalm = Palm.fromCaptureFrame(frame)
            playSuccessAnimation(R.string.left_palm_success) {
                state = CaptureState.SCANNING_RIGHT
                binding.palmImage.isGone = false
                startScanning()
            }
        }
    }

    private fun handleRightPalmCapture(frame: CaptureFrame) {
        if (frame.palmType == Palm.RIGHT_PALM) {
            stopScanning()
            rightPalm = Palm.fromCaptureFrame(frame)
            playSuccessAnimation(R.string.right_palm_success) {
                completeRegistration()
            }
        }
    }

    private fun playSuccessAnimation(messageResId: Int, onEnd: () -> Unit) {
        binding.scanInfo.setText(messageResId)
        binding.palmImage.isGone = true
        palmAnimation.isVisible = true
        palmAnimation.playAnimation()

        palmAnimation.addAnimatorListener(object : Animator.AnimatorListener {
            override fun onAnimationEnd(animation: Animator) {
                palmAnimation.removeAnimatorListener(this)
                onEnd()
            }
            override fun onAnimationStart(animation: Animator) {}
            override fun onAnimationCancel(animation: Animator) {}
            override fun onAnimationRepeat(animation: Animator) {}
        })
    }

    private fun completeRegistration() {
        lifecycleScope.launch {
            try {
                val user = User.create("user", leftPalm!!, rightPalm!!)
                userRepository.setUser(user)
                navigateToLoading()
            } catch (e: Exception) {
                Log.e(TAG, "Registration failed", e)
                showToast(R.string.error_registration_failed)
                resetToInitial()
            }
        }
    }

    private fun navigateToLoading() {
        findNavController().navigate(
            RegistrationFragmentDirections.actionRegistrationToLoading()
        )
    }

    private fun validateDeviceReady(): Boolean {
        return when {
            deviceController.getAlgorithmStatus() != DeviceController.AlgorithmStatus.ENABLED -> {
                showToast(R.string.error_algorithm_init_failed)
                false
            }
            !deviceController.isPalmClientCreated() -> {
                showToast(R.string.error_server_connection)
                false
            }
            !deviceController.isDeviceDefined() -> {
                showToast(R.string.error_no_device_detected)
                false
            }
            else -> true
        }
    }

    private fun initializeDevice() {
        try {
            val palmServer = PalmServerFactory.fromResources(this)
            val modelPath = requireContext().filesDir.resolve("models/").absolutePath

            deviceController = DeviceController(
                handler,
                palmServer,
                modelPath,
                requireContext()
            ).apply {
                setActiveStreamType(StreamType.IR)
                setPalmCaptureListener(this@RegistrationFragment)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Device initialization failed", e)
//            showToast(R.string.error_device_init_failed)
        }
    }

    private fun resetToInitial() {
        leftPalm = null
        rightPalm = null
        state = CaptureState.SCANNING_LEFT
        resetStartState()
        stopScanning()
        setupUI()
    }

    private fun startTimeout() {
        handler.postDelayed({
            if (isScanning) {
                showToast(R.string.error_capture_timeout)
                stopScanning()
            }
        }, TIMEOUT_MS)
    }

    private fun resetTimeout() {
        handler.removeCallbacksAndMessages(null)
    }

    override fun onPalmHint(hint: Hint) {
        Log.d(TAG, "Palm hint: $hint")
        // Update UI with positioning hints if needed
    }

    private fun showToast(messageResId: Int) {
        Toast.makeText(requireContext(), getString(messageResId), Toast.LENGTH_LONG).show()
    }

    override fun onPause() {
        super.onPause()
        stopScanning()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        deviceController.release()
        handler.removeCallbacksAndMessages(null)
        _binding = null
    }

    enum class CaptureState {
        SCANNING_LEFT,
        SCANNING_RIGHT
    }
}