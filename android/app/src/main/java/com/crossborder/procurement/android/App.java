package com.crossborder.procurement.android;

import android.app.Application;

import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.data.SessionManager;

public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        SessionManager.init(this);
        ApiClient.init(this);
    }
}
