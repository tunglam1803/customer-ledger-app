package com.example.customer_ledger_app.models;

public class Payment {
    private String id;
    private String debtId;
    private long amount;
    private long paidDate;

    public Payment() {}

    public Payment(String id, String debtId, long amount) {
        this.id = id;
        this.debtId = debtId;
        this.amount = amount;
        this.paidDate = System.currentTimeMillis();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getDebtId() { return debtId; }
    public void setDebtId(String debtId) { this.debtId = debtId; }

    public long getAmount() { return amount; }
    public void setAmount(long amount) { this.amount = amount; }

    public long getPaidDate() { return paidDate; }
    public void setPaidDate(long paidDate) { this.paidDate = paidDate; }
}
