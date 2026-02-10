package com.example.customer_ledger_app;

import android.app.Application;
import android.util.Log;

import androidx.appcompat.app.AppCompatDelegate;

import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class MyApp extends Application {
    private static final String TAG = "MyApp";

    @Override
    public void onCreate() {
        // Apply saved theme preference if any, otherwise follow system
        PreferencesHelper prefs = new PreferencesHelper(this);
        int savedMode = prefs.getThemeMode();
        AppCompatDelegate.setDefaultNightMode(savedMode);
        super.onCreate();
        Log.d(TAG, "Initializing Firebase...");

        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this);
                Log.d(TAG, "✅ Firebase initialized successfully");
            }

            FirebaseAuth auth = FirebaseAuth.getInstance();
            FirebaseFirestore db = FirebaseFirestore.getInstance();

            Log.d(TAG, "✅ FirebaseAuth instance: " + (auth != null));
            Log.d(TAG, "✅ FirebaseFirestore instance: " + (db != null));

        } catch (Exception e) {
            Log.e(TAG, "Firebase initialization error", e);
        }
    }
}
