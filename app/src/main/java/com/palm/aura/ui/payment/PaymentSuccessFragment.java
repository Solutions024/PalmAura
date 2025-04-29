package com.palm.aura.ui.payment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.google.android.material.button.MaterialButton;
import com.palm.aura.R;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class PaymentSuccessFragment extends Fragment {
    private TextView amountValue;
    private TextView transactionIdValue;
    private TextView dateValue;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_payment_success, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Initialize views
        amountValue = view.findViewById(R.id.amount_value);
        transactionIdValue = view.findViewById(R.id.transaction_id_value);
        dateValue = view.findViewById(R.id.date_value);
        MaterialButton doneButton = view.findViewById(R.id.done_button);

        // Set transaction details from arguments
        setupTransactionDetails();

        // Set up button click listener
        doneButton.setOnClickListener(v -> {
            // Navigate back to home
            Navigation.findNavController(v)
                    .navigate(R.id.action_paymentSuccessFragment_to_homeFragment);
        });
    }

    private void setupTransactionDetails() {
        Bundle args = getArguments();
        if (args != null) {
            // Set amount and currency
            String amount = args.getString("amount", "0.00");
            String currency = args.getString("currency", "USD");
            amountValue.setText(String.format("%s %s", currency, amount));

            // Set transaction ID
            String transactionId = args.getString("transactionId", "TRX00000000");
            transactionIdValue.setText(transactionId);

            // Set date
            String date = args.getString("date",
                    new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(new Date()));
            dateValue.setText(date);
        }
    }
}
