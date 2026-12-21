package com.gx.account.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;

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

    @Column(name = "ifsc_code", length = 4)
    private String ifscCode;

    protected AccountEntity() {}

    public AccountEntity(String accountNumber, String customerSubjectId) {
        this(accountNumber, customerSubjectId, null);
    }

    public AccountEntity(String accountNumber, String customerSubjectId, String ifscCode) {
        this.accountNumber = accountNumber;
        this.customerSubjectId = customerSubjectId;
        this.ifscCode = ifscCode;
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
    public String getIfscCode() { return ifscCode; }
    public void setIfscCode(String ifscCode) { this.ifscCode = ifscCode; }

    public AccountEntity withBalance(BigDecimal balance) {
        AccountEntity newAccount = new AccountEntity(this.accountNumber, this.customerSubjectId, this.ifscCode);
        newAccount.currency = this.currency;
        newAccount.balance = balance.setScale(2, RoundingMode.HALF_UP);
        newAccount.status = this.status;
        return newAccount;
    }

    public AccountEntity addToBalance(BigDecimal amount) {
        return withBalance(this.balance.add(amount));
    }

    public AccountEntity subtractFromBalance(BigDecimal amount) {
        return withBalance(this.balance.subtract(amount));
    }

    public void debit(BigDecimal amount) {
        this.balance = this.balance.subtract(amount).setScale(2);
    }

    public void credit(BigDecimal amount) {
        this.balance = this.balance.add(amount).setScale(2);
    }
}
