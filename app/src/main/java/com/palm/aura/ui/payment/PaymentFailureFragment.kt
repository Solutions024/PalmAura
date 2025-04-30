package com.palm.aura.ui.payment

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.palm.aura.R
import dagger.hilt.android.AndroidEntryPoint


class PaymentFailureFragment : Fragment(R.layout.fragment_payment_failure) {

    private lateinit var errorMessage: TextView
    private lateinit var tryAgainButton: MaterialButton
    private lateinit var homeButton: MaterialButton

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Initialize views
        errorMessage = view.findViewById(R.id.error_message)
        tryAgainButton = view.findViewById(R.id.try_again_button)
        homeButton = view.findViewById(R.id.home_button)

        // Retrieve error message from arguments
        arguments?.getString("errorMessage")?.let {
            errorMessage.text = it
        } ?: run {
            errorMessage.text = getString(R.string.error_details)
        }

        // Set up button click listener
        tryAgainButton.setOnClickListener {
            findNavController().navigate(
                PaymentFailureFragmentDirections.actionPaymentFailureFragmentToPaymentFragment()
            )
        }

        homeButton.setOnClickListener {
            findNavController().navigate(
                PaymentFailureFragmentDirections.actionPaymentFailureFragmentToHomeFragment2()
            )
        }
    }
}
