package com.palm.aura.ui.payment;

import static android.os.SystemClock.sleep;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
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
import com.palm.aura.data.Palm;
import com.palm.aura.data.PaymentDetails;
import com.palm.aura.data.User;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PaymentLoadingFragment extends Fragment {

    public static final String ARG_AMOUNT = "payment_amount";
    public static final String ARG_CURRENCY = "payment_currency";
    public static final String ARG_PALM = "payment_palm";

    private static final String DEFAULT_AMOUNT = "0.00";
    private static final String DEFAULT_CURRENCY = "USD";
    private static final String TAG = "PaymentLoadingFragment";

    private LottieAnimationView loadingAnimation;
    private TextView loadingText;
    private TextView amountValue;
    private TextView dateValue;

    private PaymentDetails paymentDetails;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Log.d(TAG, "onCreate: Fragment created");
        initializeArguments();
    }

    private void initializeArguments() {
        Bundle args = getArguments();
        if (args == null) {
            Log.e(TAG, "initializeArguments: Missing arguments");
            throw new IllegalArgumentException("PaymentLoadingFragment requires arguments.");
        }

        String amount = args.getString(ARG_AMOUNT, DEFAULT_AMOUNT);
        String currency = args.getString(ARG_CURRENCY, DEFAULT_CURRENCY);
        Palm palm = (Palm) args.get(ARG_PALM);


        if (amount == null || currency == null) {
            Log.e(TAG, "initializeArguments: Amount or currency is null");
            throw new IllegalArgumentException("Amount and currency must be provided.");
        }

        paymentDetails = PaymentDetails.createPaymentDetails(amount, currency, palm, null, null);
        Log.d(TAG, "initializeArguments: Loaded arguments - Amount: " + amount + ", Currency: " + currency);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        Log.d(TAG, "onCreateView: Inflating layout");
        View view = inflater.inflate(R.layout.fragment_payment_loading, container, false);
        setupUI(view);
        return view;
    }

    private void setupUI(View view) {
        loadingAnimation = view.findViewById(R.id.loading_animation);
        loadingText = view.findViewById(R.id.loading_text);
        amountValue = view.findViewById(R.id.amount_value);
        dateValue = view.findViewById(R.id.date_value);

        loadingAnimation.setAnimation(R.raw.payment_processing_animation);
        loadingAnimation.playAnimation();
        Log.d(TAG, "setupUI: Animation started");
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Log.d(TAG, "onViewCreated: Setting up transaction details and starting process");
        showTransactionDetails();
        startPaymentProcess();
    }

    private void showTransactionDetails() {
        String formattedAmount = String.format(
                Locale.US, "%s %s", paymentDetails.getCurrency(), paymentDetails.getAmount()
        );
        amountValue.setText(formattedAmount);

        String formattedDate = new SimpleDateFormat(
                "MMM dd, yyyy", Locale.getDefault()
        ).format(new Date());
        dateValue.setText(formattedDate);

        Log.d(TAG, "showTransactionDetails: Displayed Amount: " + formattedAmount + ", Date: " + formattedDate);
    }

    private void startPaymentProcess() {
        Log.d(TAG, "startPaymentProcess: Beginning simulated payment steps");
        executor.execute(() -> {
            updateLoadingText(R.string.verifying_payment);
            Log.d(TAG, "startPaymentProcess: Verifying payment...");
            sleep(1500);

            updateLoadingText(R.string.authorizing_transaction);
            Log.d(TAG, "startPaymentProcess: Authorizing transaction...");
            sleep(1500);

            boolean paymentSuccess = processPayment(paymentDetails);
            Log.d(TAG, "startPaymentProcess: Payment processing result: " + (paymentSuccess ? "Success" : "Failure"));
            sleep(500);

            mainHandler.post(() -> {
                if (paymentSuccess) {
                    navigateToSuccessScreen();
                } else {
                    navigateToFailureScreen();
                }
            });
        });
    }

    private void updateLoadingText(int stringResId) {
        mainHandler.post(() -> {
            loadingText.setText(stringResId);
            Log.d(TAG, "updateLoadingText: Updated loading text to: " + getString(stringResId));
        });
    }

    private boolean processPayment(PaymentDetails details) {
        // TODO: Implement payment processing logic
        Log.d(TAG, "processPayment: Simulating payment processing for " + details.getAmount() + " " + details.getCurrency());
        return paymentDetails.getPalm().getPalmType() == 1;
    }

    private void navigateToSuccessScreen() {
        Bundle bundle = new Bundle();
        bundle.putString(ARG_AMOUNT, paymentDetails.getAmount());
        bundle.putString(ARG_CURRENCY, paymentDetails.getCurrency());
        String transactionId = generateTransactionId();
        bundle.putString("transactionId", transactionId);

        Log.d(TAG, "navigateToSuccessScreen: Navigating to success screen with transactionId: " + transactionId);
        Navigation.findNavController(requireView())
                .navigate(R.id.action_paymentLoadingFragment_to_paymentSuccessFragment, bundle);
    }

    private void navigateToFailureScreen() {
        Log.d(TAG, "navigateToFailureScreen: Navigating to failure screen");
        Navigation.findNavController(requireView())
                .navigate(R.id.action_paymentLoadingFragment_to_paymentFailureFragment);
    }

    private String generateTransactionId() {
        String trxId = "TRX" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Log.d(TAG, "generateTransactionId: Generated transaction ID: " + trxId);
        return trxId;
    }
}
