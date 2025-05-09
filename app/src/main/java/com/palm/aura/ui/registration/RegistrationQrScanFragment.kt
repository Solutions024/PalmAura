package com.palm.aura.ui.registration

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Bundle
import android.os.CountDownTimer
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.createBitmap
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.palm.aura.R
import com.palm.aura.databinding.FragmentRegistrationQrScanBinding
import com.palm.aura.external.webSockets.WebSocketClient
import com.palm.aura.external.webSockets.WebSocketEvent
import com.palm.aura.factory.MwServerFactory
import com.palm.aura.utils.QRCodeHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RegistrationQrScanFragment : Fragment() {
    private val TAG = "RegistrationQrScanFragment"
    private val args: RegistrationQrScanFragmentArgs by navArgs()

    private val webSocketClient = WebSocketClient.getInstance()
    private var _binding: FragmentRegistrationQrScanBinding? = null
    private val binding get() = _binding!!

    private var countdownTimer: CountDownTimer? = null
    private val countdownTimeMs = 5 * 60 * 1000L // 5 minutes

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRegistrationQrScanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initializeComponents()
    }

    private fun initializeComponents() {
        Log.d(TAG, "Initializing with callback URL: ${args.callbackUrl}, customerId: ${args.customerId}")

        generateQrCode(args.callbackUrl)
        startCountdown()
        setupWebSocketConnection(args.customerId)
    }

    private fun generateQrCode(data: String) {
        lifecycleScope.launch {
            val qrBitmap = generateQrCodeWithLogo(data)
            updateQrCodeUi(qrBitmap)
        }
    }

    private suspend fun generateQrCodeWithLogo(data: String): Bitmap? {
        return withContext(Dispatchers.Default) {
            try {
                QRCodeHelper.generateQRCodeWithLogo(
                    data = data,
                    logo = getLogoBitmap(),
                    foregroundColorHex = "#000000",
                    backgroundColorHex = "#FFFFFF"
                )
            } catch (e: Exception) {
                Log.e(TAG, "QR generation failed", e)
                null
            }
        }
    }

    private fun updateQrCodeUi(qrBitmap: Bitmap?) {
        if (qrBitmap != null) {
            binding.qrCodeImage.setImageBitmap(qrBitmap)
            binding.qrCodeImage.isVisible = true
            binding.helpMessage.text = getString(R.string.qr_scan_instructions)
            Log.d(TAG, "QR code displayed successfully")
        } else {
            binding.qrCodeImage.isVisible = false
            binding.helpMessage.text = getString(R.string.qr_generation_failed)
            Log.e(TAG, "Failed to display QR code")
        }
    }

    @SuppressLint("UseCompatLoadingForDrawables")
    private fun getLogoBitmap(): Bitmap {
        return requireContext().getDrawable(R.drawable.qr_logo)?.let { drawable ->
            createBitmap(drawable.intrinsicWidth, drawable.intrinsicHeight).apply {
                val canvas = android.graphics.Canvas(this)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
            }
        } ?: throw IllegalStateException("Could not load QR logo")
    }

    private fun startCountdown() {
        countdownTimer?.cancel()
        countdownTimer = createCountdownTimer().apply {
            start()
            Log.d(TAG, "Countdown timer started")
        }
    }

    private fun createCountdownTimer(): CountDownTimer {
        return object : CountDownTimer(countdownTimeMs, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                updateCountdownText(millisUntilFinished)
            }

            override fun onFinish() {
                handleCountdownFinish()
            }
        }
    }

    private fun updateCountdownText(millisUntilFinished: Long) {
        val minutes = (millisUntilFinished / 1000) / 60
        val seconds = (millisUntilFinished / 1000) % 60
        binding.countdownTimer.text = String.format("Expires in %02d:%02d", minutes, seconds)
    }

    private fun handleCountdownFinish() {
        binding.countdownTimer.text = "QR Code expired"
        Log.d(TAG, "Countdown finished: QR Code expired")
    }

    private fun setupWebSocketConnection(customerId: String) {
        val url = "${MwServerFactory.fromResources(requireContext()).baseWsUrl}/status/$customerId/"
        Log.d(TAG, "Connecting to WebSocket: $url")

        webSocketClient.connect(url)
        observeWebSocketEvents()
    }

    private fun observeWebSocketEvents() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                webSocketClient.events.collect { event ->
                    when (event) {
                        is WebSocketEvent.Open -> handleWebSocketOpen()
                        is WebSocketEvent.Message -> handleWebSocketMessage(event.content)
                        is WebSocketEvent.Closed -> handleWebSocketClosed(event)
                        is WebSocketEvent.Error -> handleWebSocketError(event)
                    }
                }
            }
        }
    }

    private fun handleWebSocketOpen() {
        Log.d(TAG, "WebSocket connection opened")
        binding.helpMessage.text = "Waiting for confirmation..."
    }

    private fun handleWebSocketMessage(message: String) {
        Log.d(TAG, "WebSocket message received: $message")
        countdownTimer?.cancel()
        webSocketClient.close()
        binding.helpMessage.text = "Response received!"
        navigate(
            RegistrationQrScanFragmentDirections.actionQrScanToSuccessFragment()
        )
    }

    private fun handleWebSocketClosed(event: WebSocketEvent.Closed) {
        Log.d(TAG, "WebSocket closed: ${event.reason}")
        cleanupWebSocket("Connection closed: ${event.reason}")
        navigate(
            RegistrationQrScanFragmentDirections.actionQrScanToFailureFragment(
                errorMessage = "Connection closed: ${event.reason}"
            )
        )
    }

    private fun handleWebSocketError(event: WebSocketEvent.Error) {
        Log.e(TAG, "WebSocket error", event.throwable)
        cleanupWebSocket("Connection error: ${event.throwable.localizedMessage}")
        navigate(
            RegistrationQrScanFragmentDirections.actionQrScanToFailureFragment(
                errorMessage = "Connection error: ${event.throwable.localizedMessage}"
            )
        )
    }

    private fun navigate(direction: androidx.navigation.NavDirections) {
        lifecycleScope.launch(Dispatchers.Main) {
            findNavController().navigate(direction)
        }
    }

    private fun cleanupWebSocket(message: String) {
        webSocketClient.dispose()
        binding.helpMessage.text = message
        Log.d(TAG, "WebSocket cleaned up: $message")
    }

    override fun onDestroyView() {
        cleanupResources()
        super.onDestroyView()
    }

    private fun cleanupResources() {
        countdownTimer?.cancel()
        cleanupWebSocket("Session ended")
        _binding = null
        Log.d(TAG, "View resources cleaned up")
    }
}