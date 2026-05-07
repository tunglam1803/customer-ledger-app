package com.example.customer_ledger_app.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.models.Debt;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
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
        this.debts = new ArrayList<>(debts != null ? debts : new ArrayList<>());
        this.listener = listener;
    }

    public void updateData(List<Debt> newDebts) {
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return debts.size();
            }

            @Override
            public int getNewListSize() {
                return newDebts.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                return debts.get(oldItemPosition).getId() != null
                        && debts.get(oldItemPosition).getId().equals(newDebts.get(newItemPosition).getId());
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                Debt oldD = debts.get(oldItemPosition);
                Debt newD = newDebts.get(newItemPosition);
                return oldD.getAmount() == newD.getAmount() && oldD.getCreated_at() == newD.getCreated_at()
                        && (oldD.getStatus() != null ? oldD.getStatus().equals(newD.getStatus())
                                : newD.getStatus() == null);
            }
        });
        this.debts.clear();
        this.debts.addAll(newDebts);
        diffResult.dispatchUpdatesTo(this);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        return new ViewHolder(
                LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.item_debt, parent, false));
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        Debt debt = debts.get(position);
        String desc = debt.getDescription();
        String shortDesc = "";
        if (desc != null && !desc.isEmpty()) {
            int max = 40;
            shortDesc = desc.length() > max ? desc.substring(0, max).trim() + "..." : desc;
        }
        Context context = holder.itemView.getContext();
        String title = context.getString(R.string.debt_receipt) + (!shortDesc.isEmpty() ? ": " + shortDesc : "");
        holder.tvDescription.setText(title);

        holder.tvAmount.setText(formatCurrency(debt.getAmount()));
        holder.tvCreatedDate.setText(formatDate(debt.getCreated_at()));
        holder.tvStatus.setText(
                debt.getStatus() != null && debt.getStatus().equals("paid") ? context.getString(R.string.status_paid)
                        : context.getString(R.string.status_unpaid));

        holder.itemView.setOnClickListener(v -> listener.onDebtClick(debt));
    }

    @Override
    public int getItemCount() {
        return debts.size();
    }

    private String formatCurrency(long amount) {
        return String.format(Locale.getDefault(), "%,dđ", amount);
    }

    private String formatDate(long timestamp) {
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        return sdf.format(new Date(timestamp * 1000L));
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDescription, tvAmount, tvCreatedDate, tvStatus;

        public ViewHolder(View itemView) {
            super(itemView);
            tvDescription = itemView.findViewById(R.id.tvDescription);
            tvAmount = itemView.findViewById(R.id.tvAmount);
            tvCreatedDate = itemView.findViewById(R.id.tvCreatedDate);
            tvStatus = itemView.findViewById(R.id.tvStatus);
        }
    }
}