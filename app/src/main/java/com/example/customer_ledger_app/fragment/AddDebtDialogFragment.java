package com.example.customer_ledger_app.fragment;

import android.app.Dialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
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
    private EditText etAmount, etDueDate;
    private Button btnAdd, btnCancel;
    private FirebaseHelper firebaseHelper;
    private String customerId;

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireActivity());
        android.view.View view = requireActivity().getLayoutInflater()
                .inflate(R.layout.dialog_add_debt, null);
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

        btnCancel.setOnClickListener(v -> dismiss());

        // Format số tiền khi nhập: 100.000
        etAmount.addTextChangedListener(new TextWatcher() {
            private String current = "";
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (!s.toString().equals(current)) {
                    etAmount.removeTextChangedListener(this);
                    String cleanString = s.toString().replaceAll("[.,]", "").replaceAll("[^\\d]", "");
                    if (!cleanString.isEmpty()) {
                        long parsed = Long.parseLong(cleanString);
                        String formatted = String.format(Locale.getDefault(), "%,d", parsed).replace(',', '.');
                        current = formatted;
                        etAmount.setText(formatted);
                        etAmount.setSelection(formatted.length());
                    } else {
                        current = "";
                        etAmount.setText("");
                    }
                    etAmount.addTextChangedListener(this);
                }
            }
        });

        btnAdd.setOnClickListener(v -> {
            String amountStr = etAmount.getText().toString().replace(".", "").replace(",", "").replaceAll("[^\\d]", "");
            long amount = 0;
            try {
                amount = Long.parseLong(amountStr);
            } catch (Exception ignored) {}
            String dueDateStr = etDueDate.getText().toString();
            long dueDate = 0;
            try {
                dueDate = parseDate(dueDateStr) / 1000;
            } catch (Exception ignored) {}
            Debt debt = new Debt();
            debt.setAmount(amount);
            debt.setDue_date(dueDate);
            debt.setCustomer_id(customerId);
            firebaseHelper.addDebt(debt,
                () -> {
                    Toast.makeText(requireContext(), "Thêm nợ thành công", Toast.LENGTH_SHORT).show();
                    dismiss();
                },
                error -> {
                    Toast.makeText(requireContext(), "Thêm nợ thất bại", Toast.LENGTH_SHORT).show();
                }
            );
        });

        builder.setView(view);
        return builder.create();
    }

    private long parseDate(String dateStr) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            Date date = sdf.parse(dateStr);
            return date.getTime();
        } catch (Exception e) {
            return System.currentTimeMillis()/1000;
        }
    }
}
