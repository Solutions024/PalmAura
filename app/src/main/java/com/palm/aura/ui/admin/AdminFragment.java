package com.palm.aura.ui.admin;

import android.os.Bundle;
import android.text.TextUtils;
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

public class AdminFragment extends Fragment {

    private EditText passwordInput;
    private MaterialButton submitButton;
    private TextView errorMessage;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        Log.d("Admin Fragment", "onCreateView called!");
        View view = inflater.inflate(R.layout.fragment_admin, container, false);

        passwordInput = view.findViewById(R.id.admin_password_input);
        submitButton = view.findViewById(R.id.admin_submit_button);
        errorMessage = view.findViewById(R.id.error_message);

        submitButton.setOnClickListener(v -> {
            String enteredPassword = passwordInput.getText().toString();

            if (TextUtils.isEmpty(enteredPassword)) {
                errorMessage.setText("Password cannot be empty.");
                errorMessage.setVisibility(View.VISIBLE);
                return;
            }

            if (verifyAdminPassword(enteredPassword)) {
                errorMessage.setVisibility(View.GONE);
                // TODO: Navigate to admin section or show settings
                Log.d("Admin Fragment", "Access granted.");
            } else {
                errorMessage.setText("Incorrect password.");
                errorMessage.setVisibility(View.VISIBLE);
            }
        });

        return view;
    }

    // Dummy method for now – you can later integrate a real secure method here
    private boolean verifyAdminPassword(String password) {
        // Replace with proper secure checking logic (e.g., encrypted shared prefs)
        return "admin123".equals(password);
    }
}
