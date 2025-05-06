package com.palm.aura.ui.admin.keysync

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.palm.aura.data.Merchant
import com.palm.aura.databinding.FragmentKeySyncBinding
import com.palm.aura.device.DeviceController
import com.palm.aura.factory.PalmServerFactory
import com.palm.aura.repository.MerchantRepository
import com.palm.aura.repository.PalmRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

private const val TAG = "KeySyncFragment"

@AndroidEntryPoint
class KeySyncFragment : Fragment() {

    @Inject lateinit var palmRepository: PalmRepository
    @Inject lateinit var merchantRepository: MerchantRepository

    private lateinit var deviceController: DeviceController

    private var _binding: FragmentKeySyncBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentKeySyncBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initDeviceController()
        initializeDeviceConnection()
        initListeners()
    }

    private fun initDeviceController() {
        val modelPath = requireContext().filesDir.toString() + "/models/"
        deviceController = DeviceController(
            Handler(Looper.getMainLooper()),
            PalmServerFactory.fromResources(this),
            modelPath,
            requireContext()
        )
    }

    private fun initializeDeviceConnection() {
        Log.d(TAG, "Connecting to device...")

        disableSyncButton()

        deviceController.openDevice(object : DeviceController.DeviceOpenCallback {
            override fun onDeviceOpenStarting() {
                Log.d(TAG, "Device connection starting...")
            }

            override fun onDeviceOpenSuccess() {
                Log.d(TAG, "Device connected")
                runOnMainThread { enableSyncButton() }
            }

            override fun onDeviceOpenFailed() {
                Log.e(TAG, "Device connection failed")
                runOnMainThread {
                    Toast.makeText(requireContext(), "Device connection failed", Toast.LENGTH_SHORT).show()
                }
            }
        })
    }

    private fun initListeners() {
        binding.syncButton.setOnClickListener {
            if (!validateInputs()) return@setOnClickListener

            val deviceId = getDeviceInfo() ?: run {
                Toast.makeText(requireContext(), "Failed to retrieve device ID", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val merchant = Merchant(
                merchantId = binding.merchantIdInput.text.toString(),
                terminalId = binding.terminalIdInput.text.toString(),
                passkey = binding.passwordInput.text.toString(),
                deviceId = deviceId
            )

            merchantRepository.setMerchant(merchant)
            findNavController().navigate(
                KeySyncFragmentDirections.actionKeySyncToSyncLoading()
            )
        }
    }

    private fun validateInputs(): Boolean {
        return when {
            binding.merchantIdInput.text.isNullOrBlank() -> {
                binding.merchantIdInput.error = "Merchant ID is required"
                false
            }
            binding.terminalIdInput.text.isNullOrBlank() -> {
                binding.terminalIdInput.error = "Terminal ID is required"
                false
            }
            binding.passwordInput.text.isNullOrBlank() -> {
                binding.passwordInput.error = "Password is required"
                false
            }
            else -> true
        }
    }

    private fun getDeviceInfo(): String? {
        return try {
            Log.d(TAG, "Retrieving device ID...")
            deviceController.getDeviceId()?.toString()
        } catch (e: Exception) {
            Log.e(TAG, "Error retrieving device ID", e)
            null
        }
    }

    private fun enableSyncButton() {
        binding.syncButton.isEnabled = true
        binding.syncButton.alpha = 1.0f
    }

    private fun disableSyncButton() {
        binding.syncButton.isEnabled = false
        binding.syncButton.alpha = 0.5f
    }

    private fun runOnMainThread(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            Handler(Looper.getMainLooper()).post { action() }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        deviceController.release()
        _binding = null
    }
}
