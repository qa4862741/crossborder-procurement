package com.crossborder.procurement.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.data.ApiCallback;
import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.data.ApiService;
import com.crossborder.procurement.android.data.SessionManager;
import com.crossborder.procurement.android.databinding.DialogEditProfileBinding;
import com.crossborder.procurement.android.databinding.FragmentProfileBinding;
import com.crossborder.procurement.android.model.Models;
import com.crossborder.procurement.android.util.LanguageManager;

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
        bindProfile(SessionManager.get().getUser(), SessionManager.get().getCustomer());
        binding.languageValue.setText(LanguageManager.currentLabel(requireContext()));
        binding.languageRow.setOnClickListener(v -> showLanguageDialog());
        binding.editProfileButton.setOnClickListener(v -> showEditProfileDialog());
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

    private void bindProfile(Models.User user, Models.Customer customer) {
        if (binding == null) {
            return;
        }
        if (user != null) {
            binding.nameText.setText(user.displayName);
            binding.usernameText.setText("@" + user.username);
        }
        if (customer != null) {
            binding.customerText.setText(customer.name);
            binding.contactText.setText(customer.contactName == null ? "-" : customer.contactName);
            binding.countryText.setText(customer.country);
        }
        binding.serverText.setText(ApiClient.currentBaseUrl());
    }

    private void showLanguageDialog() {
        if (binding == null) {
            return;
        }
        String[] modes = LanguageManager.modes();
        String[] labels = new String[modes.length];
        int checked = 0;
        String current = LanguageManager.getMode();
        for (int i = 0; i < modes.length; i++) {
            labels[i] = LanguageManager.modeLabel(requireContext(), modes[i]);
            if (modes[i].equals(current)) {
                checked = i;
            }
        }
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.language)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    String selected = modes[which];
                    if (!selected.equals(LanguageManager.getMode())) {
                        // AppCompat recreates the current Activity with the new locale;
                        // SessionManager keeps the signed-in session in SharedPreferences.
                        LanguageManager.setMode(requireContext(), selected);
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showEditProfileDialog() {
        Models.User user = SessionManager.get().getUser();
        Models.Customer customer = SessionManager.get().getCustomer();
        if (user == null || binding == null) {
            return;
        }
        DialogEditProfileBinding dialogBinding = DialogEditProfileBinding.inflate(
                LayoutInflater.from(requireContext()));
        dialogBinding.editNickname.setText(user.displayName == null ? "" : user.displayName);
        dialogBinding.editCountry.setText(customer == null ? "" : customer.country);
        dialogBinding.editCompany.setText(customer == null ? "" : customer.name);
        dialogBinding.editUsername.setText(user.username == null ? "" : user.username);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.edit_profile_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String nickname = text(dialogBinding.editNickname);
                    String country = text(dialogBinding.editCountry).toUpperCase();
                    String company = text(dialogBinding.editCompany);
                    String username = text(dialogBinding.editUsername);
                    dialogBinding.editError.setText("");
                    if (nickname.isEmpty() || country.length() < 2 || company.isEmpty()) {
                        dialogBinding.editError.setText(R.string.required);
                        return;
                    }
                    if (!username.matches("[A-Za-z0-9._-]{4,32}")) {
                        dialogBinding.editError.setText(R.string.register_username_invalid);
                        return;
                    }
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                    Models.ProfileUpdate request = new Models.ProfileUpdate(
                            nickname, country, company, username);
                    ApiClient.api().updateProfile(request)
                            .enqueue(new ApiCallback<ApiService.LoginEnvelope>(requireContext()) {
                                @Override
                                public void onSuccess(ApiService.LoginEnvelope data) {
                                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                                    if (data == null || data.user == null) {
                                        dialogBinding.editError.setText(R.string.profile_update_failed);
                                        return;
                                    }
                                    SessionManager.get().updateAccount(data.user, data.customer);
                                    bindProfile(data.user, data.customer);
                                    dialog.dismiss();
                                    Toast.makeText(requireContext(), R.string.profile_saved,
                                            Toast.LENGTH_SHORT).show();
                                }

                                @Override
                                public void onError(String message) {
                                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                                    dialogBinding.editError.setText(message);
                                }
                            });
                }));
        dialog.show();
    }

    private String text(EditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
