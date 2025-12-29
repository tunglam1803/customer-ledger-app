package com.example.customer_ledger_app.models;

import java.io.Serializable;

public class Debt implements Serializable {
    public String id;
    public String customerId;
    public String user_id;
    public long amount;
    public String description;
    public long dueDate;           // ← Đổi tên: dueDateMilis → dueDate
    public String status;          // ← Thêm: status (unpaid/paid)
    public long paid_amount;       // ← Thêm: paid_amount
    public long createdAt;

    public Debt() {
        this.status = "unpaid";
        this.paid_amount = 0;
    }

    public Debt(String id, String customerId, long amount, String description, long dueDate) {
        this.id = id;
        this.customerId = customerId;
        this.amount = amount;
        this.description = description;
        this.dueDate = dueDate;
        this.status = "unpaid";
        this.paid_amount = 0;
        this.createdAt = System.currentTimeMillis();
    }

    // Getters & Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }

    public String getUser_id() { return user_id; }
    public void setUser_id(String user_id) { this.user_id = user_id; }

    public long getAmount() { return amount; }
    public void setAmount(long amount) { this.amount = amount; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public long getDueDate() { return dueDate; }
    public void setDueDate(long dueDate) { this.dueDate = dueDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public long getPaid_amount() { return paid_amount; }
    public void setPaid_amount(long paid_amount) { this.paid_amount = paid_amount; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
}