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

import com.api.stream.bean.CaptureFrame;
import com.api.stream.enumclass.Hint;
import com.google.android.material.button.MaterialButton;
import com.palm.aura.R;
import com.palm.aura.device.DeviceController;
import com.api.stream.StreamType;
import com.palm.aura.utils.PalmServer;
import com.palm.aura.utils.ShimmerBorderCardView;

import java.math.BigDecimal;
import java.util.Locale;

public class PaymentScanFragment extends Fragment implements DeviceController.PalmCaptureListener {
    private static final String TAG = "PaymentScanFragment";
    public static final String ARG_AMOUNT = "payment_amount";

    private BigDecimal paymentAmount;
    private ShimmerBorderCardView shimmerCardView;
    private MaterialButton scanButton;
    private TextView statusText;
    private DeviceController deviceController;

    // Track the payment processing state
    private boolean isScanning = false;
    private boolean isProcessingPayment = false;
    private Handler mainHandler;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            paymentAmount = (BigDecimal) getArguments().getSerializable(ARG_AMOUNT);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_payment_scan, container, false);
        mainHandler = new Handler(Looper.getMainLooper());

        // Set up UI elements
        TextView instructionsText = view.findViewById(R.id.instructions_text);
        //statusText = view.findViewById(R.id.);
        shimmerCardView = view.findViewById(R.id.cardView);
        scanButton = view.findViewById(R.id.scan_button);

        // Display the amount in the instructions
        if (instructionsText != null && paymentAmount != null) {
            instructionsText.setText(getString(R.string.payment_amount_instructions,
                    String.format(Locale.US, "%.2f", paymentAmount)));
        }

        // Set up scan button
        if (scanButton != null) {
            scanButton.setOnClickListener(v -> {
                if (isScanning) {
                    stopScan();
                    scanButton.setText(R.string.start_scan_button_text); // Set text back to "Scan"
                    isScanning = false;
                } else {
                    startScan();
                    scanButton.setText(R.string.stop_scan_button_text); // Set text to "Stop Scan"
                    isScanning = true;
                }
            });
        }

        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        initializeDeviceController();
    }

    private void initializeDeviceController() {
        Log.d(TAG, "Initializing device controller");
        deviceController = new DeviceController(
                mainHandler,
                new PalmServer.Builder(
                        getString(R.string.PALM_SERVER_COMPANY_ID),
                        getString(R.string.PALM_SERVER_SN),
                        getString(R.string.PALM_SERVER_IP),
                        getString(R.string.PALM_SERVER_PORT),
                        getString(R.string.PALM_SERVER_HOSTNAME)
                ).build(),
                requireContext().getFilesDir() + "/models/",
                requireContext()
        );

        // Set the stream type to IR as specified in the updated DeviceController
        deviceController.setActiveStreamType(StreamType.IR);
        deviceController.setPalmCaptureListener(this);
    }

    private void startScan() {
        Log.d(TAG, "Starting palm scanning for amount: " + paymentAmount);
        scanButton.setEnabled(true);

        this.deviceController.openDevice(new DeviceController.DeviceOpenCallback() {
            @Override
            public void onDeviceOpenSuccess() {
                // Updated to match the new DeviceController API
                if (deviceController.getAlgorithmStatus() != DeviceController.AlgorithmStatus.ENABLED) {
                    Toast.makeText(requireContext(), "Algorithm Init Failed!", Toast.LENGTH_LONG).show();
                    return;
                }

                if (!deviceController.isPalmClientCreated()) {
                    Toast.makeText(requireContext(), "Server Conn Failed!", Toast.LENGTH_LONG).show();
                    return;
                }

                if (!deviceController.isDeviceDefined()) {
                    Toast.makeText(requireContext(), "No Device Detected", Toast.LENGTH_LONG).show();
                    return;
                }

                isProcessingPayment = true;
                deviceController.startScan();
                shimmerCardView.startShimmer();
                Log.d(TAG, "DEVICE Opened Successfully");
            }

            @Override
            public void onDeviceOpenFailed() {
                Log.d(TAG, "DEVICE open Failed!");
            }
        });
    }

    private void stopScan() {
        this.deviceController.stopScan();
        this.shimmerCardView.stopShimmer();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (deviceController != null) {
            deviceController.release();
        }
    }

    @Override
    public void onPalmCaptured(CaptureFrame captureFrame) {
        Log.d(TAG, "Captured Palm - Hand Type: " + captureFrame.palmType);
    }

    @Override
    public void onPalmHint(Hint hint) {
        Log.d(TAG, "Hint: " + hint.toString());
    }
}