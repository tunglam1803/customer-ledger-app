package com.example.customer_ledger_app.adapters;

import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.models.Customer;
import com.example.customer_ledger_app.models.Payment;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class PaymentAdapter extends RecyclerView.Adapter<PaymentAdapter.PaymentViewHolder> {
    private final List<Payment> payments;
    private final OnPaymentClickListener clickListener;

    public interface OnPaymentClickListener {
        void onPaymentClick(Payment payment, Customer customer);
    }

    public interface OnPaymentDeleteListener {
        void onPaymentDelete(Payment payment);
    }

    public PaymentAdapter(List<Payment> payments, Map<String, Customer> customerMap,
            OnPaymentDeleteListener deleteListener, OnPaymentClickListener clickListener) {
        this.payments = new ArrayList<>(payments != null ? payments : new ArrayList<>());
        this.clickListener = clickListener;
    }

    public void updateData(List<Payment> newPayments) {
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return payments.size();
            }

            @Override
            public int getNewListSize() {
                return newPayments.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                return payments.get(oldItemPosition).getId() != null
                        && payments.get(oldItemPosition).getId().equals(newPayments.get(newItemPosition).getId());
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                Payment oldP = payments.get(oldItemPosition);
                Payment newP = newPayments.get(newItemPosition);
                return oldP.getAmount() == newP.getAmount() && oldP.getPaidDate() == newP.getPaidDate();
            }
        });
        this.payments.clear();
        this.payments.addAll(newPayments);
        diffResult.dispatchUpdatesTo(this);
    }

    @NonNull
    @Override
    public PaymentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_payment, parent, false);
        return new PaymentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PaymentViewHolder holder, int position) {
        Payment payment = payments.get(position);
        Log.d("PaymentAdapter", "Bind payment: amount=" + payment.getAmount() + ", note=" + payment.getNote());
        holder.tvPaymentAmount.setText(formatCurrency(payment.getAmount()));
        holder.tvPaymentDate.setText(formatDate(payment.getPaidDate()));
        if (payment.getNote() != null && !payment.getNote().isEmpty()) {
            String note = payment.getNote();
            int maxLen = 40;
            if (note.length() > maxLen) {
                note = note.substring(0, maxLen) + "...";
            }
            holder.tvNote.setText(note);
            holder.tvNote.setVisibility(View.VISIBLE);
        } else {
            holder.tvNote.setVisibility(View.GONE);
        }
        holder.tvPaymentNote.setVisibility(View.GONE);
        holder.itemView.setOnClickListener(v -> {
            if (clickListener != null)
                clickListener.onPaymentClick(payment, null);
        });
    }

    @Override
    public int getItemCount() {
        return payments.size();
    }

    public static class PaymentViewHolder extends RecyclerView.ViewHolder {
        TextView tvPaymentAmount, tvPaymentDate, tvPaymentNote, tvNote;

        public PaymentViewHolder(@NonNull View itemView) {
            super(itemView);
            tvPaymentAmount = itemView.findViewById(R.id.tvPaymentAmount);
            tvPaymentDate = itemView.findViewById(R.id.tvPaymentDate);
            tvPaymentNote = itemView.findViewById(R.id.tvPaymentNote);
            tvNote = itemView.findViewById(R.id.tvNote);
        }
    }

    private String formatCurrency(long amount) {
        return String.format(Locale.getDefault(), "%,dđ", amount);
    }

    private String formatDate(long timestamp) {
        if (timestamp == 0)
            return "";
        Date date = new Date(timestamp * 1000);
        return new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(date);
    }
}
