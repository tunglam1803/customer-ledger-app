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
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class WarrantyAdapter extends RecyclerView.Adapter<WarrantyAdapter.ViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(Warranty warranty);
    }

    private final List<Warranty> warranties;
    private final OnItemClickListener listener;

    public WarrantyAdapter(List<Warranty> warranties, OnItemClickListener listener) {
        this.warranties = warranties;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_warranty, parent, false);
        return new ViewHolder(view);
    }

    @SuppressLint("SetTextI18n")
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Warranty warranty = warranties.get(position);
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

        holder.tvProductName.setText(warranty.getProduct_name() != null ? warranty.getProduct_name() : "");
        holder.tvDescription.setText(warranty.getDescription() != null ? warranty.getDescription() : "");

        String startDate = warranty.getStart_date() > 0 ? sdf.format(new Date(warranty.getStart_date() * 1000L)) : "—";
        String endDate = warranty.getEnd_date() > 0 ? sdf.format(new Date(warranty.getEnd_date() * 1000L)) : "—";
        holder.tvDateRange.setText(startDate + "  →  " + endDate);

        // Tự tính trạng thái theo ngày hiện tại
        long now = System.currentTimeMillis() / 1000L;
        boolean isExpired = warranty.getEnd_date() > 0 && warranty.getEnd_date() < now;
        boolean expiringSoon = !isExpired && warranty.getEnd_date() > 0
                && (warranty.getEnd_date() - now) <= 7 * 24 * 3600; // trong vòng 7 ngày

        if (isExpired) {
            holder.tvStatus.setText("Hết hạn");
            holder.tvStatus.setBackgroundColor(Color.parseColor("#F44336"));
        } else if (expiringSoon) {
            holder.tvStatus.setText("Sắp hết hạn");
            holder.tvStatus.setBackgroundColor(Color.parseColor("#FF9800"));
        } else {
            holder.tvStatus.setText("Còn hạn");
            holder.tvStatus.setBackgroundColor(Color.parseColor("#4CAF50"));
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null)
                listener.onItemClick(warranty);
        });
    }

    @Override
    public int getItemCount() {
        return warranties.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvProductName, tvDescription, tvDateRange, tvStatus;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvProductName = itemView.findViewById(R.id.tvProductName);
            tvDescription = itemView.findViewById(R.id.tvWarrantyDescription);
            tvDateRange = itemView.findViewById(R.id.tvDateRange);
            tvStatus = itemView.findViewById(R.id.tvWarrantyStatus);
        }
    }
}
