package com.example.customer_ledger_app.fragment;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Customer;
import com.google.firebase.firestore.DocumentSnapshot;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class AddCustomerDialogFragment extends DialogFragment {
    private EditText etName, etPhone, etAddress, etDescription;
    private Button btnAdd, btnCancel, btnPickAvatar;
    private ImageView imgAvatar;
    private FirebaseHelper firebaseHelper;
    private OnCustomerAddedListener listener;
    private Uri selectedAvatarUri = null;
    private String uploadedAvatarUrl = null;
    private ActivityResultLauncher<Intent> imagePickerLauncher;

    private final String SUPABASE_URL = "https://boqgcmjxpvdbmhfywwho.supabase.co";
    private final String SUPABASE_ANON_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImJvcWdjbWp4cHZkYm1oZnl3d2hvIiwicm9sZSI6ImFub24iLCJpYXQiOjE3NjY5ODk4MjEsImV4cCI6MjA4MjU2NTgyMX0.f4AJM5hAzHNWXQPkPRhDGVf7Ka_FMwUUqrEjgQ_okZk";
    private final String BUCKET = "uploads";
    private final String fileName = "customer_avatar_" + (System.currentTimeMillis()/1000) + ".jpg";
    private final String uploadUrl = SUPABASE_URL + "/storage/v1/object/" + BUCKET + "/" + fileName;

    public interface OnCustomerAddedListener {
        void onCustomerAdded();
    }

    public void setOnCustomerAddedListener(OnCustomerAddedListener listener) {
        this.listener = listener;
    }

    @SuppressLint("SetTextI18n")
    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireActivity());

        View view = requireActivity().getLayoutInflater()
                .inflate(R.layout.dialog_add_customer, null);

        etName = view.findViewById(R.id.etName);
        etPhone = view.findViewById(R.id.etPhone);
        etAddress = view.findViewById(R.id.etAddress);
        etDescription = view.findViewById(R.id.etDescription);
        btnAdd = view.findViewById(R.id.btnAdd);
        btnCancel = view.findViewById(R.id.btnCancel);
        btnPickAvatar = view.findViewById(R.id.btnPickAvatar);
        imgAvatar = view.findViewById(R.id.imgAvatar);
        // Image picker launcher
        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                        selectedAvatarUri = result.getData().getData();
                        imgAvatar.setImageURI(selectedAvatarUri);
                        // Tải ảnh lên Supabase
                        btnPickAvatar.setEnabled(false);
                        btnPickAvatar.setText("Đang upload...");
                        uploadImageToSupabase(selectedAvatarUri, new OnImageUploadListener() {
                            @Override
                            public void onSuccess(String url) {
                                requireActivity().runOnUiThread(() -> {
                                    uploadedAvatarUrl = url;
                                    btnPickAvatar.setEnabled(true);
                                    btnPickAvatar.setText("Chọn ảnh đại diện");
                                    Toast.makeText(getContext(), "Upload avatar thành công", Toast.LENGTH_SHORT).show();
                                });
                            }
                            @Override
                            public void onFailure(String error) {
                                requireActivity().runOnUiThread(() -> {
                                    btnPickAvatar.setEnabled(true);
                                    btnPickAvatar.setText("Chọn ảnh đại diện");
                                    Toast.makeText(getContext(), "Upload avatar thất bại", Toast.LENGTH_SHORT).show();
                                });
                            }
                        });
                    }
                }
        );

        if (btnPickAvatar != null) {
            btnPickAvatar.setOnClickListener(v -> {
                Intent intent = new Intent(Intent.ACTION_PICK);
                intent.setType("image/*");
                imagePickerLauncher.launch(intent);
            });
        }

        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        if (btnAdd != null) {
            btnAdd.setOnClickListener(v -> saveCustomer());
        }
        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dismiss());
        }

        builder.setView(view);
        AlertDialog dialog = builder.create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(
                    (int)(getResources().getDisplayMetrics().widthPixels * 0.9),
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }

        return dialog;
    }

    @SuppressLint("SetTextI18n")
    private void saveCustomer() {
        String name = etName.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        String address = etAddress.getText().toString().trim();
        String description = etDescription.getText().toString().trim();

        if (name.isEmpty()) {
            etName.setError("Vui lòng nhập tên");
            return;
        }
        if (phone.isEmpty()) {
            etPhone.setError("Vui lòng nhập số điện thoại");
            return;
        }
        // Kiểm tra số điện thoại phải đúng 10 số
        if (!phone.matches("^\\d{10}$")) {
            etPhone.setError("Số điện thoại phải đủ 10 số");
            etPhone.requestFocus();
            return;
        }
        if (address.isEmpty()) {
            etAddress.setError("Vui lòng nhập địa chỉ");
            return;
        }
        if (description.isEmpty()) {
            etDescription.setError("Vui lòng nhập mô tả");
            return;
        }

        btnAdd.setEnabled(false);
        btnAdd.setText("Đang kiểm tra...");
        // Kiểm tra trùng số điện thoại
        firebaseHelper.getCustomers(querySnapshot -> {
            boolean existed = false;
            if (querySnapshot != null) {
                for (DocumentSnapshot doc : querySnapshot) {
                    Customer c = doc.toObject(Customer.class);
                    if (c != null && phone.equals(c.getPhone())) {
                        existed = true;
                        break;
                    }
                }
            }
            if (existed) {
                Toast.makeText(getContext(), "Số điện thoại khách hàng đã được lưu trước đó!", Toast.LENGTH_LONG).show();
                btnAdd.setEnabled(true);
                btnAdd.setText("Thêm");
            } else {
                btnAdd.setText("⏳ Đang lưu...");
                firebaseHelper.addCustomer(
                        name, phone, address, description, uploadedAvatarUrl,
                        (customerId) -> {
                            Toast.makeText(getContext(), "Thêm thành công", Toast.LENGTH_SHORT).show();
                            if (listener != null) listener.onCustomerAdded();
                            dismiss();
                        },
                        error -> {
                            Toast.makeText(getContext(), "❌ " + error, Toast.LENGTH_SHORT).show();
                            btnAdd.setEnabled(true);
                            btnAdd.setText("Thêm");
                        }
                );
            }
        }, error -> {
            Toast.makeText(getContext(), "❌ " + error, Toast.LENGTH_SHORT).show();
            btnAdd.setEnabled(true);
            btnAdd.setText("Thêm");
        });
    }

    private void uploadImageToSupabase(Uri uri, OnImageUploadListener listener) {
        try {
            InputStream inputStream = requireContext().getContentResolver().openInputStream(uri);
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            int nRead;
            byte[] data = new byte[4096];
            while ((nRead = inputStream.read(data, 0, data.length)) != -1) {
                buffer.write(data, 0, nRead);
            }
            buffer.flush();
            byte[] imageBytes = buffer.toByteArray();

            okhttp3.RequestBody body = okhttp3.RequestBody.create(imageBytes, okhttp3.MediaType.parse("image/jpeg"));
            okhttp3.Request request = new okhttp3.Request.Builder()
                .url(uploadUrl)
                .addHeader("Authorization", "Bearer " + SUPABASE_ANON_KEY)
                .put(body)
                .build();

            new okhttp3.OkHttpClient().newCall(request).enqueue(new okhttp3.Callback() {
                @Override
                public void onFailure(okhttp3.Call call, IOException e) {
                    listener.onFailure(e.getMessage());
                }
                @Override
                public void onResponse(okhttp3.Call call, okhttp3.Response response) throws IOException {
                    if (response.isSuccessful()) {
                        String publicUrl = SUPABASE_URL + "/storage/v1/object/public/" + BUCKET + "/" + fileName;
                        listener.onSuccess(publicUrl);
                    } else {
                        String errorBody = response.body() != null ? response.body().string() : "";
                        listener.onFailure("Upload failed: " + response.message() + ", body: " + errorBody);
                    }
                }
            });
        } catch (Exception e) {
            listener.onFailure(e.getMessage());
        }
    }

    private interface OnImageUploadListener {
        void onSuccess(String url);
        void onFailure(String error);
    }
}