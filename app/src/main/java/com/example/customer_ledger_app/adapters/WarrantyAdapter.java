package com.example.customer_ledger_app.adapters;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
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
        this.warranties = new java.util.ArrayList<>(warranties != null ? warranties : new java.util.ArrayList<>());
        this.listener = listener;
    }

    public void updateData(List<Warranty> newWarranties) {
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return warranties.size();
            }

            @Override
            public int getNewListSize() {
                return newWarranties.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                return warranties.get(oldItemPosition).getId() != null
                        && warranties.get(oldItemPosition).getId().equals(newWarranties.get(newItemPosition).getId());
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                Warranty oldW = warranties.get(oldItemPosition);
                Warranty newW = newWarranties.get(newItemPosition);
                return oldW.getStart_date() == newW.getStart_date() && oldW.getEnd_date() == newW.getEnd_date() &&
                        (oldW.getStatus() != null ? oldW.getStatus().equals(newW.getStatus())
                                : newW.getStatus() == null);
            }
        });
        this.warranties.clear();
        this.warranties.addAll(newWarranties);
        diffResult.dispatchUpdatesTo(this);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_warranty, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Warranty warranty = warranties.get(position);
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        android.content.Context context = holder.itemView.getContext();

        holder.tvProductName.setText(warranty.getProduct_name() != null ? warranty.getProduct_name() : "");
        holder.tvDescription.setText(warranty.getDescription() != null ? warranty.getDescription() : "");

        String startDate = warranty.getStart_date() > 0 ? sdf.format(new Date(warranty.getStart_date() * 1000L))
                : context.getString(R.string.dash);
        String endDate = warranty.getEnd_date() > 0 ? sdf.format(new Date(warranty.getEnd_date() * 1000L))
                : context.getString(R.string.dash);
        holder.tvDateRange.setText(String.format(Locale.getDefault(), "%s  →  %s", startDate, endDate));

        // Tự tính trạng thái theo ngày hiện tại
        long now = System.currentTimeMillis() / 1000L;
        boolean isExpired = warranty.getEnd_date() > 0 && warranty.getEnd_date() < now;
        boolean expiringSoon = !isExpired && warranty.getEnd_date() > 0
                && (warranty.getEnd_date() - now) <= 7 * 24 * 3600; // trong vòng 7 ngày

        if (isExpired) {
            holder.tvStatus.setText(context.getString(R.string.status_expired));
            holder.tvStatus.setBackgroundColor(Color.parseColor("#F44336"));
        } else if (expiringSoon) {
            holder.tvStatus.setText(context.getString(R.string.status_expiring_soon));
            holder.tvStatus.setBackgroundColor(Color.parseColor("#FF9800"));
        } else {
            holder.tvStatus.setText(context.getString(R.string.status_active));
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
