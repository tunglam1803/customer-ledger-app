package com.example.customer_ledger_app.helpers;

import android.util.Log;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.example.customer_ledger_app.models.Debt;

import java.util.HashMap;
import java.util.Map;

public class FirebaseHelper {
    private static final String TAG = "FirebaseHelper";
    private static FirebaseFirestore db = FirebaseFirestore.getInstance();
    private String userId;

    // ========== CONSTRUCTOR ==========
    public FirebaseHelper(String userId) {
        this.userId = userId;
    }

    // ========== ADD CUSTOMER ==========
    public void addCustomer(String name, String phone, String address, Long totalDebt, Long totalPaid, String description,
                            OnSuccessListener listener, OnFailureListener failureListener) {
        Map<String, Object> customer = new HashMap<>();
        customer.put("user_id", userId);
        customer.put("name", name);
        customer.put("phone", phone);
        customer.put("address", address);
        customer.put("total_debt", totalDebt);
        customer.put("total_paid", totalPaid);
        customer.put("description", description);
        customer.put("created_at", System.currentTimeMillis()/1000);
        customer.put("updated_at", System.currentTimeMillis()/1000);

        db.collection("customers")
                .add(customer)
                .addOnSuccessListener(docRef -> {
                    Log.d(TAG, "✅ Customer added: " + docRef.getId());
                    if (listener != null) listener.onSuccess();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "❌ Error: " + e.getMessage());
                    if (failureListener != null) failureListener.onFailure(e.getMessage());
                });
    }

    // ========== GET CUSTOMERS ==========
    public void getCustomers(OnGetCustomersListener listener,
                             OnFailureListener failureListener) {
        db.collection("customers")
                .whereEqualTo("user_id", userId)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    Log.d(TAG, "✅ Fetched " + querySnapshot.size() + " customers");
                    if (listener != null) listener.onSuccess(querySnapshot);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "❌ Error: " + e.getMessage());
                    if (failureListener != null) failureListener.onFailure(e.getMessage());
                });
    }

    // ========== ADD DEBT ==========
    public void addDebt(Debt debt, OnSuccessListener listener, OnFailureListener failureListener) {
        Map<String, Object> debtMap = new HashMap<>();
        debtMap.put("customer_id", debt.customerId);
        debtMap.put("user_id", userId);
        debtMap.put("amount", debt.amount);
        debtMap.put("description", debt.description);
        debtMap.put("due_date", debt.dueDate);
        debtMap.put("status", "unpaid");
        debtMap.put("paid_amount", 0L);
        debtMap.put("created_at", System.currentTimeMillis());

        db.collection("debts")
                .add(debtMap)
                .addOnSuccessListener(docRef -> {
                    Log.d(TAG, "✅ Debt added: " + docRef.getId());
                    if (listener != null) listener.onSuccess();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "❌ Error: " + e.getMessage());
                    if (failureListener != null) failureListener.onFailure(e.getMessage());
                });
    }

    // ========== GET DEBTS ==========
    public void getDebts(String customerId, OnGetDebtsListener listener,
                         OnFailureListener failureListener) {
        db.collection("debts")
                .whereEqualTo("customer_id", customerId)
                .whereEqualTo("user_id", userId)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    Log.d(TAG, "✅ Fetched " + querySnapshot.size() + " debts");
                    if (listener != null) listener.onSuccess(querySnapshot);
                })
                .addOnFailureListener(e -> {
                    if (failureListener != null) failureListener.onFailure(e.getMessage());
                });
    }

    // ========== UPDATE CUSTOMER ==========
    public void updateCustomer(String customerId, Map<String, Object> updates,
                               OnSuccessListener listener, OnFailureListener failureListener) {
        db.collection("customers")
                .document(customerId)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "✅ Customer updated: " + customerId);
                    if (listener != null) listener.onSuccess();
                })
                .addOnFailureListener(e -> {
                    if (failureListener != null) failureListener.onFailure(e.getMessage());
                });
    }

    // ========== DELETE CUSTOMER ==========
    public void deleteCustomer(String customerId, OnSuccessListener listener,
                               OnFailureListener failureListener) {
        db.collection("customers")
                .document(customerId)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "✅ Customer deleted: " + customerId);
                    if (listener != null) listener.onSuccess();
                })
                .addOnFailureListener(e -> {
                    if (failureListener != null) failureListener.onFailure(e.getMessage());
                });
    }

    public void getAllDebts(OnGetDebtsListener listener,
                            OnFailureListener failureListener) {
        db.collection("debts")
                .whereEqualTo("user_id", userId)
                .whereEqualTo("status", "unpaid")  // ← Chỉ lấy nợ chưa thanh toán
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    Log.d(TAG, "✅ Fetched " + querySnapshot.size() + " unpaid debts");
                    if (listener != null) listener.onSuccess(querySnapshot);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "❌ Error: " + e.getMessage());
                    if (failureListener != null) failureListener.onFailure(e.getMessage());
                });
    }

    // ========== INTERFACES ==========
    public interface OnSuccessListener {
        void onSuccess();
    }

    public interface OnFailureListener {
        void onFailure(String error);
    }

    public interface OnGetCustomersListener {
        void onSuccess(QuerySnapshot querySnapshot);
    }

    public interface OnGetDebtsListener {
        void onSuccess(QuerySnapshot querySnapshot);
    }
}