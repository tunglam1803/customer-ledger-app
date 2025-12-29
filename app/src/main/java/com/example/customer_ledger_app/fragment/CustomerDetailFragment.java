package com.example.customer_ledger_app.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.adapters.DebtAdapter;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Debt;

import java.util.ArrayList;
import java.util.List;

public class CustomerDetailFragment extends Fragment {
    private TextView tvCustomerName, tvCustomerPhone, tvDebt, tvPaidAmount, tvRemainDebt;
    private RecyclerView rvDebts;
    private Button btnAddDebt, btnExport;
    private DebtAdapter debtAdapter;
    private List<Debt> debts = new ArrayList<>();
    private FirebaseHelper firebaseHelper;
    private String customerId, customerName;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_customer_detail, container, false);

        tvCustomerName = view.findViewById(R.id.tvCustomerName);
        tvCustomerPhone = view.findViewById(R.id.tvCustomerPhone);
        tvDebt = view.findViewById(R.id.tvDebt);
        tvPaidAmount = view.findViewById(R.id.tvPaidAmount);
        tvRemainDebt = view.findViewById(R.id.tvRemainDebt);
        rvDebts = view.findViewById(R.id.rvDebts);
        btnAddDebt = view.findViewById(R.id.btnAddDebt);
        btnExport = view.findViewById(R.id.btnExport);

        // Get data từ Bundle
        if (getArguments() != null) {
            customerId = getArguments().getString("customerId");
            customerName = getArguments().getString("customerName");
        }

        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        setupRecyclerView();
        loadCustomerData();
        loadDebts();

        btnAddDebt.setOnClickListener(v -> {
            AddDebtDialogFragment dialog = new AddDebtDialogFragment();
            Bundle args = new Bundle();
            args.putString("customerId", customerId);
            dialog.setArguments(args);
            dialog.show(getChildFragmentManager(), "AddDebt");
        });

        btnExport.setOnClickListener(v -> {
            android.widget.Toast.makeText(requireContext(), "Tính năng xuất sắp ra mắt", android.widget.Toast.LENGTH_SHORT).show();
        });

        return view;
    }

    private void setupRecyclerView() {
        debtAdapter = new DebtAdapter(debts, debt -> {
            // Click trên phiếu nợ
        });
        rvDebts.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvDebts.setAdapter(debtAdapter);
    }

    private void loadCustomerData() {
        tvCustomerName.setText(customerName);
        tvCustomerPhone.setText("Số điện thoại: 0912345678");
    }

    private void loadDebts() {
        firebaseHelper.getDebts(customerId,
                querySnapshot -> {
                    debts.clear();
                    if (querySnapshot != null) {
                        querySnapshot.forEach(doc -> {
                            Debt debt = doc.toObject(Debt.class);
                            debts.add(debt);
                        });
                    }
                    debtAdapter.notifyDataSetChanged();
                    updateStats();
                },
                error -> {
                    android.widget.Toast.makeText(requireContext(), "Lỗi: " + error, android.widget.Toast.LENGTH_SHORT).show();
                }
        );
    }

    private void updateStats() {
        long totalDebt = 0;
        long paid = 0;

        for (Debt debt : debts) {
            if (debt.getStatus() != null && debt.getStatus().equals("unpaid")) {
                totalDebt += debt.getAmount();
            } else {
                paid += debt.getAmount();
            }
        }

        tvDebt.setText(String.format("%,d VNĐ", totalDebt + paid));
        tvPaidAmount.setText(String.format("%,d VNĐ", paid));
        tvRemainDebt.setText(String.format("%,d VNĐ", totalDebt));
    }
}