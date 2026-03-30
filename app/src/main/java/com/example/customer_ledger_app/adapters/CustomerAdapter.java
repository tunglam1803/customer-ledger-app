package com.example.customer_ledger_app.adapters;

import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.models.Customer;

import java.util.List;
import java.util.Locale;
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

    public CustomerAdapter(List<Customer> customers, Map<String, Long> totalDebtMap, Map<String, Long> totalPaidMap,
            OnCustomerClickListener listener, OnCustomerDeleteListener deleteListener) {
        this.customers = new java.util.ArrayList<>(customers != null ? customers : new java.util.ArrayList<>());
        this.totalDebtMap = totalDebtMap != null ? new java.util.HashMap<>(totalDebtMap) : new java.util.HashMap<>();
        this.totalPaidMap = totalPaidMap != null ? new java.util.HashMap<>(totalPaidMap) : new java.util.HashMap<>();
        this.listener = listener;
        this.deleteListener = deleteListener;
    }

    public void updateData(List<Customer> newCustomers, Map<String, Long> newTotalDebtMap,
            Map<String, Long> newTotalPaidMap) {
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return customers.size();
            }

            @Override
            public int getNewListSize() {
                return newCustomers.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                String oldId = customers.get(oldItemPosition).getId();
                String newId = newCustomers.get(newItemPosition).getId();
                return oldId != null && oldId.equals(newId);
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                Customer oldC = customers.get(oldItemPosition);
                Customer newC = newCustomers.get(newItemPosition);

                String oname = oldC.getName() != null ? oldC.getName() : "";
                String nname = newC.getName() != null ? newC.getName() : "";
                String ophone = oldC.getPhone() != null ? oldC.getPhone() : "";
                String nphone = newC.getPhone() != null ? newC.getPhone() : "";

                long odebt = totalDebtMap != null && totalDebtMap.containsKey(oldC.getId())
                        ? totalDebtMap.get(oldC.getId())
                        : 0L;
                long ndebt = newTotalDebtMap != null && newTotalDebtMap.containsKey(newC.getId())
                        ? newTotalDebtMap.get(newC.getId())
                        : 0L;
                long opaid = totalPaidMap != null && totalPaidMap.containsKey(oldC.getId())
                        ? totalPaidMap.get(oldC.getId())
                        : 0L;
                long npaid = newTotalPaidMap != null && newTotalPaidMap.containsKey(newC.getId())
                        ? newTotalPaidMap.get(newC.getId())
                        : 0L;

                return oname.equals(nname) && ophone.equals(nphone) && odebt == ndebt && opaid == npaid;

            }
        });
        this.customers.clear();
        this.customers.addAll(newCustomers);
        if (this.totalDebtMap != null) {
            this.totalDebtMap.clear();
            if (newTotalDebtMap != null)
                this.totalDebtMap.putAll(newTotalDebtMap);
        }
        if (this.totalPaidMap != null) {
            this.totalPaidMap.clear();
            if (newTotalPaidMap != null)
                this.totalPaidMap.putAll(newTotalPaidMap);
        }
        diffResult.dispatchUpdatesTo(this);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        return new ViewHolder(
                LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.item_customer, parent, false));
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
        long totalDebt = totalDebtMap != null && totalDebtMap.containsKey(customerId) ? totalDebtMap.get(customerId)
                : 0;
        long totalPaid = totalPaidMap != null && totalPaidMap.containsKey(customerId) ? totalPaidMap.get(customerId)
                : 0;
        long remaining = totalDebt - totalPaid;
        holder.tvRemaining.setText(formatCurrency(remaining));
        holder.itemView.setOnClickListener(v -> listener.onCustomerClick(customer));
        holder.btnDeleteCustomer.setOnClickListener(v -> {
            if (deleteListener != null)
                deleteListener.onCustomerDelete(customer);
        });
    }

    @Override
    public int getItemCount() {
        return customers.size();
    }

    private String formatCurrency(long amount) {
        return String.format(Locale.getDefault(), "%,dđ", amount);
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
