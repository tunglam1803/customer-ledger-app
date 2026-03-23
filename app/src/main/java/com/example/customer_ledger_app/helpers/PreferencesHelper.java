package com.example.customer_ledger_app.helpers;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

public class PreferencesHelper {
    private static final String PREF_NAME = "CustomerLedgerPrefs";
    private static final String KEY_USER_ID = "userId";
    private static final String KEY_USER_EMAIL = "userEmail";
    private static final String KEY_IS_LOGGED_IN = "isLoggedIn";
    private static final String KEY_THEME_MODE = "themeMode";
    
    // VietQR Banking details
    private static final String KEY_BANK_ID = "bankId";
    private static final String KEY_ACCOUNT_NO = "accountNo";
    private static final String KEY_ACCOUNT_NAME = "accountName";

    private final SharedPreferences sharedPreferences;

    public PreferencesHelper(Context context) {
        sharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void saveLogin(String userId, String email) {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(KEY_USER_ID, userId);
        editor.putString(KEY_USER_EMAIL, email);
        editor.putBoolean(KEY_IS_LOGGED_IN, true);
        editor.apply();
    }

    public String getUserId() {
        return sharedPreferences.getString(KEY_USER_ID, "");
    }

    public String getUserEmail() {
        return sharedPreferences.getString(KEY_USER_EMAIL, "");
    }

    public boolean isLoggedIn() {
        return sharedPreferences.getBoolean(KEY_IS_LOGGED_IN, false);
    }

    public void logout() {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.remove(KEY_USER_ID);
        editor.remove(KEY_USER_EMAIL);
        editor.putBoolean(KEY_IS_LOGGED_IN, false);
        editor.remove(KEY_BANK_ID);
        editor.remove(KEY_ACCOUNT_NO);
        editor.remove(KEY_ACCOUNT_NAME);
        editor.apply();
    }

    // Theme helpers
    public void setThemeMode(int mode) {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putInt(KEY_THEME_MODE, mode);
        editor.apply();
    }

    public int getThemeMode() {
        return sharedPreferences.getInt(KEY_THEME_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    // VietQR helpers
    public void saveBankInfo(String bankId, String accountNo, String accountName) {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(KEY_BANK_ID, bankId);
        editor.putString(KEY_ACCOUNT_NO, accountNo);
        editor.putString(KEY_ACCOUNT_NAME, accountName);
        editor.apply();
    }

    public String getBankId() {
        return sharedPreferences.getString(KEY_BANK_ID, "");
    }

    public String getAccountNo() {
        return sharedPreferences.getString(KEY_ACCOUNT_NO, "");
    }

    public String getAccountName() {
        return sharedPreferences.getString(KEY_ACCOUNT_NAME, "");
    }
}