package com.palm.aura.ui.payment;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import com.google.android.material.button.MaterialButton;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.palm.aura.R;

public class PaymentFragment extends Fragment {
    private EditText amountInput;
    private MaterialButton nextButton;
    private TextView promptText;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        Log.d("Payment Fragment", "onCreatedView Called!");
        View view = inflater.inflate(R.layout.fragment_payment, container, false);

        amountInput = view.findViewById(R.id.amount_input);
        nextButton = view.findViewById(R.id.next_button);
        promptText = view.findViewById(R.id.scan_prompt);

        nextButton.setOnClickListener(v -> {
            String amount = amountInput.getText().toString();
            if (!amount.isEmpty()) {
                promptText.setVisibility(View.VISIBLE);
                promptText.setText("Please scan your palm to complete payment of BDT " + amount);
            }
        });

        return view;
    }
}
