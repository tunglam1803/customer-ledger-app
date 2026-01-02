package com.example.customer_ledger_app.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.models.Debt;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ReminderAdapter extends RecyclerView.Adapter<ReminderAdapter.ViewHolder> {
    private List<Debt> reminders;
    private java.util.Map<String, String> customerNameMap;
    private OnReminderActionListener listener;

    public interface OnReminderActionListener {
        void onPayNow(Debt debt);
        void onViewDetail(Debt debt);
    }

    public ReminderAdapter(List<Debt> reminders, java.util.Map<String, String> customerNameMap, OnReminderActionListener listener) {
        this.reminders = reminders;
        this.customerNameMap = customerNameMap;
        this.listener = listener;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        return new ViewHolder(
                LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.item_reminder, parent, false)
        );
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        Debt debt = reminders.get(position);
        String customerId = debt.getCustomer_id();
        String customerName = customerNameMap != null && customerNameMap.containsKey(customerId)
            ? customerNameMap.get(customerId)
            : ("Khách hàng #" + customerId.substring(0, 4));
        holder.tvCustomerName.setText(customerName);
        holder.tvDebtAmount.setText(formatCurrency(debt.getAmount()));
        holder.tvDueDate.setText(formatDate(debt.getDue_date()));

        // Phân loại trạng thái nợ: overdue/upcoming, hiển thị chữ rõ ràng
        long nowSeconds = System.currentTimeMillis() / 1000L;
        long daysRemaining = (debt.getDue_date() - nowSeconds) / 86400;
        if (debt.getDue_date() < nowSeconds) {
            holder.tvStatus.setText("🔴 Quá Hạn");
            holder.badgeStatus.setBackgroundResource(R.drawable.badge_overdue);
            holder.tvDaysRemaining.setText(Math.abs(daysRemaining) + " ngày quá hạn");
        } else {
            holder.tvStatus.setText("🟡 Sắp Đến");
            holder.badgeStatus.setBackgroundResource(R.drawable.badge_upcoming);
            holder.tvDaysRemaining.setText(daysRemaining + " ngày nữa");
        }

        holder.btnPayNow.setOnClickListener(v -> listener.onPayNow(debt));
        holder.btnViewDetail.setOnClickListener(v -> listener.onViewDetail(debt));
    }

    @Override
    public int getItemCount() {
        return reminders.size();
    }

    private String formatCurrency(long amount) {
        return String.format(Locale.getDefault(), "%,d VNĐ", amount);
    }

    private String formatDate(long timestamp) {
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        return sdf.format(new Date(timestamp * 1000L));
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvCustomerName, tvCustomerPhone, tvStatus, tvDebtAmount, tvDueDate, tvDaysRemaining;
        LinearLayout badgeStatus;
        Button btnPayNow, btnViewDetail;

        public ViewHolder(android.view.View itemView) {
            super(itemView);
            tvCustomerName = itemView.findViewById(R.id.tvCustomerName);
            tvCustomerPhone = itemView.findViewById(R.id.tvCustomerPhone);
            tvStatus = itemView.findViewById(R.id.tvStatus);
            badgeStatus = itemView.findViewById(R.id.badgeStatus);
            tvDebtAmount = itemView.findViewById(R.id.tvDebtAmount);
            tvDueDate = itemView.findViewById(R.id.tvDueDate);
            tvDaysRemaining = itemView.findViewById(R.id.tvDaysRemaining);
            btnPayNow = itemView.findViewById(R.id.btnPayNow);
            btnViewDetail = itemView.findViewById(R.id.btnViewDetail);
        }
    }
}