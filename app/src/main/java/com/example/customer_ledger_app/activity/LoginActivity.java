package com.example.customer_ledger_app.activity;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;

import androidx.appcompat.app.AppCompatActivity;

import com.example.customer_ledger_app.MainActivity;
import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.ToastUtils;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.google.firebase.auth.FirebaseAuth;

public class LoginActivity extends AppCompatActivity {

    private static final String TAG = "LoginActivity";
    private EditText etEmail, etPassword;
    private Button btnLogin;
    private FirebaseAuth auth;
    private PreferencesHelper preferencesHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Log.d(TAG, "onCreate started");

        try {
            setContentView(R.layout.activity_login);

            etEmail = findViewById(R.id.etEmail);
            etPassword = findViewById(R.id.etPassword);
            btnLogin = findViewById(R.id.btnLogin);

            Log.d(TAG, "Views found: email=" + (etEmail != null) + ", password=" + (etPassword != null) + ", button="
                    + (btnLogin != null));

            if (btnLogin == null) {
                Log.e(TAG, "btnLogin is NULL!");
                ToastUtils.showLong(this, "Layout error: button not found");
                return;
            }

            auth = FirebaseAuth.getInstance();
            preferencesHelper = new PreferencesHelper(this);

            if (preferencesHelper.isLoggedIn()) {
                Log.d(TAG, "User already logged in, going to MainActivity");
                Intent intent = new Intent(LoginActivity.this, MainActivity.class);
                startActivity(intent);
                finish();
                return;
            }

            btnLogin.setOnClickListener(v -> login());

            Log.d(TAG, "LoginActivity setup complete");

        } catch (Exception e) {
            Log.e(TAG, "Exception in onCreate", e);
            ToastUtils.showLong(this, "❌ Error: " + e.getMessage());
        }
    }

    private void login() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        Log.d(TAG, "Login button clicked");
        Log.d(TAG, "Email: " + email + ", Password length: " + password.length());

        // Validation
        if (email.isEmpty()) {
            etEmail.setError(getString(R.string.please_enter_email));
            etEmail.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            etPassword.setError(getString(R.string.please_enter_password));
            etPassword.requestFocus();
            return;
        }

        if (password.length() < 6) {
            etPassword.setError(getString(R.string.password_min_length));
            etPassword.requestFocus();
            return;
        }

        // Show loading
        btnLogin.setEnabled(false);
        btnLogin.setText(getString(R.string.logging_in));

        // Firebase Sign In
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    Log.d(TAG, "Login successful");
                    String userId = authResult.getUser().getUid();

                    // Save login info
                    preferencesHelper.saveLogin(userId, email);

                    ToastUtils.showShort(LoginActivity.this, getString(R.string.login_success));

                    Intent intent = new Intent(LoginActivity.this, MainActivity.class);
                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Login failed", e);
                    btnLogin.setEnabled(true);
                    btnLogin.setText(getString(R.string.login_action_b));

                    String errorMessage = e.getMessage();

                    // Handle different error types
                    if (errorMessage != null && errorMessage.contains("no user record")) {
                        ToastUtils.showShort(LoginActivity.this, getString(R.string.email_not_exist));
                    } else if (errorMessage != null && errorMessage.contains("password is invalid")) {
                        ToastUtils.showShort(LoginActivity.this, getString(R.string.incorrect_password));
                    } else {
                        ToastUtils.showShort(LoginActivity.this, getString(R.string.login_failed) + errorMessage);
                    }
                });
    }

    // Option: Demo login nếu Firebase chưa setup
    private void demoLogin() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (email.equals("test@test.com") && password.equals("123456")) {
            Log.d(TAG, "Demo login successful");
            ToastUtils.showShort(LoginActivity.this, getString(R.string.login_success_demo));

            // Save demo user
            preferencesHelper.saveLogin("demo_user_123", email);

            Intent intent = new Intent(LoginActivity.this, MainActivity.class);
            startActivity(intent);
            finish();
        } else {
            Log.d(TAG, "Invalid credentials");
            ToastUtils.showShort(LoginActivity.this, getString(R.string.invalid_credentials_demo));
        }
    }
}