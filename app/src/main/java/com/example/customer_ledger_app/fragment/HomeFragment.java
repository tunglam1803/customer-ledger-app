package com.example.customer_ledger_app.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.adapters.CustomerAdapter;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Customer;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import java.util.ArrayList;
import java.util.List;

public class HomeFragment extends Fragment {
    private RecyclerView rvCustomers;
    private FloatingActionButton fabAddCustomer;
    private CustomerAdapter adapter;
    private List<Customer> customers = new ArrayList<>();
    private java.util.Map<String, Long> totalDebtMap = new java.util.HashMap<>();
    private java.util.Map<String, Long> totalPaidMap = new java.util.HashMap<>();

    // Thống kê
    private TextView tvTotalDebt, tvPaid, tvRemaining;
    private long totalDebt = 0;
    private long totalPaid = 0;

    private FirebaseHelper firebaseHelper;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // ← Khởi tạo FirebaseHelper
        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        initViews(view);
        setupRecyclerView();
        setupFAB();
        loadCustomers();
    }

    private void initViews(View view) {
        rvCustomers = view.findViewById(R.id.rvCustomers);
        fabAddCustomer = view.findViewById(R.id.fabAddCustomer);
        tvTotalDebt = view.findViewById(R.id.tvTotalDebt);
        tvPaid = view.findViewById(R.id.tvPaid);
        tvRemaining = view.findViewById(R.id.tvRemaining);
    }

    private void setupRecyclerView() {
        adapter = new CustomerAdapter(customers, totalDebtMap, totalPaidMap, customer -> {
            Bundle args = new Bundle();
            args.putString("customerId", customer.id);
            args.putString("customerName", customer.name);
            CustomerDetailFragment fragment = new CustomerDetailFragment();
            fragment.setArguments(args);
            fragment.show(requireActivity().getSupportFragmentManager(), "CustomerDetail");
        });
        rvCustomers.setLayoutManager(new LinearLayoutManager(getContext()));
        rvCustomers.setAdapter(adapter);
    }

    private void setupFAB() {
        fabAddCustomer.setOnClickListener(v -> {
            AddCustomerDialogFragment dialog = new AddCustomerDialogFragment();
            dialog.setOnCustomerAddedListener(() -> loadCustomers());
            dialog.show(getParentFragmentManager(), "AddCustomer");
        });
    }

    private void loadCustomers() {
        Toast.makeText(getContext(), "⏳ Đang tải...", Toast.LENGTH_SHORT).show();

        firebaseHelper.getCustomers(
                querySnapshot -> {
                    customers.clear();
                    totalDebt = 0;
                    totalPaid = 0;

                    querySnapshot.forEach(doc -> {
                        Customer customer = doc.toObject(Customer.class);
                        customer.id = doc.getId();

                        // Đảm bảo lấy đúng kiểu Long, nếu không thì parse từ String
                        Object debtObj = doc.get("total_debt");
                        Object paidObj = doc.get("total_paid");
                        long debt = 0, paid = 0;
                        if (debtObj instanceof Number) {
                            debt = ((Number) debtObj).longValue();
                        } else if (debtObj instanceof String) {
                            try { debt = Long.parseLong((String) debtObj); } catch (Exception ignored) {}
                        }
                        if (paidObj instanceof Number) {
                            paid = ((Number) paidObj).longValue();
                        } else if (paidObj instanceof String) {
                            try { paid = Long.parseLong((String) paidObj); } catch (Exception ignored) {}
                        }

                        customers.add(customer);
                        totalDebt += debt;
                        totalPaid += paid;
                    });

                    updateStats();
                    adapter.notifyDataSetChanged();

                    if (customers.isEmpty()) {
                        Toast.makeText(getContext(), "Chưa có khách hàng", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(getContext(), "Tải " + customers.size() + " khách hàng", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> Toast.makeText(getContext(), "Lỗi: " + error, Toast.LENGTH_SHORT).show()
        );
    }

    private void updateStats() {
        long remaining = totalDebt - totalPaid;

        tvTotalDebt.setText(formatCurrency(totalDebt));
        tvPaid.setText(formatCurrency(totalPaid));
        tvRemaining.setText(formatCurrency(remaining));

        if (remaining > 0) {
            tvRemaining.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
        } else {
            tvRemaining.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
        }
    }

    private static String formatCurrency(long amount) {
        return String.format("%,d VNĐ", amount);
    }

    @Override
    public void onResume() {
        super.onResume();
        loadCustomers();
    }
}