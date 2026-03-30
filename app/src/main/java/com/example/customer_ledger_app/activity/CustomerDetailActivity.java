package com.example.customer_ledger_app.activity;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.fragment.CustomerDetailFragment;

public class CustomerDetailActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_customer_detail);

        String customerId = getIntent().getStringExtra("customerId");
        String customerName = getIntent().getStringExtra("customerName");

        CustomerDetailFragment fragment = new CustomerDetailFragment();
        Bundle args = new Bundle();
        args.putString("customerId", customerId);
        args.putString("customerName", customerName);
        fragment.setArguments(args);

        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.detail_fragment_container, fragment)
                .commit();
    }
}
