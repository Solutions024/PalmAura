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


public class PaymentFailureFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_payment_failure, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Initialize views
        TextView errorMessage = view.findViewById(R.id.error_message);
        MaterialButton tryAgainButton = view.findViewById(R.id.try_again_button);

        // Get error message from arguments if available
        Bundle args = getArguments();
        if (args != null && args.containsKey("errorMessage")) {
            errorMessage.setText(args.getString("errorMessage"));
        }

        // Set up button click listener
        tryAgainButton.setOnClickListener(v -> {
            // Navigate back to payment entry screen
            Navigation.findNavController(v)
                    .navigate(R.id.action_paymentFailureFragment_to_paymentFragment);
        });
    }
}
