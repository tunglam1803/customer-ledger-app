package com.example.customer_ledger_app.fragment;

import android.app.Dialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import com.example.customer_ledger_app.models.Debt;
import com.example.customer_ledger_app.models.Payment;
import com.example.customer_ledger_app.R;

import java.io.Serializable;

public class PaymentDialogFragment extends DialogFragment {
    public interface PaymentListener {
        void onPaymentConfirmed(long amount, String note);
    }

    private static final String ARG_DEBT = "debt";
    private PaymentListener listener;
    private Debt debt;

    public static PaymentDialogFragment newInstance(Debt debt) {
        PaymentDialogFragment fragment = new PaymentDialogFragment();
        Bundle args = new Bundle();
        args.putSerializable(ARG_DEBT, debt);
        fragment.setArguments(args);
        return fragment;
    }

    public void setPaymentListener(PaymentListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        if (getArguments() != null) {
            debt = (Debt) getArguments().getSerializable(ARG_DEBT);
        }
        View view = LayoutInflater.from(getContext()).inflate(R.layout.dialog_payment, null);
        EditText etAmount = view.findViewById(R.id.etPaymentAmount);
        etAmount.setInputType(InputType.TYPE_CLASS_NUMBER);
        etAmount.setHint("Nhập số tiền thanh toán");
        if (debt != null) {
            etAmount.setText(String.format(java.util.Locale.getDefault(), "%,d", debt.getAmount()).replace(',', '.'));
        } else {
            etAmount.setText("");
        }
        // Format số tiền khi nhập: 1.000.000
        etAmount.addTextChangedListener(new android.text.TextWatcher() {
            private String current = "";
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(android.text.Editable s) {
                if (!s.toString().equals(current)) {
                    etAmount.removeTextChangedListener(this);
                    String cleanString = s.toString().replaceAll("[.,]", "").replaceAll("[^\\d]", "");
                    if (!cleanString.isEmpty()) {
                        long parsed = Long.parseLong(cleanString);
                        String formatted = String.format(java.util.Locale.getDefault(), "%,d", parsed).replace(',', '.');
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

        EditText etNote = view.findViewById(R.id.etPaymentNote);
        // Ẩn trường ngày thanh toán nếu có
        View etPaymentDate = view.findViewById(R.id.etPaymentDate);
        if (etPaymentDate != null) etPaymentDate.setVisibility(View.GONE);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
            .setView(view)
            .create();

        view.findViewById(R.id.btnCancel).setOnClickListener(v -> dialog.dismiss());
        view.findViewById(R.id.btnSave).setOnClickListener(v -> {
            long amount = 0;
            try {
                String amountStr = etAmount.getText().toString().replace(".", "").replace(",", "").replaceAll("[^\\d]", "");
                amount = Long.parseLong(amountStr);
            } catch (Exception ignored) {}
            String note = etNote.getText().toString();
            if (listener != null) listener.onPaymentConfirmed(amount, note);
            dialog.dismiss();
        });

        return dialog;
    }
}
