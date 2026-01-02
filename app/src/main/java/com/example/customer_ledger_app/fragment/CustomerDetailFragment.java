package com.example.customer_ledger_app.fragment;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.adapters.DebtAdapter;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Debt;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import android.app.AlertDialog;

import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

public class CustomerDetailFragment extends Fragment {

    private EditText etCustomerName, etCustomerAddress, etCustomerDesc, etCreatedAt, etUpdatedAt, etCustomerPhone;
    private EditText etDebt, etPaidAmount, etRemainDebt;
    private Button btnEditCustomer, btnExport, btnAddDebt;
    private RecyclerView rvDebtHistory;
    private DebtAdapter debtAdapter;
    private List<Debt> debts = new ArrayList<>();
    private FirebaseHelper firebaseHelper;
    private String customerId, customerName;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_customer_detail, container, false);

        // Hiển thị fragment_container khi mở chi tiết
        android.view.View containerView = requireActivity().findViewById(R.id.fragment_container);
        if (containerView != null) containerView.setVisibility(android.view.View.VISIBLE);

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
        btnAddDebt = view.findViewById(R.id.btnAddDebt);
        rvDebtHistory = view.findViewById(R.id.rvDebtHistory);

        // Setup RecyclerView
        debtAdapter = new DebtAdapter(debts, this::showDebtOptionsDialog);
        rvDebtHistory.setLayoutManager(new LinearLayoutManager(getContext()));
        rvDebtHistory.setAdapter(debtAdapter);
        btnAddDebt.setOnClickListener(v -> showAddDebtDialog());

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
                // Chuyển sang chế độ sửa, KHÔNG cho sửa ngày tạo
                if (etCustomerName != null) etCustomerName.setEnabled(true);
                if (etCustomerAddress != null) etCustomerAddress.setEnabled(true);
                if (etCustomerDesc != null) etCustomerDesc.setEnabled(true);
                if (etCustomerPhone != null) etCustomerPhone.setEnabled(true);
                if (etCreatedAt != null) etCreatedAt.setEnabled(false); // Không cho sửa ngày tạo
                btnEditCustomer.setText("Lưu");
            } else {
                // Lưu dữ liệu, ngày cập nhật sẽ tự động update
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
                            if (etCreatedAt != null) etCreatedAt.setEnabled(false);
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

        // Xử lý nút back
        android.widget.ImageButton btnBack = view.findViewById(R.id.btnBack);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> {
                android.view.View containerView2 = requireActivity().findViewById(R.id.fragment_container);
                if (containerView2 != null) containerView2.setVisibility(android.view.View.GONE);
                requireActivity().onBackPressed();
            });
        }

        return view;
    }
    // Hiển thị dialog thêm nợ mới
    private void showAddDebtDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Thêm nợ mới");
        LayoutInflater inflater = LayoutInflater.from(getContext());
        View dialogView = inflater.inflate(R.layout.dialog_debt, null);
        final EditText etAmount = dialogView.findViewById(R.id.etAmount);
        final EditText etDesc = dialogView.findViewById(R.id.etDesc);
        final EditText etDueDate = dialogView.findViewById(R.id.etDueDate);
        final long[] dueDateSeconds = {0};
        etDueDate.setOnClickListener(v -> {
            java.util.Calendar calendar = java.util.Calendar.getInstance();
            new android.app.DatePickerDialog(getContext(), (view, year, month, dayOfMonth) -> {
                calendar.set(year, month, dayOfMonth, 0, 0, 0);
                calendar.set(java.util.Calendar.MILLISECOND, 0);
                long millis = calendar.getTimeInMillis();
                dueDateSeconds[0] = millis / 1000L;
                java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd/MM/yyyy");
                etDueDate.setText(sdf.format(calendar.getTime()));
            }, calendar.get(java.util.Calendar.YEAR), calendar.get(java.util.Calendar.MONTH), calendar.get(java.util.Calendar.DAY_OF_MONTH)).show();
        });
        builder.setView(dialogView);
        builder.setPositiveButton("Thêm", (dialog, which) -> {
            long amount = 0;
            try { amount = Long.parseLong(etAmount.getText().toString()); } catch (Exception ignored) {}
            String desc = etDesc.getText().toString();
            long dueDate = dueDateSeconds[0];
            Debt debt = new Debt();
            debt.setCustomer_id(customerId);
            debt.setAmount(amount);
            debt.setDescription(desc);
            debt.setDue_date(dueDate);
            debt.setStatus("unpaid");
            firebaseHelper.addDebt(debt, this::loadDebts, err -> android.widget.Toast.makeText(getContext(), "Lỗi thêm nợ: " + err, android.widget.Toast.LENGTH_SHORT).show());
        });
        builder.setNegativeButton("Hủy", null);
        builder.show();
    }

    // Hiển thị dialog sửa/xóa nợ
    private void showDebtOptionsDialog(Debt debt) {
        // Nếu phiếu nợ đã thanh toán thì chỉ cho xóa, không cho sửa
        if (debt.getStatus() != null && debt.getStatus().equals("paid")) {
            String[] options = {"Xóa"};
            new AlertDialog.Builder(getContext())
                    .setTitle("Tùy chọn phiếu nợ")
                    .setItems(options, (dialog, which) -> {
                        if (which == 0) confirmDeleteDebt(debt);
                    })
                    .show();
        } else {
            String[] options = {"Sửa", "Xóa"};
            new AlertDialog.Builder(getContext())
                    .setTitle("Tùy chọn phiếu nợ")
                    .setItems(options, (dialog, which) -> {
                        if (which == 0) showEditDebtDialog(debt);
                        else if (which == 1) confirmDeleteDebt(debt);
                    })
                    .show();
        }
    }

    private void showEditDebtDialog(Debt debt) {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Sửa phiếu nợ");
        LayoutInflater inflater = LayoutInflater.from(getContext());
        View dialogView = inflater.inflate(R.layout.dialog_debt, null);
        final EditText etAmount = dialogView.findViewById(R.id.etAmount);
        final EditText etDesc = dialogView.findViewById(R.id.etDesc);
        final EditText etDueDate = dialogView.findViewById(R.id.etDueDate);
        etAmount.setText(String.valueOf(debt.getAmount()));
        etDesc.setText(debt.getDescription());
        final long[] dueDateSeconds = {debt.getDue_date()};
        if (debt.getDue_date() > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
            etDueDate.setText(sdf.format(new Date(debt.getDue_date() * 1000L)));
        }
        etDueDate.setOnClickListener(v -> {
            Calendar calendar = Calendar.getInstance();
            if (dueDateSeconds[0] > 0) calendar.setTimeInMillis(dueDateSeconds[0] * 1000L);
            new android.app.DatePickerDialog(getContext(), (view, year, month, dayOfMonth) -> {
                calendar.set(year, month, dayOfMonth, 0, 0, 0);
                calendar.set(Calendar.MILLISECOND, 0);
                long millis = calendar.getTimeInMillis();
                dueDateSeconds[0] = millis / 1000L;
                java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd/MM/yyyy");
                etDueDate.setText(sdf.format(calendar.getTime()));
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show();
        });
        builder.setView(dialogView);
        builder.setPositiveButton("Lưu", (dialog, which) -> {
            long amount = 0;
            try { amount = Long.parseLong(etAmount.getText().toString()); } catch (Exception ignored) {}
            String desc = etDesc.getText().toString();
            long dueDate = dueDateSeconds[0];
            Map<String, Object> updates = new HashMap<>();
            updates.put("amount", amount);
            updates.put("description", desc);
            updates.put("due_date", dueDate);
            updates.put("updated_at", System.currentTimeMillis()/1000);
            com.google.firebase.firestore.FirebaseFirestore.getInstance().collection("debts")
                    .document(debt.getId())
                    .update(updates)
                    .addOnSuccessListener(aVoid -> loadDebts())
                    .addOnFailureListener(e -> android.widget.Toast.makeText(getContext(), "Lỗi cập nhật: " + e.getMessage(), android.widget.Toast.LENGTH_SHORT).show());
        });
        builder.setNegativeButton("Hủy", null);
        builder.show();
    }

    private void confirmDeleteDebt(Debt debt) {
        new AlertDialog.Builder(getContext())
                .setTitle("Xóa phiếu nợ")
                .setMessage("Bạn có chắc muốn xóa phiếu nợ này?")
                .setPositiveButton("Xóa", (dialog, which) -> {
                    com.google.firebase.firestore.FirebaseFirestore.getInstance().collection("debts")
                            .document(debt.getId())
                            .delete()
                            .addOnSuccessListener(aVoid -> loadDebts())
                            .addOnFailureListener(e -> android.widget.Toast.makeText(getContext(), "Lỗi xóa: " + e.getMessage(), android.widget.Toast.LENGTH_SHORT).show());
                })
                .setNegativeButton("Hủy", null)
                .show();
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