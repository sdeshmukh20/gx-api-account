package com.gx.account.model;

import jakarta.persistence.*;

@Entity
@Table(name = "beneficiaries", uniqueConstraints = @UniqueConstraint(name = "uk_beneficiary_owner_account", columnNames = {"owner_subject_id", "account_number"}))
public class BeneficiaryEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_subject_id", nullable = false, length = 128)
    private String ownerSubjectId;

    @Column(name = "beneficiary_name", nullable = false)
    private String beneficiaryName;

    @Column(name = "account_holder_name", nullable = false)
    private String accountHolderName;

    @Column(name = "account_number", nullable = false, length = 12)
    private String accountNumber;

    @Column(nullable = false, length = 4)
    private String ifsc;

    @Column(nullable = false)
    private String nickname;

    protected BeneficiaryEntity() {}

    public BeneficiaryEntity(String ownerSubjectId, String beneficiaryName, String accountHolderName, String accountNumber, String ifsc, String nickname) {
        this.ownerSubjectId = ownerSubjectId;
        this.beneficiaryName = beneficiaryName;
        this.accountHolderName = accountHolderName;
        this.accountNumber = accountNumber;
        this.ifsc = ifsc;
        this.nickname = nickname;
    }

    public String getOwnerSubjectId() { return ownerSubjectId; }
    public String getBeneficiaryName() { return beneficiaryName; }
    public String getAccountHolderName() { return accountHolderName; }
    public String getAccountNumber() { return accountNumber; }
    public String getIfsc() { return ifsc; }
    public String getNickname() { return nickname; }
    public String getIfscCode() { return ifsc; }
}
