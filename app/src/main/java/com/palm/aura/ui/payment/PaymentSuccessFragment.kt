package com.palm.aura.ui.payment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.findNavController
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.palm.aura.R
import com.palm.aura.repository.TransactionDetailsRepository
import dagger.hilt.android.AndroidEntryPoint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class PaymentSuccessFragment : Fragment() {

    @Inject
    lateinit var transactionDetailsRepository: TransactionDetailsRepository

    private lateinit var amountValue: TextView
    private lateinit var transactionIdValue: TextView
    private lateinit var dateValue: TextView
    private lateinit var walletNumber: TextView

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_payment_success, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        amountValue = view.findViewById(R.id.amount_value)
        transactionIdValue = view.findViewById(R.id.transaction_id_value)
        dateValue = view.findViewById(R.id.date_value)
        walletNumber = view.findViewById(R.id.wallet_number_value)
        val doneButton: MaterialButton = view.findViewById(R.id.done_button)


        setupTransactionDetails()

        doneButton.setOnClickListener {
            findNavController().navigate(
                PaymentSuccessFragmentDirections.actionPaymentSuccessFragmentToHomeFragment()
            )
        }
    }

    private fun setupTransactionDetails() {
        amountValue.text = transactionDetailsRepository.getTransaction()?.getFormattedAmount()
        transactionIdValue.text = transactionDetailsRepository.getTransaction()?.transactionId
        dateValue.text = transactionDetailsRepository.getTransaction()?.getFormattedTimestamp()
        walletNumber.text = transactionDetailsRepository.getTransaction()?.walletNumber
    }
}
