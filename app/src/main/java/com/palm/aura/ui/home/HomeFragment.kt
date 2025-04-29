package com.palm.aura.ui.home

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.palm.aura.R

class HomeFragment : Fragment() {

    private var statusIcon: ImageView? = null
    private var statusText: TextView? = null
    private var terminalName: TextView? = null

    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_home, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Log.d("HomeFragment", "Creating View")

        view.findViewById<MaterialButton>(R.id.btn_payment).setOnClickListener {
            findNavController().navigate(R.id.paymentFragment)
        }
        view.findViewById<MaterialButton>(R.id.btn_registration).setOnClickListener {
            findNavController().navigate(R.id.registrationFragment)
        }
        view.findViewById<FloatingActionButton>(R.id.btn_admin).setOnClickListener {
            findNavController().navigate(R.id.adminFragment)
        }

        statusIcon = view.findViewById(R.id.statusIcon)
        statusText = view.findViewById(R.id.statusText)
        terminalName = view.findViewById(R.id.terminalName)

        setTerminalName("Main Device")
        setupConnectivityMonitoring()
        updateConnectionStatus()
    }

    override fun onResume() {
        super.onResume()
        Log.d("HomeFragment", "Resuming View")
        updateConnectionStatus()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        Log.d("HomeFragment", "Destroying View")
        networkCallback?.let {
            connectivityManager?.unregisterNetworkCallback(it)
        }
    }

    private fun setupConnectivityMonitoring() {
        connectivityManager = requireContext().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (isAdded) requireActivity().runOnUiThread { setConnectionStatus(true) }
            }

            override fun onLost(network: Network) {
                if (isAdded) requireActivity().runOnUiThread { setConnectionStatus(false) }
            }
        }

        connectivityManager?.registerDefaultNetworkCallback(networkCallback!!)
    }

    private fun updateConnectionStatus() {
        val isConnected = isInternetAvailable()
        setConnectionStatus(isConnected)
    }

    private fun isInternetAvailable(): Boolean {
        val network = connectivityManager?.activeNetwork ?: return false
        val capabilities = connectivityManager?.getNetworkCapabilities(network) ?: return false
        return capabilities.run {
            hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }
    }

    fun setTerminalName(name: String) {
        terminalName?.text = name
    }

    @SuppressLint("SetTextI18n")
    fun setConnectionStatus(isConnected: Boolean) {
        statusIcon?.let { icon ->
            statusText?.let { text ->
                if (isConnected) {
                    icon.setImageResource(R.drawable.ic_connection)
                    icon.imageTintList = ContextCompat.getColorStateList(requireContext(), R.color.primary)
                    text.text = "Connected"
                } else {
                    icon.setImageResource(R.drawable.ic_disconnected)
                    icon.imageTintList = ContextCompat.getColorStateList(requireContext(), R.color.error)
                    text.text = "Disconnected"
                }
            }
        }
    }

    fun setCustomConnectionStatus(statusMessage: String, iconResId: Int, iconTintColorResId: Int) {
        statusIcon?.setImageResource(iconResId)
        statusIcon?.imageTintList = ContextCompat.getColorStateList(requireContext(), iconTintColorResId)
        statusText?.text = statusMessage
    }
}
