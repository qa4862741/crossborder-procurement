package com.crossborder.procurement.android.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.crossborder.procurement.android.BuildConfig;
import com.crossborder.procurement.android.model.Models;
import com.google.gson.Gson;

public final class SessionManager {

    private static final String PREFS = "crossborder_session";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_USER = "user";
    private static final String KEY_CUSTOMER = "customer";
    private static final String KEY_BASE_URL = "base_url";

    private static SessionManager instance;

    private final SharedPreferences preferences;
    private final Gson gson = new Gson();

    private SessionManager(Context context) {
        preferences = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized void init(Context context) {
        if (instance == null) {
            instance = new SessionManager(context);
        }
    }

    public static SessionManager get() {
        if (instance == null) {
            throw new IllegalStateException("SessionManager not initialized");
        }
        return instance;
    }

    public String getBaseUrl() {
        String value = preferences.getString(KEY_BASE_URL, BuildConfig.API_BASE_URL);
        if (value == null) {
            value = BuildConfig.API_BASE_URL;
        }
        if (!value.endsWith("/")) {
            value = value + "/";
        }
        return value;
    }

    public void setBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return;
        }
        String normalized = baseUrl.trim();
        if (!normalized.matches("(?i)^https?://.*")) {
            normalized = "http://" + normalized;
        }
        if (!normalized.endsWith("/")) {
            normalized = normalized + "/";
        }
        preferences.edit().putString(KEY_BASE_URL, normalized).apply();
    }

    public String getToken() {
        return preferences.getString(KEY_TOKEN, null);
    }

    public boolean isLoggedIn() {
        return getToken() != null;
    }

    public Models.User getUser() {
        String json = preferences.getString(KEY_USER, null);
        return json == null ? null : gson.fromJson(json, Models.User.class);
    }

    public Models.Customer getCustomer() {
        String json = preferences.getString(KEY_CUSTOMER, null);
        return json == null ? null : gson.fromJson(json, Models.Customer.class);
    }

    public void saveLogin(Models.LoginResponse response) {
        preferences.edit()
                .putString(KEY_TOKEN, response.token)
                .putString(KEY_USER, gson.toJson(response.user))
                .putString(KEY_CUSTOMER, gson.toJson(response.customer))
                .apply();
    }

    public void updateCustomer(Models.Customer customer) {
        if (customer != null) {
            preferences.edit().putString(KEY_CUSTOMER, gson.toJson(customer)).apply();
        }
    }

    public void updateAccount(Models.User user, Models.Customer customer) {
        if (user != null) {
            preferences.edit().putString(KEY_USER, gson.toJson(user)).apply();
        }
        updateCustomer(customer);
    }

    public void clear() {
        preferences.edit().remove(KEY_TOKEN).remove(KEY_USER).remove(KEY_CUSTOMER).apply();
    }
}
