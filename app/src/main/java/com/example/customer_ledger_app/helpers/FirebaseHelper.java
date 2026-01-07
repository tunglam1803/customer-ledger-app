package com.example.customer_ledger_app.helpers;

import android.util.Log;

import com.example.customer_ledger_app.models.Payment;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.example.customer_ledger_app.models.Debt;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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
    // Thêm customer, trả về customerId
    public void addCustomer(String name, String phone, String address, String description, String avatar,
                           OnAddCustomerIdListener listener, OnFailureListener failureListener) {
        Map<String, Object> customer = new HashMap<>();
        customer.put("user_id", userId);
        customer.put("name", name);
        customer.put("phone", phone);
        customer.put("address", address);
        customer.put("created_at", System.currentTimeMillis()/1000);
        customer.put("updated_at", System.currentTimeMillis()/1000);
        customer.put("description", description);
        customer.put("avatar", avatar);

        db.collection("customers")
                .add(customer)
                .addOnSuccessListener(docRef -> {
                    Log.d(TAG, "✅ Customer added: " + docRef.getId());
                    if (listener != null) listener.onSuccess(docRef.getId());
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "❌ Error: " + e.getMessage());
                    if (failureListener != null) failureListener.onFailure(e.getMessage());
                });
    }
    public interface OnAddCustomerIdListener {
        void onSuccess(String customerId);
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
        debtMap.put("customer_id", debt.getCustomer_id());
        debtMap.put("user_id", userId);
        debtMap.put("amount", debt.getAmount());
        debtMap.put("description", debt.getDescription());
        debtMap.put("due_date", debt.getDue_date());
        debtMap.put("status", "unpaid");
        debtMap.put("created_at", System.currentTimeMillis()/1000);
        debtMap.put("updated_at", System.currentTimeMillis()/1000);
        debtMap.put("imageUrl", debt.getImageUrl());

        db.collection("debts")
                .add(debtMap)
                .addOnSuccessListener(docRef -> {
                    Log.d(TAG, "Debt added: " + docRef.getId());
                    if (listener != null) listener.onSuccess();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error: " + e.getMessage());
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
                    Log.d(TAG, "Fetched " + querySnapshot.size() + " debts");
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
        // Xóa tất cả debts liên quan
        db.collection("debts")
                .whereEqualTo("customer_id", customerId)
                .whereEqualTo("user_id", userId)
                .get()
                .addOnSuccessListener(debtsSnapshot -> {
                    if (debtsSnapshot != null && !debtsSnapshot.isEmpty()) {
                        for (DocumentSnapshot doc : debtsSnapshot.getDocuments()) {
                            doc.getReference().delete();
                        }
                    }
                    // Xóa tất cả payments liên quan
                    db.collection("payments")
                            .whereEqualTo("customerId", customerId)
                            .whereEqualTo("user_id", userId)
                            .get()
                            .addOnSuccessListener(paymentsSnapshot -> {
                                if (paymentsSnapshot != null && !paymentsSnapshot.isEmpty()) {
                                    for (DocumentSnapshot doc : paymentsSnapshot.getDocuments()) {
                                        doc.getReference().delete();
                                    }
                                }
                                // Xóa customer cuối cùng
                                db.collection("customers")
                                        .document(customerId)
                                        .delete()
                                        .addOnSuccessListener(aVoid -> {
                                            Log.d(TAG, "✅ Customer and related debts/payments deleted: " + customerId);
                                            if (listener != null) listener.onSuccess();
                                        })
                                        .addOnFailureListener(e -> {
                                            if (failureListener != null) failureListener.onFailure(e.getMessage());
                                        });
                            })
                            .addOnFailureListener(e -> {
                                if (failureListener != null) failureListener.onFailure(e.getMessage());
                            });
                })
                .addOnFailureListener(e -> {
                    if (failureListener != null) failureListener.onFailure(e.getMessage());
                });
    }

    public void getAllDebts(OnGetDebtsListener listener,
                            OnFailureListener failureListener) {
        db.collection("debts")
                .whereEqualTo("user_id", userId)
                // KHÔNG filter status, lấy tất cả các khoản nợ của user
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    Log.d(TAG, "✅ Fetched " + querySnapshot.size() + " debts (all status)");
                    if (listener != null) listener.onSuccess(querySnapshot);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "❌ Error: " + e.getMessage());
                    if (failureListener != null) failureListener.onFailure(e.getMessage());
                });
    }

    // ========== GET PAYMENTS ========== 
    public void getAllPayments(OnGetPaymentsListener listener, OnFailureListener failureListener) {
        db.collection("payments")
                .whereEqualTo("user_id", userId)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    Log.d(TAG, "✅ Fetched " + querySnapshot.size() + " payments");
                    if (listener != null) listener.onSuccess(querySnapshot);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "❌ Error: " + e.getMessage());
                    if (failureListener != null) failureListener.onFailure(e.getMessage());
                });
    }

    public void addPayment(Payment payment, OnSuccessListener listener, OnFailureListener failureListener) {
        Map<String, Object> paymentMap = new HashMap<>();
        paymentMap.put("customerId", payment.getCustomerId());
        paymentMap.put("amount", payment.getAmount());
        paymentMap.put("debtId", payment.getDebtId());
        paymentMap.put("paidDate", payment.getPaidDate());
        paymentMap.put("note", payment.getNote());
        paymentMap.put("user_id", userId);
        db.collection("payments")
                .add(paymentMap)
                .addOnSuccessListener(docRef -> {
                    Log.d(TAG, "✅ Payment added: " + docRef.getId());
                    // Sau khi thêm payment, kiểm tra các debts của customer theo FIFO
                    db.collection("debts")
                        .whereEqualTo("customer_id", payment.getCustomerId())
                        .whereEqualTo("user_id", userId)
                        .get()
                        .addOnSuccessListener(debtsSnapshot -> {
                            if (debtsSnapshot != null && !debtsSnapshot.isEmpty()) {
                                // Lấy tất cả payments của customer này
                                db.collection("payments")
                                    .whereEqualTo("customerId", payment.getCustomerId())
                                    .whereEqualTo("user_id", userId)
                                    .get()
                                    .addOnSuccessListener(paymentsSnapshot -> {
                                        // Tính tổng số tiền đã trả
                                        long totalPaid = 0;
                                        if (paymentsSnapshot != null) {
                                            for (DocumentSnapshot payDoc : paymentsSnapshot.getDocuments()) {
                                                Payment pay = payDoc.toObject(Payment.class);
                                                if (pay != null) totalPaid += pay.getAmount();
                                            }
                                        }
                                        // Sắp xếp debts theo ngày tạo (giả sử có trường createdDate, nếu không thì theo thứ tự trả về)
                                        List<DocumentSnapshot> debtDocs = new ArrayList<>();
                                        for (DocumentSnapshot doc : debtsSnapshot.getDocuments()) {
                                            Debt debt = doc.toObject(Debt.class);
                                            if (debt != null && !"paid".equals(debt.getStatus())) {
                                                debtDocs.add(doc);
                                            }
                                        }
                                        // Optional: sort by createdDate if available
                                        // debtDocs.sort(Comparator.comparing(doc -> doc.getDate("createdDate")));
                                        for (DocumentSnapshot debtDoc : debtDocs) {
                                            Debt debt = debtDoc.toObject(Debt.class);
                                            if (debt == null) continue;
                                            if (totalPaid >= debt.getAmount()) {
                                                if (!"paid".equals(debt.getStatus())) {
                                                    debtDoc.getReference().update("status", "paid");
                                                }
                                                totalPaid -= debt.getAmount();
                                            } else {
                                                // Chưa đủ tiền để trả hết debt này
                                                break;
                                            }
                                        }
                                    });
                            }
                        });
                    if (listener != null) listener.onSuccess();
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

    public interface OnGetPaymentsListener {
        void onSuccess(QuerySnapshot querySnapshot);
    }
}