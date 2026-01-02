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

public class CustomersFragment extends Fragment {
    private RecyclerView rvCustomers;
    private CustomerAdapter customerAdapter;
    private final List<Customer> customers = new ArrayList<>();
    private final Map<String, Long> totalDebtMap = new HashMap<>();
    private final Map<String, Long> totalPaidMap = new HashMap<>();
    private FirebaseHelper firebaseHelper;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_customers, container, false);

        rvCustomers = view.findViewById(R.id.rvCustomersFilter);

        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        setupRecyclerView();
        loadCustomers();

        return view;
    }
    private void setupRecyclerView() {
        customerAdapter = new com.example.customer_ledger_app.adapters.CustomerAdapter(
                customers,
                totalDebtMap,
                totalPaidMap,
                customer -> {
                    // Xử lý click vào item nếu cần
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
                    customers.clear();
                    if (querySnapshot != null) {
                        querySnapshot.forEach(doc -> {
                            Customer customer = doc.toObject(Customer.class);
                            customer.id = doc.getId();
                            customers.add(customer);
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
        // Reset map
        totalDebtMap.clear();
        totalPaidMap.clear();
        // Lấy debts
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
                    // Sau khi lấy debts, lấy tiếp payments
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
                                customerAdapter.notifyDataSetChanged();
                            },
                            error -> {
                                customerAdapter.notifyDataSetChanged();
                            }
                    );
                },
                error -> {
                    customerAdapter.notifyDataSetChanged();
                }
        );
    }

    @Override
    public void onResume() {
        super.onResume();
        loadCustomers();
    }
}
