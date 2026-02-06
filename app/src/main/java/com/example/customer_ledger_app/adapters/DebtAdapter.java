package com.example.customer_ledger_app.adapters;

import android.view.LayoutInflater;
import android.view.View;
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
    private final List<Debt> debts;
    private final OnDebtClickListener listener;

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
        // Tiêu đề: "Phiếu nợ" + mô tả (nếu có). Nếu quá dài thì rút gọn với '...'
        String desc = debt.getDescription();
        String shortDesc = "";
        if (desc != null && !desc.isEmpty()) {
            int max = 40; // giới hạn ký tự
            shortDesc = desc.length() > max ? desc.substring(0, max).trim() + "..." : desc;
        }
        String title = "Phiếu nợ" + (!shortDesc.isEmpty() ? ": " + shortDesc : "");
        holder.tvDescription.setText(title);

        holder.tvAmount.setText(formatCurrency(debt.getAmount()));
        holder.tvCreatedDate.setText(formatDate(debt.getCreated_at()));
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
        return sdf.format(new Date(timestamp * 1000L));
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDescription, tvAmount, tvCreatedDate, tvStatus;

        public ViewHolder(View itemView) {
            super(itemView);
            tvDescription = itemView.findViewById(R.id.tvDescription);  // ← Uncomment
            tvAmount = itemView.findViewById(R.id.tvAmount);            // ← Uncomment
            tvCreatedDate = itemView.findViewById(R.id.tvCreatedDate);
            tvStatus = itemView.findViewById(R.id.tvStatus);
        }
    }
}