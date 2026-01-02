package com.example.customer_ledger_app.fragment;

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
    private List<Customer> customers = new ArrayList<>();
    private Map<String, Long> totalDebtMap = new HashMap<>();
    private Map<String, Long> totalPaidMap = new HashMap<>();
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
        customerAdapter = new CustomerAdapter(customers, totalDebtMap, totalPaidMap, customer -> {
            // Mở chi tiết khách hàng
        });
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
                            if (customer != null) {
                                customer.id = doc.getId(); // Đảm bảo customerId đúng để map với tổng nợ/tổng trả
                                customers.add(customer);
                            }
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
                            android.util.Log.d("CustomersFragment", "DEBT: customerId=" + customerId + ", amount=" + amount);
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
                                        android.util.Log.d("CustomersFragment", "PAYMENT: customerId=" + customerId + ", amount=" + amount);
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
}
