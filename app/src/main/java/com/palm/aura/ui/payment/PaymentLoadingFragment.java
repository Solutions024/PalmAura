package com.palm.aura.ui.payment;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.airbnb.lottie.LottieAnimationView;
import com.palm.aura.R;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PaymentLoadingFragment extends Fragment {
    private LottieAnimationView loadingAnimation;
    private TextView loadingText;
    private TextView amountValue;
    private TextView dateValue;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_payment_loading, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Initialize views
        loadingAnimation = view.findViewById(R.id.loading_animation);
        loadingText = view.findViewById(R.id.loading_text);
        amountValue = view.findViewById(R.id.amount_value);
        dateValue = view.findViewById(R.id.date_value);

        // Set up animation
        loadingAnimation.setAnimation(R.raw.payment_processing_animation);
        loadingAnimation.playAnimation();

        // Set transaction details
        setupTransactionDetails();

        // Start processing in background
        processPaymentInBackground();
    }

    private void setupTransactionDetails() {
        // Get amount from arguments
        Bundle args = getArguments();
        if (args != null) {
            String amount = args.getString("amount", "0.00");
            String currency = args.getString("currency", "USD");

            // Format and display amount
            amountValue.setText(String.format("%s %s", currency, amount));

            // Set current date
            SimpleDateFormat dateFormat = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
            String currentDate = dateFormat.format(new Date());
            dateValue.setText(currentDate);
        }
    }

    private void processPaymentInBackground() {
        // Get payment details from arguments
        Bundle args = getArguments();
        String amount = "0.00";
        String currency = "USD";

        if (args != null) {
            amount = args.getString("amount", "0.00");
            currency = args.getString("currency", "USD");
        }

        // Create payment details object
        final PaymentDetails paymentDetails = new PaymentDetails(amount, currency);

        // Process in background
        ExecutorService executor = Executors.newSingleThreadExecutor();
        Handler handler = new Handler(Looper.getMainLooper());

        executor.execute(() -> {
            // Update UI to show processing status
            handler.post(() -> {
                loadingText.setText(R.string.verifying_payment);
            });

            // First delay to simulate processing
            sleep(1500);

            // Update UI to show authorization
            handler.post(() -> {
                loadingText.setText(R.string.authorizing_transaction);
            });

            // Second delay to simulate authorization
            sleep(1500);

            // Perform payment processing
            boolean paymentSuccess = processPayment(paymentDetails);

            // Add a small delay before showing result
            sleep(500);

            // Navigate to appropriate screen
            handler.post(() -> {
                if (paymentSuccess) {
                    navigateToSuccessScreen(paymentDetails);
                } else {
                    navigateToFailureScreen();
                }
            });
        });
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private boolean processPayment(PaymentDetails details) {
        // Your actual payment processing logic here
        // This is a placeholder - replace with your actual implementation
        return true; // Simulate success
    }

    private void navigateToSuccessScreen(PaymentDetails details) {
        // Create bundle with transaction details for success screen
        Bundle bundle = new Bundle();
        bundle.putString("amount", details.getAmount());
        bundle.putString("currency", details.getCurrency());
        bundle.putString("transactionId", generateTransactionId());

        // Navigate to success screen
        Navigation.findNavController(requireView())
                .navigate(R.id.action_paymentLoadingFragment_to_paymentSuccessFragment, bundle);
    }

    private void navigateToFailureScreen() {
        Navigation.findNavController(requireView())
                .navigate(R.id.action_paymentLoadingFragment_to_paymentFailureFragment);
    }

    private String generateTransactionId() {
        // Generate a random transaction ID for demo purposes
        return "TRX" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    // Simple class to hold payment details
    private static class PaymentDetails {
        private final String amount;
        private final String currency;

        public PaymentDetails(String amount, String currency) {
            this.amount = amount;
            this.currency = currency;
        }

        public String getAmount() {
            return amount;
        }

        public String getCurrency() {
            return currency;
        }
    }
}
