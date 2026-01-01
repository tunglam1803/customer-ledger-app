package com.example.customer_ledger_app.models;

public class Payment {
    private String id;
    private String customerId;
    private long amount;
    private long paidDate;

    public Payment() {}

    public Payment(String id, String customerId, long amount) {
        this.id = id;
        this.customerId = customerId;
        this.amount = amount;
        this.paidDate = System.currentTimeMillis();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }

    public long getAmount() { return amount; }
    public void setAmount(long amount) { this.amount = amount; }

    public long getPaidDate() { return paidDate; }
    public void setPaidDate(long paidDate) { this.paidDate = paidDate; }
}
