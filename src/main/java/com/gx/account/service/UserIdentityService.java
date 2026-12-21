package com.gx.account.service;

import com.gx.account.exception.BusinessException;
import com.gx.account.exception.ErrorCode;
import com.gx.account.identity.CustomerIdentity;
import com.gx.account.identity.CustomerIdentityClient;
import com.gx.account.model.AuditRecord;
import com.gx.account.repository.AuditRecordRepository;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class UserIdentityService {
    private final CustomerIdentityClient identityClient;
    private final AuditRecordRepository audits;

    public UserIdentityService(CustomerIdentityClient identityClient, AuditRecordRepository audits) {
        this.identityClient = identityClient;
        this.audits = audits;
    }

    private Jwt jwt(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return jwtAuthentication.getToken();
    }

    private void requireAdmin(Authentication authentication) {
        Jwt jwt = jwt(authentication);
        Map<String, Object> realmAccess = jwt.getClaim("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> values)
                || !values.contains("ADMIN") || values.contains("CUSTOMER")) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    public List<CustomerIdentity> listPendingUsers(Authentication authentication) {
        requireAdmin(authentication);
        return identityClient.findPendingUsers();
    }

    public CustomerIdentity getPendingUser(Authentication authentication, String subjectId) {
        requireAdmin(authentication);
        if (subjectId == null || subjectId.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "subjectId", "Subject ID is required.");
        }
        return identityClient.findPendingUserBySubjectId(subjectId).orElseThrow(
                () -> new BusinessException(ErrorCode.NOT_FOUND, "subjectId", "Registered user is not pending or has no pending role request."));
    }

    public String assignRole(Authentication authentication, String subjectId, String role) {
        requireAdmin(authentication);
        if (subjectId == null || subjectId.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "subjectId", "Subject ID is required.");
        }
        if (!Set.of("ADMIN", "CUSTOMER").contains(role)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "role", "Role must be ADMIN or CUSTOMER.");
        }

        CustomerIdentity pending = identityClient.findPendingUserBySubjectId(subjectId).orElseThrow(
                () -> new BusinessException(ErrorCode.NOT_FOUND, "subjectId", "Registered user is not pending or has no pending role request."));
        try {
            identityClient.assignRole(pending.subjectId(), role);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "subjectId", "Pending user not found.");
        } catch (RuntimeException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }

        audits.save(new AuditRecord(jwt(authentication).getSubject(), pending.subjectId(),
                "ROLE_ASSIGN", "Assigned " + role + " realm role", MDC.get("request-id")));
        return role;
    }

    public CustomerIdentity getMyProfile(Authentication authentication) {
        String subjectId = jwt(authentication).getSubject();
        CustomerIdentity identity = identityClient.findBySubjectId(subjectId).orElseThrow(
                () -> new BusinessException(ErrorCode.NOT_FOUND, "subjectId", "Authenticated user not found in Keycloak."));
        if (!identity.enabled()) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "subjectId", "Authenticated user is disabled.");
        }
        boolean admin = identity.adminRole();
        boolean customer = identity.customerRole();
        if (admin == customer) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "role", "Authenticated user must have exactly one GX Bank role.");
        }
        return identity;
    }
}
