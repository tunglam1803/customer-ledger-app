package com.example.customer_ledger_app.adapters;

import android.annotation.SuppressLint;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.models.Payment;
import com.example.customer_ledger_app.models.Customer;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class PaymentAdapter extends RecyclerView.Adapter<PaymentAdapter.PaymentViewHolder> {
    private List<Payment> payments;
    private OnPaymentDeleteListener deleteListener;
    private Map<String, Customer> customerMap;
    private OnPaymentClickListener clickListener;

    public interface OnPaymentClickListener {
        void onPaymentClick(Payment payment, Customer customer);
    }

    public interface OnPaymentDeleteListener {
        void onPaymentDelete(Payment payment);
    }

    public PaymentAdapter(List<Payment> payments, Map<String, Customer> customerMap, OnPaymentDeleteListener deleteListener, OnPaymentClickListener clickListener) {
        this.payments = payments;
        this.customerMap = customerMap;
        this.deleteListener = deleteListener;
        this.clickListener = clickListener;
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
        // Hiển thị số tiền
        holder.tvPaymentAmount.setText(formatCurrency(payment.getAmount()));
        // Hiển thị ngày thanh toán
        holder.tvPaymentDate.setText(formatDate(payment.getPaidDate()));
        // Chỉ hiển thị 1 dòng note ngắn gọn (ưu tiên note, nếu không có thì ẩn)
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
        // Không hiển thị tvPaymentNote ở ngoài list nữa
        holder.tvPaymentNote.setVisibility(View.GONE);
        // Khi click vào item, gọi callback để hiện chi tiết phiếu thanh toán
        holder.itemView.setOnClickListener(v -> {
            if (clickListener != null) clickListener.onPaymentClick(payment, null);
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

    @SuppressLint("DefaultLocale")
    private String formatCurrency(long amount) {
        return String.format("%,dđ", amount);
    }
    private String formatDate(long timestamp) {
        if (timestamp == 0) return "";
        Date date = new Date(timestamp * 1000);
        return new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(date);
    }
}
