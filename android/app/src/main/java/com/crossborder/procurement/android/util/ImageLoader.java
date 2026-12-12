package com.crossborder.procurement.android.util;

import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.load.model.LazyHeaders;
import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.data.SessionManager;

public final class ImageLoader {

    private ImageLoader() {
    }

    public static void load(ImageView view, String path) {
        if (view == null || path == null || path.isBlank()) {
            return;
        }
        String base = SessionManager.get().getBaseUrl();
        String url = path.startsWith("http") ? path : base.replaceAll("/+$", "") + path;
        String token = SessionManager.get().getToken();
        LazyHeaders headers = new LazyHeaders.Builder()
                .addHeader("Authorization", "Bearer " + (token == null ? "" : token))
                .build();
        Glide.with(view)
                .load(new GlideUrl(url, headers))
                .placeholder(R.drawable.bg_placeholder)
                .error(R.drawable.bg_placeholder)
                .centerCrop()
                .into(view);
    }

    public static void loadFit(ImageView view, String path) {
        if (view == null || path == null || path.isBlank()) {
            return;
        }
        String base = SessionManager.get().getBaseUrl();
        String url = path.startsWith("http") ? path : base.replaceAll("/+$", "") + path;
        String token = SessionManager.get().getToken();
        LazyHeaders headers = new LazyHeaders.Builder()
                .addHeader("Authorization", "Bearer " + (token == null ? "" : token))
                .build();
        Glide.with(view)
                .load(new GlideUrl(url, headers))
                .placeholder(R.drawable.bg_placeholder)
                .error(R.drawable.bg_placeholder)
                .fitCenter()
                .into(view);
    }
}
