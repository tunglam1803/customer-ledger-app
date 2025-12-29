package com.example.customer_ledger_app.fragment;

import android.app.Dialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.fragment.app.DialogFragment;
import androidx.appcompat.app.AlertDialog;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Debt;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AddDebtDialogFragment extends DialogFragment {
    private EditText etDescription, etAmount, etDueDate;
    private Button btnAdd, btnCancel;
    private FirebaseHelper firebaseHelper;
    private String customerId;

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireActivity());

        android.view.View view = requireActivity().getLayoutInflater()
                .inflate(R.layout.dialog_add_debt, null);

        etDescription = view.findViewById(R.id.etDescription);
        etAmount = view.findViewById(R.id.etAmount);
        etDueDate = view.findViewById(R.id.etDueDate);
        btnAdd = view.findViewById(R.id.btnAdd);
        btnCancel = view.findViewById(R.id.btnCancel);

        // Get customerId từ Bundle
        if (getArguments() != null) {
            customerId = getArguments().getString("customerId");
        }

        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        btnAdd.setOnClickListener(v -> addDebt());
        btnCancel.setOnClickListener(v -> dismiss());

        builder.setView(view);
        return builder.create();
    }

    private void addDebt() {
        String description = etDescription.getText().toString().trim();
        String amountStr = etAmount.getText().toString().trim();
        String dueDate = etDueDate.getText().toString().trim();

        if (description.isEmpty()) {
            etDescription.setError("Vui lòng nhập mô tả");
            return;
        }

        if (amountStr.isEmpty()) {
            etAmount.setError("Vui lòng nhập số tiền");
            return;
        }

        if (dueDate.isEmpty()) {
            etDueDate.setError("Vui lòng chọn ngày hạn");
            return;
        }

        long amount = Long.parseLong(amountStr);
        long dueDateMilis = parseDate(dueDate);

        Debt debt = new Debt(
                "",
                customerId,
                amount,
                description,
                dueDateMilis
        );

        firebaseHelper.addDebt(
                debt,
                () -> {
                    Toast.makeText(requireContext(), "✅ Thêm phiếu nợ thành công", Toast.LENGTH_SHORT).show();
                    dismiss();
                },
                error -> {
                    Toast.makeText(requireContext(), "❌ Lỗi: " + error, Toast.LENGTH_SHORT).show();
                }
        );
    }

    private long parseDate(String dateStr) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            Date date = sdf.parse(dateStr);
            return date.getTime();
        } catch (Exception e) {
            return System.currentTimeMillis();
        }
    }
}
