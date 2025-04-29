package com.palm.aura.ui.payment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.Navigation
import com.google.android.material.button.MaterialButton
import com.palm.aura.R
import java.text.SimpleDateFormat
import java.util.*
import androidx.navigation.findNavController

class PaymentSuccessFragment : Fragment() {

    private lateinit var amountValue: TextView
    private lateinit var transactionIdValue: TextView
    private lateinit var dateValue: TextView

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
        val doneButton: MaterialButton = view.findViewById(R.id.done_button)

        setupTransactionDetails()

        doneButton.setOnClickListener {
            it.findNavController()
                .navigate(R.id.action_paymentSuccessFragment_to_homeFragment)
        }
    }

    private fun setupTransactionDetails() {
        val args = arguments ?: return

        val amount = args.getString("amount", "0.00")
        val currency = args.getString("currency", "৳")
        amountValue.text = "$currency $amount"

        val transactionId = args.getString("transactionId", "TRX00000000")
        transactionIdValue.text = transactionId

        val date = args.getString("date") ?: SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date())
        dateValue.text = date
    }
}
