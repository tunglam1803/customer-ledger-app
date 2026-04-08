package com.example.customer_ledger_app.fragment;

import android.annotation.SuppressLint;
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
import com.example.customer_ledger_app.ToastUtils;
import com.example.customer_ledger_app.adapters.ReminderAdapter;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Customer;
import com.example.customer_ledger_app.models.Debt;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.example.customer_ledger_app.models.Payment;

public class RemindersFragment extends Fragment {
    private RecyclerView rvReminders;
    private ReminderAdapter reminderAdapter;
    private final List<Debt> reminders = new ArrayList<>();
    private final Map<String, String> customerNameMap = new HashMap<>();
    private TextView tvOverdueCount, tvUpcomingCount;
    private FirebaseHelper firebaseHelper;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_reminders, container, false);

        rvReminders = view.findViewById(R.id.rvReminders);
        tvOverdueCount = view.findViewById(R.id.tvOverdueCount);
        tvUpcomingCount = view.findViewById(R.id.tvUpcomingCount);
        
        android.widget.ImageButton btnBack = view.findViewById(R.id.btnBack);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> requireActivity().getSupportFragmentManager().popBackStack());
        }

        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        setupRecyclerView();
        loadReminders();

        return view;
    }

    public void reloadRemindersFromAdapter() {
        if (getActivity() != null && isAdded()) {
            getActivity().runOnUiThread(this::loadReminders);
        }
    }

    private void setupRecyclerView() {
        reminderAdapter = new ReminderAdapter(reminders, customerNameMap,
                new ReminderAdapter.OnReminderActionListener() {
                    @Override
                    public void onPayNow(Debt debt) {
                        PaymentDialogFragment dialog = PaymentDialogFragment.newInstance(debt);
                        dialog.setPaymentListener((amount, paidAt, note) -> {
                            if (amount > 0) {
                                Payment payment = new Payment();
                                payment.setCustomerId(debt.getCustomer_id());
                                payment.setAmount(amount);
                                payment.setNote(note);
                                payment.setPaidDate(paidAt);
                                firebaseHelper.addPayment(payment,
                                        () -> {
                                            if (!isAdded()) return;
                                            ToastUtils.showShort(getContext(), getString(R.string.payment_success));
                                            loadReminders();
                                        },
                                        err -> {
                                            if (getContext() != null) {
                                                ToastUtils.showShort(getContext(),
                                                        getString(R.string.payment_error_prefix) + err);
                                            }
                                        });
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
        firebaseHelper.getCustomers(
                customersSnapshot -> {
                    if (!isAdded()) return;
                    customerNameMap.clear();
                    if (customersSnapshot != null) {
                        customersSnapshot.forEach(doc -> {
                            Customer customer = doc.toObject(Customer.class);
                            customerNameMap.put(doc.getId(), customer.name);
                        });
                    }
                    firebaseHelper.getAllDebts(
                            debtsSnapshot -> {
                                if (!isAdded()) return;
                                Map<String, Long> totalDebtMap = new HashMap<>();
                                Map<String, Long> latestDueDateMap = new HashMap<>();
                                Map<String, Integer> debtCountMap = new HashMap<>();
                                Map<String, String> latestDebtIdMap = new HashMap<>();
                                if (debtsSnapshot != null) {
                                    debtsSnapshot.forEach(doc -> {
                                        Debt debt = doc.toObject(Debt.class);
                                        String customerId = debt.getCustomer_id();
                                        long amount = debt.getAmount();
                                        totalDebtMap.put(customerId,
                                                totalDebtMap.getOrDefault(customerId, 0L) + amount);
                                        debtCountMap.put(customerId, debtCountMap.getOrDefault(customerId, 0) + 1);
                                        long due = debt.getDue_date();
                                        if (!latestDueDateMap.containsKey(customerId)
                                                || due > latestDueDateMap.get(customerId)) {
                                            latestDueDateMap.put(customerId, due);
                                            latestDebtIdMap.put(customerId, doc.getId());
                                        }
                                    });
                                }
                                firebaseHelper.getAllPayments(
                                        paymentsSnapshot -> {
                                            if (!isAdded()) return;
                                            Map<String, Long> paidMap = new HashMap<>();
                                            if (paymentsSnapshot != null) {
                                                paymentsSnapshot.forEach(doc -> {
                                                    Payment payment = doc.toObject(Payment.class);
                                                    if (payment.getCustomerId() != null) {
                                                        String customerId = payment.getCustomerId();
                                                        paidMap.put(customerId, paidMap.getOrDefault(customerId, 0L)
                                                                + payment.getAmount());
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
                                                    debt.setDescription(getString(R.string.remaining_prefix) + " "
                                                            + debtCountMap.getOrDefault(customerId, 0) + " "
                                                            + getString(R.string.receipts_suffix));
                                                    debt.setId(latestDebtIdMap.get(customerId));
                                                    reminders.add(debt);
                                                }
                                            }
                                            reminderAdapter.updateData(new ArrayList<>(reminders), customerNameMap);
                                            updateStats();
                                        },
                                        error -> {
                                            if (getContext() != null) {
                                                ToastUtils.showShort(getContext(),
                                                        getString(R.string.load_receipts_error) + error);
                                            }
                                        });
                            },
                            error -> {
                                if (getContext() != null) {
                                    ToastUtils.showShort(getContext(), getString(R.string.load_customers_error) + error);
                                }
                            });
                },
                error -> {
                    ToastUtils.showShort(getContext(), getString(R.string.load_customers_error) + error);
                });
    }

    @Override
    public void onResume() {
        super.onResume();
        loadReminders();
    }

    private void updateStats() {
        long now = System.currentTimeMillis() / 1000;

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