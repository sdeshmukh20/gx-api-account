package com.gx.account.service;

import com.gx.account.exception.BusinessException;
import com.gx.account.exception.ErrorCode;
import com.gx.account.identity.CustomerIdentity;
import com.gx.account.identity.CustomerIdentityClient;
import com.gx.account.model.*;
import com.gx.account.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class BankingServiceTest {
    private BankCustomerRepository customers;
    private AccountRepository accounts;
    private BeneficiaryRepository beneficiaries;
    private AuditRecordRepository audits;
    private CustomerIdentityClient identityClient;
    private IfscCodeRepository ifscCodes;
    private PaymentRepository payments;
    private BankingService service;

    @BeforeEach
    void setUp() {
        customers = mock(BankCustomerRepository.class);
        accounts = mock(AccountRepository.class);
        beneficiaries = mock(BeneficiaryRepository.class);
        audits = mock(AuditRecordRepository.class);
        identityClient = mock(CustomerIdentityClient.class);
        ifscCodes = mock(IfscCodeRepository.class);
        payments = mock(PaymentRepository.class);
        when(ifscCodes.findById("MUMB")).thenReturn(Optional.of(new IfscCodeEntity("MUMB", "Mumbai", "Maharashtra")));
        service = new BankingService(customers, accounts, beneficiaries, audits, ifscCodes, identityClient, payments);
    }

    private JwtAuthenticationToken authentication(String subject, String role) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject(subject)
                .claim("realm_access", Map.of("roles", List.of(role)))
                .build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    @Test
    void adminCreatesInrAccountForExistingCustomer() {
        BankCustomer customer = new BankCustomer("customer-1", "customer-1", CustomerRole.CUSTOMER);
        when(customers.findById("customer-1")).thenReturn(Optional.of(customer));
        when(accounts.findByAccountNumber(any())).thenReturn(Optional.empty());
        when(accounts.save(any(AccountEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AccountEntity account = service.createAccount(authentication("admin-1", "ADMIN"), "customer-1", "MUMB");

        assertEquals("INR", account.getCurrency());
        assertEquals("10000.00", account.getBalance().toPlainString());
        assertEquals(AccountStatus.ACTIVE, account.getStatus());
        assertEquals(12, account.getAccountNumber().length());
        verify(audits).save(any(AuditRecord.class));
    }

    @Test
    void customerCannotCreateAccount() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> service.createAccount(authentication("customer-1", "CUSTOMER"), "customer-1", "MUMB"));
        assertEquals(ErrorCode.FORBIDDEN, error.getErrorCode());
    }

    @Test
    void customerListsOnlyOwnedAccounts() {
        when(customers.findById("customer-1")).thenReturn(Optional.of(new BankCustomer("customer-1", "key", CustomerRole.CUSTOMER)));
        AccountEntity owned = new AccountEntity("123456789012", "customer-1");
        when(accounts.findByCustomerSubjectId("customer-1")).thenReturn(List.of(owned));

        assertEquals(List.of(owned), service.getCustomerAccounts(authentication("customer-1", "CUSTOMER")));
    }

    @Test
    void beneficiaryRejectsMalformedAccountNumber() {
        when(customers.findById("customer-1")).thenReturn(Optional.of(new BankCustomer("customer-1", "key", CustomerRole.CUSTOMER)));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.addBeneficiary(authentication("customer-1", "CUSTOMER"),
                        "Payee", "Holder", "123", "MUMB", "Home"));
        assertEquals(ErrorCode.VALIDATION_FAILED, error.getErrorCode());
    }

    @Test
    void customerWithoutReconciledBankCustomerIsDeniedWithoutCreatingData() {
        when(customers.findById("customer-new")).thenReturn(Optional.empty());

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.getCustomerAccounts(authentication("customer-new", "CUSTOMER")));

        assertEquals(ErrorCode.NOT_FOUND, error.getErrorCode());
        assertEquals("customerSubjectId", error.getField());
        verify(customers, never()).save(any(BankCustomer.class));
        verify(accounts, never()).save(any(AccountEntity.class));
    }

    @Test
    void adminCreatesAccountAndReconcilesAssignedCustomer() {
        when(customers.findById("customer-new")).thenReturn(Optional.empty());
        when(identityClient.findBySubjectId("customer-new"))
                .thenReturn(Optional.of(new CustomerIdentity("customer-new", "customer-new", null, null, null,
                        true, false, true, false)));
        when(customers.save(any(BankCustomer.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(accounts.findByAccountNumber(any())).thenReturn(Optional.empty());
        when(accounts.save(any(AccountEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AccountEntity account = service.createAccount(authentication("admin-1", "ADMIN"), "customer-new", "MUMB");

        assertEquals("customer-new", account.getCustomerSubjectId());
        verify(customers).save(any(BankCustomer.class));
        verify(accounts).save(any(AccountEntity.class));
    }

    @Test
    void adminCreatesAndListsIfscCodes() {
        IfscCodeEntity created = new IfscCodeEntity("TEST", "Test City", "Test State");
        when(ifscCodes.findById("TEST")).thenReturn(Optional.empty());
        when(ifscCodes.save(any(IfscCodeEntity.class))).thenReturn(created);
        when(ifscCodes.findAll()).thenReturn(List.of(created));

        assertEquals(created, service.createAdminIfscCode(
                authentication("admin-1", "ADMIN"), "TEST", "Test City", "Test State"));
        assertEquals(List.of(created), service.listAdminIfscCodes(authentication("admin-1", "ADMIN")));
    }

    @Test
    void duplicateIfscCodeIsRejectedWithoutSave() {
        when(ifscCodes.findById("MUMB")).thenReturn(Optional.of(
                new IfscCodeEntity("MUMB", "Mumbai", "Maharashtra")));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.createAdminIfscCode(authentication("admin-1", "ADMIN"),
                        "MUMB", "Mumbai", "Maharashtra"));

        assertEquals(ErrorCode.CONFLICT, error.getErrorCode());
        verify(ifscCodes, never()).save(any(IfscCodeEntity.class));
    }

    @Test
    void adminListsAndGetsOnlyEligibleCustomerIdentities() {
        CustomerIdentity customer = new CustomerIdentity("customer-1", "customer-1", null, null, null,
                true, false, true, false);
        when(identityClient.findCustomerUsers()).thenReturn(List.of(customer));
        when(identityClient.findCustomerUserBySubjectId("customer-1")).thenReturn(Optional.of(customer));

        assertEquals(List.of(customer), service.listAdminCustomers(authentication("admin-1", "ADMIN")));
        assertEquals(customer, service.getAdminCustomer(authentication("admin-1", "ADMIN"), "customer-1"));
    }

    @Test
    void customerCanAddOwnAccountAsBeneficiary() {
        when(customers.findById("customer-1"))
                .thenReturn(Optional.of(new BankCustomer("customer-1", "key", CustomerRole.CUSTOMER)));
        AccountEntity target = new AccountEntity("123456789012", "customer-1", "MUMB");
        when(accounts.findByAccountNumber("123456789012")).thenReturn(Optional.of(target));
        when(beneficiaries.findByOwnerSubjectIdAndAccountNumber("customer-1", "123456789012"))
                .thenReturn(Optional.empty());
        when(beneficiaries.save(any(BeneficiaryEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        BeneficiaryEntity beneficiary = service.addBeneficiary(
                authentication("customer-1", "CUSTOMER"),
                "Self account", "Customer One", "123456789012", "MUMB", "Primary");

        assertEquals("customer-1", beneficiary.getOwnerSubjectId());
        assertEquals("123456789012", beneficiary.getAccountNumber());
        verify(beneficiaries).save(any(BeneficiaryEntity.class));
    }

    @Test
    void customerCanAddCrossCustomerAccountAsBeneficiary() {
        when(customers.findById("customer-1"))
                .thenReturn(Optional.of(new BankCustomer("customer-1", "key", CustomerRole.CUSTOMER)));
        AccountEntity target = new AccountEntity("517777548146", "customer-2", "AHMD");
        when(accounts.findByAccountNumber("517777548146")).thenReturn(Optional.of(target));
        when(beneficiaries.findByOwnerSubjectIdAndAccountNumber("customer-1", "517777548146"))
                .thenReturn(Optional.empty());
        when(beneficiaries.save(any(BeneficiaryEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        BeneficiaryEntity beneficiary = service.addBeneficiary(
                authentication("customer-1", "CUSTOMER"),
                "Cross account", "Customer Two", "517777548146", "AHMD", "Shared");

        assertEquals("customer-1", beneficiary.getOwnerSubjectId());
        assertEquals("517777548146", beneficiary.getAccountNumber());
        verify(beneficiaries).save(any(BeneficiaryEntity.class));
    }

    @Test
    void customerCannotPayBelowMinimumBalance() {
        when(customers.findById("customer-1"))
                .thenReturn(Optional.of(new BankCustomer("customer-1", "key", CustomerRole.CUSTOMER)));
        AccountEntity source = new AccountEntity("123456789012", "customer-1", "MUMB");
        source.debit(new BigDecimal("9900.00"));
        AccountEntity destination = new AccountEntity("987654321098", "customer-2", "MUMB");
        when(accounts.findLockedByAccountNumber("123456789012")).thenReturn(Optional.of(source));
        when(accounts.findLockedByAccountNumber("987654321098")).thenReturn(Optional.of(destination));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.createPayment(authentication("customer-1", "CUSTOMER"),
                        "123456789012", "987654321098", "MUMB", new BigDecimal("50.00")));

        assertEquals(ErrorCode.CONFLICT, error.getErrorCode());
        verify(payments, never()).save(any(PaymentEntity.class));
    }

    @Test
    void customerCanPayCrossCustomerAccount() {
        when(customers.findById("customer-1"))
                .thenReturn(Optional.of(new BankCustomer("customer-1", "key", CustomerRole.CUSTOMER)));
        AccountEntity source = new AccountEntity("123456789012", "customer-1", "MUMB");
        AccountEntity destination = new AccountEntity("987654321098", "customer-2", "MUMB");
        when(accounts.findLockedByAccountNumber("123456789012")).thenReturn(Optional.of(source));
        when(accounts.findLockedByAccountNumber("987654321098")).thenReturn(Optional.of(destination));
        when(payments.save(any(PaymentEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PaymentEntity payment = service.createPayment(authentication("customer-1", "CUSTOMER"),
                "123456789012", "987654321098", "MUMB", new BigDecimal("100.00"));

        assertEquals("123456789012", payment.getSourceAccountNumber());
        assertEquals("987654321098", payment.getDestinationAccountNumber());
        assertEquals(new BigDecimal("9900.00"), source.getBalance());
        assertEquals(new BigDecimal("10100.00"), destination.getBalance());
    }

    @Test
    void customerCanTransferToOwnOrCrossCustomerAccount() {
        when(customers.findById("customer-1")).thenReturn(Optional.of(
                new BankCustomer("customer-1", "key", CustomerRole.CUSTOMER)));
        AccountEntity source = new AccountEntity("123456789012", "customer-1", "MUMB");
        AccountEntity destination = new AccountEntity("517777548146", "customer-2", "AHMD");
        when(accounts.findLockedByAccountNumber("123456789012")).thenReturn(Optional.of(source));
        when(accounts.findLockedByAccountNumber("517777548146")).thenReturn(Optional.of(destination));
        when(payments.save(any(PaymentEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PaymentEntity payment = service.createPayment(
                authentication("customer-1", "CUSTOMER"),
                "123456789012", "517777548146", "AHMD", new BigDecimal("100.00"));

        assertEquals(new BigDecimal("9900.00"), source.getBalance());
        assertEquals(new BigDecimal("10100.00"), destination.getBalance());
        assertEquals("123456789012", payment.getSourceAccountNumber());
        assertEquals("517777548146", payment.getDestinationAccountNumber());
    }

    @Test
    void paymentRejectsBalanceBelowMinimum() {
        when(customers.findById("customer-1")).thenReturn(Optional.of(
                new BankCustomer("customer-1", "key", CustomerRole.CUSTOMER)));
        AccountEntity source = new AccountEntity("123456789012", "customer-1", "MUMB");
        AccountEntity destination = new AccountEntity("517777548146", "customer-2", "AHMD");
        when(accounts.findLockedByAccountNumber("123456789012")).thenReturn(Optional.of(source));
        when(accounts.findLockedByAccountNumber("517777548146")).thenReturn(Optional.of(destination));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.createPayment(authentication("customer-1", "CUSTOMER"),
                        "123456789012", "517777548146", "AHMD", new BigDecimal("9901.00")));

        assertEquals(ErrorCode.CONFLICT, error.getErrorCode());
        verify(payments, never()).save(any(PaymentEntity.class));
    }
}
