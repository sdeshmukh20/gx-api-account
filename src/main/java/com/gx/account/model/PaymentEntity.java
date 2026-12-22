package com.gx.account.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "payments")
public class PaymentEntity {
    @Id
    @Column(name = "payment_id", length = 36, nullable = false)
    private String paymentId;

    @Column(name = "owner_subject_id", length = 128, nullable = false)
    private String ownerSubjectId;

    @Column(name = "source_account_number", length = 12, nullable = false)
    private String sourceAccountNumber;

    @Column(name = "destination_account_number", length = 12, nullable = false)
    private String destinationAccountNumber;

    @Column(name = "destination_ifsc_code", length = 4, nullable = false)
    private String destinationIfscCode;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(length = 3, nullable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(length = 16, nullable = false)
    private PaymentStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PaymentEntity() {}

    public PaymentEntity(String paymentId, String ownerSubjectId, String sourceAccountNumber,
                         String destinationAccountNumber, String destinationIfscCode,
                         BigDecimal amount) {
        this.paymentId = paymentId;
        this.ownerSubjectId = ownerSubjectId;
        this.sourceAccountNumber = sourceAccountNumber;
        this.destinationAccountNumber = destinationAccountNumber;
        this.destinationIfscCode = destinationIfscCode;
        this.amount = amount;
        this.currency = "INR";
        this.status = PaymentStatus.COMPLETED;
        this.createdAt = Instant.now();
    }

    public String getPaymentId() { return paymentId; }
    public String getOwnerSubjectId() { return ownerSubjectId; }
    public String getSourceAccountNumber() { return sourceAccountNumber; }
    public String getDestinationAccountNumber() { return destinationAccountNumber; }
    public String getDestinationIfscCode() { return destinationIfscCode; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public PaymentStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
