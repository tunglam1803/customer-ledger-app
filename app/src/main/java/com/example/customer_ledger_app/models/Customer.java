package com.example.customer_ledger_app.models;

import java.io.Serializable;

public class Customer implements Serializable {
    public String id;
    public String user_id;
    public String name;
    public String phone;
    public String phone2;
    public String address;
    public String description;
    public Long created_at;
    public Long updated_at;

    private String avatar;

    public Customer() {
    }

    public Customer(String name, String phone, String address) {
        this.name = name;
        this.phone = phone;
        this.address = address;
    }

    public Customer(String name, String phone, String phone2, String address) {
        this.name = name;
        this.phone = phone;
        this.phone2 = phone2;
        this.address = address;
    }

    public Customer(String id, String user_id, String name, String phone, String phone2, String address,
            String description,
            Long created_at, Long updated_at, String avatar) {
        this.id = id;
        this.user_id = user_id;
        this.name = name;
        this.phone = phone;
        this.phone2 = phone2;
        this.address = address;
        this.description = description;
        this.created_at = created_at;
        this.updated_at = updated_at;
        this.avatar = avatar;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getUser_id() {
        return user_id;
    }

    public void setUser_id(String user_id) {
        this.user_id = user_id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getPhone2() {
        return phone2;
    }

    public void setPhone2(String phone2) {
        this.phone2 = phone2;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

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
}