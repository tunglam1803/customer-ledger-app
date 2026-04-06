package com.example.customer_ledger_app;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.customer_ledger_app.activity.LoginActivity;
import com.example.customer_ledger_app.fragment.CustomersFragment;
import com.example.customer_ledger_app.fragment.HomeFragment;
import com.example.customer_ledger_app.fragment.MoreFragment;
import com.example.customer_ledger_app.fragment.StatisticsFragment;
import com.example.customer_ledger_app.fragment.BarcodeScannerFragment;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.helpers.WarrantyNotificationHelper;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.FirebaseApp;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = "MainActivity";
    private BottomNavigationView bottomNavigation;
    private PreferencesHelper preferencesHelper;

    // Keep fragment instances to avoid recreation
    private final HomeFragment homeFragment = new HomeFragment();
    private final CustomersFragment customersFragment = new CustomersFragment();
    private final StatisticsFragment statisticsFragment = new StatisticsFragment();
    private final MoreFragment moreFragment = new MoreFragment();
    private Fragment activeFragment;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Log.d(TAG, "MainActivity started");

        try {
            FirebaseApp.initializeApp(this);
            Log.d(TAG, "Firebase initialized");
        } catch (Exception e) {
            Log.e(TAG, "Firebase already initialized");
        }

        preferencesHelper = new PreferencesHelper(this);

        if (!preferencesHelper.isLoggedIn()) {
            Intent intent = new Intent(MainActivity.this, LoginActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        bottomNavigation = findViewById(R.id.bottomNavigation);
        setupBottomNavigation();
        setupScanFAB();

        WarrantyNotificationHelper.checkAndNotifyExpiringWarranties(this, preferencesHelper.getUserId());
    }

    private void setupBottomNavigation() {
        // Add all fragments but hide non-active ones
        activeFragment = homeFragment;

        getSupportFragmentManager().beginTransaction()
                .add(R.id.fragment_container, moreFragment, "more").hide(moreFragment)
                .add(R.id.fragment_container, statisticsFragment, "statistics").hide(statisticsFragment)
                .add(R.id.fragment_container, customersFragment, "customers").hide(customersFragment)
                .add(R.id.fragment_container, homeFragment, "home")
                .commit();

        bottomNavigation.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
                switchFragment(homeFragment);
                return true;
            } else if (itemId == R.id.nav_customers) {
                switchFragment(customersFragment);
                return true;
            } else if (itemId == R.id.nav_statistics) {
                switchFragment(statisticsFragment);
                return true;
            } else if (itemId == R.id.nav_more) {
                switchFragment(moreFragment);
                return true;
            }
            return false;
        });
    }

    private void setupScanFAB() {
        View.OnClickListener scanListener = v -> {
            BarcodeScannerFragment scannerFragment = BarcodeScannerFragment.newInstance((rawValue, format) -> {
                Log.d(TAG, "Scanned: " + rawValue);
            });
            getSupportFragmentManager().beginTransaction()
                    .setCustomAnimations(android.R.anim.slide_in_left, android.R.anim.slide_out_right,
                            android.R.anim.slide_in_left, android.R.anim.slide_out_right)
                    .add(R.id.full_screen_container, scannerFragment)
                    .addToBackStack(null)
                    .commit();
        };

        findViewById(R.id.fabScan).setOnClickListener(scanListener);
        findViewById(R.id.containerScan).setOnClickListener(scanListener);
        
        // Ensure the full screen container doesn't block touches when empty
        findViewById(R.id.full_screen_container).setClickable(false);
        findViewById(R.id.full_screen_container).setFocusable(false);
    }

    private void switchFragment(Fragment target) {
        if (target == activeFragment) return;
        getSupportFragmentManager().beginTransaction()
                .hide(activeFragment)
                .show(target)
                .commit();
        activeFragment = target;
    }

    // Called from MoreFragment to switch to a specific tab
    public void switchToTab(int navItemId) {
        bottomNavigation.setSelectedItemId(navItemId);
    }
}