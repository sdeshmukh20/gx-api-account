package com.gx.account.service;

import com.gx.account.exception.BusinessException;
import com.gx.account.exception.ErrorCode;
import com.gx.account.identity.CustomerIdentity;
import com.gx.account.identity.CustomerIdentityClient;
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
    private final CustomerIdentityClient identityClient;

    public BankingService(BankCustomerRepository customers, AccountRepository accounts,
                          BeneficiaryRepository beneficiaries, AuditRecordRepository auditRecords,
                          CustomerIdentityClient identityClient) {
        this.customers = customers;
        this.accounts = accounts;
        this.beneficiaries = beneficiaries;
        this.auditRecords = auditRecords;
        this.identityClient = identityClient;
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
        boolean hasAdmin = roles.contains("ADMIN");
        boolean hasCustomer = roles.contains("CUSTOMER");
        boolean mutuallyExclusive = hasAdmin != hasCustomer;
        if (!mutuallyExclusive || !roles.contains(requiredRole)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    @Transactional
    private BankCustomer reconcileCustomer(String subjectId) {
        BankCustomer existing = customers.findById(subjectId).orElse(null);
        if (existing != null) {
            ensureInitialAccount(existing);
            return existing;
        }

        CustomerIdentity identity = identityClient.findBySubjectId(subjectId).orElseThrow(
                () -> new BusinessException(ErrorCode.NOT_FOUND, "customerSubjectId",
                        "Registered customer not found for this subject ID."));
        if (!identity.enabled()) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "customerSubjectId", "The registered customer is locked.");
        }
        if (!identity.customerRole()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "customerSubjectId",
                    "The subject ID must belong to a CUSTOMER.");
        }

        String bankingKey = "GX-CUSTOMER-" + identity.subjectId();
        BankCustomer reconciled = customers.save(new BankCustomer(identity.subjectId(), bankingKey, CustomerRole.CUSTOMER));
        ensureInitialAccount(reconciled);
        return reconciled;
    }

    private BankCustomer requireUnlockedCustomer(String subjectId) {
        BankCustomer customer = reconcileCustomer(subjectId);
        if (customer.isLocked()) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "customerSubjectId", "The registered customer is locked.");
        }
        return customer;
    }

    private String generateAccountNumber() {
        for (int i = 0; i < 100; i++) {
            long value = 100_000_000_000L + random.nextLong(900_000_000_000L);
            String candidate = String.valueOf(value);
            if (accounts.findByAccountNumber(candidate).isEmpty()) return candidate;
        }
        throw new BusinessException(ErrorCode.CONFLICT, "accountNumber");
    }

    private void ensureInitialAccount(BankCustomer customer) {
        if (!accounts.findByCustomerSubjectId(customer.getSubjectId()).isEmpty()) return;
        AccountEntity account = accounts.save(new AccountEntity(generateAccountNumber(), customer.getSubjectId()));
        if (account != null) {
            auditRecords.save(new AuditRecord(customer.getSubjectId(), account.getAccountNumber(),
                    "ACCOUNT_AUTO_CREATE", "First-registration account reconciliation", MDC.get("request-id")));
        }
    }

    @Transactional
    public AccountEntity createAccount(Authentication authentication, String customerSubjectId) {
        requireRole(authentication, "ADMIN");
        if (customerSubjectId == null || customerSubjectId.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "customerSubjectId", "Registered customer subject ID is required.");
        }
        BankCustomer target = customers.findById(customerSubjectId).orElse(null);
        if (target == null) {
            target = reconcileCustomer(customerSubjectId);
            List<AccountEntity> initial = accounts.findByCustomerSubjectId(customerSubjectId);
            if (!initial.isEmpty()) return initial.get(0);
        }
        if (target.getRole() != CustomerRole.CUSTOMER) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "customerSubjectId", "The subject ID must belong to a CUSTOMER.");
        }
        if (target.isLocked()) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "customerSubjectId", "The registered customer is locked.");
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
        if (beneficiaryName == null || beneficiaryName.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "beneficiaryName", "Beneficiary name is required.");
        }
        if (accountHolderName == null || accountHolderName.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "accountHolderName", "Account holder name is required.");
        }
        if (nickname == null || nickname.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "nickname", "Nickname is required.");
        }
        if (accountNumber == null || !accountNumber.matches("^[0-9]{12}$")) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "accountNumber", "Account number must contain exactly 12 digits.");
        }
        if (ifsc == null || !ifsc.matches("^[A-Z]{4}0[A-Z0-9]{6}$") || !ifsc.startsWith("GXBK")) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "ifsc", "IFSC must use GX Bank format: 4 letters, 0, then 6 letters or digits.");
        }
        if (accounts.findByAccountNumber(accountNumber).isEmpty()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "accountNumber", "No GX Bank account exists for this 12-digit account number.");
        }
        if (beneficiaries.findByOwnerSubjectIdAndAccountNumber(owner, accountNumber).isPresent()) {
            throw new BusinessException(ErrorCode.CONFLICT, "accountNumber", "This account number is already added as a beneficiary.");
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
