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

    private static final String TAG = "PaymentFragment";
    private static final BigDecimal MIN_AMOUNT = BigDecimal.valueOf(5.00);

    private EditText amountInput;
    private MaterialButton nextButton;
    private TextView promptText;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        Log.d(TAG, "Creating PaymentFragment view");

        View view = inflater.inflate(R.layout.fragment_payment, container, false);
        initViews(view);
        setupListeners();
        return view;
    }

    private void initViews(View view) {
        amountInput = view.findViewById(R.id.amount_input);
        nextButton = view.findViewById(R.id.next_button);
        promptText = view.findViewById(R.id.scan_prompt);
    }

    private void setupListeners() {
        nextButton.setOnClickListener(v -> handleNextButtonClick());
    }

    private void handleNextButtonClick() {
        String input = amountInput.getText().toString().trim();

        try {
            BigDecimal amount = new BigDecimal(input).setScale(2, RoundingMode.HALF_UP);

            if (amount.compareTo(MIN_AMOUNT) < 0) {
                showError(getString(R.string.error_minimum_amount,
                        String.format(Locale.US, "%.2f", MIN_AMOUNT)));
            } else {
                promptText.setVisibility(View.GONE);
                amountInput.setText("");
                navigateToScanScreen(amount);
            }
        } catch (NumberFormatException e) {
            showError(getString(R.string.error_invalid_amount));
        }
    }

    private void showError(String message) {
        promptText.setText(message);
        promptText.setVisibility(View.VISIBLE);
    }

    private void navigateToScanScreen(BigDecimal amount) {
        Bundle args = new Bundle();
        args.putSerializable(PaymentScanFragment.ARG_AMOUNT, amount);

        NavController navController = NavHostFragment.findNavController(this);
        navController.navigate(R.id.action_paymentFragmentToPaymentScanFragment, args);
    }

    // PaymentScanListener methods
    @Override
    public void onScanCancelled() {
        NavHostFragment.findNavController(this).popBackStack();
    }

    @Override
    public void onPaymentProcessed(BigDecimal amount, String transactionId) {
        Log.d(TAG, "Payment processed: " + transactionId + " | Amount: " + amount);

        String message = getString(R.string.payment_successful_format,
                String.format(Locale.US, "%.2f", amount), transactionId);
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();

        NavHostFragment.findNavController(this).popBackStack();
    }
}
