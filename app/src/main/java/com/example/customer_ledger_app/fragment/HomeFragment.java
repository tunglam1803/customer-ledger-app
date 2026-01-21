package com.example.customer_ledger_app.fragment;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.activity.CustomerDetailActivity;
import com.example.customer_ledger_app.adapters.CustomerAdapter;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Customer;
import com.example.customer_ledger_app.models.Debt;
import com.example.customer_ledger_app.models.Payment;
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
    private SwipeRefreshLayout swipeRefreshLayout;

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
        // KHÔNG gọi loadCustomers() ở đây để tránh nhân đôi dữ liệu
    }

    private void initViews(View view) {
        // Nếu bạn chưa thêm SwipeRefreshLayout vào layout, hãy thêm nó vào fragment_home.xml:
        // <androidx.swiperefreshlayout.widget.SwipeRefreshLayout
        //     android:id="@+id/swipeRefreshLayout"
        //     ... >
        //     <RecyclerView ... />
        // </androidx.swiperefreshlayout.widget.SwipeRefreshLayout>
        swipeRefreshLayout = view.findViewById(R.id.swipeRefreshLayout);
        rvCustomers = view.findViewById(R.id.rvCustomers);
        fabAddCustomer = view.findViewById(R.id.fabAddCustomer);
        tvTotalDebt = view.findViewById(R.id.tvTotalDebt);
        tvPaid = view.findViewById(R.id.tvPaid);
        tvRemaining = view.findViewById(R.id.tvRemaining);
        if (swipeRefreshLayout != null) {
            swipeRefreshLayout.setOnRefreshListener(this::loadCustomers);
        }
    }

    private void setupRecyclerView() {
        adapter = new CustomerAdapter(
            customers,
            totalDebtMap,
            totalPaidMap,
            customer -> {
                Intent intent = new Intent(requireContext(), CustomerDetailActivity.class);
                intent.putExtra("customerId", customer.id);
                intent.putExtra("customerName", customer.name);
                startActivity(intent);
            },
                customer -> {
                    // Xác nhận xóa
                    new AlertDialog.Builder(requireContext())
                            .setTitle("Xóa khách hàng")
                            .setMessage("Bạn có chắc chắn muốn xóa khách hàng này?")
                            .setPositiveButton("Xóa", (dialog, which) -> {
                                firebaseHelper.deleteCustomer(customer.id,
                                        () -> {
                                            if (getContext() != null) {
                                                Toast.makeText(getContext(), "Đã xóa khách hàng", Toast.LENGTH_SHORT).show();
                                            }
                                            loadCustomers();
                                        },
                                        error -> {
                                            if (getContext() != null) {
                                                Toast.makeText(getContext(), "Lỗi xóa: " + error, Toast.LENGTH_SHORT).show();
                                            }
                                        }
                                );
                            })
                            .setNegativeButton("Hủy", null)
                            .show();
                }
        );
        rvCustomers.setLayoutManager(new LinearLayoutManager(getContext()));
        rvCustomers.setAdapter(adapter);
    }

    private void setupFAB() {
        fabAddCustomer.setOnClickListener(v -> {
            AddCustomerDialogFragment dialog = new AddCustomerDialogFragment();
            dialog.setOnCustomerAddedListener(this::loadCustomers);
            dialog.show(getParentFragmentManager(), "AddCustomer");
        });
    }

    @SuppressLint("NotifyDataSetChanged")
    private void loadCustomers() {
        if (swipeRefreshLayout != null && !swipeRefreshLayout.isRefreshing()) {
            swipeRefreshLayout.setRefreshing(true);
        }
        firebaseHelper.getCustomers(
                querySnapshot -> {
                    customers.clear();
                    if (querySnapshot != null) {
                        querySnapshot.forEach(doc -> {
                            Customer customer = doc.toObject(Customer.class);
                            customer.id = doc.getId();
                            customers.add(customer);
                        });
                        // Sort customers by created_at descending (newest first)
                        customers.sort((c1, c2) -> Long.compare(
                            c2.created_at != null ? c2.created_at : 0,
                            c1.created_at != null ? c1.created_at : 0
                        ));
                    }
                    // Sau khi lấy customers, lấy debts/payments để tính tổng
                    loadDebtsAndPayments();
                    adapter.notifyDataSetChanged();
                    if (customers.isEmpty()) {
                        if (getContext() != null) {
                            Toast.makeText(getContext(), "Chưa có khách hàng", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        if (getContext() != null) {
                            Toast.makeText(getContext(), "Tải " + customers.size() + " khách hàng", Toast.LENGTH_SHORT).show();
                        }
                    }
                    if (swipeRefreshLayout != null) swipeRefreshLayout.setRefreshing(false);
                },
                error -> {
                    if (getContext() != null) {
                        Toast.makeText(getContext(), "Lỗi: " + error, Toast.LENGTH_SHORT).show();
                    }
                    if (swipeRefreshLayout != null) swipeRefreshLayout.setRefreshing(false);
                }
        );
    }

    private void loadDebtsAndPayments() {
        totalDebtMap.clear();
        totalPaidMap.clear();
        totalDebt = 0;
        totalPaid = 0;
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
                                // Tính tổng nợ/đã thu cho toàn bộ khách hàng
                                totalDebt = 0;
                                totalPaid = 0;
                                for (Long value : totalDebtMap.values()) totalDebt += value;
                                for (Long value : totalPaidMap.values()) totalPaid += value;
                                updateStats();
                                // Cập nhật lại danh sách khách hàng với số nợ mới nhất
                                if (adapter != null) adapter.notifyDataSetChanged();
                            },
                            error -> {
                                updateStats();
                                if (adapter != null) adapter.notifyDataSetChanged();
                            }
                    );
                },
                error -> {
                    updateStats();
                    if (adapter != null) adapter.notifyDataSetChanged();
                }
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
        // Không tự động load lại khi quay lại màn hình, chỉ load khi khởi tạo hoặc người dùng kéo xuống refresh
    }
    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        // Load dữ liệu lần đầu khi fragment được tạo
        loadCustomers();
    }
}