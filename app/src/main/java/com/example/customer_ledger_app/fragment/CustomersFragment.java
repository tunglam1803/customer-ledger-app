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
import androidx.recyclerview.widget.ItemTouchHelper;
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

import com.google.android.material.textfield.TextInputEditText;

public class CustomersFragment extends Fragment {
    private RecyclerView rvCustomers;
    private RecyclerView rvPayments;
    private Button btnFilterAll, btnFilterOwing, btnFilterPaid;
    private TextInputEditText etSearch;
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

        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        setupRecyclerView();
        setupFilterButtons();
        setupSearch();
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
                                            ToastUtils.showShort(requireContext(),
                                                    getString(R.string.customer_deleted));
                                            loadCustomers();
                                        },
                                        error -> ToastUtils.showShort(requireContext(),
                                                getString(R.string.delete_error_prefix) + error));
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

        // Swipe-to-delete for payments
        ItemTouchHelper.SimpleCallback swipePayments = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            @Override
            public boolean onMove(@androidx.annotation.NonNull RecyclerView recyclerView,
                    @androidx.annotation.NonNull RecyclerView.ViewHolder viewHolder,
                    @androidx.annotation.NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@androidx.annotation.NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getAdapterPosition();
                Payment payment = payments.get(position);
                paymentAdapter.notifyItemChanged(position);
                confirmDeletePayment(payment);
            }

            @Override
            public void onChildDraw(@androidx.annotation.NonNull android.graphics.Canvas c,
                    @androidx.annotation.NonNull RecyclerView recyclerView,
                    @androidx.annotation.NonNull RecyclerView.ViewHolder viewHolder, float dX, float dY,
                    int actionState, boolean isCurrentlyActive) {
                if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE && dX < 0) {
                    android.view.View itemView = viewHolder.itemView;
                    android.graphics.Paint paint = new android.graphics.Paint();
                    paint.setColor(android.graphics.Color.parseColor("#F44336"));
                    c.drawRect(itemView.getRight() + dX, itemView.getTop(), itemView.getRight(), itemView.getBottom(),
                            paint);
                    android.graphics.Paint textPaint = new android.graphics.Paint();
                    textPaint.setColor(android.graphics.Color.WHITE);
                    textPaint.setTextSize(40f);
                    textPaint.setAntiAlias(true);
                    textPaint.setTextAlign(android.graphics.Paint.Align.CENTER);
                    float textX = itemView.getRight() + dX / 2;
                    float textY = itemView.getTop() + (itemView.getHeight() + textPaint.getTextSize()) / 2 - 8;
                    c.drawText(getString(R.string.delete_j), textX, textY, textPaint);
                }
                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
            }
        };
        new ItemTouchHelper(swipePayments).attachToRecyclerView(rvPayments);

        // Swipe-to-delete for customers
        ItemTouchHelper.SimpleCallback swipeCustomers = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            @Override
            public boolean onMove(@androidx.annotation.NonNull RecyclerView recyclerView,
                    @androidx.annotation.NonNull RecyclerView.ViewHolder viewHolder,
                    @androidx.annotation.NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@androidx.annotation.NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getAdapterPosition();
                Customer customer = customers.get(position);
                customerAdapter.notifyItemChanged(position);
                new android.app.AlertDialog.Builder(requireContext())
                        .setTitle(getString(R.string.delete_customer_j))
                        .setMessage(getString(R.string.confirm_delete_customer))
                        .setPositiveButton(getString(R.string.delete_j), (dialog, which) -> {
                            firebaseHelper.deleteCustomer(customer.id,
                                    () -> {
                                        ToastUtils.showShort(requireContext(), getString(R.string.customer_deleted));
                                        loadCustomers();
                                    },
                                    error -> ToastUtils.showShort(requireContext(),
                                            getString(R.string.delete_error_prefix) + error));
                        })
                        .setNegativeButton(getString(R.string.cancel_action_j), null)
                        .show();
            }

            @Override
            public void onChildDraw(@androidx.annotation.NonNull android.graphics.Canvas c,
                    @androidx.annotation.NonNull RecyclerView recyclerView,
                    @androidx.annotation.NonNull RecyclerView.ViewHolder viewHolder, float dX, float dY,
                    int actionState, boolean isCurrentlyActive) {
                if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE && dX < 0) {
                    android.view.View itemView = viewHolder.itemView;
                    android.graphics.Paint paint = new android.graphics.Paint();
                    paint.setColor(android.graphics.Color.parseColor("#F44336"));
                    c.drawRect(itemView.getRight() + dX, itemView.getTop(), itemView.getRight(), itemView.getBottom(),
                            paint);
                    android.graphics.Paint textPaint = new android.graphics.Paint();
                    textPaint.setColor(android.graphics.Color.WHITE);
                    textPaint.setTextSize(40f);
                    textPaint.setAntiAlias(true);
                    textPaint.setTextAlign(android.graphics.Paint.Align.CENTER);
                    float textX = itemView.getRight() + dX / 2;
                    float textY = itemView.getTop() + (itemView.getHeight() + textPaint.getTextSize()) / 2 - 8;
                    c.drawText(getString(R.string.delete_j), textX, textY, textPaint);
                }
                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
            }
        };
        new ItemTouchHelper(swipeCustomers).attachToRecyclerView(rvCustomers);
    }

    private void loadCustomers() {
        firebaseHelper.getCustomers(
                (querySnapshot) -> {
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
                    ToastUtils.showShort(requireContext(), getString(R.string.fetch_customers_error) + error);
                });
    }

    private void showPaymentDetailDialog(Payment payment, Customer customer) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(requireContext());
        LayoutInflater inflater = requireActivity().getLayoutInflater();
        View view = inflater.inflate(R.layout.dialog_payment_detail, null);

        EditText etCustomerName = view.findViewById(R.id.etCustomerName);
        EditText etPhone = view.findViewById(R.id.etPhone);
        EditText etPaymentAmount = view.findViewById(R.id.etPaymentAmount);
        EditText etPaymentDate = view.findViewById(R.id.etPaymentDate);
        EditText etPaymentNote = view.findViewById(R.id.etPaymentNote);

        String customerNameStr = getString(R.string.unknown_j);
        String customerPhone = "";
        String customerId = payment.getCustomerId();
        if (customerId != null && customerMap.containsKey(customerId)) {
            Customer c = customerMap.get(customerId);
            if (c != null) {
                if (c.getName() != null && !c.getName().isEmpty())
                    customerNameStr = c.getName();
                if (c.getPhone() != null)
                    customerPhone = c.getPhone();
            }
        }
        etCustomerName.setText(customerNameStr);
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
        android.app.AlertDialog dialog = builder.create();
        view.findViewById(R.id.btnCancel).setOnClickListener(v -> dialog.dismiss());

        View btnDelete = view.findViewById(R.id.btnDeletePayment);
        if (btnDelete != null) {
            btnDelete.setOnClickListener(v -> {
                dialog.dismiss();
                confirmDeletePayment(payment);
            });
        }

        dialog.show();
    }

    private void confirmDeletePayment(Payment payment) {
        new android.app.AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.delete_payment_title))
                .setMessage(getString(R.string.confirm_delete_payment))
                .setPositiveButton(getString(R.string.delete_j), (d, w) -> {
                    if (payment.getId() != null) {
                        firebaseHelper.deletePayment(payment.getId(),
                                () -> {
                                    ToastUtils.showShort(requireContext(), getString(R.string.payment_deleted));
                                    loadCustomers();
                                },
                                error -> ToastUtils.showShort(requireContext(),
                                        getString(R.string.delete_payment_error) + error));
                    }
                })
                .setNegativeButton(getString(R.string.cancel_action_j), null)
                .show();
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
                                        payment.setId(doc.getId());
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
                ? etSearch.getText().toString().trim().toLowerCase(java.util.Locale.getDefault())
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
                boolean matchSearch = customer.getName().toLowerCase(java.util.Locale.getDefault()).contains(keyword)
                        || (customer.getPhone() != null
                                && customer.getPhone().toLowerCase(java.util.Locale.getDefault()).contains(keyword));
                if (matchFilter && matchSearch) {
                    customers.add(customer);
                }
            }
            customerAdapter.updateData(new ArrayList<>(customers), totalDebtMap, totalPaidMap);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        loadCustomers();
    }
}
