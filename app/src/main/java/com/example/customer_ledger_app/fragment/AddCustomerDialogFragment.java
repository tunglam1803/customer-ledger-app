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
import com.example.customer_ledger_app.formatter.CurrencyTextWatcher;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Debt;
import com.example.customer_ledger_app.models.Payment;

public class AddCustomerDialogFragment extends DialogFragment {
    private EditText etName, etPhone, etAddress, etTotalDebt, etTotalPaid, etDescription;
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

        android.view.View view = requireActivity().getLayoutInflater()
                .inflate(R.layout.dialog_add_customer, null);

        etName = view.findViewById(R.id.etName);
        etPhone = view.findViewById(R.id.etPhone);
        etAddress = view.findViewById(R.id.etAddress);
        etTotalDebt = view.findViewById(R.id.etTotalDebt);
        etTotalPaid = view.findViewById(R.id.etTotalPaid);
        etDescription = view.findViewById(R.id.etDescription);
        btnAdd = view.findViewById(R.id.btnAdd);
        btnCancel = view.findViewById(R.id.btnCancel);

        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        etTotalDebt.addTextChangedListener(new CurrencyTextWatcher(etTotalDebt));

        etTotalPaid.addTextChangedListener(new CurrencyTextWatcher(etTotalPaid));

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
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }

        return dialog;
    }

    private void saveCustomer() {
        String name = etName.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        String address = etAddress.getText().toString().trim();
        String totalDebt = etTotalDebt.getText().toString().trim();
        String totalPaid = etTotalPaid.getText().toString().trim();
        String description = etDescription.getText().toString().trim();

        long debtAmount, paidAmount;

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
        if (totalDebt.isEmpty()) {
            etTotalDebt.setError("Vui lòng nhập tổng nợ");
            return;
        }
        if (totalPaid.isEmpty()) {
            etTotalPaid.setError("Vui lòng nhập tổng trả");
            return;
        }
        if (description.isEmpty()) {
            etDescription.setError("Vui lòng nhập mô tả");
            return;
        }

        try {
            String debtStr = totalDebt.replace(".", "");
            String paidStr = totalPaid.replace(".", "");
            debtAmount = debtStr.isEmpty() ? 0 : Long.parseLong(debtStr);
            paidAmount = paidStr.isEmpty() ? 0 : Long.parseLong(paidStr);
        } catch (NumberFormatException e) {
            Toast.makeText(getContext(), "❌ Số tiền không hợp lệ", Toast.LENGTH_SHORT).show();
            return;
        }

        btnAdd.setEnabled(false);
        btnAdd.setText("Đang kiểm tra...");
        // Kiểm tra trùng số điện thoại
        firebaseHelper.getCustomers(querySnapshot -> {
            String existedCustomerId = null;
            if (querySnapshot != null) {
                for (com.google.firebase.firestore.DocumentSnapshot doc : querySnapshot) {
                    com.example.customer_ledger_app.models.Customer c = doc.toObject(com.example.customer_ledger_app.models.Customer.class);
                    if (c != null && phone.equals(c.getPhone())) {
                        existedCustomerId = doc.getId();
                        break;
                    }
                }
            }
            if (existedCustomerId != null) {
                // Đã tồn tại KH, chỉ thêm nợ và payment
                Toast.makeText(getContext(), "Số điện thoại khách hàng đã được lưu trước đó! Chỉ thêm nợ và thanh toán.", Toast.LENGTH_LONG).show();
                if (debtAmount > 0) {
                    Debt debt = new Debt();
                    debt.setCustomer_id(existedCustomerId);
                    debt.setAmount(debtAmount);
                    debt.setStatus("unpaid");
                    debt.setDescription(description);
                    debt.setCreated_at(System.currentTimeMillis()/1000);
                    debt.setUpdated_at(System.currentTimeMillis()/1000);
                    debt.setDue_date(System.currentTimeMillis()/1000);
                    firebaseHelper.addDebt(debt, null, null);
                }
                if (paidAmount > 0) {
                    Payment payment = new Payment();
                    payment.setCustomerId(existedCustomerId);
                    payment.setAmount(paidAmount);
                    payment.setPaidDate(System.currentTimeMillis()/1000);
                    payment.setNote(description);
                    firebaseHelper.addPayment(payment, null, null);
                }
                if (listener != null) listener.onCustomerAdded();
                dismiss();
            } else {
                // Không trùng, thêm mới customer
                btnAdd.setText("⏳ Đang lưu...");
                firebaseHelper.addCustomer(
                        name, phone, address,
                        (customerId) -> {
                            if (debtAmount > 0) {
                                Debt debt = new Debt();
                                debt.setCustomer_id(customerId);
                                debt.setAmount(debtAmount);
                                debt.setStatus("unpaid");
                                debt.setDescription(description);
                                debt.setCreated_at(System.currentTimeMillis()/1000);
                                debt.setUpdated_at(System.currentTimeMillis()/1000);
                                debt.setDue_date(System.currentTimeMillis()/1000);
                                firebaseHelper.addDebt(debt, null, null);
                            }
                            if (paidAmount > 0) {
                                Payment payment = new Payment();
                                payment.setCustomerId(customerId);
                                payment.setAmount(paidAmount);
                                payment.setPaidDate(System.currentTimeMillis()/1000);
                                payment.setNote(description);
                                firebaseHelper.addPayment(payment, null, null);
                            }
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
        }, error -> {
            Toast.makeText(getContext(), "❌ " + error, Toast.LENGTH_SHORT).show();
            btnAdd.setEnabled(true);
            btnAdd.setText("✅ Thêm");
        });
    }
}