package com.gx.account.service;

import com.gx.account.exception.BusinessException;
import com.gx.account.exception.ErrorCode;
import com.gx.account.identity.CustomerIdentity;
import com.gx.account.identity.CustomerIdentityClient;
import com.gx.account.model.*;
import com.gx.account.repository.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.slf4j.MDC;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.util.*;

@Service
public class BankingService {
    private final BankCustomerRepository customers;
    private final AccountRepository accounts;
    private final BeneficiaryRepository beneficiaries;
    private final AuditRecordRepository auditRecords;
    private final IfscCodeRepository ifscCodes;
    private final PaymentRepository payments;
    private final SecureRandom random = new SecureRandom();
    private final CustomerIdentityClient identityClient;

    public BankingService(BankCustomerRepository customers, AccountRepository accounts,
                          BeneficiaryRepository beneficiaries, AuditRecordRepository auditRecords,
                          IfscCodeRepository ifscCodes, PaymentRepository payments,
                          CustomerIdentityClient identityClient) {
        this.customers = customers;
        this.accounts = accounts;
        this.beneficiaries = beneficiaries;
        this.auditRecords = auditRecords;
        this.ifscCodes = ifscCodes;
        this.payments = payments;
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

    @Transactional(readOnly = true)
    private BankCustomer requireUnlockedCustomer(String subjectId) {
        BankCustomer customer = customers.findById(subjectId).orElseThrow(
                () -> new BusinessException(ErrorCode.NOT_FOUND, "customerSubjectId",
                        "Registered reconciled customer not found for this subject ID."));
        if (customer.isLocked()) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "customerSubjectId", "The registered customer is locked.");
        }
        if (customer.getRole() != CustomerRole.CUSTOMER) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "customerSubjectId",
                    "The subject ID must belong to a CUSTOMER.");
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

    @Transactional
    public AccountEntity createAccount(Authentication authentication, String customerSubjectId) {
        requireRole(authentication, "ADMIN");
        if (customerSubjectId == null || customerSubjectId.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "customerSubjectId", "Registered customer subject ID is required.");
        }
        BankCustomer target = customers.findById(customerSubjectId).orElse(null);
        if (target == null) {
            com.gx.account.identity.CustomerIdentity identity = identityClient.findBySubjectId(customerSubjectId).orElseThrow(
                    () -> new BusinessException(ErrorCode.NOT_FOUND, "customerSubjectId", "Registered customer not found for this subject ID."));
            if (!identity.enabled()) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "customerSubjectId", "The registered customer is locked.");
            }
            if (!identity.customerRole()) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "customerSubjectId", "The subject ID must belong to a CUSTOMER.");
            }
            target = customers.save(new BankCustomer(identity.subjectId(), "GX-CUSTOMER-" + identity.subjectId(), CustomerRole.CUSTOMER));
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
    public BeneficiaryEntity addBeneficiary(Authentication authentication, String accountNumber,
                                             String ifsc, String nickname) {
        requireRole(authentication, "CUSTOMER");
        String owner = subject(authentication);
        requireUnlockedCustomer(owner);
        if (nickname == null || nickname.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "nickname", "Nickname is required.");
        }
        if (accountNumber == null || !accountNumber.matches("^[0-9]{12}$")) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "accountNumber",
                    "Account number must contain exactly 12 digits.");
        }
        if (ifsc == null || !ifsc.matches("^[A-Z]{4}$")) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "ifscCode",
                    "IFSC code must contain exactly four uppercase letters.");
        }
        AccountEntity targetAccount = accounts.findByAccountNumber(accountNumber).orElse(null);
        if (targetAccount == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "accountNumber",
                    "No GX Bank account exists for this 12-digit account number.");
        }
        if (!ifsc.equals(targetAccount.getIfscCode())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "accountNumber",
                    "The account number and IFSC code do not identify a matching local account.");
        }
        if (beneficiaries.findByOwnerSubjectIdAndAccountNumber(owner, accountNumber).isPresent()) {
            throw new BusinessException(ErrorCode.CONFLICT, "accountNumber",
                    "This account number is already added as a beneficiary.");
        }
        BeneficiaryEntity saved = beneficiaries.save(new BeneficiaryEntity(owner, accountNumber, ifsc, nickname));
        auditRecords.save(new AuditRecord(owner, accountNumber, "BENEFICIARY_ADD",
                "Customer beneficiary addition", MDC.get("request-id")));
        return saved;
    }

    @Transactional(readOnly = true)
    public List<BeneficiaryEntity> getCustomerBeneficiaries(Authentication authentication) {
        requireRole(authentication, "CUSTOMER");
        String owner = subject(authentication);
        requireUnlockedCustomer(owner);
        return beneficiaries.findByOwnerSubjectId(owner);
    }

    @Transactional
    public List<IfscCodeEntity> listAdminIfscCodes(Authentication authentication) {
        requireRole(authentication, "ADMIN");
        return ifscCodes.findAll();
    }

    @Transactional
    public IfscCodeEntity createAdminIfscCode(Authentication authentication, String code,
                                              String city, String state) {
        requireRole(authentication, "ADMIN");
        if (code == null || !code.matches("^[A-Z]{4}$")) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "ifscCode",
                    "IFSC code must contain exactly four uppercase letters.");
        }
        if (city == null || city.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "city", "City is required.");
        }
        if (state == null || state.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "state", "State is required.");
        }
        if (ifscCodes.findById(code).isPresent()) {
            throw new BusinessException(ErrorCode.CONFLICT, "ifscCode", "This IFSC code already exists.");
        }
        IfscCodeEntity saved = ifscCodes.save(new IfscCodeEntity(code, city, state));
        auditRecords.save(new AuditRecord(subject(authentication), code,
                "IFSC_CODE_CREATE", "Administrative IFSC code creation", MDC.get("request-id")));
        return saved;
    }

    @Transactional
    public AccountEntity createAccount(Authentication authentication, String customerSubjectId,
                                       String ifscCode) {
        requireRole(authentication, "ADMIN");
        if (customerSubjectId == null || customerSubjectId.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "customerSubjectId",
                    "Registered customer subject ID is required.");
        }
        if (ifscCode == null || !ifscCode.matches("^[A-Z]{4}$")
                || ifscCodes.findById(ifscCode).isEmpty()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "ifscCode",
                    "The selected IFSC code does not exist.");
        }
        BankCustomer target = customers.findById(customerSubjectId).orElse(null);
        if (target == null) {
            com.gx.account.identity.CustomerIdentity identity = identityClient.findBySubjectId(customerSubjectId).orElseThrow(
                    () -> new BusinessException(ErrorCode.NOT_FOUND, "customerSubjectId", "Registered customer not found for this subject ID."));
            if (!identity.enabled()) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "customerSubjectId", "The registered customer is locked.");
            }
            if (!identity.customerRole()) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "customerSubjectId", "The subject ID must belong to a CUSTOMER.");
            }
            target = customers.save(new BankCustomer(identity.subjectId(), "GX-CUSTOMER-" + identity.subjectId(), CustomerRole.CUSTOMER));
        }
        if (target.getRole() != CustomerRole.CUSTOMER) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "customerSubjectId", "The subject ID must belong to a CUSTOMER.");
        }
        if (target.isLocked()) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "customerSubjectId", "The registered customer is locked.");
        }
        AccountEntity account = new AccountEntity(generateAccountNumber(), customerSubjectId, ifscCode);
        account = accounts.save(account);
        auditRecords.save(new AuditRecord(subject(authentication), customerSubjectId,
                "ACCOUNT_CREATE", "Administrative account creation", MDC.get("request-id")));
        return account;
    }

    @Transactional(readOnly = true)
    public List<CustomerIdentity> listAdminCustomers(Authentication authentication) {
        requireRole(authentication, "ADMIN");
        return identityClient.findCustomerUsers();
    }

    @Transactional(readOnly = true)
    public CustomerIdentity getAdminCustomer(Authentication authentication, String subjectId) {
        requireRole(authentication, "ADMIN");
        if (subjectId == null || subjectId.isBlank()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "subjectId", "Customer not found.");
        }
        return identityClient.findCustomerUserBySubjectId(subjectId).orElseThrow(
                () -> new BusinessException(ErrorCode.NOT_FOUND, "subjectId", "Eligible customer not found."));
    }

    @Transactional(readOnly = true)
    public List<AccountEntity> getAdminCustomerAccounts(Authentication authentication, String subjectId) {
        requireRole(authentication, "ADMIN");
        return accounts.findByCustomerSubjectId(subjectId);
    }

    @Transactional
    public PaymentEntity createPayment(Authentication authentication, String sourceAccountNumber,
                                       String destinationAccountNumber, String destinationIfscCode,
                                       BigDecimal amount) {
        requireRole(authentication, "CUSTOMER");
        String owner = subject(authentication);
        requireUnlockedCustomer(owner);

        if (sourceAccountNumber == null || !sourceAccountNumber.matches("^[0-9]{12}$")) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "sourceAccountNumber",
                    "Source account number must contain exactly 12 digits.");
        }
        if (destinationAccountNumber == null || !destinationAccountNumber.matches("^[0-9]{12}$")) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "destinationAccountNumber",
                    "Destination account number must contain exactly 12 digits.");
        }
        if (destinationIfscCode == null || !destinationIfscCode.matches("^[A-Z]{4}$")) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "destinationIfscCode",
                    "Destination IFSC code must contain exactly four uppercase letters.");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "amount",
                    "Payment amount must be greater than zero.");
        }

        AccountEntity source = accounts.findLockedByAccountNumber(sourceAccountNumber).orElseThrow(
                () -> new BusinessException(ErrorCode.NOT_FOUND, "sourceAccountNumber",
                        "Source account does not exist."));
        if (!owner.equals(source.getCustomerSubjectId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "sourceAccountNumber",
                    "The source account is not owned by the authenticated customer.");
        }
        if (source.getStatus() == AccountStatus.FROZEN) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "sourceAccountNumber", "The source account is frozen.");
        }

        AccountEntity destination = accounts.findLockedByAccountNumber(destinationAccountNumber).orElseThrow(
                () -> new BusinessException(ErrorCode.NOT_FOUND, "destinationAccountNumber",
                        "Destination account does not exist."));
        if (!destinationIfscCode.equals(destination.getIfscCode())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "destinationIfscCode",
                    "The destination account number and IFSC code do not match.");
        }
        if (destination.getStatus() == AccountStatus.FROZEN) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "destinationAccountNumber",
                    "The destination account is frozen.");
        }

        BigDecimal normalizedAmount = amount.setScale(2, RoundingMode.HALF_UP);
        BigDecimal remainingBalance = source.getBalance().subtract(normalizedAmount);
        if (remainingBalance.compareTo(new BigDecimal("100.00")) < 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "amount",
                    "Payment would reduce the source account below the minimum INR 100 balance.");
        }

        source.debit(normalizedAmount);
        destination.credit(normalizedAmount);
        accounts.save(source);
        accounts.save(destination);

        PaymentEntity payment = payments.save(new PaymentEntity(
                UUID.randomUUID().toString(), owner, sourceAccountNumber,
                destinationAccountNumber, destinationIfscCode, normalizedAmount));
        auditRecords.save(new AuditRecord(owner, sourceAccountNumber, "PAYMENT_CREATE",
                "Customer payment transfer", MDC.get("request-id")));
        return payment;
    }

    @Transactional(readOnly = true)
    public List<PaymentEntity> getCustomerPayments(Authentication authentication) {
        requireRole(authentication, "CUSTOMER");
        String owner = subject(authentication);
        requireUnlockedCustomer(owner);
        return payments.findCustomerTransactions(owner);
    }

    @Transactional(readOnly = true)
    public Map<String, String> getPaymentDirections(Authentication authentication, List<PaymentEntity> transactions) {
        requireRole(authentication, "CUSTOMER");
        String owner = subject(authentication);
        requireUnlockedCustomer(owner);
        Set<String> owned = new HashSet<>();
        accounts.findByCustomerSubjectId(owner).forEach(account -> owned.add(account.getAccountNumber()));
        Map<String, String> directions = new HashMap<>();
        for (PaymentEntity payment : transactions) {
            boolean source = owned.contains(payment.getSourceAccountNumber());
            boolean destination = owned.contains(payment.getDestinationAccountNumber());
            if (!source && !destination) throw new BusinessException(ErrorCode.FORBIDDEN);
            directions.put(payment.getPaymentId(), source && destination ? "SELF_TRANSFER"
                    : source ? "OUTGOING" : "INCOMING");
        }
        return directions;
    }

    @Transactional(readOnly = true)
    public AdminDashboardData getAdminDashboard(Authentication authentication) {
        requireRole(authentication, "ADMIN");
        List<AccountEntity> allAccounts = accounts.findAll();
        Map<String, Integer> countByIfsc = new HashMap<>();
        for (AccountEntity account : allAccounts) {
            String ifsc = account.getIfscCode() == null ? "" : account.getIfscCode();
            countByIfsc.merge(ifsc, 1, Integer::sum);
        }
        List<IfscDashboardItem> ifscCounts = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : countByIfsc.entrySet()) {
            if (entry.getKey().isBlank()) continue;
            IfscCodeEntity ifsc = ifscCodes.findById(entry.getKey()).orElse(null);
            ifscCounts.add(new IfscDashboardItem(
                    entry.getKey(),
                    ifsc == null ? "" : ifsc.getCity(),
                    ifsc == null ? "" : ifsc.getState(),
                    entry.getValue()));
        }
        ifscCounts.sort(Comparator.comparing(IfscDashboardItem::ifscCode));
        return new AdminDashboardData(customers.count(), allAccounts.size(), ifscCounts);
    }

    public record IfscDashboardItem(String ifscCode, String city, String state, int accountCount) {}
    public record AdminDashboardData(long totalCustomers, int totalAccounts,
                                     List<IfscDashboardItem> ifscCounts) {}
}
