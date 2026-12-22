package com.gx.account.repository;

import com.gx.account.model.PaymentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PaymentRepository extends JpaRepository<PaymentEntity, String> {
    List<PaymentEntity> findByOwnerSubjectIdOrderByCreatedAtDesc(String ownerSubjectId);

    @Query("""
            SELECT p FROM PaymentEntity p WHERE
            p.sourceAccountNumber IN (SELECT a.accountNumber FROM AccountEntity a WHERE a.customerSubjectId = :subject)
            OR p.destinationAccountNumber IN
                (SELECT a.accountNumber FROM AccountEntity a WHERE a.customerSubjectId = :subject)
            ORDER BY p.createdAt DESC, p.paymentId DESC
            """)
    List<PaymentEntity> findCustomerTransactions(@Param("subject") String subject);
}
