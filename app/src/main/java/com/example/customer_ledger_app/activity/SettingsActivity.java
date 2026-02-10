package com.example.customer_ledger_app.activity;

import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.ToastUtils;
import com.example.customer_ledger_app.helpers.PreferencesHelper;

public class SettingsActivity extends AppCompatActivity {
    private PreferencesHelper preferencesHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        preferencesHelper = new PreferencesHelper(this);

        RadioGroup rg = findViewById(R.id.rgTheme);
        RadioButton rbSystem = findViewById(R.id.rbSystem);
        RadioButton rbLight = findViewById(R.id.rbLight);
        RadioButton rbDark = findViewById(R.id.rbDark);

        int currentMode = preferencesHelper.getThemeMode();
        if (currentMode == AppCompatDelegate.MODE_NIGHT_NO) {
            rbLight.setChecked(true);
        } else if (currentMode == AppCompatDelegate.MODE_NIGHT_YES) {
            rbDark.setChecked(true);
        } else {
            rbSystem.setChecked(true);
        }

        rg.setOnCheckedChangeListener((group, checkedId) -> {
            int mode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
            if (checkedId == R.id.rbLight) mode = AppCompatDelegate.MODE_NIGHT_NO;
            if (checkedId == R.id.rbDark) mode = AppCompatDelegate.MODE_NIGHT_YES;

            preferencesHelper.setThemeMode(mode);
            AppCompatDelegate.setDefaultNightMode(mode);
            ToastUtils.showShort(this, "Giao diện đã được lưu");
        });

        // Back button to return home
        ImageButton btnBack = findViewById(R.id.btnBackSettings);
        btnBack.setOnClickListener(v -> finish());
    }
}