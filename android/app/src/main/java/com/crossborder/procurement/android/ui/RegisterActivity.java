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
        // Keep the fixed footer action above the IME on every API level.
        getWindow().setSoftInputMode(
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        binding = ActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.closeButton.setOnClickListener(v -> finish());
        binding.signInLink.setOnClickListener(v -> finish());
        binding.registerButton.setOnClickListener(v -> submit());
        binding.countryInput.setText(R.string.default_country_code);
    }

    private void submit() {
        String nickname = text(binding.contactInput);
        String country = text(binding.countryInput).toUpperCase();
        String email = text(binding.contactChannelInput);
        String password = text(binding.passwordInput);
        String confirm = text(binding.confirmInput);
        binding.errorText.setText("");

        if (nickname.isEmpty()) {
            binding.errorText.setText(R.string.required);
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

        String username = generateUsername(email);
        String company = nickname;

        setLoading(true);
        Models.RegisterRequest request = new Models.RegisterRequest(company, nickname, username,
                password, country, email, TimeZone.getDefault().getID());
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

    private String generateUsername(String email) {
        String local = email.substring(0, email.indexOf('@')).toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^a-z0-9._-]", "");
        if (local.length() > 20) {
            local = local.substring(0, 20);
        }
        if (local.length() < 4) {
            local = "user" + local;
        }
        String suffix = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 6);
        String username = local + "_" + suffix;
        return username.length() > 32 ? username.substring(0, 32) : username;
    }
}
