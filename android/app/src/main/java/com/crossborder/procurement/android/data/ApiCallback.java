package com.crossborder.procurement.android.data;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

import com.crossborder.procurement.android.model.Models;
import com.crossborder.procurement.android.ui.LoginActivity;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.io.IOException;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public abstract class ApiCallback<T> implements Callback<T> {

    protected final Context context;
    private final Gson gson = new Gson();

    protected ApiCallback(Context context) {
        this.context = context;
    }

    public abstract void onSuccess(T data);

    public void onError(String message) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show();
    }

    protected boolean redirectOn401() {
        return true;
    }

    @Override
    public void onResponse(Call<T> call, Response<T> response) {
        if (response.isSuccessful()) {
            onSuccess(response.body());
            return;
        }
        if (response.code() == 401) {
            SessionManager.get().clear();
            if (redirectOn401()) {
                Intent intent = new Intent(context, LoginActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                context.startActivity(intent);
                if (context instanceof Activity activity) {
                    activity.finish();
                }
            }
            onError(context.getString(com.crossborder.procurement.android.R.string.session_expired));
            return;
        }
        String message = parseError(response);
        onError(message);
    }

    @Override
    public void onFailure(Call<T> call, Throwable throwable) {
        if (throwable instanceof IOException) {
            onError(context.getString(com.crossborder.procurement.android.R.string.network_error));
        } else {
            onError(throwable.getMessage() == null
                    ? context.getString(com.crossborder.procurement.android.R.string.request_failed)
                    : throwable.getMessage());
        }
    }

    private String parseError(Response<T> response) {
        try {
            if (response.errorBody() != null) {
                String raw = response.errorBody().string();
                JsonObject object = gson.fromJson(raw, JsonObject.class);
                if (object != null && object.has("code")) {
                    String localized = com.crossborder.procurement.android.util.ErrorText.of(
                            context, object.get("code").getAsString());
                    if (localized != null) {
                        return localized;
                    }
                }
                if (object != null && object.has("message")) {
                    String message = object.get("message").getAsString();
                    if (object.has("fieldErrors") && object.get("fieldErrors").isJsonObject()) {
                        StringBuilder builder = new StringBuilder(message).append(": ");
                        object.getAsJsonObject("fieldErrors").entrySet().forEach(entry ->
                                builder.append(entry.getValue().getAsString()).append(" "));
                        return builder.toString().trim();
                    }
                    return message;
                }
            }
        } catch (Exception ignored) {
            // fall through
        }
        return context.getString(com.crossborder.procurement.android.R.string.request_failed)
                + " (" + response.code() + ")";
    }
}
