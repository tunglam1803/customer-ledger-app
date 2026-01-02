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
            if (btnEditCustomer.getText().toString().equals("Sửa")) {
                // Chuyển sang chế độ sửa
                if (etCustomerName != null) etCustomerName.setEnabled(true);
                if (etCustomerAddress != null) etCustomerAddress.setEnabled(true);
                if (etCustomerDesc != null) etCustomerDesc.setEnabled(true);
                if (etCustomerPhone != null) etCustomerPhone.setEnabled(true);
                btnEditCustomer.setText("Lưu");
            } else {
                // Lưu dữ liệu
                String name = etCustomerName.getText().toString().trim();
                String address = etCustomerAddress.getText().toString().trim();
                String desc = etCustomerDesc.getText().toString().trim();
                String phone = etCustomerPhone.getText().toString().trim();
                java.util.Map<String, Object> updates = new java.util.HashMap<>();
                updates.put("name", name);
                updates.put("address", address);
                updates.put("description", desc);
                updates.put("phone", phone);
                updates.put("updated_at", System.currentTimeMillis() / 1000);
                firebaseHelper.updateCustomer(customerId, updates,
                        () -> {
                            if (etCustomerName != null) etCustomerName.setEnabled(false);
                            if (etCustomerAddress != null) etCustomerAddress.setEnabled(false);
                            if (etCustomerDesc != null) etCustomerDesc.setEnabled(false);
                            if (etCustomerPhone != null) etCustomerPhone.setEnabled(false);
                            btnEditCustomer.setText("Sửa");
                            android.widget.Toast.makeText(requireContext(), "Cập nhật thành công", android.widget.Toast.LENGTH_SHORT).show();
                        },
                        error -> android.widget.Toast.makeText(requireContext(), "Lỗi cập nhật: " + error, android.widget.Toast.LENGTH_SHORT).show()
                );
            }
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
                            etCreatedAt.setText(formatDate(customer.getCreated_at()));
                            etUpdatedAt.setText(formatDate(customer.getUpdated_at()));
                            loadDebtAndPaymentForCustomer(customerId);
                        }
                        break;
                    }
                }
            }
        }, error -> {
            android.widget.Toast.makeText(requireContext(), "Lỗi: " + error, android.widget.Toast.LENGTH_SHORT).show();
        });
    }

    // Lấy tổng nợ và tổng trả cho customerId
    @SuppressLint({"DefaultLocale", "SetTextI18n"})
    private void loadDebtAndPaymentForCustomer(String customerId) {
        // Map debtId -> amount
        java.util.Map<String, Long> debtIdToAmount = new java.util.HashMap<>();
        final long[] totalDebt = {0};
        final long[] totalPaid = {0};
        // Lấy debts
        firebaseHelper.getAllDebts(debtsSnapshot -> {
            if (debtsSnapshot != null) {
                for (com.google.firebase.firestore.DocumentSnapshot doc : debtsSnapshot) {
                    com.example.customer_ledger_app.models.Debt debt = doc.toObject(com.example.customer_ledger_app.models.Debt.class);
                    if (debt != null && customerId.equals(debt.getCustomer_id())) {
                        long amount = debt.getAmount();
                        String debtId = doc.getId();
                        etCustomerDesc.setText(debt.getDescription() != null ? debt.getDescription() : "");
                        totalDebt[0] += amount;
                        if (debtId != null) debtIdToAmount.put(debtId, amount);
                    }
                }
            }
        }, error -> {
            etDebt.setText("0 VNĐ");
            etPaidAmount.setText("0 VNĐ");
            etRemainDebt.setText("0 VNĐ");
        });
        // Lấy payments
        firebaseHelper.getAllPayments(paymentsSnapshot -> {
            if (paymentsSnapshot != null) {
                for (com.google.firebase.firestore.DocumentSnapshot doc : paymentsSnapshot) {
                    com.example.customer_ledger_app.models.Payment payment = doc.toObject(com.example.customer_ledger_app.models.Payment.class);
                    if (payment != null && customerId.equals(payment.getCustomerId())) {
                        totalPaid[0] += payment.getAmount();
                    }
                }
            }
            long remain = totalDebt[0] - totalPaid[0];
            etDebt.setText(String.format("%,d VNĐ", totalDebt[0]));
            etPaidAmount.setText(String.format("%,d VNĐ", totalPaid[0]));
            etRemainDebt.setText(String.format("%,d VNĐ", remain));
        }, error -> {
            etDebt.setText(String.format("%,d VNĐ", totalDebt[0]));
            etPaidAmount.setText("0 VNĐ");
            etRemainDebt.setText(String.format("%,d VNĐ", totalDebt[0]));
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