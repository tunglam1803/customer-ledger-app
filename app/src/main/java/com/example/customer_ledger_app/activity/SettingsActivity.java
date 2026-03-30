package com.example.customer_ledger_app.activity;

import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.RadioButton;
import android.widget.RadioGroup;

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
            if (checkedId == R.id.rbLight)
                mode = AppCompatDelegate.MODE_NIGHT_NO;
            if (checkedId == R.id.rbDark)
                mode = AppCompatDelegate.MODE_NIGHT_YES;

            preferencesHelper.setThemeMode(mode);
            AppCompatDelegate.setDefaultNightMode(mode);
            ToastUtils.showShort(this, getString(R.string.theme_saved));
        });

        ImageButton btnBack = findViewById(R.id.btnBackSettings);
        btnBack.setOnClickListener(v -> finish());

        // Bank Config Setup
        android.widget.AutoCompleteTextView etBankId = findViewById(R.id.etBankId);
        android.widget.EditText etAccountNo = findViewById(R.id.etAccountNo);
        android.widget.EditText etAccountName = findViewById(R.id.etAccountName);
        androidx.appcompat.widget.AppCompatButton btnSaveBankConfig = findViewById(R.id.btnSaveBankConfig);

        String[] defaultBanks = new String[] {
                "MB - Ngân hàng Quân Đội", "VCB - Vietcombank", "TCB - Techcombank", "TPB - TPBank",
                "VPB - VPBank", "CTG - VietinBank", "BIDV - BIDV", "VBA - Agribank", "ACB - ACB",
                "STB - Sacombank", "HDB - HDBank", "VIB - VIB", "SHB - SHB", "EIB - Eximbank",
                "MSB - MSB", "OCB - OCB", "SCB - SCB"
        };
        java.util.List<String> currentBanks = new java.util.ArrayList<>(java.util.Arrays.asList(defaultBanks));

        etBankId.setFocusable(false);
        etBankId.setClickable(true);
        etBankId.setCursorVisible(false);
        etBankId.setOnClickListener(v -> {
            androidx.appcompat.app.AlertDialog.Builder builder = new androidx.appcompat.app.AlertDialog.Builder(
                    SettingsActivity.this);
            android.view.View dialogView = getLayoutInflater().inflate(R.layout.dialog_searchable_spinner, null);
            builder.setView(dialogView);
            androidx.appcompat.app.AlertDialog dialog = builder.create();

            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(
                        new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            }

            android.widget.EditText etSearch = dialogView.findViewById(R.id.etSearch);
            android.widget.ListView listView = dialogView.findViewById(R.id.listView);

            android.widget.ArrayAdapter<String> dialogAdapter = new android.widget.ArrayAdapter<>(SettingsActivity.this,
                    android.R.layout.simple_list_item_1, currentBanks);
            listView.setAdapter(dialogAdapter);

            etSearch.addTextChangedListener(new android.text.TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    dialogAdapter.getFilter().filter(s);
                }

                @Override
                public void afterTextChanged(android.text.Editable s) {
                }
            });

            listView.setOnItemClickListener((parent, view, position, id) -> {
                etBankId.setText(dialogAdapter.getItem(position));
                dialog.dismiss();
            });

            dialog.show();
        });

        // Lấy danh sách toàn bộ ngân hàng từ API chuẩn của VietQR
        new Thread(() -> {
            try {
                java.net.URL url = new java.net.URL("https://api.vietqr.io/v2/banks");
                java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                java.io.BufferedReader in = new java.io.BufferedReader(
                        new java.io.InputStreamReader(conn.getInputStream()));
                String inputLine;
                StringBuilder content = new StringBuilder();
                while ((inputLine = in.readLine()) != null) {
                    content.append(inputLine);
                }
                in.close();

                org.json.JSONObject jsonObject = new org.json.JSONObject(content.toString());
                org.json.JSONArray data = jsonObject.getJSONArray("data");
                java.util.List<String> apiBanks = new java.util.ArrayList<>();
                for (int i = 0; i < data.length(); i++) {
                    org.json.JSONObject bank = data.getJSONObject(i);
                    String shortName = bank.getString("shortName");
                    String fullName = bank.getString("name");
                    apiBanks.add(shortName + " - " + fullName);
                }

                runOnUiThread(() -> {
                    currentBanks.clear();
                    currentBanks.addAll(apiBanks);
                });
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();

        etBankId.setText(preferencesHelper.getBankId());
        etAccountNo.setText(preferencesHelper.getAccountNo());
        etAccountName.setText(preferencesHelper.getAccountName());

        btnSaveBankConfig.setOnClickListener(v -> {
            String bankIdRaw = etBankId.getText().toString().trim();
            // Lấy mã NH trước dấu "-" nếu người dùng chọ gợi ý (VD: "MB - Ngân hàng Quân
            // Đội" -> "MB")
            String bankId = bankIdRaw.split(" - ")[0].trim();

            String accountNo = etAccountNo.getText().toString().trim();
            String accountName = etAccountName.getText().toString().trim();
            preferencesHelper.saveBankInfo(bankId, accountNo, accountName);
            ToastUtils.showShort(this, getString(R.string.bank_info_saved));
        });
    }
}