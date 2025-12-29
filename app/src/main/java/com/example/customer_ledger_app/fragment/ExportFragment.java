package com.example.customer_ledger_app.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import androidx.fragment.app.Fragment;

import com.example.customer_ledger_app.R;

public class ExportFragment extends Fragment {
    private Button btnExportExcel, btnExportPDF, btnExportQR;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_export, container, false);

        btnExportExcel = view.findViewById(R.id.btnExportExcel);
        btnExportPDF = view.findViewById(R.id.btnExportPDF);
        btnExportQR = view.findViewById(R.id.btnExportQR);

        btnExportExcel.setOnClickListener(v -> exportExcel());
        btnExportPDF.setOnClickListener(v -> exportPDF());
        btnExportQR.setOnClickListener(v -> exportQR());

        return view;
    }

    private void exportExcel() {
        // TODO: Implement Excel export
    }

    private void exportPDF() {
        // TODO: Implement PDF export
    }

    private void exportQR() {
        // TODO: Implement QR code export
    }
}