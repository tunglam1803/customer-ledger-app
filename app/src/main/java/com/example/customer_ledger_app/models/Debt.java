package com.example.customer_ledger_app.models;

import java.io.Serializable;

public class Debt implements Serializable {
    public String id;
    public String customerId;
    public long amount;
    public long dueDate;
    public String status;
    public long paid_amount;
    public long createdAt;
    public long updatedAt;

    public Debt() {
        this.status = "unpaid";
        this.paid_amount = 0;
    }

    public Debt(String id, String customerId, long amount, long description, long dueDate) {
        this.id = id;
        this.customerId = customerId;
        this.amount = amount;
        this.updatedAt = updatedAt;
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

    public long getAmount() { return amount; }
    public void setAmount(long amount) { this.amount = amount; }

    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }

    public long getDueDate() { return dueDate; }
    public void setDueDate(long dueDate) { this.dueDate = dueDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public long getPaid_amount() { return paid_amount; }
    public void setPaid_amount(long paid_amount) { this.paid_amount = paid_amount; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
}