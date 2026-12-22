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
        service = new BankingService(customers, accounts, beneficiaries, audits, ifscCodes, payments, identityClient);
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
                        "123", "MUMB", "Home"));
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
        void customerAddsAnotherCustomersAccountAsBeneficiary() {
        when(customers.findById("customer-1"))
            .thenReturn(Optional.of(new BankCustomer("customer-1", "key", CustomerRole.CUSTOMER)));
        when(accounts.findByAccountNumber("123456789012"))
            .thenReturn(Optional.of(new AccountEntity("123456789012", "customer-2", "MUMB")));
        when(beneficiaries.save(any(BeneficiaryEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BeneficiaryEntity result = service.addBeneficiary(authentication("customer-1", "CUSTOMER"),
            "123456789012", "MUMB", "Other customer");

        assertEquals("customer-1", result.getOwnerSubjectId());
        assertEquals("123456789012", result.getAccountNumber());
        assertEquals("MUMB", result.getIfscCode());
        verify(audits).save(any(AuditRecord.class));
        verify(accounts, never()).save(any(AccountEntity.class));
        }

        @Test
        void beneficiaryRejectsMismatchedIfscWithoutSavingData() {
        when(customers.findById("customer-1"))
            .thenReturn(Optional.of(new BankCustomer("customer-1", "key", CustomerRole.CUSTOMER)));
        when(accounts.findByAccountNumber("123456789012"))
            .thenReturn(Optional.of(new AccountEntity("123456789012", "customer-2", "MUMB")));

        BusinessException error = assertThrows(BusinessException.class,
            () -> service.addBeneficiary(authentication("customer-1", "CUSTOMER"),
                "123456789012", "BANG", "Other customer"));

        assertEquals(ErrorCode.NOT_FOUND, error.getErrorCode());
        verify(beneficiaries, never()).save(any(BeneficiaryEntity.class));
        verify(audits, never()).save(any(AuditRecord.class));
        }

        @Test
        void beneficiaryRejectsMissingAccountWithoutSavingData() {
        when(customers.findById("customer-1"))
            .thenReturn(Optional.of(new BankCustomer("customer-1", "key", CustomerRole.CUSTOMER)));

        BusinessException error = assertThrows(BusinessException.class,
            () -> service.addBeneficiary(authentication("customer-1", "CUSTOMER"),
                "123456789012", "MUMB", "Missing customer"));

        assertEquals(ErrorCode.NOT_FOUND, error.getErrorCode());
        verify(beneficiaries, never()).save(any(BeneficiaryEntity.class));
        }

        @Test
        void duplicateCrossCustomerBeneficiaryIsRejected() {
        when(customers.findById("customer-1"))
            .thenReturn(Optional.of(new BankCustomer("customer-1", "key", CustomerRole.CUSTOMER)));
        when(accounts.findByAccountNumber("123456789012"))
            .thenReturn(Optional.of(new AccountEntity("123456789012", "customer-2", "MUMB")));
        when(beneficiaries.findByOwnerSubjectIdAndAccountNumber("customer-1", "123456789012"))
            .thenReturn(Optional.of(new BeneficiaryEntity("customer-1", "123456789012", "MUMB", "Existing")));

        BusinessException error = assertThrows(BusinessException.class,
            () -> service.addBeneficiary(authentication("customer-1", "CUSTOMER"),
                "123456789012", "MUMB", "Duplicate"));

        assertEquals(ErrorCode.CONFLICT, error.getErrorCode());
        verify(beneficiaries, never()).save(any(BeneficiaryEntity.class));
        }

        @Test
        void beneficiaryListRemainsPrivateToTheSignedInCustomer() {
        when(customers.findById("customer-1"))
            .thenReturn(Optional.of(new BankCustomer("customer-1", "key", CustomerRole.CUSTOMER)));
        BeneficiaryEntity beneficiary = new BeneficiaryEntity("customer-1", "123456789012", "MUMB", "Other");
        when(beneficiaries.findByOwnerSubjectId("customer-1")).thenReturn(List.of(beneficiary));

        assertEquals(List.of(beneficiary),
            service.getCustomerBeneficiaries(authentication("customer-1", "CUSTOMER")));
        verify(beneficiaries).findByOwnerSubjectId("customer-1");
        verifyNoMoreInteractions(beneficiaries);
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
}
