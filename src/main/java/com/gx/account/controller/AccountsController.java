package com.gx.account.controller;

import com.gx.account.api.AccountsApi;
import com.gx.account.model.Account;
import com.gx.account.model.AccountEntity;
import com.gx.account.model.CreateAccountRequest;
import com.gx.account.service.BankingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class AccountsController implements AccountsApi {
    private final BankingService bankingService;

    public AccountsController(BankingService bankingService) {
        this.bankingService = bankingService;
    }

    private Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Account> createAccount(CreateAccountRequest request) {
        AccountEntity entity = bankingService.createAccount(authentication(),
                request.getCustomerSubjectId(), request.getIfscCode());
        return ResponseEntity.status(HttpStatus.CREATED).body(toContract(entity));
    }

    @Override
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<List<Account>> getCustomerAccounts() {
        List<Account> result = bankingService.getCustomerAccounts(authentication()).stream()
                .map(AccountsController::toContract).toList();
        return ResponseEntity.ok(result);
    }

    private static Account toContract(AccountEntity entity) {
        return new Account(entity.getAccountNumber(), Account.CurrencyEnum.INR,
                entity.getBalance().doubleValue(),
                entity.getStatus().name().equals("ACTIVE")
                        ? Account.StatusEnum.ACTIVE
                        : Account.StatusEnum.FROZEN,
                entity.getCustomerSubjectId(), entity.getIfscCode());
    }
}
