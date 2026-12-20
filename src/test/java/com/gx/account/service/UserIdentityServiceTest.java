package com.gx.account.service;

import com.gx.account.exception.BusinessException;
import com.gx.account.exception.ErrorCode;
import com.gx.account.identity.CustomerIdentity;
import com.gx.account.identity.CustomerIdentityClient;
import com.gx.account.model.AuditRecord;
import com.gx.account.repository.AuditRecordRepository;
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

class UserIdentityServiceTest {
    private CustomerIdentityClient identityClient;
    private AuditRecordRepository audits;
    private UserIdentityService service;

    @BeforeEach
    void setUp() {
        identityClient = mock(CustomerIdentityClient.class);
        audits = mock(AuditRecordRepository.class);
        service = new UserIdentityService(identityClient, audits);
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
    void listsOnlyPendingUsersForAdmin() {
        CustomerIdentity pending = new CustomerIdentity("subject-1", "pending", "pending@example.com",
                "Pending", "User", false, false, true, false);
        when(identityClient.findPendingUsers()).thenReturn(List.of(pending));

        assertEquals(List.of(pending), service.listPendingUsers(authentication("admin-1", "ADMIN")));
    }

    @Test
    void assignsRoleAndAuditsOnce() {
        CustomerIdentity pending = new CustomerIdentity("subject-1", "pending", "pending@example.com",
                "Pending", "User", false, false, true, false);
        when(identityClient.findPendingUserBySubjectId("subject-1")).thenReturn(Optional.of(pending));

        assertEquals("CUSTOMER", service.assignRole(authentication("admin-1", "ADMIN"), "subject-1", "CUSTOMER"));

        verify(identityClient).assignRole("subject-1", "CUSTOMER");
        verify(audits).save(any(AuditRecord.class));
    }

    @Test
    void roleAssignmentRejectsCustomerAndAdminConflict() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> service.assignRole(authentication("customer-1", "CUSTOMER"), "subject-1", "ADMIN"));
        assertEquals(ErrorCode.FORBIDDEN, error.getErrorCode());
        verifyNoInteractions(identityClient);
    }

    @Test
    void getMyProfileUsesJwtSubjectAndKeycloakDetails() {
        CustomerIdentity identity = new CustomerIdentity("subject-1", "customer", "customer@example.com",
                "Test", "Customer", true, false, true, false);
        when(identityClient.findBySubjectId("subject-1")).thenReturn(Optional.of(identity));

        assertEquals(identity, service.getMyProfile(authentication("subject-1", "CUSTOMER")));
        verify(identityClient).findBySubjectId("subject-1");
    }
}
