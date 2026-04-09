package com.example.customer_ledger_app.fragment;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.example.customer_ledger_app.MainActivity;
import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.activity.LoginActivity;
import com.example.customer_ledger_app.activity.SettingsActivity;
import com.example.customer_ledger_app.helpers.PreferencesHelper;

public class MoreFragment extends Fragment {

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_more, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setupClickListeners(view);
    }

    private void setupClickListeners(View view) {
        // Sổ nợ → go to home tab
        view.findViewById(R.id.moreLedger).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).switchToTab(R.id.nav_home);
            }
        });

        // Thống kê → open StatisticsFragment
        view.findViewById(R.id.moreStatistics).setOnClickListener(v -> {
            StatisticsFragment statisticsFragment = new StatisticsFragment();
            requireActivity().getSupportFragmentManager().beginTransaction()
                    .setCustomAnimations(android.R.anim.slide_in_left, android.R.anim.slide_out_right,
                            android.R.anim.slide_in_left, android.R.anim.slide_out_right)
                    .add(R.id.full_screen_container, statisticsFragment)
                    .addToBackStack(null)
                    .commit();
        });

        // Nhắc nhở → open RemindersFragment
        view.findViewById(R.id.moreReminders).setOnClickListener(v -> {
            RemindersFragment remindersFragment = new RemindersFragment();
            requireActivity().getSupportFragmentManager().beginTransaction()
                    .setCustomAnimations(android.R.anim.slide_in_left, android.R.anim.slide_out_right,
                            android.R.anim.slide_in_left, android.R.anim.slide_out_right)
                    .add(R.id.full_screen_container, remindersFragment)
                    .addToBackStack(null)
                    .commit();
        });

        // Khách hàng → go to customers tab
        view.findViewById(R.id.moreCustomers).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).switchToTab(R.id.nav_customers);
            }
        });

        // Bảo hành → open WarrantiesFragment
        view.findViewById(R.id.moreWarranty).setOnClickListener(v -> {
            WarrantiesFragment warrantiesFragment = new WarrantiesFragment();
            requireActivity().getSupportFragmentManager().beginTransaction()
                    .setCustomAnimations(android.R.anim.slide_in_left, android.R.anim.slide_out_right,
                            android.R.anim.slide_in_left, android.R.anim.slide_out_right)
                    .add(R.id.full_screen_container, warrantiesFragment)
                    .addToBackStack(null)
                    .commit();
        });

        // Xuất Excel
        view.findViewById(R.id.moreExportExcel).setOnClickListener(v -> {
            new com.example.customer_ledger_app.helpers.DataExportManager(requireContext()).exportExcel();
        });

        // Xuất PDF
        view.findViewById(R.id.moreExportPDF).setOnClickListener(v -> {
            new com.example.customer_ledger_app.helpers.DataExportManager(requireContext()).exportPDF();
        });

        // VietQR
        view.findViewById(R.id.moreQR).setOnClickListener(v -> {
            new com.example.customer_ledger_app.helpers.DataExportManager(requireContext()).exportQR();
        });

        // Cài đặt
        view.findViewById(R.id.moreSettings).setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), SettingsActivity.class);
            startActivity(intent);
        });

        // Đăng xuất
        view.findViewById(R.id.moreLogout).setOnClickListener(v -> {
            new AlertDialog.Builder(requireContext())
                    .setTitle(getString(R.string.log_out_action))
                    .setMessage(getString(R.string.confirm_logout))
                    .setPositiveButton(getString(R.string.log_out_action), (dialog, which) -> {
                        PreferencesHelper prefs = new PreferencesHelper(requireContext());
                        prefs.logout();
                        Intent intent = new Intent(requireContext(), LoginActivity.class);
                        startActivity(intent);
                        requireActivity().finish();
                    })
                    .setNegativeButton(getString(R.string.cancel_action_j), null)
                    .show();
        });
    }
}
