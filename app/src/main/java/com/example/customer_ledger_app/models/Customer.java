package com.example.customer_ledger_app.models;

import java.io.Serializable;

public class Customer implements Serializable {
    public String id;
    public String user_id;
    public String name;
    public String phone;
    public String address;
    public Long total_debt;
    public Long total_paid;
    public String description;
    public Long created_at;
    public Long updated_at;

    // Constructors
    public Customer() {
        this.total_debt = 0L;
        this.total_paid = 0L;
    }

    public Customer(String name, String phone, String address) {
        this.name = name;
        this.phone = phone;
        this.address = address;
        this.total_debt = 0L;
        this.total_paid = 0L;
    }

    public Customer(String id, String user_id, String name, String phone, String address, Long total_debt, Long total_paid, String description, Long created_at, Long updated_at) {
        this.id = id;
        this.user_id = user_id;
        this.name = name;
        this.phone = phone;
        this.address = address;
        this.total_debt = total_debt;
        this.total_paid = total_paid;
        this.description = description;
        this.created_at = created_at;
        this.updated_at = updated_at;
    }

    // Getters & Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUser_id() { return user_id; }
    public void setUser_id(String user_id) { this.user_id = user_id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPhone() { return phone; }

    public void setPhone(String phone) { this.phone = phone; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public Long getTotal_debt() { return total_debt; }
    public void setTotal_debt(Long total_debt) { this.total_debt = total_debt; }

    public Long getTotal_paid() { return total_paid; }
    public void setTotal_paid(Long total_paid) { this.total_paid = total_paid; }

    public Long getCreated_at() {
        return created_at;
    }

    public void setCreated_at(Long created_at) {
        this.created_at = created_at;
    }

    public Long getUpdated_at() {
        return updated_at;
    }

    public void setUpdated_at(Long updated_at) {
        this.updated_at = updated_at;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}