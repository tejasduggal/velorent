package com.velorent.app;

import android.app.Application;
import androidx.appcompat.app.AppCompatDelegate;

/**
 * Application entry point ensuring Velorent's dark theme is enforced consistently
 * regardless of device light/dark system preferences.
 */
public class VelorentApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
    }
}
