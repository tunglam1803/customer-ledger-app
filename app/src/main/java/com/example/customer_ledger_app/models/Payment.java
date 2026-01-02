package com.example.customer_ledger_app.models;

public class Payment {
    private String id;
    private String customerId;
    private long amount;
    private long paidDate;
    private String note;
    private String user_id;

    public Payment() {}

    public Payment(String id, String customerId, long amount, String note) {
        this.id = id;
        this.customerId = customerId;
        this.amount = amount;
        this.paidDate = System.currentTimeMillis()/1000;
        this.note = note;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }

    public long getAmount() { return amount; }
    public void setAmount(long amount) { this.amount = amount; }

    public long getPaidDate() { return paidDate; }
    public void setPaidDate(long paidDate) { this.paidDate = paidDate; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public String getUser_id() { return user_id; }
    public void setUser_id(String user_id) { this.user_id = user_id; }
}
