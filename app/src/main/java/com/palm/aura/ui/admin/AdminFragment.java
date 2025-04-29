package com.palm.aura.ui.admin;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.google.android.material.button.MaterialButton;
import com.palm.aura.R;

public class AdminFragment extends Fragment {

    private static final String TAG = "AdminFragment";

    private EditText passwordInput;
    private MaterialButton submitButton;
    private TextView errorMessage;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        Log.d(TAG, "onCreateView called");

        View view = inflater.inflate(R.layout.fragment_admin, container, false);
        initViews(view);
        setupListeners(view);
        return view;
    }

    private void initViews(View view) {
        passwordInput = view.findViewById(R.id.admin_password_input);
        submitButton = view.findViewById(R.id.admin_submit_button);
        errorMessage = view.findViewById(R.id.error_message);
    }

    private void setupListeners(View view) {
        submitButton.setOnClickListener(v -> handlePasswordSubmission(view));
    }

    private void handlePasswordSubmission(View view) {
        String password = passwordInput.getText().toString().trim();

        if (TextUtils.isEmpty(password)) {
            showError(getString(R.string.error_password_empty));
        } else if (verifyAdminPassword(password)) {
            errorMessage.setVisibility(View.GONE);
            Log.d(TAG, "Access granted. Navigating to AdminOptionsFragment.");
            Navigation.findNavController(view)
                    .navigate(R.id.action_adminFragment_to_adminOptionsFragment);
        } else {
            showError(getString(R.string.error_password_incorrect));
        }
    }

    private void showError(String message) {
        errorMessage.setText(message);
        errorMessage.setVisibility(View.VISIBLE);
    }

    private boolean verifyAdminPassword(String password) {
        // TODO: Replace with secure password validation logic
        return "admin123".equals(password);
    }
}
