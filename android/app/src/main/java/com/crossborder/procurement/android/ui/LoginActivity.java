package com.crossborder.procurement.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.data.ApiCallback;
import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.data.SessionManager;
import com.crossborder.procurement.android.databinding.ActivityLoginBinding;
import com.crossborder.procurement.android.model.Models;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setSoftInputMode(
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if (SessionManager.get().isLoggedIn()) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.usernameInput.setText("");
        binding.loginButton.setOnClickListener(this::submit);
        binding.registerLink.setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));
    }

    private void submit(View view) {
        String username = text(binding.usernameInput.getText());
        String password = text(binding.passwordInput.getText());
        binding.errorText.setText("");
        if (TextUtils.isEmpty(username) || TextUtils.isEmpty(password)) {
            binding.errorText.setText(R.string.required);
            return;
        }
        setLoading(true);
        ApiClient.api().login(new Models.LoginRequest(username, password))
                .enqueue(new ApiCallback<Models.LoginResponse>(this) {
                    @Override
                    public void onSuccess(Models.LoginResponse data) {
                        setLoading(false);
                        if (data == null || data.token == null) {
                            binding.errorText.setText(R.string.error_login_failed);
                            return;
                        }
                        SessionManager.get().saveLogin(data);
                        startActivity(new Intent(LoginActivity.this, MainActivity.class));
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
        binding.loginButton.setEnabled(!loading);
        binding.loginButton.setText(loading ? R.string.signing_in : R.string.sign_in);
    }

    private String text(CharSequence value) {
        return value == null ? "" : value.toString().trim();
    }
}
