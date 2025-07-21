package com.palm.aura.ui.payment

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
import com.palm.aura.databinding.FragmentPaymentScanBinding
import com.palm.aura.device.DeviceController
import com.palm.aura.factory.PalmServerFactory
import com.palm.aura.repository.PalmRepository
import com.palm.aura.repository.TransactionDetailsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class PaymentScanFragment : Fragment(), DeviceController.PalmCaptureListener {

    companion object {
        private const val TAG = "PaymentScanFragment"
        private const val DEBOUNCE_INTERVAL = 2000L
    }

    private var _binding: FragmentPaymentScanBinding? = null
    private val binding get() = _binding!!

    @Inject lateinit var palmRepository: PalmRepository
    @Inject lateinit var transactionDetailsRepository: TransactionDetailsRepository

    private lateinit var deviceController: DeviceController

    private var capturedPalm: Palm? = null
    private var isScanning = false
    private var isStarting = false
    private var hasNavigated = false
    private var lastClickTime = 0L

    private val palmAnimation: LottieAnimationView by lazy {
        binding.palmScanAnimation.apply { progress = 0f }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPaymentScanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        setupUI()
        initializeDevice()
    }

    override fun onDestroyView() {
        releaseDevice()
        _binding = null
        super.onDestroyView()
    }

    /** ---------------- UI Setup ---------------- */

    private fun setupUI() = with(binding) {
        scanButton.setOnClickListener { onScanButtonClick() }

        transactionDetailsRepository.getTransaction()
            ?.getFormattedAmount()
            ?.let { amount ->
                instructionsText.text = getString(R.string.payment_amount_instructions, amount)
            }

        palmImage.isVisible = true
        palmScanAnimation.isGone = true
        scanInfo.setText(R.string.scan_info__start_the_scanner)
        scanButton.setText(R.string.start_scan_button_text)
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
                scanning -> R.string.scan_info__place_palm
                else -> R.string.scan_info__start_the_scanner
            }
        )
    }

    /** ---------------- Scan Control ---------------- */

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
            override fun onDeviceOpenStarting() = updateScanUI(starting = true)

            override fun onDeviceOpenSuccess() {
                if (isDeviceReady()) {
                    deviceController.startScan()
                    binding.cardView.startShimmer()
                    updateScanUI(scanning = true)
                    isScanning = true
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
        updateScanUI()
        isScanning = false
    }

    private fun resetStartState() {
        isStarting = false
        binding.scanButton.isEnabled = true
    }

    private fun isDeviceReady(): Boolean {
        return when {
            deviceController.getAlgorithmStatus() != DeviceController.AlgorithmStatus.ENABLED -> {
                showToast(R.string.error_algorithm_init_failed); false
            }
            !deviceController.isPalmClientCreated() -> {
                showToast(R.string.error_server_connection); false
            }
            !deviceController.isDeviceDefined() -> {
                showToast(R.string.error_no_device_detected); false
            }
            else -> true
        }
    }

    /** ---------------- Device Initialization ---------------- */

    private fun initializeDevice() {
        val palmServer = PalmServerFactory.fromResources(this)
        val modelPath = requireContext().filesDir.resolve("models/").absolutePath

        deviceController = DeviceController(
            Handler(Looper.getMainLooper()),
            palmServer,
            modelPath,
            requireContext()
        ).apply {
            setActiveStreamType(StreamType.IR)
            setPalmCaptureListener(this@PaymentScanFragment)
        }
    }

    private fun releaseDevice() {
        deviceController.release()
    }

    /** ---------------- Post-capture Flow ---------------- */

    override fun onPalmCaptured(captureFrame: CaptureFrame) {
        capturedPalm = Palm.fromCaptureFrame(captureFrame).also {
            palmRepository.setPalm(it)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            stopScanning()
            playAnimationThenNavigate()
        }
    }

    private fun playAnimationThenNavigate() {
        if (hasNavigated) return

        binding.palmImage.isGone = true
        palmAnimation.isVisible = true
        binding.scanButton.isVisible = false
        binding.scanInfo.text = getString(R.string.scan_info__palm_captured)

        palmAnimation.playAnimation()
        palmAnimation.addAnimatorListener(object : Animator.AnimatorListener {
            override fun onAnimationEnd(animation: Animator) {
                palmAnimation.removeAnimatorListener(this)
                navigateToNextScreen()
            }

            override fun onAnimationStart(animation: Animator) {}
            override fun onAnimationCancel(animation: Animator) {}
            override fun onAnimationRepeat(animation: Animator) {}
        })
    }

    private fun navigateToNextScreen() {
        if (hasNavigated || capturedPalm == null) return

        hasNavigated = true
        findNavController().navigate(
            PaymentScanFragmentDirections.actionPaymentScanFragmentToPaymentLoadingFragment()
        )
    }

    /** ---------------- Utility ---------------- */

    private fun showToast(messageResId: Int) {
        Toast.makeText(requireContext(), getString(messageResId), Toast.LENGTH_LONG).show()
    }

    override fun onPalmHint(hint: Hint) {
        Log.d(TAG, "Palm hint: $hint")
    }
}
