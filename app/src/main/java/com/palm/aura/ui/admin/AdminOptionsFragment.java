package com.palm.aura.ui.admin;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.google.android.material.button.MaterialButton;
import com.palm.aura.R;

public class AdminOptionsFragment extends Fragment {

    private MaterialButton keySyncButton;
    private MaterialButton changeLanguageButton;
    private MaterialButton changePasswordButton;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        Log.d("Admin Options", "onCreateView called!");
        View view = inflater.inflate(R.layout.fragment_admin_options, container, false);

        // Initialize buttons
        keySyncButton = view.findViewById(R.id.key_sync_button);
        changeLanguageButton = view.findViewById(R.id.change_language_button);
        changePasswordButton = view.findViewById(R.id.change_password_button);

        setupClickListeners();

        return view;
    }

    private void setupClickListeners() {
        keySyncButton.setOnClickListener(v -> {
            handleKeySync();
        });

        changeLanguageButton.setOnClickListener(v -> {
            handleChangeLanguage();
        });

        changePasswordButton.setOnClickListener(v -> {
            handleChangePassword();
        });
    }

    // Handlers for admin options
    private void handleKeySync() {
        // TODO: Implement key sync functionality or navigate to key sync fragment
        Toast.makeText(getContext(), "Key Sync selected", Toast.LENGTH_SHORT).show();
        Log.d("Admin Options", "Key Sync option selected");
    }

    private void handleChangeLanguage() {
        // TODO: Implement language change functionality or navigate to language fragment
        Toast.makeText(getContext(), "Change Language selected", Toast.LENGTH_SHORT).show();
        Log.d("Admin Options", "Change Language option selected");
    }

    private void handleChangePassword() {
        // TODO: Implement password change functionality or navigate to password change fragment
        Toast.makeText(getContext(), "Change Password selected", Toast.LENGTH_SHORT).show();
        Log.d("Admin Options", "Change Password option selected");
    }
}