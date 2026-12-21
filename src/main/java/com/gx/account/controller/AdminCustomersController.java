package com.gx.account.controller;

import com.gx.account.api.AdminCustomersApi;
import com.gx.account.identity.CustomerIdentity;
import com.gx.account.model.Account;
import com.gx.account.model.AdminCustomerDetail;
import com.gx.account.model.AdminCustomerSummary;
import com.gx.account.model.AccountEntity;
import com.gx.account.service.BankingService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class AdminCustomersController implements AdminCustomersApi {
    private final BankingService bankingService;

    public AdminCustomersController(BankingService bankingService) {
        this.bankingService = bankingService;
    }

    private Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<AdminCustomerSummary>> listAdminCustomers() {
        List<AdminCustomerSummary> result = bankingService.listAdminCustomers(authentication()).stream()
                .map(AdminCustomersController::toSummary)
                .toList();
        return ResponseEntity.ok(result);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AdminCustomerDetail> getAdminCustomer(String subjectId) {
        CustomerIdentity identity = bankingService.getAdminCustomer(authentication(), subjectId);
        List<Account> accounts = bankingService.getAdminCustomerAccounts(authentication(), subjectId).stream()
                .map(AdminCustomersController::toAccount)
                .toList();

        AdminCustomerDetail detail = new AdminCustomerDetail(identity.subjectId(), identity.username(), identity.enabled(), accounts);
        detail.setFirstName(identity.firstName());
        detail.setLastName(identity.lastName());
        detail.setEmail(identity.email());
        detail.setRole(AdminCustomerDetail.RoleEnum.CUSTOMER);
        return ResponseEntity.ok(detail);
    }

    private static AdminCustomerSummary toSummary(CustomerIdentity identity) {
        AdminCustomerSummary summary = new AdminCustomerSummary(
                identity.subjectId(), identity.username(), identity.enabled());
        summary.setFirstName(identity.firstName());
        summary.setLastName(identity.lastName());
        summary.setEmail(identity.email());
        summary.setRole(AdminCustomerSummary.RoleEnum.CUSTOMER);
        return summary;
    }

    private static Account toAccount(AccountEntity entity) {
        return new Account(entity.getAccountNumber(), Account.CurrencyEnum.INR,
                entity.getBalance().doubleValue(),
                entity.getStatus().name().equals("ACTIVE")
                        ? Account.StatusEnum.ACTIVE
                        : Account.StatusEnum.FROZEN,
                entity.getCustomerSubjectId(), entity.getIfscCode());
    }
}
