package com.example.customer_ledger_app.fragment;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.adapters.CustomerAdapter;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Customer;
import com.example.customer_ledger_app.models.Debt;
import com.example.customer_ledger_app.models.Payment;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import com.google.android.material.textfield.TextInputEditText;

public class CustomersFragment extends Fragment {
    private RecyclerView rvCustomers;
    private Button btnFilterAll, btnFilterOwing, btnFilterPaid;
    private TextInputEditText etSearch;
    private List<Customer> allCustomers = new ArrayList<>();
    private String currentFilter = "all";
    private CustomerAdapter customerAdapter;
    private final List<Customer> customers = new ArrayList<>();
    private final Map<String, Long> totalDebtMap = new HashMap<>();
    private final Map<String, Long> totalPaidMap = new HashMap<>();
    private FirebaseHelper firebaseHelper;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_customers, container, false);

        rvCustomers = view.findViewById(R.id.rvCustomersFilter);
        btnFilterAll = view.findViewById(R.id.btnFilterAll);
        btnFilterOwing = view.findViewById(R.id.btnFilterOwing);
        btnFilterPaid = view.findViewById(R.id.btnFilterPaid);
        etSearch = view.findViewById(R.id.etSearch);

        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        setupRecyclerView();
        setupFilterButtons();
        setupSearch();
        loadCustomers();

        return view;
    }
        private void setupFilterButtons() {
            View.OnClickListener tabListener = v -> {
                if (v == btnFilterAll) currentFilter = "all";
                else if (v == btnFilterOwing) currentFilter = "owing";
                else if (v == btnFilterPaid) currentFilter = "paid";
                updateTabUI();
                filterAndDisplayCustomers();
            };
            btnFilterAll.setOnClickListener(tabListener);
            btnFilterOwing.setOnClickListener(tabListener);
            btnFilterPaid.setOnClickListener(tabListener);
            updateTabUI();
        }

        private void updateTabUI() {
            int selectedColor = getResources().getColor(R.color.teal_700);
            int unselectedColor = getResources().getColor(R.color.white);
            int selectedText = getResources().getColor(R.color.white);
            int unselectedText = getResources().getColor(R.color.teal_700);
            btnFilterAll.setBackgroundColor(currentFilter.equals("all") ? selectedColor : unselectedColor);
            btnFilterOwing.setBackgroundColor(currentFilter.equals("owing") ? selectedColor : unselectedColor);
            btnFilterPaid.setBackgroundColor(currentFilter.equals("paid") ? selectedColor : unselectedColor);
            btnFilterAll.setTextColor(currentFilter.equals("all") ? selectedText : unselectedText);
            btnFilterOwing.setTextColor(currentFilter.equals("owing") ? selectedText : unselectedText);
            btnFilterPaid.setTextColor(currentFilter.equals("paid") ? selectedText : unselectedText);
        }

        private void setupSearch() {
            etSearch.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    filterAndDisplayCustomers();
                }
                @Override
                public void afterTextChanged(Editable s) {}
            });
        }
    private void setupRecyclerView() {
        customerAdapter = new com.example.customer_ledger_app.adapters.CustomerAdapter(
            customers,
            totalDebtMap,
            totalPaidMap,
            customer -> {
                // Mở CustomerDetailActivity khi click
                android.content.Intent intent = new android.content.Intent(requireContext(), com.example.customer_ledger_app.activity.CustomerDetailActivity.class);
                intent.putExtra("customerId", customer.getId());
                intent.putExtra("customerName", customer.getName());
                startActivity(intent);
            },
                customer -> {
                    // Xác nhận xóa
                    new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                            .setTitle("Xóa khách hàng")
                            .setMessage("Bạn có chắc chắn muốn xóa khách hàng này?")
                            .setPositiveButton("Xóa", (dialog, which) -> {
                                firebaseHelper.deleteCustomer(customer.id,
                                        () -> {
                                            android.widget.Toast.makeText(requireContext(), "Đã xóa khách hàng", android.widget.Toast.LENGTH_SHORT).show();
                                            loadCustomers();
                                        },
                                        error -> android.widget.Toast.makeText(requireContext(), "Lỗi xóa: " + error, android.widget.Toast.LENGTH_SHORT).show()
                                );
                            })
                            .setNegativeButton("Hủy", null)
                            .show();
                }
        );
        rvCustomers.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvCustomers.setAdapter(customerAdapter);
    }

    private void loadCustomers() {
        firebaseHelper.getCustomers(
                (querySnapshot) -> {
                    allCustomers.clear();
                    if (querySnapshot != null) {
                        querySnapshot.forEach(doc -> {
                            Customer customer = doc.toObject(Customer.class);
                            customer.id = doc.getId();
                            allCustomers.add(customer);
                        });
                    }
                    // Sau khi lấy customers, lấy debts và payments
                    loadDebtsAndPayments();
                },
                error -> {
                    // Handle error
                }
        );
    }
    @SuppressLint("NotifyDataSetChanged")
    private void loadDebtsAndPayments() {
        totalDebtMap.clear();
        totalPaidMap.clear();
        firebaseHelper.getAllDebts(
                debtsSnapshot -> {
                    if (debtsSnapshot != null) {
                        debtsSnapshot.forEach(doc -> {
                            Debt debt = doc.toObject(Debt.class);
                            String customerId = debt.getCustomer_id();
                            long amount = debt.getAmount();
                            totalDebtMap.put(customerId, totalDebtMap.getOrDefault(customerId, 0L) + amount);
                        });
                    }
                    firebaseHelper.getAllPayments(
                            paymentsSnapshot -> {
                                if (paymentsSnapshot != null) {
                                    paymentsSnapshot.forEach(doc -> {
                                        Payment payment = doc.toObject(Payment.class);
                                        String customerId = payment.getCustomerId();
                                        long amount = payment.getAmount();
                                        if (customerId != null) {
                                            totalPaidMap.put(customerId, totalPaidMap.getOrDefault(customerId, 0L) + amount);
                                        }
                                    });
                                }
                                filterAndDisplayCustomers();
                            },
                            error -> {
                                filterAndDisplayCustomers();
                            }
                    );
                },
                error -> {
                    filterAndDisplayCustomers();
                }
        );
    }
    // Lọc và hiển thị danh sách khách hàng theo filter và search
    @SuppressLint("NotifyDataSetChanged")
    private void filterAndDisplayCustomers() {
        String keyword = etSearch.getText() != null ? etSearch.getText().toString().trim().toLowerCase() : "";
        customers.clear();
        for (Customer customer : allCustomers) {
            String customerId = customer.getId();
            long totalDebt = totalDebtMap.getOrDefault(customerId, 0L);
            long totalPaid = totalPaidMap.getOrDefault(customerId, 0L);
            long remaining = totalDebt - totalPaid;
            boolean owing = remaining > 0;
            boolean paid = (totalDebt > 0 && remaining == 0) || (totalDebt == 0 && totalPaid == 0);
            boolean matchFilter = currentFilter.equals("all")
                    || (currentFilter.equals("owing") && owing)
                    || (currentFilter.equals("paid") && paid);
            boolean matchSearch = customer.getName().toLowerCase().contains(keyword)
                    || (customer.getPhone() != null && customer.getPhone().toLowerCase().contains(keyword));
            if (matchFilter && matchSearch) {
                customers.add(customer);
            }
        }
        customerAdapter.notifyDataSetChanged();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadCustomers();
    }
}
