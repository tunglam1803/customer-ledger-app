package com.example.customer_ledger_app.adapters;

import android.annotation.SuppressLint;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.models.Customer;

import java.util.List;
import java.util.Map;

public class CustomerAdapter extends RecyclerView.Adapter<CustomerAdapter.ViewHolder> {
    private final List<Customer> customers;
    private final Map<String, Long> totalDebtMap;
    private final Map<String, Long> totalPaidMap;
    private final OnCustomerClickListener listener;
    private final OnCustomerDeleteListener deleteListener;

    public interface OnCustomerClickListener {
        void onCustomerClick(Customer customer);
    }
    public interface OnCustomerDeleteListener {
        void onCustomerDelete(Customer customer);
    }

    public CustomerAdapter(List<Customer> customers, Map<String, Long> totalDebtMap, Map<String, Long> totalPaidMap, OnCustomerClickListener listener, OnCustomerDeleteListener deleteListener) {
        this.customers = customers;
        this.totalDebtMap = totalDebtMap;
        this.totalPaidMap = totalPaidMap;
        this.listener = listener;
        this.deleteListener = deleteListener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        return new ViewHolder(
                LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.item_customer, parent, false)
        );
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        Customer customer = customers.get(position);
        if (holder.imgAvatar != null) {
            if (customer.getAvatar() != null && !customer.getAvatar().isEmpty()) {
                Glide.with(holder.imgAvatar.getContext())
                        .load(customer.getAvatar())
                        .placeholder(R.drawable.ic_person)
                        .error(R.drawable.ic_person)
                        .into(holder.imgAvatar);
                holder.imgAvatar.setTag(customer.getAvatar());
            } else {
                holder.imgAvatar.setImageResource(R.drawable.ic_person);
                holder.imgAvatar.setTag("");
            }
        }
        holder.tvName.setText(customer.getName());
        holder.tvPhone.setText(customer.getPhone());

        String customerId = customer.getId();
        long totalDebt = totalDebtMap != null && totalDebtMap.containsKey(customerId) ? totalDebtMap.get(customerId) : 0;
        long totalPaid = totalPaidMap != null && totalPaidMap.containsKey(customerId) ? totalPaidMap.get(customerId) : 0;
        long remaining = totalDebt - totalPaid;
        Log.d("CustomerAdapter", "customerId=" + customerId + ", totalDebt=" + totalDebt + ", totalPaid=" + totalPaid + ", remaining=" + remaining);
        holder.tvRemaining.setText(formatCurrency(remaining));
        holder.itemView.setOnClickListener(v -> listener.onCustomerClick(customer));
        holder.btnDeleteCustomer.setOnClickListener(v -> {
            if (deleteListener != null) deleteListener.onCustomerDelete(customer);
        });
    }

    @Override
    public int getItemCount() {
        return customers.size();
    }

    @SuppressLint("DefaultLocale")
    private String formatCurrency(long amount) {
        return String.format("%,dđ", amount);
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvPhone, tvRemaining;
        ImageView imgAvatar;
        ImageButton btnDeleteCustomer;

        public ViewHolder(View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvName);
            tvPhone = itemView.findViewById(R.id.tvPhone);
            tvRemaining = itemView.findViewById(R.id.tvRemaining);
            imgAvatar = itemView.findViewById(R.id.imgAvatar);
            btnDeleteCustomer = itemView.findViewById(R.id.btnDeleteCustomer);
        }
    }
}
