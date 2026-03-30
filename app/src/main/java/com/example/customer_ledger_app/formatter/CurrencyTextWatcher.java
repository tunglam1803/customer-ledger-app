package com.example.customer_ledger_app.formatter;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

public class CurrencyTextWatcher implements TextWatcher {
    private EditText editText;
    private boolean isUpdating = false;

    public CurrencyTextWatcher(EditText editText) {
        this.editText = editText;
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
    }

    @Override
    public void afterTextChanged(Editable s) {
        if (isUpdating)
            return;

        isUpdating = true;

        // Xóa tất cả dấu .
        String str = s.toString().replace(".", "");

        // Format lại với dấu .
        if (!str.isEmpty()) {
            StringBuilder formatted = new StringBuilder();
            int count = 0;
            for (int i = str.length() - 1; i >= 0; i--) {
                if (count == 3) {
                    formatted.insert(0, ".");
                    count = 0;
                }
                formatted.insert(0, str.charAt(i));
                count++;
            }

            editText.setText(formatted.toString());
            editText.setSelection(formatted.length());
        }

        isUpdating = false;
    }
}
