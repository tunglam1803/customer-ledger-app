package com.example.customer_ledger_app;

import com.example.customer_ledger_app.R;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.ImageButton;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;

import com.example.customer_ledger_app.activity.LoginActivity;
import com.example.customer_ledger_app.activity.SettingsActivity;
import com.example.customer_ledger_app.adapters.MainPagerAdapter;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.helpers.WarrantyNotificationHelper;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.google.firebase.FirebaseApp;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = "MainActivity";
    private ViewPager2 viewPager;
    private TabLayout tabLayout;
    private ImageButton btnLogout;
    private ImageButton btnSettings;
    private PreferencesHelper preferencesHelper;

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

        try {
            viewPager = findViewById(R.id.viewPager);
            tabLayout = findViewById(R.id.tabLayout);
            btnLogout = findViewById(R.id.btnLogout);
            btnSettings = findViewById(R.id.btnSettings);
            Log.d(TAG, "Views initialized");
        } catch (Exception e) {
            Log.e(TAG, "View init error: " + e.getMessage(), e);
            return;
        }

        preferencesHelper = new PreferencesHelper(this);

        if (!preferencesHelper.isLoggedIn()) {
            Intent intent = new Intent(MainActivity.this, LoginActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        setupViewPager();

        // Kiểm tra và gửi thông báo bảo hành sắp/đã hết hạn
        WarrantyNotificationHelper.checkAndNotifyExpiringWarranties(this, preferencesHelper.getUserId());

        btnLogout.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.auto_j_dang_xuat))
                    .setMessage(getString(R.string.auto_j_ban_co_chac_chan_muon_dang_xua))
                    .setPositiveButton(getString(R.string.auto_j_dang_xuat), (dialog, which) -> logout())
                    .setNegativeButton(getString(R.string.auto_j_huy), null)
                    .show();
        });

        btnSettings.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this,
                    SettingsActivity.class);
            startActivity(intent);
        });
    }

    private void setupViewPager() {
        MainPagerAdapter adapter = new MainPagerAdapter(this);
        viewPager.setAdapter(adapter);

        new TabLayoutMediator(tabLayout, viewPager, (tab, position) -> {
            switch (position) {
                case 0:
                    tab.setText(getString(R.string.auto_j_trang_chu));
                    break;
                case 1:
                    tab.setText(getString(R.string.auto_j_khach_hang));
                    break;
                case 2:
                    tab.setText(getString(R.string.auto_j_nhac_nho));
                    break;
                case 3:
                    tab.setText(getString(R.string.auto_j_bao_hanh));
                    break;
                case 4:
                    tab.setText(getString(R.string.auto_j_xuat_file));
                    break;
            }
        }).attach();
    }

    // private void setupListeners() {
    // fab.setOnClickListener(v -> {
    // AddCustomerDialogFragment dialog = new AddCustomerDialogFragment();
    // dialog.setOnCustomerAddedListener(() -> {
    // Toast.makeText(MainActivity.this, getString(R.string.auto_j_dang_tai_lai_du_lieu),
    // Toast.LENGTH_SHORT).show();
    // // Refresh các fragment
    // refreshAllFragments();
    // });
    // dialog.show(getSupportFragmentManager(), "AddCustomer");
    // });
    //
    // btnLogout.setOnClickListener(v -> {
    // preferencesHelper.logout();
    // Intent intent = new Intent(MainActivity.this, LoginActivity.class);
    // startActivity(intent);
    // finish();
    // });
    // }

    private void logout() {
        preferencesHelper.logout();
        Intent intent = new Intent(MainActivity.this, LoginActivity.class);
        startActivity(intent);
        finish();
    }

}