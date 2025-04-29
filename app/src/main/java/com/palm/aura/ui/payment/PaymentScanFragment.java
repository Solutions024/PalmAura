package com.palm.aura.ui.payment;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.api.stream.StreamType;
import com.api.stream.bean.CaptureFrame;
import com.api.stream.enumclass.Hint;
import com.google.android.material.button.MaterialButton;
import com.palm.aura.R;
import com.palm.aura.data.Palm;
import com.palm.aura.device.DeviceController;
import com.palm.aura.utils.PalmServer;
import com.palm.aura.utils.ShimmerBorderCardView;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Locale;

public class PaymentScanFragment extends Fragment implements DeviceController.PalmCaptureListener {

    private static final String TAG = "PaymentScanFragment";
    public static final String ARG_AMOUNT = "payment_amount";

    private BigDecimal paymentAmount;
    private ShimmerBorderCardView shimmerCardView;
    private MaterialButton scanButton;
    private TextView statusText;
    private Handler mainHandler;
    private DeviceController deviceController;

    private boolean hasNavigatedToLoading = false;
    private boolean isScanning = false;
    private boolean isProcessingPayment = false;

    private Palm capturedPalm;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        initializeArguments();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_payment_scan, container, false);
        mainHandler = new Handler(Looper.getMainLooper());
        initUI(view);
        setupScanButton();
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        initializeDeviceController();
    }

    private void initializeArguments() {
        Bundle args = getArguments();
        if (args != null) {
            paymentAmount = (BigDecimal) args.getSerializable(ARG_AMOUNT);
        } else {
            throw new IllegalArgumentException("Payment amount is required.");
        }
    }

    private void initUI(View view) {
        shimmerCardView = view.findViewById(R.id.cardView);
        scanButton = view.findViewById(R.id.scan_button);
        TextView instructionsText = view.findViewById(R.id.instructions_text);

        if (paymentAmount != null && instructionsText != null) {
            String formattedAmount = String.format(Locale.US, "%.2f", paymentAmount);
            instructionsText.setText(getString(R.string.payment_amount_instructions, formattedAmount));
        }
    }

    private void setupScanButton() {
        if (scanButton != null) {
            scanButton.setOnClickListener(v -> {
                if (isScanning) {
                    stopScan();
                    scanButton.setText(R.string.start_scan_button_text);
                } else {
                    startScan();
                    scanButton.setText(R.string.stop_scan_button_text);
                }
                isScanning = !isScanning;
            });
        }
    }

    private void initializeDeviceController() {
        Log.d(TAG, "Initializing device controller");

        PalmServer palmServer = new PalmServer.Builder(
                getString(R.string.PALM_SERVER_COMPANY_ID),
                getString(R.string.PALM_SERVER_SN),
                getString(R.string.PALM_SERVER_IP),
                getString(R.string.PALM_SERVER_PORT),
                getString(R.string.PALM_SERVER_HOSTNAME)
        ).build();

        deviceController = new DeviceController(
                mainHandler,
                palmServer,
                requireContext().getFilesDir() + "/models/",
                requireContext()
        );

        deviceController.setActiveStreamType(StreamType.IR);
        deviceController.setPalmCaptureListener(this);
    }

    private void startScan() {
        Log.d(TAG, "Starting palm scan for amount: " + paymentAmount);
        scanButton.setEnabled(true);

        deviceController.openDevice(new DeviceController.DeviceOpenCallback() {
            @Override
            public void onDeviceOpenSuccess() {
                if (!validateDeviceStatus()) return;

                isProcessingPayment = true;
                deviceController.startScan();
                shimmerCardView.startShimmer();
                Log.d(TAG, "Device opened successfully, scanning started.");
            }

            @Override
            public void onDeviceOpenFailed() {
                Log.e(TAG, "Failed to open device.");
                Toast.makeText(requireContext(), "Device open failed!", Toast.LENGTH_LONG).show();
            }
        });
    }

    private boolean validateDeviceStatus() {
        if (deviceController.getAlgorithmStatus() != DeviceController.AlgorithmStatus.ENABLED) {
            showToast("Algorithm initialization failed!");
            return false;
        }

        if (!deviceController.isPalmClientCreated()) {
            showToast("Server connection failed!");
            return false;
        }

        if (!deviceController.isDeviceDefined()) {
            showToast("No device detected!");
            return false;
        }

        return true;
    }

    private void stopScan() {
        deviceController.stopScan();
        shimmerCardView.stopShimmer();
        Log.d(TAG, "Scan stopped.");
    }

    private void showToast(String message) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onPalmCaptured(CaptureFrame captureFrame) {
        Log.d(TAG, "Palm captured: " + captureFrame.palmType);
        capturedPalm = Palm.createPalm(
            captureFrame.palmType,
            captureFrame.rgbFeature,
            captureFrame.irFeature,
            null,
            null,
            null,
            captureFrame
        );
        navigateToPaymentLoading();
    }

    @Override
    public void onPalmHint(Hint hint) {
        Log.d(TAG, "Palm hint: " + hint);
    }

    private void navigateToPaymentLoading() {
        if (hasNavigatedToLoading) return;
        hasNavigatedToLoading = true;

        mainHandler.post(() -> {
            Bundle args = new Bundle();
            args.putSerializable(PaymentLoadingFragment.ARG_AMOUNT, paymentAmount.toString());
            args.putSerializable(PaymentLoadingFragment.ARG_CURRENCY, "BDT");
            args.putSerializable(PaymentLoadingFragment.ARG_PALM, (Serializable) capturedPalm);

            NavController navController = NavHostFragment.findNavController(this);
            navController.navigate(R.id.action_paymentScanFragment_to_paymentLoadingFragment, args);
        });
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (deviceController != null) {
            deviceController.release();
            Log.d(TAG, "Device controller released.");
        }
    }
}
