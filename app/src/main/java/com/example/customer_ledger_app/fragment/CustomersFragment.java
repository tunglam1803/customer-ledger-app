package com.example.customer_ledger_app.fragment;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.ToastUtils;
import com.example.customer_ledger_app.activity.CustomerDetailActivity;
import com.example.customer_ledger_app.adapters.CustomerAdapter;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Customer;
import com.example.customer_ledger_app.models.Debt;
import com.example.customer_ledger_app.models.Payment;
import com.example.customer_ledger_app.adapters.PaymentAdapter;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;

public class CustomersFragment extends Fragment {
    private RecyclerView rvCustomers;
    private RecyclerView rvPayments;
    private Button btnFilterAll, btnFilterOwing, btnFilterPaid;
    private TextInputEditText etSearch;
    private FloatingActionButton fabAddCustomer;
    private final List<Customer> allCustomers = new ArrayList<>();
    private String currentFilter = "all";
    private final List<Payment> payments = new ArrayList<>();
    private PaymentAdapter paymentAdapter;
    private CustomerAdapter customerAdapter;
    private final List<Customer> customers = new ArrayList<>();
    private final Map<String, Long> totalDebtMap = new HashMap<>();
    private final Map<String, Long> totalPaidMap = new HashMap<>();
    private final Map<String, Customer> customerMap = new HashMap<>();
    private FirebaseHelper firebaseHelper;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_customers, container, false);

        rvCustomers = view.findViewById(R.id.rvCustomersFilter);
        rvPayments = view.findViewById(R.id.rvPayments);
        btnFilterAll = view.findViewById(R.id.btnFilterAll);
        btnFilterOwing = view.findViewById(R.id.btnFilterOwing);
        btnFilterPaid = view.findViewById(R.id.btnFilterPaid);
        etSearch = view.findViewById(R.id.etSearch);
        fabAddCustomer = view.findViewById(R.id.fabAddCustomer);

        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        setupRecyclerView();
        setupFilterButtons();
        setupSearch();
        setupFAB();
        loadCustomers();

        return view;
    }

    private void setupFilterButtons() {
        View.OnClickListener tabListener = v -> {
            if (v == btnFilterAll)
                currentFilter = "all";
            else if (v == btnFilterOwing)
                currentFilter = "owing";
            else if (v == btnFilterPaid)
                currentFilter = "paid";
            updateTabUI();
            filterAndDisplayCustomers();
        };
        btnFilterAll.setOnClickListener(tabListener);
        btnFilterOwing.setOnClickListener(tabListener);
        btnFilterPaid.setOnClickListener(tabListener);
        updateTabUI();
    }

    private void updateTabUI() {
        int selectedColor = ContextCompat.getColor(requireContext(), R.color.teal_700);
        int unselectedColor = ContextCompat.getColor(requireContext(), R.color.white);
        int selectedText = ContextCompat.getColor(requireContext(), R.color.white);
        int unselectedText = ContextCompat.getColor(requireContext(), R.color.teal_700);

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
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterAndDisplayCustomers();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void setupRecyclerView() {
        customerAdapter = new CustomerAdapter(
                customers,
                totalDebtMap,
                totalPaidMap,
                customer -> {
                    Intent intent = new Intent(requireContext(), CustomerDetailActivity.class);
                    intent.putExtra("customerId", customer.getId());
                    intent.putExtra("customerName", customer.getName());
                    startActivity(intent);
                },
                customer -> {
                    new AlertDialog.Builder(requireContext())
                            .setTitle(getString(R.string.delete_customer_j))
                            .setMessage(getString(R.string.confirm_delete_customer))
                            .setPositiveButton(getString(R.string.delete_j), (dialog, which) -> {
                                firebaseHelper.deleteCustomer(customer.id,
                                        () -> {
                                            if (!isAdded()) return;
                                            ToastUtils.showShort(getContext(),
                                                    getString(R.string.customer_deleted));
                                            loadCustomers();
                                        },
                                        error -> {
                                            if (getContext() != null) {
                                                ToastUtils.showShort(getContext(),
                                                        getString(R.string.delete_error_prefix) + error);
                                            }
                                        });
                            })
                            .setNegativeButton(getString(R.string.cancel_action_j), null)
                            .show();
                });
        rvCustomers.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvCustomers.setAdapter(customerAdapter);

        paymentAdapter = new PaymentAdapter(payments, customerMap,
                payment -> {
                },
                this::showPaymentDetailDialog);
        rvPayments.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvPayments.setAdapter(paymentAdapter);
    }

    private void loadCustomers() {
        firebaseHelper.getCustomers(
                (querySnapshot) -> {
                    if (!isAdded()) return;
                    allCustomers.clear();
                    customerMap.clear();
                    if (querySnapshot != null) {
                        querySnapshot.forEach(doc -> {
                            Customer customer = doc.toObject(Customer.class);
                            customer.id = doc.getId();
                            allCustomers.add(customer);
                            customerMap.put(customer.id, customer);
                        });
                    }
                    loadDebtsAndPayments();
                },
                error -> {
                    if (getContext() != null) {
                        ToastUtils.showShort(getContext(), getString(R.string.fetch_customers_error) + error);
                    }
                });
    }

    private void showPaymentDetailDialog(Payment payment, Customer customer) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        LayoutInflater inflater = requireActivity().getLayoutInflater();
        View view = inflater.inflate(R.layout.dialog_payment_detail, null);

        EditText etCustomerName = view.findViewById(R.id.etCustomerName);
        EditText etPhone = view.findViewById(R.id.etPhone);
        EditText etPaymentAmount = view.findViewById(R.id.etPaymentAmount);
        EditText etPaymentDate = view.findViewById(R.id.etPaymentDate);
        EditText etPaymentNote = view.findViewById(R.id.etPaymentNote);

        String customerName = getString(R.string.unknown_j);
        String customerPhone = "";
        String customerId = payment.getCustomerId();
        if (customerId != null && customerMap.containsKey(customerId)) {
            Customer c = customerMap.get(customerId);
            if (c != null) {
                if (c.getName() != null && !c.getName().isEmpty())
                    customerName = c.getName();
                if (c.getPhone() != null)
                    customerPhone = c.getPhone();
            }
        }
        etCustomerName.setText(customerName);
        etPhone.setText(customerPhone);
        etPaymentAmount.setText(String.format(Locale.getDefault(), "%,d", payment.getAmount()));
        etPaymentDate.setText(formatDate(payment.getPaidDate()));
        etPaymentNote.setText(payment.getNote() != null ? payment.getNote() : "");

        etCustomerName.setEnabled(false);
        etPhone.setEnabled(false);
        etPaymentAmount.setEnabled(false);
        etPaymentDate.setEnabled(false);
        etPaymentNote.setEnabled(false);

        builder.setView(view);
        AlertDialog dialog = builder.create();
        view.findViewById(R.id.btnCancel).setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private String formatDate(long timestamp) {
        if (timestamp == 0)
            return "";
        Date date = new Date(timestamp * 1000);
        return new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(date);
    }

    private void loadDebtsAndPayments() {
        totalDebtMap.clear();
        totalPaidMap.clear();
        payments.clear();
        firebaseHelper.getAllDebts(
                debtsSnapshot -> {
                    if (!isAdded()) return;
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
                                payments.clear();
                                if (paymentsSnapshot != null) {
                                    paymentsSnapshot.forEach(doc -> {
                                        Payment payment = doc.toObject(Payment.class);
                                        String customerId = payment.getCustomerId();
                                        long amount = payment.getAmount();
                                        if (customerId != null) {
                                            totalPaidMap.put(customerId,
                                                    totalPaidMap.getOrDefault(customerId, 0L) + amount);
                                        }
                                        payments.add(payment);
                                    });
                                    payments.sort((c1, c2) -> Long.compare(
                                            c2.getPaidDate(),
                                            c1.getPaidDate()));
                                }
                                filterAndDisplayCustomers();
                                paymentAdapter.updateData(new ArrayList<>(payments));
                            },
                            error -> {
                                payments.clear();
                                filterAndDisplayCustomers();
                                paymentAdapter.updateData(new ArrayList<>(payments));
                            });
                },
                error -> {
                    payments.clear();
                    filterAndDisplayCustomers();
                    paymentAdapter.updateData(new ArrayList<>(payments));
                });
    }

    private void filterAndDisplayCustomers() {
        String keyword = etSearch.getText() != null
                ? etSearch.getText().toString().trim().toLowerCase(Locale.getDefault())
                : "";
        if (currentFilter.equals("paid")) {
            rvCustomers.setVisibility(View.GONE);
            rvPayments.setVisibility(View.VISIBLE);
            paymentAdapter.updateData(new ArrayList<>(payments));
        } else {
            rvCustomers.setVisibility(View.VISIBLE);
            rvPayments.setVisibility(View.GONE);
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
                boolean matchSearch = customer.getName().toLowerCase(Locale.getDefault()).contains(keyword)
                        || (customer.getPhone() != null
                                && customer.getPhone().toLowerCase(Locale.getDefault()).contains(keyword));
                if (matchFilter && matchSearch) {
                    customers.add(customer);
                }
            }
            customerAdapter.updateData(new ArrayList<>(customers), totalDebtMap, totalPaidMap);
        }
    }

    private void setupFAB() {
        if (fabAddCustomer != null) {
            fabAddCustomer.setOnClickListener(v -> {
                AddCustomerDialogFragment dialog = new AddCustomerDialogFragment();
                dialog.setOnCustomerAddedListener(this::loadCustomers);
                dialog.show(getParentFragmentManager(), "AddCustomer");
            });
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        loadCustomers();
    }
}
