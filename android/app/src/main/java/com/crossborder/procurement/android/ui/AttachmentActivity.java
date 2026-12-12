package com.crossborder.procurement.android.ui;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.data.SessionManager;
import com.crossborder.procurement.android.databinding.ActivityAttachmentBinding;

import java.io.InputStream;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class AttachmentActivity extends AppCompatActivity {

    private ActivityAttachmentBinding binding;
    private final OkHttpClient client = new OkHttpClient();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAttachmentBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        long id = getIntent().getLongExtra("attachmentId", 0L);
        if (id <= 0) {
            finish();
            return;
        }
        load(id);
    }

    private void load(long id) {
        binding.progress.setVisibility(View.VISIBLE);
        Request request = new Request.Builder()
                .url(SessionManager.get().getBaseUrl() + "api/attachments/" + id)
                .header("Authorization", "Bearer " + SessionManager.get().getToken())
                .build();
        client.newCall(request).enqueue(new okhttp3.Callback() {
            @Override
            public void onFailure(okhttp3.Call call, java.io.IOException e) {
                runOnUiThread(() -> showMessage(getString(R.string.network_error)));
            }

            @Override
            public void onResponse(okhttp3.Call call, Response response) {
                try (response; InputStream input = response.body() == null ? null : response.body().byteStream()) {
                    if (!response.isSuccessful() || input == null) {
                        runOnUiThread(() -> showMessage(getString(R.string.request_failed)));
                        return;
                    }
                    Bitmap bitmap = BitmapFactory.decodeStream(input);
                    runOnUiThread(() -> {
                        binding.progress.setVisibility(View.GONE);
                        if (bitmap == null) {
                            showMessage(getString(R.string.preview_unavailable));
                        } else {
                            binding.imageView.setImageBitmap(bitmap);
                        }
                    });
                } catch (Exception ex) {
                    runOnUiThread(() -> showMessage(getString(R.string.request_failed)));
                }
            }
        });
    }

    private void showMessage(String message) {
        binding.progress.setVisibility(View.GONE);
        binding.messageText.setText(message);
        binding.messageText.setVisibility(View.VISIBLE);
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
