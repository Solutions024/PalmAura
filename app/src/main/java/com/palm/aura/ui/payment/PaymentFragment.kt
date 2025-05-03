package com.palm.aura.ui.payment

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.palm.aura.R
import com.palm.aura.data.TransactionDetails
import com.palm.aura.data.TransactionType
import com.palm.aura.repository.TransactionDetailsRepository
import com.palm.aura.utils.generateOrderId
import dagger.hilt.android.AndroidEntryPoint
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDateTime
import javax.inject.Inject

@AndroidEntryPoint
class PaymentFragment : Fragment() {

    @Inject
    lateinit var transactionDetailsRepository: TransactionDetailsRepository

    companion object {
        private const val TAG = "PaymentFragment"
        private val MIN_AMOUNT = BigDecimal.valueOf(5.00)
    }

    private lateinit var amountInput: EditText
    private lateinit var amountInputLayout: TextView
    private lateinit var nextButton: MaterialButton

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        Log.d(TAG, "Creating PaymentFragment view")
        return inflater.inflate(R.layout.fragment_payment, container, false).also {
            initViews(it)
            setupListeners()
        }
    }

    private fun initViews(view: View) {
        amountInput = view.findViewById(R.id.amount_input)
        amountInputLayout = view.findViewById(R.id.amount_input_layout)
        nextButton = view.findViewById(R.id.next_button)
    }

    private fun setupListeners() {
        // Real-time input validation
        amountInput.doAfterTextChanged { editable ->
            editable?.toString()?.let { input ->
                validateInput(input)
            }
        }

        nextButton.setOnClickListener {
            validateInput(amountInput.text.toString().trim())
            if (amountInput.text.toString().trim().isNotBlank()) {
                handleNextButtonClick()
            }

        }
    }

    private fun validateInput(input: String) {
        when {
            input.isBlank() -> {
                amountInputLayout.error = getString(R.string.error_invalid_amount)
                nextButton.isEnabled = false
            }
            !isValidAmount(input) -> {
                amountInputLayout.error = getString(R.string.error_invalid_amount)
                nextButton.isEnabled = false
            }
            else -> {
                amountInputLayout.error = null
                nextButton.isEnabled = true
            }
        }
    }

    private fun isValidAmount(input: String): Boolean {
        return try {
            BigDecimal(input) > BigDecimal.ZERO
        } catch (e: NumberFormatException) {
            false
        }
    }

    private fun handleNextButtonClick() {
        val input = amountInput.text.toString().trim()
        transactionDetailsRepository.setTransaction(TransactionDetails.create(
            amount = input,
            currency = "৳",
            transactionType = TransactionType.PAYMENT,
            orderId = generateOrderId(TransactionType.PAYMENT),
            timestamp = LocalDateTime.now(),
            description = null,
            referenceNumber = null,
            transactionId = null
        ))

        try {
            val amount = BigDecimal(input).setScale(2, RoundingMode.HALF_UP)
            if (amount < MIN_AMOUNT) {
                showError(getString(R.string.error_minimum_amount, MIN_AMOUNT.setScale(2).toString()))
            } else {
                clearInputs()
                navigateToScanScreen()
            }
        } catch (e: NumberFormatException) {
            showError(getString(R.string.error_invalid_amount))
        }
    }

    private fun clearInputs() {
        amountInput.text.clear()
        amountInput.clearFocus()
    }

    private fun showError(message: String) {
        amountInputLayout.error = message
    }

    private fun navigateToScanScreen() {
        findNavController().navigate(
            PaymentFragmentDirections.actionPaymentFragmentToPaymentScanFragment()
        )
    }
}