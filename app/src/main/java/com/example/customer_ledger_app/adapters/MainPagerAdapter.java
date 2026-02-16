package com.example.customer_ledger_app.adapters;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import com.example.customer_ledger_app.fragment.CustomersFragment;
import com.example.customer_ledger_app.fragment.ExportFragment;
import com.example.customer_ledger_app.fragment.HomeFragment;
import com.example.customer_ledger_app.fragment.RemindersFragment;
import com.example.customer_ledger_app.fragment.WarrantiesFragment;

public class MainPagerAdapter extends FragmentStateAdapter {

    public MainPagerAdapter(@NonNull FragmentActivity fragmentActivity) {
        super(fragmentActivity);
    }

    @NonNull
    @Override
    public Fragment createFragment(int position) {
        switch (position) {
            case 1:
                return new CustomersFragment();
            case 2:
                return new RemindersFragment();
            case 3:
                return new WarrantiesFragment();
            case 4:
                return new ExportFragment();
            default:
                return new HomeFragment();
        }
    }

    @Override
    public int getItemCount() {
        return 5;
    }
}