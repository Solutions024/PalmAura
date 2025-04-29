package com.palm.aura.ui.payment

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import com.google.android.material.button.MaterialButton
import com.palm.aura.R
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.*

class PaymentFragment : Fragment(), PaymentScanListener {

    private val TAG = "PaymentFragment"
    private val MIN_AMOUNT = BigDecimal.valueOf(5.00)

    private lateinit var amountInput: EditText
    private lateinit var nextButton: MaterialButton
    private lateinit var promptText: TextView

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        Log.d(TAG, "Creating PaymentFragment view")

        val view = inflater.inflate(R.layout.fragment_payment, container, false)
        initViews(view)
        setupListeners()
        return view
    }

    private fun initViews(view: View) {
        amountInput = view.findViewById(R.id.amount_input)
        nextButton = view.findViewById(R.id.next_button)
        promptText = view.findViewById(R.id.scan_prompt)
    }

    private fun setupListeners() {
        nextButton.setOnClickListener { handleNextButtonClick() }
    }

    private fun handleNextButtonClick() {
        val input = amountInput.text.toString().trim()

        try {
            val amount = BigDecimal(input).setScale(2, RoundingMode.HALF_UP)

            if (amount.compareTo(MIN_AMOUNT) < 0) {
                showError(getString(R.string.error_minimum_amount, String.format(Locale.US, "%.2f", MIN_AMOUNT)))
            } else {
                promptText.visibility = View.GONE
                amountInput.setText("")
                navigateToScanScreen(amount)
            }
        } catch (e: NumberFormatException) {
            showError(getString(R.string.error_invalid_amount))
        }
    }

    private fun showError(message: String) {
        promptText.text = message
        promptText.visibility = View.VISIBLE
    }

    private fun navigateToScanScreen(amount: BigDecimal) {
        val args = Bundle().apply {
            putSerializable(PaymentScanFragment.Companion.ARG_AMOUNT, amount)
        }

        val navController = NavHostFragment.findNavController(this)
        navController.navigate(R.id.action_paymentFragmentToPaymentScanFragment, args)
    }

    // PaymentScanListener methods
    override fun onScanCancelled() {
        NavHostFragment.findNavController(this).popBackStack()
    }

    override fun onPaymentProcessed(amount: BigDecimal, transactionId: String) {
        Log.d(TAG, "Payment processed: $transactionId | Amount: $amount")

        val message = getString(R.string.payment_successful_format, String.format(Locale.US, "%.2f", amount), transactionId)
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()

        NavHostFragment.findNavController(this).popBackStack()
    }
}
