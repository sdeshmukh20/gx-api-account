package com.gx.account.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "ifsc_codes")
public class IfscCodeEntity {
    @Id
    @Column(name = "ifsc_code", nullable = false, length = 4)
    private String ifscCode;

    @Column(nullable = false)
    private String city;

    @Column(nullable = false)
    private String state;

    protected IfscCodeEntity() {}

    public IfscCodeEntity(String ifscCode, String city, String state) {
        this.ifscCode = ifscCode;
        this.city = city;
        this.state = state;
    }

    public String getIfscCode() { return ifscCode; }
    public String getCity() { return city; }
    public String getState() { return state; }
}
