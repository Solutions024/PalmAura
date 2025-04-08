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

public class RegistrationFragment extends Fragment {
    private TextView instructionsText;
    private MaterialButton scanPalmButton;
    private TextView qrCodeDisplay;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_registration, container, false);

        instructionsText = view.findViewById(R.id.instructions_text);
        scanPalmButton = view.findViewById(R.id.scan_button);
        qrCodeDisplay = view.findViewById(R.id.qr_code_display);

        scanPalmButton.setOnClickListener(v -> {
            instructionsText.setText("Palm scan successful. Now scan the QR code below to complete registration.");
            qrCodeDisplay.setVisibility(View.VISIBLE);
        });

        return view;
    }
}

