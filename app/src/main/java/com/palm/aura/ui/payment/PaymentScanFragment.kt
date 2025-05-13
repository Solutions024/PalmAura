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
import com.palm.aura.databinding.FragmentPaymentScanBinding
import com.palm.aura.device.DeviceController
import com.palm.aura.factory.PalmServerFactory
import com.palm.aura.repository.PalmRepository
import com.palm.aura.repository.TransactionDetailsRepository
import com.palm.aura.utils.PalmServer
import com.palm.aura.utils.ShimmerBorderCardView
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class PaymentScanFragment : Fragment(), DeviceController.PalmCaptureListener {

    private var _binding: FragmentPaymentScanBinding? = null
    private val binding get() = _binding!!

    @Inject lateinit var transactionDetailsRepository: TransactionDetailsRepository
    @Inject lateinit var palmRepository: PalmRepository

    private lateinit var deviceController: DeviceController
    private var capturedPalm: Palm? = null

    private var hasNavigatedToLoading = false
    private var isScanning = false
    private var isStarting = false
    private var lastClickTime = 0L
    private val debounceInterval = 2000L

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPaymentScanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        setupUI()
        initDeviceController()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        releaseResources()
    }

    private fun setupUI() = with(binding) {
        scanButton.setOnClickListener { handleScanClick() }
        val amount = transactionDetailsRepository.getTransaction()?.getFormattedAmount()
        instructionsText.text = getString(R.string.payment_amount_instructions, amount)
    }

    private fun handleScanClick() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastClickTime < debounceInterval || isStarting) return
        lastClickTime = now

        if (isScanning) stopScanning() else startScanning()
    }

    private fun startScanning() = with(binding) {
        isStarting = true
        scanButton.isEnabled = false
        updateScanUI(starting = true)

        deviceController.openDevice(object : DeviceController.DeviceOpenCallback {
            override fun onDeviceOpenStarting() {
                scanButton.setText(R.string.starting_scan_button_text)
            }

            override fun onDeviceOpenSuccess() {
                if (validateDeviceStatus()) {
                    deviceController.startScan()
                    binding.cardView.startShimmer()
                    updateScanUI(scanning = true)
                    isScanning = true
                }
                resetStartState()
            }

            override fun onDeviceOpenFailed() {
                showToast("Device open failed!")
                resetStartState()
            }
        })
    }

    private fun stopScanning() = with(binding) {
        deviceController.stopScan()
        binding.cardView.stopShimmer()
        updateScanUI(scanning = false)
        isScanning = false
    }

    private fun resetStartState() {
        isStarting = false
        binding.scanButton.isEnabled = true
    }

    private fun updateScanUI(scanning: Boolean = false, starting: Boolean = false) = with(binding) {
        scanButton.setText(
            when {
                starting -> R.string.starting_scan_button_text
                scanning -> R.string.stop_scan_button_text
                else -> R.string.start_scan_button_text
            }
        )
        scanInfo.setText(
            if (scanning) R.string.place_your_palm_on_the_scanner else R.string.ready_to_start_scan
        )
    }

    private fun validateDeviceStatus(): Boolean {
        return when {
            deviceController.getAlgorithmStatus() != DeviceController.AlgorithmStatus.ENABLED -> {
                showToast("Algorithm initialization failed!")
                false
            }
            !deviceController.isPalmClientCreated() -> {
                showToast("Server connection failed!")
                false
            }
            !deviceController.isDeviceDefined() -> {
                showToast("No device detected!")
                false
            }
            else -> true
        }
    }

    private fun initDeviceController() {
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

    private fun releaseResources() {
        deviceController.release()
    }

    override fun onPalmCaptured(captureFrame: CaptureFrame) {
        capturedPalm = Palm.fromCaptureFrame(captureFrame).also {
            palmRepository.setPalm(it)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            stopScanning()
            navigateToLoading()
        }
    }

    override fun onPalmHint(hint: Hint) {
        Log.d(TAG, "Palm hint: $hint")
    }

    private fun navigateToLoading() {
        if (hasNavigatedToLoading) return
        hasNavigatedToLoading = true

        capturedPalm?.let {
            findNavController().navigate(
                PaymentScanFragmentDirections.actionPaymentScanFragmentToPaymentLoadingFragment()
            )
        } ?: showToast("Scan failed, please try again")
    }

    private fun showToast(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    }

    companion object {
        private const val TAG = "PaymentScanFragment"
    }
}
