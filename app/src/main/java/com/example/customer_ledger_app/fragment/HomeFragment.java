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
        adapter = new CustomerAdapter(customers, customer -> {
            Toast.makeText(getContext(), "Chi tiết: " + customer.name, Toast.LENGTH_SHORT).show();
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

        // ← Gọi instance method
        firebaseHelper.getCustomers(
                querySnapshot -> {
                    customers.clear();
                    totalDebt = 0;
                    totalPaid = 0;

                    querySnapshot.forEach(doc -> {
                        Customer customer = doc.toObject(Customer.class);
                        customer.id = doc.getId();
                        customers.add(customer);
                        totalDebt += (customer.total_debt != null ? customer.total_debt : 0);
                        totalPaid += (customer.total_paid != null ? customer.total_paid : 0);
                    });

                    updateStats();
                    adapter.notifyDataSetChanged();

                    if (customers.isEmpty()) {
                        Toast.makeText(getContext(), "📭 Chưa có khách hàng", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(getContext(), "✅ Tải " + customers.size() + " khách hàng", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> Toast.makeText(getContext(), "❌ Lỗi: " + error, Toast.LENGTH_SHORT).show()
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