package com.example.customer_ledger_app;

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
                    .setTitle("Đăng xuất")
                    .setMessage("Bạn có chắc chắn muốn đăng xuất?")
                    .setPositiveButton("Đăng xuất", (dialog, which) -> logout())
                    .setNegativeButton("Hủy", null)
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
                    tab.setText("🏠 Trang Chủ");
                    break;
                case 1:
                    tab.setText("👥 Khách Hàng");
                    break;
                case 2:
                    tab.setText("🔔 Nhắc Nhở");
                    break;
                case 3:
                    tab.setText("🛡️ Bảo Hành");
                    break;
                case 4:
                    tab.setText("📤 Xuất file");
                    break;
            }
        }).attach();
    }

    // private void setupListeners() {
    // fab.setOnClickListener(v -> {
    // AddCustomerDialogFragment dialog = new AddCustomerDialogFragment();
    // dialog.setOnCustomerAddedListener(() -> {
    // Toast.makeText(MainActivity.this, "Đang tải lại dữ liệu...",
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

    // @SuppressLint("NotifyDataSetChanged")
    // private void refreshAllFragments() {
    // // Force reload ViewPager
    // MainPagerAdapter adapter = (MainPagerAdapter) viewPager.getAdapter();
    // if (adapter != null) {
    // adapter.notifyDataSetChanged();
    // }
    // }
}