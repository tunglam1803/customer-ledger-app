package com.example.customer_ledger_app.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.models.Debt;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class DebtAdapter extends RecyclerView.Adapter<DebtAdapter.ViewHolder> {
    private List<Debt> debts;
    private OnDebtClickListener listener;

    public interface OnDebtClickListener {
        void onDebtClick(Debt debt);
    }

    public DebtAdapter(List<Debt> debts, OnDebtClickListener listener) {
        this.debts = debts;
        this.listener = listener;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        return new ViewHolder(
                LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.item_debt, parent, false)
        );
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        Debt debt = debts.get(position);
        holder.tvDescription.setText(debt.getDescription());
        holder.tvAmount.setText(formatCurrency(debt.getAmount()));
        holder.tvDueDate.setText(formatDate(debt.getDueDate()));
        holder.tvStatus.setText(debt.getStatus() != null && debt.getStatus().equals("paid") ? "✅ Đã thanh toán" : "⏳ Chưa thanh toán");

        holder.itemView.setOnClickListener(v -> listener.onDebtClick(debt));
    }

    @Override
    public int getItemCount() {
        return debts.size();
    }

    private String formatCurrency(long amount) {
        return String.format(Locale.getDefault(), "%,d VNĐ", amount);
    }

    private String formatDate(long timestamp) {
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        return sdf.format(new Date(timestamp));
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDescription, tvAmount, tvDueDate, tvStatus;

        public ViewHolder(android.view.View itemView) {
            super(itemView);
            tvDescription = itemView.findViewById(R.id.tvDescription);  // ← Uncomment
            tvAmount = itemView.findViewById(R.id.tvAmount);            // ← Uncomment
            tvDueDate = itemView.findViewById(R.id.tvDueDate);
            tvStatus = itemView.findViewById(R.id.tvStatus);
        }
    }
}