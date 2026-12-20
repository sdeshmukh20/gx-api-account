package com.gx.account.repository;

import com.gx.account.model.BankCustomer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BankCustomerRepository extends JpaRepository<BankCustomer, String> {
}
