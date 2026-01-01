package com.example.customer_ledger_app.fragment;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import androidx.fragment.app.DialogFragment;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.adapters.DebtAdapter;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Debt;

import java.util.ArrayList;
import java.util.List;

public class CustomerDetailFragment extends DialogFragment {
        @Override
        public void onStart() {
            super.onStart();
            if (getDialog() != null && getDialog().getWindow() != null) {
                int width = (int) (requireContext().getResources().getDisplayMetrics().widthPixels * 0.9);
                getDialog().getWindow().setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            }
        }

    private EditText etCustomerName, etCustomerAddress, etCustomerDesc, etCreatedAt, etUpdatedAt, etCustomerPhone;
    private EditText etDebt, etPaidAmount, etRemainDebt;
    private Button btnEditCustomer, btnExport;
    private DebtAdapter debtAdapter;
    private List<Debt> debts = new ArrayList<>();
    private FirebaseHelper firebaseHelper;
    private String customerId, customerName;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_customer_detail, container, false);

        etDebt = view.findViewById(R.id.etDebt);
        etPaidAmount = view.findViewById(R.id.etPaidAmount);
        etRemainDebt = view.findViewById(R.id.etRemainDebt);
        etCustomerName = view.findViewById(R.id.etCustomerName);
        etCustomerAddress = view.findViewById(R.id.etCustomerAddress);
        etCustomerDesc = view.findViewById(R.id.etCustomerDesc);
        etCreatedAt = view.findViewById(R.id.etCreatedAt);
        etUpdatedAt = view.findViewById(R.id.etUpdatedAt);
        etCustomerPhone = view.findViewById(R.id.etCustomerPhone);
        btnEditCustomer = view.findViewById(R.id.btnEditCustomer);
        btnExport = view.findViewById(R.id.btnExport);

        // Get data từ Bundle
        if (getArguments() != null) {
            customerId = getArguments().getString("customerId");
            customerName = getArguments().getString("customerName");
        }

        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        loadCustomerData();
        loadDebts();


        btnEditCustomer.setOnClickListener(v -> {
            if (etCustomerName != null) etCustomerName.setEnabled(true);
            if (etCustomerAddress != null) etCustomerAddress.setEnabled(true);
            if (etCustomerDesc != null) etCustomerDesc.setEnabled(true);
            if (etCustomerPhone != null) etCustomerPhone.setEnabled(true);
        });

        btnExport.setOnClickListener(v -> {
            android.widget.Toast.makeText(requireContext(), "Tính năng xuất sắp ra mắt", android.widget.Toast.LENGTH_SHORT).show();
        });

        return view;
    }

    @SuppressLint("DefaultLocale")
    private void loadCustomerData() {
        // Lấy thông tin khách hàng từ Firestore
        firebaseHelper.getCustomers(querySnapshot -> {
            if (querySnapshot != null && !querySnapshot.isEmpty()) {
                for (com.google.firebase.firestore.DocumentSnapshot doc : querySnapshot) {
                    if (doc.getId().equals(customerId)) {
                        com.example.customer_ledger_app.models.Customer customer = doc.toObject(com.example.customer_ledger_app.models.Customer.class);
                        if (customer != null) {
                            etCustomerName.setText(customer.getName());
                            etCustomerPhone.setText(customer.getPhone());
                            etCustomerAddress.setText(customer.getAddress() != null ? customer.getAddress() : "");
                            etCustomerDesc.setText(customer.getDescription() != null ? customer.getDescription() : "");
                            etCreatedAt.setText(formatDate(customer.getCreated_at()));
                            etUpdatedAt.setText(formatDate(customer.getUpdated_at()));
                            etDebt.setText(String.format("%,d VNĐ", customer.getTotal_debt() != null ? customer.getTotal_debt() : 0));
                            etPaidAmount.setText(String.format("%,d VNĐ", customer.getTotal_paid() != null ? customer.getTotal_paid() : 0));
                            long remain = (customer.getTotal_debt() != null ? customer.getTotal_debt() : 0) - (customer.getTotal_paid() != null ? customer.getTotal_paid() : 0);
                            etRemainDebt.setText(String.format("%,d VNĐ", remain));
                        }
                        break;
                    }
                }
            }
        }, error -> {
            android.widget.Toast.makeText(requireContext(), "Lỗi: " + error, android.widget.Toast.LENGTH_SHORT).show();
        });
    }

    private String formatDate(Long timestamp) {
        if (timestamp == null) return "";
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd/MM/yyyy");
        java.util.Date date = new java.util.Date(timestamp * 1000L);
        return sdf.format(date);
    }

    private void loadDebts() {
        firebaseHelper.getDebts(customerId,
                querySnapshot -> {
                    debts.clear();
                    if (querySnapshot != null) {
                        querySnapshot.forEach(doc -> {
                            Debt debt = doc.toObject(Debt.class);
                            debts.add(debt);
                        });
                    }
                    if (debtAdapter != null) {
                        debtAdapter.notifyDataSetChanged();
                    }
                    updateStats();
                },
                error -> {
                    android.widget.Toast.makeText(requireContext(), "Lỗi: " + error, android.widget.Toast.LENGTH_SHORT).show();
                }
        );
    }

    @SuppressLint("DefaultLocale")
    private void updateStats() {
        long totalDebt = 0;
        long paid = 0;

        for (Debt debt : debts) {
            if (debt.getStatus() != null && debt.getStatus().equals("unpaid")) {
                totalDebt += debt.getAmount();
            } else {
                paid += debt.getAmount();
            }
        }

        etDebt.setText(String.format("%,d VNĐ", totalDebt + paid));
        etPaidAmount.setText(String.format("%,d VNĐ", paid));
        etRemainDebt.setText(String.format("%,d VNĐ", totalDebt));
    }
}