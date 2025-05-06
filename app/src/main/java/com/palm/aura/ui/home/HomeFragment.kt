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
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.palm.aura.R
import com.palm.aura.data.toDomain
import com.palm.aura.repository.TransactionDetailsHistoryRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject
import androidx.core.graphics.toColorInt
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.palm.aura.encryption.AndroidSecureDataProvider
import com.palm.aura.encryption.SecretManager
import com.palm.aura.encryption.SecureStorage
import com.palm.aura.encryption.initializeRAOne
import com.palm.aura.ui.payment.adapters.TransactionAdapter

@AndroidEntryPoint
class HomeFragment : Fragment() {

    @Inject
    lateinit var transactionDetailsHistoryRepository: TransactionDetailsHistoryRepository

    private var statusDot: View? = null
    private var connectionStatus: TextView? = null
    private var terminalName: TextView? = null

    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_home, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Log.d("HomeFragment", "Creating View")

        loadTransactions()
        context?.let { setupAndroidRAOne(it) }

        // Find the LinearLayout containers instead of MaterialButtons
        view.findViewById<View>(R.id.btn_payment).setOnClickListener {
            findNavController().navigate(R.id.paymentFragment)
        }
        view.findViewById<View>(R.id.btn_registration).setOnClickListener {
            findNavController().navigate(R.id.registrationFragment)
        }
        view.findViewById<View>(R.id.btn_admin).setOnClickListener {
            findNavController().navigate(R.id.adminFragment)
        }

        statusDot = view.findViewById(R.id.statusDot)
        connectionStatus = view.findViewById(R.id.statusText)
        terminalName = view.findViewById(R.id.terminalName)

        setTerminalName("Main Counter")
        setupConnectivityMonitoring()
        updateConnectionStatus()
    }

    override fun onResume() {
        super.onResume()
        Log.d("HomeFragment", "Resuming View")
        updateConnectionStatus()
        loadTransactions()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        Log.d("HomeFragment", "Destroying View")
        networkCallback?.let {
            connectivityManager?.unregisterNetworkCallback(it)
        }
    }

    private fun loadTransactions() {
        lifecycleScope.launch {
            updateRecentTransactions()
            updateTodayCounts()
        }
    }

    private fun setupAndroidRAOne(context: Context) {
        val dataProvider = AndroidSecureDataProvider(context, R.raw.one)
        val secureStorage = object : SecureStorage {
            override suspend fun storeEncryptedData(data: CharArray) {
                SecretManager.getInstance(context).storeEncryptedData("one", String(data))
            }
        }

        initializeRAOne(dataProvider, secureStorage)
    }

    private suspend fun updateTodayCounts() {
        try {
            val paymentCount = transactionDetailsHistoryRepository.getTodaysPaymentCount()
            val registrationCount = transactionDetailsHistoryRepository.getTodaysRegistrationCount()

            requireView().apply {
                findViewById<TextView>(R.id.transactionCount).text = paymentCount.toString()
                findViewById<TextView>(R.id.registrationCount).text = registrationCount.toString()
            }

        } catch (e: Exception) {
            Log.e("HomeFragment", "Error loading today's counts", e)
        }
    }

    private suspend fun updateRecentTransactions() {
        val transactions = transactionDetailsHistoryRepository
            .getNewestHistory(10)
            .map { it.toDomain() }

        val header = requireView().findViewById<View>(R.id.transactionsHeaderContainer)
        val recycler = requireView().findViewById<RecyclerView>(R.id.transactionsRecycler)
        val container = requireView().findViewById<MaterialCardView>(R.id.transactions)

        if (transactions.isEmpty()) {
            header.visibility = View.GONE
            recycler.visibility = View.GONE
            container.visibility = View.GONE
        } else {
            header.visibility = View.VISIBLE
            recycler.visibility = View.VISIBLE
            container.visibility = View.VISIBLE

            recycler.layoutManager = LinearLayoutManager(requireContext())
            recycler.adapter = TransactionAdapter(transactions)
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

    private fun setTerminalName(name: String) {
        terminalName?.text = name
    }

    @SuppressLint("SetTextI18n")
    fun setConnectionStatus(isConnected: Boolean) {
        val color = if (isConnected) "#74fcb5".toColorInt() else "#F44336".toColorInt()
        statusDot!!.background.setTint(color)
        val text = if (isConnected) "Connected" else "Disconnected"
        connectionStatus?.text = text

    }
}