package com.gx.account.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "accounts", uniqueConstraints = @UniqueConstraint(name = "uk_accounts_number", columnNames = "account_number"))
public class AccountEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_number", nullable = false, length = 12)
    private String accountNumber;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AccountStatus status;

    @Column(name = "customer_subject_id", nullable = false, length = 128)
    private String customerSubjectId;

    protected AccountEntity() {}

    public AccountEntity(String accountNumber, String customerSubjectId) {
        this.accountNumber = accountNumber;
        this.customerSubjectId = customerSubjectId;
        this.currency = "INR";
        this.balance = new BigDecimal("10000.00");
        this.status = AccountStatus.ACTIVE;
    }

    public Long getId() { return id; }
    public String getAccountNumber() { return accountNumber; }
    public String getCurrency() { return currency; }
    public BigDecimal getBalance() { return balance; }
    public AccountStatus getStatus() { return status; }
    public String getCustomerSubjectId() { return customerSubjectId; }
}
