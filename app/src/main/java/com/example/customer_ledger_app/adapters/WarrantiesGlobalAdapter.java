package com.example.customer_ledger_app.adapters;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.models.Warranty;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Adapter hiển thị TẤT CẢ bảo hành (mọi khách hàng) kèm tên KH và SĐT.
 */
public class WarrantiesGlobalAdapter extends RecyclerView.Adapter<WarrantiesGlobalAdapter.ViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(Warranty warranty);
    }

    private final List<Warranty> allWarranties = new ArrayList<>();
    private List<Warranty> filteredList = new ArrayList<>();
    private Map<String, String> customerNameMap; // customerId -> name
    private Map<String, String> customerPhoneMap; // customerId -> phone
    private final OnItemClickListener listener;

    public WarrantiesGlobalAdapter(Map<String, String> customerNameMap,
            Map<String, String> customerPhoneMap, OnItemClickListener listener) {
        this.customerNameMap = customerNameMap;
        this.customerPhoneMap = customerPhoneMap;
        this.listener = listener;
    }

    @SuppressLint("NotifyDataSetChanged")
    public void setData(List<Warranty> warranties) {
        allWarranties.clear();
        allWarranties.addAll(warranties);
        filteredList = new ArrayList<>(allWarranties);
        notifyDataSetChanged();
    }

    @SuppressLint("NotifyDataSetChanged")
    public void filter(String query) {
        filteredList.clear();
        if (query == null || query.trim().isEmpty()) {
            filteredList.addAll(allWarranties);
        } else {
            String q = query.toLowerCase(Locale.getDefault()).trim();
            for (Warranty w : allWarranties) {
                String name = customerNameMap.getOrDefault(w.getCustomer_id(), "").toLowerCase();
                String phone = customerPhoneMap.getOrDefault(w.getCustomer_id(), "").toLowerCase();
                String product = w.getProduct_name() != null ? w.getProduct_name().toLowerCase() : "";
                if (name.contains(q) || phone.contains(q) || product.contains(q)) {
                    filteredList.add(w);
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_warranty_global, parent, false);
        return new ViewHolder(v);
    }

    @SuppressLint("SetTextI18n")
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Warranty w = filteredList.get(position);
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

        String customerId = w.getCustomer_id();
        String customerName = customerNameMap.getOrDefault(customerId, "Không xác định");
        String customerPhone = customerPhoneMap.getOrDefault(customerId, "—");

        holder.tvCustomerName.setText(customerName);
        holder.tvCustomerPhone.setText(customerPhone);
        holder.tvProductName.setText(w.getProduct_name() != null ? w.getProduct_name() : "—");

        String startStr = w.getStart_date() > 0 ? sdf.format(new Date(w.getStart_date() * 1000L)) : "—";
        String endStr = w.getEnd_date() > 0 ? sdf.format(new Date(w.getEnd_date() * 1000L)) : "—";
        holder.tvDateRange.setText(startStr + "  →  " + endStr);

        // Ghi chú
        String desc = w.getDescription();
        if (desc != null && !desc.trim().isEmpty()) {
            holder.tvNote.setVisibility(View.VISIBLE);
            holder.tvNote.setText(desc);
        } else {
            holder.tvNote.setVisibility(View.GONE);
        }

        // Badge trạng thái
        long now = System.currentTimeMillis() / 1000L;
        long diff = w.getEnd_date() - now;
        if (w.getEnd_date() <= 0 || diff < 0) {
            holder.tvStatus.setText("Hết hạn");
            holder.tvStatus.setBackgroundColor(Color.parseColor("#F44336"));
        } else if (diff <= 7 * 24 * 3600) {
            holder.tvStatus.setText("Sắp hết hạn");
            holder.tvStatus.setBackgroundColor(Color.parseColor("#FF9800"));
        } else {
            holder.tvStatus.setText("Còn hạn");
            holder.tvStatus.setBackgroundColor(Color.parseColor("#4CAF50"));
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null)
                listener.onItemClick(w);
        });
    }

    @Override
    public int getItemCount() {
        return filteredList.size();
    }

    /** Đếm theo trạng thái để cập nhật stat cards */
    public int countActive() {
        long now = System.currentTimeMillis() / 1000L;
        int c = 0;
        for (Warranty w : allWarranties) {
            long diff = w.getEnd_date() - now;
            if (diff > 7 * 24 * 3600)
                c++;
        }
        return c;
    }

    public int countExpiringSoon() {
        long now = System.currentTimeMillis() / 1000L;
        int c = 0;
        for (Warranty w : allWarranties) {
            long diff = w.getEnd_date() - now;
            if (diff >= 0 && diff <= 7 * 24 * 3600)
                c++;
        }
        return c;
    }

    public int countExpired() {
        long now = System.currentTimeMillis() / 1000L;
        int c = 0;
        for (Warranty w : allWarranties) {
            if (w.getEnd_date() > 0 && w.getEnd_date() < now)
                c++;
        }
        return c;
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvCustomerName, tvCustomerPhone, tvProductName, tvDateRange, tvNote, tvStatus;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCustomerName = itemView.findViewById(R.id.tvWarrantyCustomerName);
            tvCustomerPhone = itemView.findViewById(R.id.tvWarrantyCustomerPhone);
            tvProductName = itemView.findViewById(R.id.tvAllWarrantyProductName);
            tvDateRange = itemView.findViewById(R.id.tvAllWarrantyDateRange);
            tvNote = itemView.findViewById(R.id.tvAllWarrantyNote);
            tvStatus = itemView.findViewById(R.id.tvAllWarrantyStatus);
        }
    }
}
