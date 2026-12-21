package com.gx.account.repository;

import com.gx.account.model.PaymentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentRepository extends JpaRepository<PaymentEntity, String> {
    List<PaymentEntity> findByOwnerSubjectIdOrderByCreatedAtDesc(String ownerSubjectId);
}
