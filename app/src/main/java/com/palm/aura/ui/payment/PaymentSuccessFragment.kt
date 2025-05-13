package com.palm.aura.ui.payment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.palm.aura.databinding.FragmentPaymentSuccessBinding
import com.palm.aura.repository.TransactionDetailsRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class PaymentSuccessFragment : Fragment() {

    @Inject
    lateinit var transactionDetailsRepository: TransactionDetailsRepository

    private var _binding: FragmentPaymentSuccessBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPaymentSuccessBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupTransactionDetails()

        binding.doneButton.setOnClickListener {
            findNavController().navigate(
                PaymentSuccessFragmentDirections.actionPaymentSuccessFragmentToHomeFragment()
            )
        }
    }

    private fun setupTransactionDetails() {
        transactionDetailsRepository.getTransaction()?.let { txn ->
            binding.amountValue.text = txn.getFormattedAmount()
            binding.transactionIdValue.text = txn.transactionId
            binding.dateValue.text = txn.getFormattedTimestamp()
            binding.walletNumberValue.text = txn.walletNumber
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
