package com.palm.aura.ui.home;

import android.annotation.SuppressLint;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.palm.aura.R;

public class HomeFragment extends Fragment {

    private ImageView statusIcon;
    private TextView statusText;
    private TextView terminalName;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);
        Log.d("Home Activity", "Creating View Home Activity View");
        //Initializing Core Navigation Buttons
        MaterialButton btnPayment = view.findViewById(R.id.btn_payment);
        MaterialButton btnRegister = view.findViewById(R.id.btn_registration);
        FloatingActionButton btnAdmin = view.findViewById(R.id.btn_admin);

        //Binding Nav Buttons with Fragments
        btnPayment.setOnClickListener(v -> Navigation.findNavController(v).navigate(R.id.paymentFragment));
        btnRegister.setOnClickListener(v -> Navigation.findNavController(v).navigate(R.id.registrationFragment));
        btnAdmin.setOnClickListener(v -> Navigation.findNavController(v).navigate(R.id.adminFragment));

        //Initializing statusCard Items
        statusIcon = view.findViewById(R.id.statusIcon);
        statusText = view.findViewById(R.id.statusText);
        terminalName = view.findViewById(R.id.terminalName);

        // Set initial terminal name
        setTerminalName("Main Device");

        // Initialize connectivity monitoring
        setupConnectivityMonitoring();

        // Check current connection status
        updateConnectionStatus();

        return view;
    }

    @Override
    public void onResume() {
        Log.d("Home Activity", "Resuming View Home Activity View");
        super.onResume();
        // Update connection status when fragment becomes visible
        updateConnectionStatus();
    }

    @Override
    public void onDestroyView() {
        Log.d("Home Activity", "Destroying View Home Activity View");
        super.onDestroyView();
        // Unregister network callback to prevent memory leaks
        if (connectivityManager != null && networkCallback != null) {
            connectivityManager.unregisterNetworkCallback(networkCallback);
        }
    }

    private void setupConnectivityMonitoring() {
        connectivityManager = (ConnectivityManager) requireContext().getSystemService(Context.CONNECTIVITY_SERVICE);

        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network network) {
                // This is called when a network becomes available
                if (isAdded()) {  // Make sure fragment is still attached to activity
                    requireActivity().runOnUiThread(() -> setConnectionStatus(true));
                }
            }

            @Override
            public void onLost(@NonNull Network network) {
                // This is called when a network is lost
                if (isAdded()) {
                    requireActivity().runOnUiThread(() -> setConnectionStatus(false));
                }
            }
        };

        // Register the callback to be notified of connectivity changes
        connectivityManager.registerDefaultNetworkCallback(networkCallback);
    }

    private void updateConnectionStatus() {
        boolean isConnected = isInternetAvailable();
        setConnectionStatus(isConnected);
    }

    private boolean isInternetAvailable() {
        if (connectivityManager == null) {
            connectivityManager = (ConnectivityManager) requireContext().getSystemService(Context.CONNECTIVITY_SERVICE);
        }

        if (connectivityManager != null) {
            Network network = connectivityManager.getActiveNetwork();
            if (network != null) {
                NetworkCapabilities capabilities = connectivityManager.getNetworkCapabilities(network);
                return capabilities != null && (
                        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));
            }
        }
        return false;
    }

    /**
     * Set the terminal name displayed in the status card
     * @param name The name of the terminal
     */
    public void setTerminalName(String name) {
        if (terminalName != null) {
            terminalName.setText(name);
        }
    }

    /**
     * Set the connection status and update the icon accordingly
     * @param isConnected true if connected, false if disconnected
     */
    @SuppressLint("SetTextI18n")
    public void setConnectionStatus(boolean isConnected) {
        if (statusIcon != null && statusText != null) {
            if (isConnected) {
                statusIcon.setImageResource(R.drawable.ic_connection);
                statusIcon.setImageTintList(
                        ContextCompat.getColorStateList(requireContext(), R.color.primary));
                statusText.setText("Connected");
            } else {
                statusIcon.setImageResource(R.drawable.ic_disconnected);
                statusIcon.setImageTintList(
                        ContextCompat.getColorStateList(requireContext(), R.color.error));
                statusText.setText("Disconnected");
            }
        }
    }

    /**
     * Set custom connection status with custom message and icon
     * @param statusMessage Custom status message
     * @param iconResId Resource ID for the custom icon
     * @param iconTintColorResId Resource ID for the icon tint color
     */
    public void setCustomConnectionStatus(String statusMessage, int iconResId, int iconTintColorResId) {
        if (statusIcon != null && statusText != null) {
            statusIcon.setImageResource(iconResId);
            statusIcon.setImageTintList(
                    ContextCompat.getColorStateList(requireContext(), iconTintColorResId));
            statusText.setText(statusMessage);
        }
    }
}