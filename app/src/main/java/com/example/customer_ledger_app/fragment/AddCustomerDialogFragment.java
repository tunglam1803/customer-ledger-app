package com.example.customer_ledger_app.fragment;

import android.app.Dialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;

public class AddCustomerDialogFragment extends DialogFragment {
    private EditText etName, etPhone, etEmail, etAddress;
    private Button btnAdd, btnCancel;
    private FirebaseHelper firebaseHelper;
    private OnCustomerAddedListener listener;

    public interface OnCustomerAddedListener {
        void onCustomerAdded();
    }

    public void setOnCustomerAddedListener(OnCustomerAddedListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireActivity());

        // ← Inflate custom layout
        android.view.View view = requireActivity().getLayoutInflater()
                .inflate(R.layout.dialog_add_customer, null);

        // ← Init views từ custom layout
        etName = view.findViewById(R.id.etName);
        etPhone = view.findViewById(R.id.etPhone);
        etEmail = view.findViewById(R.id.etEmail);  // ← Thêm email
        etAddress = view.findViewById(R.id.etAddress);
        btnAdd = view.findViewById(R.id.btnAdd);    // ← Đổi: btnSave → btnAdd
        btnCancel = view.findViewById(R.id.btnCancel);

        // ← Khởi tạo FirebaseHelper
        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        // ← Setup listeners
        if (btnAdd != null) {
            btnAdd.setOnClickListener(v -> saveCustomer());
        }
        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dismiss());
        }

        builder.setView(view);
        AlertDialog dialog = builder.create();

        // ← Set dialog width
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(
                    (int)(getResources().getDisplayMetrics().widthPixels * 0.9),
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }

        return dialog;
    }

    private void saveCustomer() {
        String name = etName.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String address = etAddress.getText().toString().trim();

        // ← Validation
        if (name.isEmpty()) {
            etName.setError("Vui lòng nhập tên");
            return;
        }

        if (phone.isEmpty()) {
            etPhone.setError("Vui lòng nhập số điện thoại");
            return;
        }

        if (email.isEmpty()) {
            etEmail.setError("Vui lòng nhập email");
            return;
        }

        if (address.isEmpty()) {
            etAddress.setError("Vui lòng nhập địa chỉ");
            return;
        }

        btnAdd.setEnabled(false);
        btnAdd.setText("⏳ Đang lưu...");

        // ← Add customer
        firebaseHelper.addCustomer(
                name, phone, email, address,
                () -> {
                    Toast.makeText(getContext(), "✅ Thêm thành công", Toast.LENGTH_SHORT).show();
                    if (listener != null) listener.onCustomerAdded();
                    dismiss();
                },
                error -> {
                    Toast.makeText(getContext(), "❌ " + error, Toast.LENGTH_SHORT).show();
                    btnAdd.setEnabled(true);
                    btnAdd.setText("✅ Thêm");
                }
        );
    }
}