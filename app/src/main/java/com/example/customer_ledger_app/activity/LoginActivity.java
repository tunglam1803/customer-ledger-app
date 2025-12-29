package com.example.customer_ledger_app.activity;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.example.customer_ledger_app.MainActivity;
import com.example.customer_ledger_app.R;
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

            Log.d(TAG, "Views found: email=" + (etEmail != null) + ", password=" + (etPassword != null) + ", button=" + (btnLogin != null));

            if (btnLogin == null) {
                Log.e(TAG, "btnLogin is NULL!");
                Toast.makeText(this, "Layout error: button not found", Toast.LENGTH_LONG).show();
                return;
            }

            // Initialize Firebase & Preferences
            auth = FirebaseAuth.getInstance();
            preferencesHelper = new PreferencesHelper(this);

            // Check if already logged in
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
            Toast.makeText(this, "❌ Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void login() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        Log.d(TAG, "Login button clicked");
        Log.d(TAG, "Email: " + email + ", Password length: " + password.length());

        // Validation
        if (email.isEmpty()) {
            etEmail.setError("Vui lòng nhập email");
            etEmail.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            etPassword.setError("Vui lòng nhập mật khẩu");
            etPassword.requestFocus();
            return;
        }

        if (password.length() < 6) {
            etPassword.setError("Mật khẩu phải có ít nhất 6 ký tự");
            etPassword.requestFocus();
            return;
        }

        // Show loading
        btnLogin.setEnabled(false);
        btnLogin.setText("⏳ Đang đăng nhập...");

        // Firebase Sign In
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    Log.d(TAG, "Login successful");
                    String userId = authResult.getUser().getUid();

                    // Save login info
                    preferencesHelper.saveLogin(userId, email);

                    Toast.makeText(LoginActivity.this, "✅ Đăng nhập thành công", Toast.LENGTH_SHORT).show();

                    Intent intent = new Intent(LoginActivity.this, MainActivity.class);
                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Login failed", e);
                    btnLogin.setEnabled(true);
                    btnLogin.setText("🔓 Đăng Nhập");

                    String errorMessage = e.getMessage();

                    // Handle different error types
                    if (errorMessage != null && errorMessage.contains("no user record")) {
                        Toast.makeText(LoginActivity.this, "❌ Email không tồn tại", Toast.LENGTH_SHORT).show();
                    } else if (errorMessage != null && errorMessage.contains("password is invalid")) {
                        Toast.makeText(LoginActivity.this, "❌ Mật khẩu không chính xác", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(LoginActivity.this, "❌ Đăng nhập thất bại: " + errorMessage, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    // Option: Demo login nếu Firebase chưa setup
    private void demoLogin() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (email.equals("test@test.com") && password.equals("123456")) {
            Log.d(TAG, "Demo login successful");
            Toast.makeText(LoginActivity.this, "✅ Đăng nhập thành công (Demo)", Toast.LENGTH_SHORT).show();

            // Save demo user
            preferencesHelper.saveLogin("demo_user_123", email);

            Intent intent = new Intent(LoginActivity.this, MainActivity.class);
            startActivity(intent);
            finish();
        } else {
            Log.d(TAG, "Invalid credentials");
            Toast.makeText(LoginActivity.this, "❌ Thông tin không chính xác\n\nDemo: test@test.com / 123456", Toast.LENGTH_SHORT).show();
        }
    }
}