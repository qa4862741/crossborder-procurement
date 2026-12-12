package com.crossborder.procurement.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.crossborder.procurement.android.BuildConfig;
import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.data.SessionManager;
import com.crossborder.procurement.android.databinding.FragmentProfileBinding;
import com.crossborder.procurement.android.model.Models;

public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Models.User user = SessionManager.get().getUser();
        Models.Customer customer = SessionManager.get().getCustomer();
        if (user != null) {
            binding.nameText.setText(user.displayName);
            binding.usernameText.setText("@" + user.username);
            binding.roleText.setText(roleLabel(user.role));
        }
        if (customer != null) {
            binding.customerText.setText(customer.name);
            binding.codeText.setText(customer.code);
            binding.contactText.setText(customer.contactName == null ? "-" : customer.contactName);
            binding.countryText.setText(customer.country);
        }
        binding.serverText.setText(SessionManager.get().getBaseUrl());
        binding.versionText.setText(BuildConfig.VERSION_NAME);
        binding.logoutButton.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                .setMessage(R.string.logout_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.logout, (dialog, which) -> {
                    SessionManager.get().clear();
                    Intent intent = new Intent(requireContext(), LoginActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                })
                .show());
    }

    private String roleLabel(String role) {
        if ("ADMIN".equals(role)) {
            return getString(R.string.role_admin);
        }
        if ("OPERATOR".equals(role)) {
            return getString(R.string.role_operator);
        }
        return getString(R.string.role_customer);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
