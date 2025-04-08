package com.palm.aura.ui.home;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.google.android.material.button.MaterialButton;
import com.palm.aura.R;

public class HomeFragment extends Fragment {
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);

        MaterialButton btnPayment = view.findViewById(R.id.btn_payment);
        MaterialButton btnRegister = view.findViewById(R.id.btn_registration);
        MaterialButton btnAdmin = view.findViewById(R.id.btn_admin);

        btnPayment.setOnClickListener(v -> Navigation.findNavController(v).navigate(R.id.paymentFragment));
        btnRegister.setOnClickListener(v -> Navigation.findNavController(v).navigate(R.id.registrationFragment));

//        btnAdmin.setOnClickListener(v -> Navigation.findNavController(v).navigate(R.id.action_home_to_admin));

        return view;
    }
}
