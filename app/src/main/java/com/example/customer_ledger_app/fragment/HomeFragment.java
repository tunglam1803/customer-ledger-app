package com.example.customer_ledger_app.fragment;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.customer_ledger_app.MainActivity;
import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.ToastUtils;
import com.example.customer_ledger_app.activity.CustomerDetailActivity;
import com.example.customer_ledger_app.activity.LoginActivity;
import com.example.customer_ledger_app.activity.SettingsActivity;
import com.example.customer_ledger_app.adapters.CustomerAdapter;
import com.example.customer_ledger_app.helpers.DataExportManager;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Customer;
import com.example.customer_ledger_app.models.Debt;
import com.example.customer_ledger_app.models.Payment;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.firestore.DocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class HomeFragment extends Fragment {
    private RecyclerView rvCustomers;
    private FloatingActionButton fabAddCustomer;
    private CustomerAdapter adapter;
    private final List<Customer> customers = new ArrayList<>();
    private final Map<String, Long> totalDebtMap = new HashMap<>();
    private final Map<String, Long> totalPaidMap = new HashMap<>();
    private TextView tvTotalDebt, tvPaid, tvRemaining;
    private TextView tvGreeting, tvDateLabel, tvViewAll;
    private long totalDebt = 0;
    private long totalPaid = 0;
    private FirebaseHelper firebaseHelper;
    private SwipeRefreshLayout swipeRefreshLayout;
    private PreferencesHelper preferencesHelper;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        initViews(view);
        setupHeader(view);
        setupFeatureGrid(view);
        setupRecyclerView();
        setupFAB();
    }

    private void initViews(View view) {
        swipeRefreshLayout = view.findViewById(R.id.swipeRefreshLayout);
        rvCustomers = view.findViewById(R.id.rvCustomers);
        fabAddCustomer = view.findViewById(R.id.fabAddCustomer);
        tvTotalDebt = view.findViewById(R.id.tvTotalDebt);
        tvPaid = view.findViewById(R.id.tvPaid);
        tvRemaining = view.findViewById(R.id.tvRemaining);
        tvGreeting = view.findViewById(R.id.tvGreeting);
        tvDateLabel = view.findViewById(R.id.tvDateLabel);
        tvViewAll = view.findViewById(R.id.tvViewAll);

        if (swipeRefreshLayout != null) {
            swipeRefreshLayout.setColorSchemeColors(
                    getResources().getColor(R.color.colorPrimary, null));
            swipeRefreshLayout.setOnRefreshListener(this::loadCustomers);
        }
    }

    private void setupHeader(View view) {
        // Greeting
        String userEmail = preferencesHelper.getUserEmail();
        String displayName = userEmail != null ? userEmail.split("@")[0] : "";
        tvGreeting.setText(getString(R.string.greeting_prefix) + " " + displayName + " 👋");

        // Date
        SimpleDateFormat sdf = new SimpleDateFormat("EEEE, dd/MM/yyyy", new Locale("vi"));
        tvDateLabel.setText(sdf.format(new Date()));

        // View all → switch to customers tab
        tvViewAll.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).switchToTab(R.id.nav_customers);
            }
        });

        // Settings button
        ImageButton btnSettings = view.findViewById(R.id.btnSettings);
        if (btnSettings != null) {
            btnSettings.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), SettingsActivity.class);
                startActivity(intent);
            });
        }

        // Logout button
        ImageButton btnLogout = view.findViewById(R.id.btnLogout);
        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                new AlertDialog.Builder(requireContext())
                        .setTitle(getString(R.string.log_out_action))
                        .setMessage(getString(R.string.confirm_logout))
                        .setPositiveButton(getString(R.string.log_out_action), (dialog, which) -> {
                            preferencesHelper.logout();
                            Intent intent = new Intent(requireContext(), LoginActivity.class);
                            startActivity(intent);
                            requireActivity().finish();
                        })
                        .setNegativeButton(getString(R.string.cancel_action_j), null)
                        .show();
            });
        }
    }

    private void setupFeatureGrid(View view) {
        // Khách hàng → switch to customers tab
        view.findViewById(R.id.featureCustomers).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).switchToTab(R.id.nav_customers);
            }
        });

        // Bảo hành → open WarrantiesFragment directly
        view.findViewById(R.id.featureWarranty).setOnClickListener(v -> {
            WarrantiesFragment warrantiesFragment = new WarrantiesFragment();
            requireActivity().getSupportFragmentManager().beginTransaction()
                    .setCustomAnimations(android.R.anim.slide_in_left, android.R.anim.slide_out_right,
                            android.R.anim.slide_in_left, android.R.anim.slide_out_right)
                    .add(R.id.full_screen_container, warrantiesFragment)
                    .addToBackStack(null)
                    .commit();
        });

        // Nhắc nhở → open RemindersFragment
        view.findViewById(R.id.featureReminders).setOnClickListener(v -> {
            RemindersFragment remindersFragment = new RemindersFragment();
            requireActivity().getSupportFragmentManager().beginTransaction()
                    .setCustomAnimations(android.R.anim.slide_in_left, android.R.anim.slide_out_right, android.R.anim.slide_in_left, android.R.anim.slide_out_right)
                    .add(R.id.full_screen_container, remindersFragment)
                    .addToBackStack(null)
                    .commit();
        });

        // Xuất file → show dialog choosing Excel or PDF
        view.findViewById(R.id.featureExport).setOnClickListener(v -> {
            new AlertDialog.Builder(requireContext())
                    .setTitle(getString(R.string.export_data))
                    .setItems(new CharSequence[]{"Excel", "PDF"}, (dialog, which) -> {
                        if (which == 0) {
                            new DataExportManager(requireContext()).exportExcel();
                        } else {
                            new DataExportManager(requireContext()).exportPDF();
                        }
                    })
                    .show();
        });

        // Cài đặt
        view.findViewById(R.id.featureSettings).setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), SettingsActivity.class);
            startActivity(intent);
        });

        // VietQR
        view.findViewById(R.id.featureQR).setOnClickListener(v -> {
            new DataExportManager(requireContext()).exportQR();
        });

        // Thống kê → open StatisticsFragment
        view.findViewById(R.id.featureStatistics).setOnClickListener(v -> {
            StatisticsFragment statisticsFragment = new StatisticsFragment();
            requireActivity().getSupportFragmentManager().beginTransaction()
                    .setCustomAnimations(android.R.anim.slide_in_left, android.R.anim.slide_out_right,
                            android.R.anim.slide_in_left, android.R.anim.slide_out_right)
                    .add(R.id.full_screen_container, statisticsFragment)
                    .addToBackStack(null)
                    .commit();
        });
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
                    new AlertDialog.Builder(requireContext())
                            .setTitle(getString(R.string.delete))
                            .setMessage(getString(R.string.del_confirm_customer))
                            .setPositiveButton(getString(R.string.delete), (dialog, which) -> {
                                firebaseHelper.deleteCustomer(customer.id,
                                        () -> {
                                            if (getContext() != null) {
                                                ToastUtils.showShort(getContext(),
                                                        getString(R.string.customer_deleted));
                                            }
                                            loadCustomers();
                                        },
                                        error -> {
                                            if (getContext() != null) {
                                                ToastUtils.showShort(getContext(),
                                                        getString(R.string.delete_error_prefix) + error);
                                            }
                                        });
                            })
                            .setNegativeButton(getString(R.string.cancel), null)
                            .show();
                });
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
                        customers.sort((c1, c2) -> Long.compare(
                                c2.created_at != null ? c2.created_at : 0,
                                c1.created_at != null ? c1.created_at : 0));
                    }
                    loadDebtsAndPayments();
                    adapter.updateData(new ArrayList<>(customers), totalDebtMap, totalPaidMap);
                    if (swipeRefreshLayout != null)
                        swipeRefreshLayout.setRefreshing(false);
                },
                error -> {
                    if (getContext() != null) {
                        ToastUtils.showShort(getContext(), getString(R.string.error_prefix_j) + error);
                    }
                    if (swipeRefreshLayout != null)
                        swipeRefreshLayout.setRefreshing(false);
                });
    }

    private void loadDebtsAndPayments() {
        totalDebtMap.clear();
        totalPaidMap.clear();
        totalDebt = 0;
        totalPaid = 0;

        firebaseHelper.getAllDebts(
                debtsSnapshot -> {
                    if (debtsSnapshot != null) {
                        for (DocumentSnapshot doc : debtsSnapshot) {
                            Debt debt = doc.toObject(Debt.class);
                            if (debt != null && debt.getCustomer_id() != null) {
                                String customerId = debt.getCustomer_id();
                                long amount = debt.getAmount();
                                totalDebtMap.put(customerId, totalDebtMap.getOrDefault(customerId, 0L) + amount);
                            }
                        }
                    }

                    firebaseHelper.getAllPayments(
                            paymentsSnapshot -> {
                                if (paymentsSnapshot != null) {
                                    for (DocumentSnapshot doc : paymentsSnapshot) {
                                        Payment payment = doc.toObject(Payment.class);
                                        if (payment != null && payment.getCustomerId() != null) {
                                            String customerId = payment.getCustomerId();
                                            long amount = payment.getAmount();
                                            totalPaidMap.put(customerId,
                                                    totalPaidMap.getOrDefault(customerId, 0L) + amount);
                                        }
                                    }
                                }
                                totalDebt = 0;
                                totalPaid = 0;
                                for (Long value : totalDebtMap.values())
                                    totalDebt += value;
                                for (Long value : totalPaidMap.values())
                                    totalPaid += value;
                                updateStats();
                                if (adapter != null)
                                    adapter.updateData(new ArrayList<>(customers), totalDebtMap, totalPaidMap);
                            },
                            error -> {
                                totalDebt = 0;
                                totalPaid = 0;
                                for (Long value : totalDebtMap.values())
                                    totalDebt += value;
                                updateStats();
                                if (adapter != null)
                                    adapter.updateData(new ArrayList<>(customers), totalDebtMap, totalPaidMap);
                            });
                },
                error -> {
                    totalDebtMap.clear();
                    totalPaidMap.clear();
                    totalDebt = 0;
                    totalPaid = 0;
                    updateStats();
                    if (adapter != null)
                        adapter.updateData(new ArrayList<>(customers), totalDebtMap, totalPaidMap);
                });
    }

    private void updateStats() {
        long remaining = totalDebt - totalPaid;

        tvTotalDebt.setText(formatCurrency(totalDebt));
        tvPaid.setText(formatCurrency(totalPaid));
        tvRemaining.setText(formatCurrency(remaining));

        if (remaining > 0) {
            tvRemaining.setTextColor(getResources().getColor(R.color.stat_remaining_text, null));
        } else {
            tvRemaining.setTextColor(getResources().getColor(R.color.stat_paid_text, null));
        }
    }

    private static String formatCurrency(long amount) {
        return String.format(Locale.getDefault(), "%,dđ", amount);
    }

    @Override
    public void onResume() {
        super.onResume();
        loadCustomers();
    }
}