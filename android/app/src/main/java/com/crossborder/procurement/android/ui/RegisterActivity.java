package com.crossborder.procurement.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.data.ApiCallback;
import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.data.SessionManager;
import com.crossborder.procurement.android.databinding.ActivityRegisterBinding;
import com.crossborder.procurement.android.model.Models;

import java.util.TimeZone;

public class RegisterActivity extends AppCompatActivity {

    private ActivityRegisterBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.closeButton.setOnClickListener(v -> finish());
        binding.signInLink.setOnClickListener(v -> finish());
        binding.registerButton.setOnClickListener(v -> submit());
        binding.countryInput.setText(R.string.default_country_code);
    }

    private void submit() {
        String company = text(binding.companyInput);
        String nickname = text(binding.contactInput);
        String username = text(binding.usernameInput);
        String country = text(binding.countryInput).toUpperCase();
        String email = text(binding.contactChannelInput);
        String areaCode = text(binding.areaCodeInput);
        String phoneNo = text(binding.phoneInput);
        String password = text(binding.passwordInput);
        String confirm = text(binding.confirmInput);
        binding.errorText.setText("");

        if (company.isEmpty() || nickname.isEmpty()) {
            binding.errorText.setText(R.string.required);
            return;
        }
        if (!username.matches("[A-Za-z0-9._-]{4,32}")) {
            binding.errorText.setText(R.string.register_username_invalid);
            return;
        }
        if (country.length() < 2) {
            binding.errorText.setText(R.string.required);
            return;
        }
        if (email.isEmpty()) {
            binding.errorText.setText(R.string.required);
            return;
        }
        if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            binding.errorText.setText(R.string.register_email_invalid);
            return;
        }
        if (password.length() < 8) {
            binding.errorText.setText(R.string.register_password);
            return;
        }
        if (!password.equals(confirm)) {
            binding.errorText.setText(R.string.register_password_mismatch);
            return;
        }

        String phonePart = (areaCode + " " + phoneNo).trim();
        String channel = phonePart.isEmpty() ? email : email + " | " + phonePart;

        setLoading(true);
        Models.RegisterRequest request = new Models.RegisterRequest(company, nickname, username,
                password, country, channel, TimeZone.getDefault().getID());
        ApiClient.api().register(request).enqueue(new ApiCallback<Models.LoginResponse>(this) {
            @Override
            public void onSuccess(Models.LoginResponse data) {
                setLoading(false);
                if (data == null || data.token == null) {
                    binding.errorText.setText(R.string.error_login_failed);
                    return;
                }
                SessionManager.get().saveLogin(data);
                startActivity(new Intent(RegisterActivity.this, MainActivity.class));
                finish();
            }

            @Override
            public void onError(String message) {
                setLoading(false);
                binding.errorText.setText(message);
            }

            @Override
            protected boolean redirectOn401() {
                return false;
            }
        });
    }

    private void setLoading(boolean loading) {
        binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.registerButton.setEnabled(!loading);
        binding.registerButton.setText(loading ? R.string.create_account : R.string.register_button);
    }

    private String text(android.widget.EditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }
}
