package com.palm.aura.ui.home

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.*
import androidx.core.graphics.toColorInt
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavDirections
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.palm.aura.R
import com.palm.aura.data.toDomain
import com.palm.aura.databinding.FragmentHomeBinding
import com.palm.aura.encryption.AndroidSecureDataProvider
import com.palm.aura.encryption.SecureStorage
import com.palm.aura.encryption.initializeRAOne
import com.palm.aura.managers.SecretManager
import com.palm.aura.managers.TokenManager
import com.palm.aura.repository.TransactionDetailsHistoryRepository
import com.palm.aura.ui.payment.adapters.TransactionAdapter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class HomeFragment : Fragment() {

    @Inject lateinit var transactionDetailsHistoryRepository: TransactionDetailsHistoryRepository

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        setupListeners()
        setupAndroidRAOne(requireContext())
        loadData()
        setTerminalName("Main Counter")
        updateConnectionStatus()
    }

    override fun onResume() {
        super.onResume()
        loadData()
        updateConnectionStatus()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun setupListeners() = with(binding) {
        btnPayment.setOnClickListener { navigate(HomeFragmentDirections.actionHomeToPayment()) }
        btnRegistration.setOnClickListener { navigate(HomeFragmentDirections.actionHomeToRegistration()) }
        btnAdmin.setOnClickListener { navigate(HomeFragmentDirections.actionHomeToAdmin()) }
    }

    private fun navigate(destinationId: NavDirections) {
        findNavController().navigate(destinationId)
    }

    private fun loadData() {
        viewLifecycleOwner.lifecycleScope.launch {
            updateRecentTransactions()
            updateTodayCounts()
        }
    }

    private suspend fun updateRecentTransactions() {
        val transactions = transactionDetailsHistoryRepository
            .getNewestHistory(10)
            .map { it.toDomain() }

        with(binding) {
            if (transactions.isEmpty()) {
                transactionsHeaderContainer.visibility = View.GONE
                transactionsRecycler.visibility = View.GONE
            } else {
                transactionsHeaderContainer.visibility = View.VISIBLE
                transactionsRecycler.visibility = View.VISIBLE

                transactionsRecycler.layoutManager = LinearLayoutManager(requireContext())
                transactionsRecycler.adapter = TransactionAdapter(transactions)
            }
        }
    }

    private suspend fun updateTodayCounts() {
        try {
            val paymentCount = transactionDetailsHistoryRepository.getTodaysPaymentCount()
            val registrationCount = transactionDetailsHistoryRepository.getTodaysRegistrationCount()

            Log.d("HomeFragment", "Today's payment count: $paymentCount")
            Log.d("HomeFragment", "Today's registration count: $registrationCount")

            binding.transactionCount.text = paymentCount.toString()
            binding.registrationCount.text = registrationCount.toString()
        } catch (e: Exception) {
            Log.e("HomeFragment", "Failed to load today's transaction or registration counts", e)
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

    private fun updateConnectionStatus() {
        viewLifecycleOwner.lifecycleScope.launch {
            val isConnected = checkSecureConnection()
            setConnectionStatus(isConnected)
        }
    }

    private suspend fun checkSecureConnection(): Boolean {
        val tokenManager = TokenManager.getInstance(requireContext())
        val accessTokenResult = tokenManager.getAccessToken()
        val accessToken = accessTokenResult.getOrNull()
        return !(accessToken.isNullOrEmpty() || tokenManager.isAccessTokenExpired())
    }

    private fun setTerminalName(name: String) {
        binding.terminalName.text = name
    }

    @SuppressLint("SetTextI18n")
    private fun setConnectionStatus(isConnected: Boolean) = with(binding) {
        val color = if (isConnected) "#66BB6A".toColorInt() else "#FF7043".toColorInt()
        statusDot.background.setTint(color)
        statusText.text = if (isConnected) "synced" else "sync failed"
    }
}
