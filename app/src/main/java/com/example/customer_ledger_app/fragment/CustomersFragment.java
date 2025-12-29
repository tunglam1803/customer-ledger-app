package com.example.customer_ledger_app.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.adapters.CustomerAdapter;
import com.example.customer_ledger_app.helpers.FirebaseHelper;
import com.example.customer_ledger_app.helpers.PreferencesHelper;
import com.example.customer_ledger_app.models.Customer;

import java.util.ArrayList;
import java.util.List;

public class CustomersFragment extends Fragment {
    private RecyclerView rvCustomers;
    private CustomerAdapter customerAdapter;
    private List<Customer> customers = new ArrayList<>();
    private FirebaseHelper firebaseHelper;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_customers, container, false);

        rvCustomers = view.findViewById(R.id.rvCustomersFilter);

        PreferencesHelper preferencesHelper = new PreferencesHelper(requireContext());
        firebaseHelper = new FirebaseHelper(preferencesHelper.getUserId());

        setupRecyclerView();
        loadCustomers();

        return view;
    }

    private void setupRecyclerView() {
        customerAdapter = new CustomerAdapter(customers, customer -> {
            // Mở chi tiết khách hàng
        });
        rvCustomers.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvCustomers.setAdapter(customerAdapter);
    }

    private void loadCustomers() {
        firebaseHelper.getCustomers(
                querySnapshot -> {
                    customers.clear();
                    if (querySnapshot != null) {
                        querySnapshot.forEach(doc -> {
                            Customer customer = doc.toObject(Customer.class);
                            customers.add(customer);
                        });
                    }
                    customerAdapter.notifyDataSetChanged();
                },
                error -> {
                    // Handle error
                }
        );
    }
}
