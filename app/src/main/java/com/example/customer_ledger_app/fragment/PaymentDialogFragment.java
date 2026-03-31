package com.example.customer_ledger_app.fragment;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import com.example.customer_ledger_app.models.Debt;
import com.example.customer_ledger_app.R;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class PaymentDialogFragment extends DialogFragment {
    public interface PaymentListener {
        void onPaymentConfirmed(long amount, long paidAt, String note);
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
        View view1 = getLayoutInflater().inflate(R.layout.dialog_payment, null);
        EditText etAmount = view1.findViewById(R.id.etPaymentAmount);
        etAmount.setInputType(InputType.TYPE_CLASS_NUMBER);
        etAmount.setHint(getString(R.string.enter_payment_amount_j));
        if (debt != null) {
            etAmount.setText(String.format(Locale.getDefault(), "%,d", debt.getAmount()).replace(',', '.'));
        } else {
            etAmount.setText("");
        }
        etAmount.addTextChangedListener(new TextWatcher() {
            private String current = "";

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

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

        EditText etNote = view1.findViewById(R.id.etPaymentNote);
        EditText etPaymentDate = view1.findViewById(R.id.etPaymentDate);
        if (etPaymentDate != null)
            etPaymentDate.setVisibility(View.VISIBLE);

        etPaymentDate.setOnClickListener(v -> {
            if (etPaymentDate.isEnabled()) {
                Calendar calendar = Calendar.getInstance();
                if (debt.getDue_date() > 0)
                    calendar.setTimeInMillis(debt.getDue_date() * 1000L);
                new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) -> {
                    calendar.set(year, month, dayOfMonth, 0, 0, 0);
                    calendar.set(Calendar.MILLISECOND, 0);
                    long millis = calendar.getTimeInMillis();
                    etPaymentDate
                            .setText(new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(new Date(millis)));
                }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH))
                        .show();
            }
        });

        long paidDate = 0;
        try {
            String createdDateStr = etPaymentDate.getText().toString();
            if (!createdDateStr.isEmpty()) {
                Date date = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).parse(createdDateStr);
                paidDate = date.getTime() / 1000L;
            }
        } catch (Exception ignored) {
        }

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(view1)
                .create();

        view1.findViewById(R.id.btnCancel).setOnClickListener(v -> dialog.dismiss());
        long finalPaidDate = paidDate;
        view1.findViewById(R.id.btnSave).setOnClickListener(v -> {
            long amount = 0;
            try {
                String amountStr = etAmount.getText().toString().replace(".", "").replace(",", "").replaceAll("[^\\d]",
                        "");
                amount = Long.parseLong(amountStr);
            } catch (Exception ignored) {
            }
            long paidAt = finalPaidDate;
            String note = etNote.getText().toString();
            if (listener != null)
                listener.onPaymentConfirmed(amount, paidAt, note);
            dialog.dismiss();
        });

        return dialog;
    }
}
