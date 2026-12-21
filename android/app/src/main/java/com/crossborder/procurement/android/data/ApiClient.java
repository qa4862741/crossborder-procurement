package com.crossborder.procurement.android.data;

import android.content.Context;

import com.crossborder.procurement.android.BuildConfig;
import com.crossborder.procurement.android.util.LanguageManager;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class ApiClient {

    private static Retrofit retrofit;
    private static ApiService service;

    private ApiClient() {
    }

    /**
     * Base URL compiled into the APK by Gradle buildConfigField (API_BASE_URL).
     * Override at build time with -PapiBaseUrl=...; at runtime the login screen
     * may persist a manual server override through {@link #setBaseUrl(String)}.
     */
    public static String buildConfigBaseUrl() {
        return BuildConfig.API_BASE_URL;
    }

    public static synchronized String currentBaseUrl() {
        return SessionManager.get().getBaseUrl();
    }

    public static synchronized void init(Context context) {
        build(currentBaseUrl());
    }

    public static synchronized void setBaseUrl(String baseUrl) {
        SessionManager.get().setBaseUrl(baseUrl);
        build(currentBaseUrl());
    }

    public static synchronized ApiService api() {
        if (service == null) {
            build(currentBaseUrl());
        }
        return service;
    }

    private static void build(String baseUrl) {
        HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
        logging.setLevel(BuildConfig.DEBUG ? HttpLoggingInterceptor.Level.BASIC : HttpLoggingInterceptor.Level.NONE);

        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .addInterceptor(chain -> {
                    okhttp3.Request.Builder builder = chain.request().newBuilder()
                            .header("Accept", "application/json")
                            .header("Accept-Language", LanguageManager.effectiveLocale().toLanguageTag());
                    String token = SessionManager.get().getToken();
                    if (token != null && !token.isEmpty()) {
                        builder.header("Authorization", "Bearer " + token);
                    }
                    return chain.proceed(builder.build());
                })
                .addInterceptor(logging)
                .build();

        Gson gson = new GsonBuilder().setLenient().create();
        retrofit = new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build();
        service = retrofit.create(ApiService.class);
    }
}
