package com.gx.account.controller;

import com.gx.account.api.AdminProfilesApi;
import com.gx.account.identity.CustomerIdentity;
import com.gx.account.model.AssignRoleRequest;
import com.gx.account.model.PendingUser;
import com.gx.account.model.UserRoleAssignment;
import com.gx.account.service.UserIdentityService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

@RestController
public class AdminProfilesController implements AdminProfilesApi {
    private final UserIdentityService identityService;

    public AdminProfilesController(UserIdentityService identityService) {
        this.identityService = identityService;
    }

    private Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<PendingUser>> getPendingUsers() {
        List<PendingUser> users = identityService.listPendingUsers(authentication()).stream()
                .map(AdminProfilesController::toPendingUser)
                .toList();
        return ResponseEntity.ok(users);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PendingUser> getPendingUser(String subjectId) {
        return ResponseEntity.ok(toPendingUser(identityService.getPendingUser(authentication(), subjectId)));
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserRoleAssignment> assignUserRole(String subjectId, AssignRoleRequest request) {
        String role = request.getRole().getValue();
        identityService.assignRole(authentication(), subjectId, role);
        UserRoleAssignment result = new UserRoleAssignment(subjectId,
                UserRoleAssignment.RoleEnum.fromValue(role), UserRoleAssignment.StatusEnum.ASSIGNED);
        return ResponseEntity.ok(result);
    }

    private static PendingUser toPendingUser(CustomerIdentity identity) {
        PendingUser pending = new PendingUser(identity.subjectId(), identity.username(), PendingUser.StatusEnum.PENDING);
        pending.setEmail(identity.email());
        pending.setFirstName(identity.firstName());
        pending.setLastName(identity.lastName());
        if (identity.registrationTime() != null) {
            pending.setRegistrationTime(
                    OffsetDateTime.ofInstant(identity.registrationTime(), ZoneOffset.UTC));
        }
        return pending;
    }
}
