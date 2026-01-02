package com.example.customer_ledger_app.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.adapters.ReminderAdapter;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Debt;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class RemindersFragment extends Fragment {
    private RecyclerView rvReminders;
    private ReminderAdapter reminderAdapter;
    private List<Debt> reminders = new ArrayList<>();
    private java.util.Map<String, String> customerNameMap = new java.util.HashMap<>();
    private TextView tvOverdueCount, tvUpcomingCount;
    private FirebaseHelper firebaseHelper;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_reminders, container, false);

        rvReminders = view.findViewById(R.id.rvReminders);
        tvOverdueCount = view.findViewById(R.id.tvOverdueCount);
        tvUpcomingCount = view.findViewById(R.id.tvUpcomingCount);

        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        setupRecyclerView();
        loadReminders();

        return view;
    }

    private void setupRecyclerView() {
        reminderAdapter = new ReminderAdapter(reminders, customerNameMap, new ReminderAdapter.OnReminderActionListener() {
            @Override
            public void onPayNow(Debt debt) {
                // Mở dialog thanh toán
            }

            @Override
            public void onViewDetail(Debt debt) {
                // Mở chi tiết
            }
        });
        rvReminders.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvReminders.setAdapter(reminderAdapter);
    }

    private void loadReminders() {
        // Lấy danh sách khách hàng trước, sau đó lấy debts
        firebaseHelper.getCustomers(
                customersSnapshot -> {
                    customerNameMap.clear();
                    if (customersSnapshot != null) {
                        customersSnapshot.forEach(doc -> {
                            com.example.customer_ledger_app.models.Customer customer = doc.toObject(com.example.customer_ledger_app.models.Customer.class);
                            customerNameMap.put(doc.getId(), customer.name);
                        });
                    }
                    // Sau khi có map tên, lấy debts
                    firebaseHelper.getAllDebts(
                            querySnapshot -> {
                                reminders.clear();
                                long now = System.currentTimeMillis();
                                if (querySnapshot != null) {
                                    querySnapshot.forEach(doc -> {
                                        Debt debt = doc.toObject(Debt.class);
                                        if (debt.getStatus() != null && debt.getStatus().equals("unpaid") && debt.getDue_date() < now + (3 * 24 * 60 * 60 * 1000)) {
                                            reminders.add(debt);
                                        }
                                    });
                                }
                                reminderAdapter.notifyDataSetChanged();
                                updateStats();
                            },
                            error -> {
                                // Handle error
                            }
                    );
                },
                error -> {
                    // Handle error
                }
        );
    }

    @Override
    public void onResume() {
        super.onResume();
        loadReminders();
    }

    private void updateStats() {
        long now = System.currentTimeMillis();

        long overdue = reminders.stream()
                .filter(d -> d.getDue_date() < now)
                .count();

        long upcoming = reminders.stream()
                .filter(d -> d.getDue_date() >= now)
                .count();

        tvOverdueCount.setText(String.valueOf(overdue));
        tvUpcomingCount.setText(String.valueOf(upcoming));
    }
}