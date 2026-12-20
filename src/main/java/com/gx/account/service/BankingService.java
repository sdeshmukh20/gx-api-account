package com.gx.account.service;

import com.gx.account.exception.BusinessException;
import com.gx.account.exception.ErrorCode;
import com.gx.account.model.*;
import com.gx.account.repository.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.slf4j.MDC;

import java.security.SecureRandom;
import java.util.*;

@Service
public class BankingService {
    private final BankCustomerRepository customers;
    private final AccountRepository accounts;
    private final BeneficiaryRepository beneficiaries;
    private final AuditRecordRepository auditRecords;
    private final SecureRandom random = new SecureRandom();

    public BankingService(BankCustomerRepository customers, AccountRepository accounts,
                          BeneficiaryRepository beneficiaries, AuditRecordRepository auditRecords) {
        this.customers = customers;
        this.accounts = accounts;
        this.beneficiaries = beneficiaries;
        this.auditRecords = auditRecords;
    }

    private Jwt jwt(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return jwtAuthentication.getToken();
    }

    private String subject(Authentication authentication) {
        return jwt(authentication).getSubject();
    }

    private Set<String> roles(Authentication authentication) {
        Jwt jwt = jwt(authentication);
        Map<String, Object> realmAccess = jwt.getClaim("realm_access");
        if (realmAccess == null) return Set.of();
        Object rawRoles = realmAccess.get("roles");
        if (!(rawRoles instanceof Collection<?> values)) return Set.of();
        Set<String> roles = new HashSet<>();
        for (Object value : values) {
            if (value != null) roles.add(value.toString());
        }
        return roles;
    }

    private void requireRole(Authentication authentication, String requiredRole) {
        Set<String> roles = roles(authentication);
        if (!(roles.size() == 1 && roles.contains(requiredRole))) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    private void requireUnlockedCustomer(String subjectId) {
        BankCustomer customer = customers.findById(subjectId).orElse(null);
        if (customer != null && customer.isLocked()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    private String generateAccountNumber() {
        for (int i = 0; i < 100; i++) {
            long value = 100_000_000_000L + random.nextLong(900_000_000_000L);
            String candidate = String.valueOf(value);
            if (accounts.findByAccountNumber(candidate).isEmpty()) return candidate;
        }
        throw new BusinessException(ErrorCode.CONFLICT, "accountNumber");
    }

    @Transactional
    public AccountEntity createAccount(Authentication authentication, String customerSubjectId) {
        requireRole(authentication, "ADMIN");
        if (customerSubjectId == null || customerSubjectId.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "customerSubjectId");
        }
        BankCustomer target = customers.findById(customerSubjectId).orElse(null);
        if (target == null || target.getRole() != CustomerRole.CUSTOMER || target.isLocked()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "customerSubjectId");
        }
        AccountEntity account = new AccountEntity(generateAccountNumber(), customerSubjectId);
        account = accounts.save(account);
        auditRecords.save(new AuditRecord(subject(authentication), customerSubjectId,
                "ACCOUNT_CREATE", "Administrative account creation", MDC.get("request-id")));
        return account;
    }

    @Transactional(readOnly = true)
    public List<AccountEntity> getCustomerAccounts(Authentication authentication) {
        requireRole(authentication, "CUSTOMER");
        String owner = subject(authentication);
        requireUnlockedCustomer(owner);
        List<AccountEntity> owned = accounts.findByCustomerSubjectId(owner);
        owned.forEach(account -> {
            if (account.getStatus() == AccountStatus.FROZEN) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "accountNumber");
            }
        });
        return owned;
    }

    @Transactional
    public BeneficiaryEntity addBeneficiary(Authentication authentication, String beneficiaryName,
                                             String accountHolderName, String accountNumber,
                                             String ifsc, String nickname) {
        requireRole(authentication, "CUSTOMER");
        String owner = subject(authentication);
        requireUnlockedCustomer(owner);
        if (beneficiaryName == null || beneficiaryName.isBlank() || accountHolderName == null || accountHolderName.isBlank()
                || nickname == null || nickname.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED);
        }
        if (accountNumber == null || !accountNumber.matches("^[0-9]{12}$")) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "accountNumber");
        }
        if (ifsc == null || !ifsc.matches("^[A-Z]{4}0[A-Z0-9]{6}$") || !ifsc.startsWith("GXBK")) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "ifsc");
        }
        if (accounts.findByAccountNumber(accountNumber).isEmpty()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "accountNumber");
        }
        if (beneficiaries.findByOwnerSubjectIdAndAccountNumber(owner, accountNumber).isPresent()) {
            throw new BusinessException(ErrorCode.CONFLICT, "accountNumber");
        }
        BeneficiaryEntity saved = beneficiaries.save(new BeneficiaryEntity(owner, beneficiaryName, accountHolderName,
                accountNumber, ifsc, nickname));
        auditRecords.save(new AuditRecord(owner, accountNumber, "BENEFICIARY_ADD", "Customer beneficiary addition", MDC.get("request-id")));
        return saved;
    }

    @Transactional(readOnly = true)
    public List<BeneficiaryEntity> getCustomerBeneficiaries(Authentication authentication) {
        requireRole(authentication, "CUSTOMER");
        String owner = subject(authentication);
        requireUnlockedCustomer(owner);
        return beneficiaries.findByOwnerSubjectId(owner);
    }
}
