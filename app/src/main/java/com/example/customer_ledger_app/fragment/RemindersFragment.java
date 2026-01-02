package com.example.customer_ledger_app.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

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
import com.example.customer_ledger_app.models.Payment;
import com.example.customer_ledger_app.fragment.PaymentDialogFragment;

public class RemindersFragment extends Fragment {
        // Cho phép adapter gọi reload khi update ngày hạn
        public void reloadRemindersFromAdapter() {
            if (getActivity() != null && isAdded()) {
                getActivity().runOnUiThread(this::loadReminders);
            }
        }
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
                PaymentDialogFragment dialog = PaymentDialogFragment.newInstance(debt);
                dialog.setPaymentListener((amount, note) -> {
                    if (amount > 0) {
                        Payment payment = new Payment();
                        payment.setCustomerId(debt.getCustomer_id());
                        payment.setAmount(amount);
                        payment.setPaidDate(System.currentTimeMillis()/1000);
                        firebaseHelper.addPayment(payment,
                                () -> {
                                    Toast.makeText(getContext(), "Thanh toán thành công", Toast.LENGTH_SHORT).show();
                                    loadReminders();
                                },
                                err -> Toast.makeText(getContext(), "Lỗi thanh toán: " + err, Toast.LENGTH_SHORT).show()
                        );
                    }
                });
                dialog.show(getParentFragmentManager(), "PaymentDialog");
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
        // Lấy danh sách khách hàng trước, sau đó lấy debts và payments
        firebaseHelper.getCustomers(
            customersSnapshot -> {
                customerNameMap.clear();
                if (customersSnapshot != null) {
                    customersSnapshot.forEach(doc -> {
                        com.example.customer_ledger_app.models.Customer customer = doc.toObject(com.example.customer_ledger_app.models.Customer.class);
                        customerNameMap.put(doc.getId(), customer.name);
                    });
                }
                // Lấy tất cả debts (không lọc status), gom nhóm theo customerId
                firebaseHelper.getAllDebts(
                    debtsSnapshot -> {
                        java.util.Map<String, Long> totalDebtMap = new java.util.HashMap<>();
                        java.util.Map<String, Long> latestDueDateMap = new java.util.HashMap<>();
                        java.util.Map<String, Integer> debtCountMap = new java.util.HashMap<>();
                        java.util.Map<String, String> latestDebtIdMap = new java.util.HashMap<>();
                        if (debtsSnapshot != null) {
                            debtsSnapshot.forEach(doc -> {
                                Debt debt = doc.toObject(Debt.class);
                                String customerId = debt.getCustomer_id();
                                long amount = debt.getAmount();
                                totalDebtMap.put(customerId, totalDebtMap.getOrDefault(customerId, 0L) + amount);
                                // Đếm số phiếu nợ
                                debtCountMap.put(customerId, debtCountMap.getOrDefault(customerId, 0) + 1);
                                // Lấy ngày hạn gần nhất và debtId tương ứng
                                long due = debt.getDue_date();
                                if (!latestDueDateMap.containsKey(customerId) || due > latestDueDateMap.get(customerId)) {
                                    latestDueDateMap.put(customerId, due);
                                    latestDebtIdMap.put(customerId, doc.getId());
                                }
                            });
                        }
                        // Lấy payments
                        firebaseHelper.getAllPayments(
                            paymentsSnapshot -> {
                                java.util.Map<String, Long> paidMap = new java.util.HashMap<>();
                                if (paymentsSnapshot != null) {
                                    paymentsSnapshot.forEach(doc -> {
                                        Payment payment = doc.toObject(Payment.class);
                                        if (payment != null && payment.getCustomerId() != null) {
                                            String customerId = payment.getCustomerId();
                                            paidMap.put(customerId, paidMap.getOrDefault(customerId, 0L) + payment.getAmount());
                                        }
                                    });
                                }
                                reminders.clear();
                                for (String customerId : totalDebtMap.keySet()) {
                                    long totalDebt = totalDebtMap.getOrDefault(customerId, 0L);
                                    long paid = paidMap.getOrDefault(customerId, 0L);
                                    long remain = totalDebt - paid;
                                    if (remain > 0) {
                                        Debt debt = new Debt();
                                        debt.setCustomer_id(customerId);
                                        debt.setAmount(remain);
                                        debt.setStatus("unpaid");
                                        debt.setDue_date(latestDueDateMap.getOrDefault(customerId, 0L));
                                        debt.setDescription("Còn " + debtCountMap.getOrDefault(customerId, 0) + " phiếu nợ");
                                        // Gán id của debt gần nhất để sửa ngày hạn không bị null
                                        debt.setId(latestDebtIdMap.get(customerId));
                                        reminders.add(debt);
                                    }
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
        long now = System.currentTimeMillis()/1000;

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