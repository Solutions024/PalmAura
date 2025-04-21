package com.palm.aura.ui.registration;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import com.google.android.material.button.MaterialButton;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.palm.aura.R;
import com.palm.aura.utils.ShimmerBorderCardView;

public class RegistrationFragment extends Fragment {
    private TextView instructionsText;
    private MaterialButton scanButton;
    private TextView qrCodeDisplay;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_registration, container, false);

        instructionsText = view.findViewById(R.id.instructions_text);
        scanButton = view.findViewById(R.id.scan_button);
        ShimmerBorderCardView shimmerCardView = view.findViewById(R.id.cardView);
//        qrCodeDisplay = view.findViewById(R.id.qr_code_display);

        // Set up scan button
        if (scanButton != null) {
            scanButton.setOnClickListener(v -> {
                // Change button text to show scanning in progress
                scanButton.setText(R.string.scanning);
                scanButton.setEnabled(false);

                // Start the shimmer effect to indicate scanning
                if (shimmerCardView != null) {
                    shimmerCardView.startShimmer();
                }

                // start scanning process
            });
        }

        return view;
    }
}

