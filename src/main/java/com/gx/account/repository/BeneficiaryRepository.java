package com.gx.account.repository;

import com.gx.account.model.BeneficiaryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface BeneficiaryRepository extends JpaRepository<BeneficiaryEntity, Long> {
    List<BeneficiaryEntity> findByOwnerSubjectId(String ownerSubjectId);
    Optional<BeneficiaryEntity> findByOwnerSubjectIdAndAccountNumber(String ownerSubjectId, String accountNumber);
}
