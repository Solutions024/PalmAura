package com.palm.aura.ui.payment;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.button.MaterialButton;
import com.palm.aura.R;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

public class PaymentFragment extends Fragment implements PaymentScanListener {

    private static final BigDecimal MIN_AMOUNT = BigDecimal.valueOf(5.00);
    private static final String TAG = "PaymentFragment";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        Log.d(TAG, "Creating View");

        View view = inflater.inflate(R.layout.fragment_payment, container, false);

        EditText amountInput = view.findViewById(R.id.amount_input);
        MaterialButton nextButton = view.findViewById(R.id.next_button);
        TextView promptText = view.findViewById(R.id.scan_prompt);

        nextButton.setOnClickListener(v -> handleAmountNextButton(amountInput, promptText));

        return view;
    }

    private void handleAmountNextButton(EditText amountInput, TextView promptText) {
        String strAmount = amountInput.getText().toString().trim();

        try {
            BigDecimal amount = new BigDecimal(strAmount).setScale(2, RoundingMode.HALF_UP);
            promptText.setVisibility(View.VISIBLE);

            if (amount.compareTo(MIN_AMOUNT) < 0) {
                promptText.setText(getString(R.string.error_minimum_amount, String.format(Locale.US, "%.2f", MIN_AMOUNT)));
            } else {
                // Launch the scan fragment
                amountInput.setText("");
                navigateToScanFragment(amount);
            }
        } catch (NumberFormatException e) {
            promptText.setVisibility(View.VISIBLE);
            promptText.setText(R.string.error_invalid_amount);
        }
    }

    private void navigateToScanFragment(BigDecimal amount) {
        // Create bundle to pass data
        Bundle args = new Bundle();
        args.putSerializable(PaymentScanFragment.ARG_AMOUNT, amount);

        // Use Navigation Component to navigate
        NavController navController = NavHostFragment.findNavController(this);
        navController.navigate(R.id.action_paymentFragmentToPaymentScanFragment, args);
    }

    // PaymentScanListener implementation
    @Override
    public void onScanCancelled() {
        // Use Navigation Component to navigate back
        NavHostFragment.findNavController(this).popBackStack();
    }

    @Override
    public void onPaymentProcessed(BigDecimal amount, String transactionId) {
        // Payment successful
        Log.d(TAG, "Payment processed successfully: " + transactionId + " for amount " + amount);

        // Navigate back using Navigation Component
        NavHostFragment.findNavController(this).popBackStack();

        // Show success message
        String message = getString(R.string.payment_successful_format,
                String.format(Locale.US, "%.2f", amount), transactionId);
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();

        // In a real app, you might navigate to a receipt or confirmation screen
        // navigateToReceiptScreen(amount, transactionId);
    }
}