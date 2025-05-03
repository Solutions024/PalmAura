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
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.android.material.chip.Chip
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.palm.aura.R
import com.palm.aura.data.TransactionDetails
import com.palm.aura.data.TransactionDetailsEntity
import com.palm.aura.data.TransactionStatus
import com.palm.aura.data.TransactionType
import com.palm.aura.data.toDomain
import com.palm.aura.repository.TransactionDetailsHistoryRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@AndroidEntryPoint
class HomeFragment : Fragment() {

    @Inject
    lateinit var transactionDetailsHistoryRepository: TransactionDetailsHistoryRepository

    private var statusChip: Chip? = null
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

        statusChip = view.findViewById(R.id.statusChip)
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

    private suspend fun updateTodayCounts() {
        try {
            // Fetch counts from database
            val paymentCount = transactionDetailsHistoryRepository.getTodaysPaymentCount()
            val registrationCount = transactionDetailsHistoryRepository.getTodaysRegistrationCount()

            // Update UI on main thread
            requireView().apply {
                findViewById<TextView>(R.id.transactionCount).text =
                    resources.getQuantityString(
                        R.plurals.transactions_today,
                        paymentCount,
                        paymentCount
                    )

                findViewById<TextView>(R.id.registrationCount).text =
                    resources.getQuantityString(
                        R.plurals.registrations_today,
                        registrationCount,
                        registrationCount
                    )
            }


        } catch (e: Exception) {
            Log.e("HomeFragment", "Error loading today's counts", e)
        }
    }

    private suspend fun updateRecentTransactions() {
        val transactions = transactionDetailsHistoryRepository.getNewestHistory(2).map { it.toDomain() }
        val transactionsHeaderContainer = requireView().findViewById<View>(R.id.transactionsHeaderContainer)
        val transaction1Card = requireView().findViewById<View>(R.id.transaction1Card)
        val transaction2Card = requireView().findViewById<View>(R.id.transaction2Card)

        if (transactions.isEmpty()) {
            transactionsHeaderContainer.visibility = View.GONE
            transaction1Card.visibility = View.GONE
            transaction2Card.visibility = View.GONE
        } else {
            transactionsHeaderContainer.visibility = View.VISIBLE
            transaction1Card.visibility = View.VISIBLE

            // Populate first transaction
            val firstTransaction = transactions[0]
            requireView().apply {
                findViewById<TextView>(R.id.transaction1Title).text = formatTransactionTitle(firstTransaction)
                findViewById<TextView>(R.id.transaction1Wallet).text = firstTransaction.walletNumber
                findViewById<TextView>(R.id.transaction1Date).text = firstTransaction.getFormattedTimestamp()
                findViewById<TextView>(R.id.transaction1Amount).text = firstTransaction.getFormattedAmount()
            }

            // Handle second transaction
            if (transactions.size >= 2) {
                transaction2Card.visibility = View.VISIBLE
                val secondTransaction = transactions[1]
                requireView().apply {
                    findViewById<TextView>(R.id.transaction2Title).text = formatTransactionTitle(secondTransaction)
                    findViewById<TextView>(R.id.transaction2Wallet).text = secondTransaction.walletNumber
                    findViewById<TextView>(R.id.transaction2Date).text = secondTransaction.getFormattedTimestamp()
                    findViewById<TextView>(R.id.transaction2Amount).text = secondTransaction.getFormattedAmount()
                }
            } else {
                transaction2Card.visibility = View.GONE
            }
        }
    }

    private fun formatTransactionTitle(transaction: TransactionDetails): String {
        val type = when (transaction.transactionType) {
            TransactionType.PAYMENT -> "Payment"
            else -> "Registration"
        }

        val status = when (transaction.transactionStatus) {
            TransactionStatus.SUCCESS -> "Successful"
            else -> "Failed"
        }

        return "$type $status"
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
        statusChip?.let { chip ->
            if (isConnected) {
                chip.text = "Online"
                chip.chipIcon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_connection)
                chip.chipIconTint = ContextCompat.getColorStateList(requireContext(), R.color.success)
                chip.chipBackgroundColor = ContextCompat.getColorStateList(requireContext(), R.color.surface)
                chip.chipStrokeColor = ContextCompat.getColorStateList(requireContext(), R.color.success)
                chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.success))
            } else {
                chip.text = "Offline"
                chip.chipIcon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_disconnected)
                chip.chipIconTint = ContextCompat.getColorStateList(requireContext(), R.color.error)
                chip.chipBackgroundColor = ContextCompat.getColorStateList(requireContext(), R.color.surface)
                chip.chipStrokeColor = ContextCompat.getColorStateList(requireContext(), R.color.error)
                chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.error))
            }
        }
    }

    fun setCustomConnectionStatus(statusMessage: String, iconResId: Int, iconTintColorResId: Int, backgroundColorResId: Int, textColorResId: Int) {
        statusChip?.apply {
            text = statusMessage
            chipIcon = ContextCompat.getDrawable(requireContext(), iconResId)
            chipIconTint = ContextCompat.getColorStateList(requireContext(), iconTintColorResId)
            chipBackgroundColor = ContextCompat.getColorStateList(requireContext(), backgroundColorResId)
            setTextColor(ContextCompat.getColor(requireContext(), textColorResId))
        }
    }
}