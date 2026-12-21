package com.gx.account.model;

import jakarta.persistence.*;

@Entity
@Table(name = "bank_customers")
public class BankCustomer {
    @Id
    @Column(name = "subject_id", nullable = false, length = 128)
    private String subjectId;

    @Column(name = "banking_key", nullable = false, unique = true, length = 64)
    private String bankingKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CustomerRole role;

    @Column(nullable = false, columnDefinition = "BIT")
    private boolean locked;

    protected BankCustomer() {}

    public BankCustomer(String subjectId, String bankingKey, CustomerRole role) {
        this.subjectId = subjectId;
        this.bankingKey = bankingKey;
        this.role = role;
        this.locked = false;
    }

    public String getSubjectId() { return subjectId; }
    public String getBankingKey() { return bankingKey; }
    public CustomerRole getRole() { return role; }
    public boolean isLocked() { return locked; }
}
