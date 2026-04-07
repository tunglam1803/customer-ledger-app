package com.example.customer_ledger_app.activity;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.AppCompatButton;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.ToastUtils;
import com.example.customer_ledger_app.helpers.PreferencesHelper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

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
        AutoCompleteTextView etBankId = findViewById(R.id.etBankId);
        EditText etAccountNo = findViewById(R.id.etAccountNo);
        EditText etAccountName = findViewById(R.id.etAccountName);
        AppCompatButton btnSaveBankConfig = findViewById(R.id.btnSaveBankConfig);

        String[] defaultBanks = new String[] {
                "MB - Ngân hàng Quân Đội", "VCB - Vietcombank", "TCB - Techcombank", "TPB - TPBank",
                "VPB - VPBank", "CTG - VietinBank", "BIDV - BIDV", "VBA - Agribank", "ACB - ACB",
                "STB - Sacombank", "HDB - HDBank", "VIB - VIB", "SHB - SHB", "EIB - Eximbank",
                "MSB - MSB", "OCB - OCB", "SCB - SCB"
        };
        List<String> currentBanks = new ArrayList<>(Arrays.asList(defaultBanks));

        etBankId.setFocusable(false);
        etBankId.setClickable(true);
        etBankId.setCursorVisible(false);
        etBankId.setOnClickListener(v -> {
            AlertDialog.Builder builder = new AlertDialog.Builder(
                    SettingsActivity.this);
            View dialogView = getLayoutInflater().inflate(R.layout.dialog_searchable_spinner, null);
            builder.setView(dialogView);
            AlertDialog dialog = builder.create();

            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(
                        new ColorDrawable(Color.TRANSPARENT));
            }

            EditText etSearch = dialogView.findViewById(R.id.etSearch);
            ListView listView = dialogView.findViewById(R.id.listView);

            ArrayAdapter<String> dialogAdapter = new ArrayAdapter<>(SettingsActivity.this,
                    android.R.layout.simple_list_item_1, currentBanks);
            listView.setAdapter(dialogAdapter);

            etSearch.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    dialogAdapter.getFilter().filter(s);
                }

                @Override
                public void afterTextChanged(Editable s) {
                }
            });

            listView.setOnItemClickListener((parent, view, position, id) -> {
                etBankId.setText(dialogAdapter.getItem(position));
                dialog.dismiss();
            });

            dialog.show();
        });

        new Thread(() -> {
            try {
                JSONArray data = getJsonArray();
                List<String> apiBanks = new ArrayList<>();
                for (int i = 0; i < data.length(); i++) {
                    JSONObject bank = data.getJSONObject(i);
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
            String bankId = bankIdRaw.split(" - ")[0].trim();

            String accountNo = etAccountNo.getText().toString().trim();
            String accountName = etAccountName.getText().toString().trim();
            preferencesHelper.saveBankInfo(bankId, accountNo, accountName);
            ToastUtils.showShort(this, getString(R.string.bank_info_saved));
        });
    }

    @NonNull
    private static JSONArray getJsonArray() throws IOException, JSONException {
        URL url = new URL("https://api.vietqr.io/v2/banks");
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        BufferedReader in = new BufferedReader(
                new InputStreamReader(conn.getInputStream()));
        String inputLine;
        StringBuilder content = new StringBuilder();
        while ((inputLine = in.readLine()) != null) {
            content.append(inputLine);
        }
        in.close();

        JSONObject jsonObject = new JSONObject(content.toString());
        JSONArray data = jsonObject.getJSONArray("data");
        return data;
    }
}