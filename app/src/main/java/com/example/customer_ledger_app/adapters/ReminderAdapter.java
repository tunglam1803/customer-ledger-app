package com.example.customer_ledger_app.adapters;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.ToastUtils;
import com.example.customer_ledger_app.fragment.RemindersFragment;
import com.example.customer_ledger_app.models.Debt;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ReminderAdapter extends RecyclerView.Adapter<ReminderAdapter.ViewHolder> {
    private List<Debt> reminders;
    private Map<String, String> customerNameMap;
    private OnReminderActionListener listener;

    public interface OnReminderActionListener {
        void onPayNow(Debt debt);
        void onViewDetail(Debt debt);
    }

    public ReminderAdapter(List<Debt> reminders, Map<String, String> customerNameMap, OnReminderActionListener listener) {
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
    @SuppressLint({"SimpleDateFormat", "SetTextI18n"})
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
        holder.btnViewDetail.setOnClickListener(v -> {
            AlertDialog.Builder builder = new AlertDialog.Builder(holder.itemView.getContext());
            builder.setTitle("Chi tiết phiếu nợ");
            LayoutInflater inflater = LayoutInflater.from(holder.itemView.getContext());
            View dialogView = inflater.inflate(R.layout.dialog_reminder_detail, null);
            final EditText etAmount = dialogView.findViewById(R.id.etAmount);
            final EditText etDesc = dialogView.findViewById(R.id.etDesc);
            final EditText etDueDate = dialogView.findViewById(R.id.etDueDate);
            etAmount.setText(String.format(Locale.getDefault(), "%,d", debt.getAmount()).replace(',', '.'));
            etDesc.setText(debt.getDescription());
            etAmount.setEnabled(false);
            etDesc.setEnabled(false);
            final long[] dueDateSeconds = {debt.getDue_date()};
            if (debt.getDue_date() > 0) {
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
                etDueDate.setText(sdf.format(new Date(debt.getDue_date() * 1000L)));
            }
            etDueDate.setOnClickListener(view -> {
                Calendar calendar = Calendar.getInstance();
                if (dueDateSeconds[0] > 0) calendar.setTimeInMillis(dueDateSeconds[0] * 1000L);
                new DatePickerDialog(holder.itemView.getContext(), (datePicker, year, month, dayOfMonth) -> {
                    calendar.set(year, month, dayOfMonth, 0, 0, 0);
                    calendar.set(Calendar.MILLISECOND, 0);
                    long millis = calendar.getTimeInMillis();
                    dueDateSeconds[0] = millis / 1000L;
                    SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
                    etDueDate.setText(sdf.format(calendar.getTime()));
                }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show();
            });
            builder.setView(dialogView);
            builder.setPositiveButton("Sửa ngày hạn", (dialog, which) -> {
                long newDueDate = dueDateSeconds[0];
                FirebaseFirestore.getInstance().collection("debts")
                        .document(debt.getId())
                        .update("due_date", newDueDate, "updated_at", System.currentTimeMillis()/1000)
                        .addOnSuccessListener(aVoid -> {
                            ToastUtils.showShort(holder.itemView.getContext(), "Đã cập nhật ngày hạn");
                            // Gọi cập nhật lại danh sách reminders nếu context là RemindersFragment
                            Activity activity = (Activity) holder.itemView.getContext();
                            if (activity instanceof FragmentActivity) {
                                FragmentManager fm = ((FragmentActivity) activity).getSupportFragmentManager();
                                List<Fragment> fragments = fm.getFragments();
                                for (Fragment f : fragments) {
                                    if (f instanceof RemindersFragment) {
                                        ((RemindersFragment) f).reloadRemindersFromAdapter();
                                    }
                                }
                            }
                        })
                        .addOnFailureListener(e -> {
                            ToastUtils.showShort(holder.itemView.getContext(), "Lỗi cập nhật: " + e.getMessage());
                        });
            });
            builder.setNegativeButton("Đóng", null);
            builder.show();
        });
    }

    @Override
    public int getItemCount() {
        return reminders.size();
    }

    private String formatCurrency(long amount) {
        return String.format(Locale.getDefault(), "%,dđ", amount);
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