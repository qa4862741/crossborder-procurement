package com.crossborder.procurement.android;

import android.app.Application;

import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.data.SessionManager;
import com.crossborder.procurement.android.util.LanguageManager;

public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        LanguageManager.init(this);
        SessionManager.init(this);
        ApiClient.init(this);
    }
}
