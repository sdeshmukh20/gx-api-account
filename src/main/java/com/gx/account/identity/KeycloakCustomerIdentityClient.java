package com.gx.account.identity;

import jakarta.ws.rs.NotFoundException;
import org.keycloak.OAuth2Constants;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.KeycloakBuilder;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component
public class KeycloakCustomerIdentityClient implements CustomerIdentityClient {
    private final String serverUrl;
    private final String realm;
    private final String adminRealm;
    private final String adminUsername;
    private final String adminPassword;

    public KeycloakCustomerIdentityClient(
            @Value("${gx.identity.keycloak.server-url:http://gx-identity-server-ticket-017:8080}") String serverUrl,
            @Value("${gx.identity.realm:gxbank}") String realm,
            @Value("${gx.identity.admin.realm:master}") String adminRealm,
            @Value("${gx.identity.admin.username:admin}") String adminUsername,
            @Value("${gx.identity.admin.password:admin}") String adminPassword) {
        this.serverUrl = serverUrl;
        this.realm = realm;
        this.adminRealm = adminRealm;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
    }

    private Keycloak keycloak() {
        return KeycloakBuilder.builder()
                .serverUrl(serverUrl)
                .realm(adminRealm)
                .username(adminUsername)
                .password(adminPassword)
                .clientId("admin-cli")
                .grantType(OAuth2Constants.PASSWORD)
                .build();
    }

    private CustomerIdentity identity(UserRepresentation user) {
        List<RoleRepresentation> roles = new ArrayList<>();
        try (Keycloak keycloak = keycloak()) {
            roles.addAll(keycloak.realm(realm).users().get(user.getId()).roles().realmLevel().listAll());
        }
        boolean customerRole = roles.stream().anyMatch(role -> "CUSTOMER".equals(role.getName()));
        boolean adminRole = roles.stream().anyMatch(role -> "ADMIN".equals(role.getName()));
        Instant registrationTime = user.getCreatedTimestamp() == null
                ? null
                : Instant.ofEpochMilli(user.getCreatedTimestamp());
        return new CustomerIdentity(user.getId(), user.getUsername(), user.getEmail(),
                user.getFirstName(), user.getLastName(), customerRole, adminRole,
                Boolean.TRUE.equals(user.isEnabled()), !Boolean.TRUE.equals(user.isEnabled()), registrationTime);
    }

    @Override
    public Optional<CustomerIdentity> findBySubjectId(String subjectId) {
        try (Keycloak keycloak = keycloak()) {
            try {
                UserRepresentation user = keycloak.realm(realm).users().get(subjectId).toRepresentation();
                return Optional.of(identity(user));
            } catch (NotFoundException ignored) {
                return Optional.empty();
            }
        }
    }

    @Override
    public List<CustomerIdentity> findPendingUsers() {
        List<CustomerIdentity> pending = new ArrayList<>();
        try (Keycloak keycloak = keycloak()) {
            for (UserRepresentation user : keycloak.realm(realm).users().list()) {
                CustomerIdentity identity = identity(user);
                if (identity.enabled() && !identity.adminRole() && !identity.customerRole()) {
                    pending.add(identity);
                }
            }
        }
        return pending;
    }

    @Override
    public Optional<CustomerIdentity> findPendingUserBySubjectId(String subjectId) {
        return findBySubjectId(subjectId).filter(identity -> identity.enabled()
                && !identity.adminRole() && !identity.customerRole());
    }

    @Override
    public List<CustomerIdentity> findCustomerUsers() {
        List<CustomerIdentity> customers = new ArrayList<>();
        try (Keycloak keycloak = keycloak()) {
            for (UserRepresentation user : keycloak.realm(realm).users().list()) {
                CustomerIdentity identity = identity(user);
                if (identity.enabled() && identity.customerRole() && !identity.adminRole()) {
                    customers.add(identity);
                }
            }
        }
        return customers;
    }

    @Override
    public Optional<CustomerIdentity> findCustomerUserBySubjectId(String subjectId) {
        return findBySubjectId(subjectId).filter(identity -> identity.enabled()
                && identity.customerRole() && !identity.adminRole());
    }

    @Override
    public synchronized void assignRole(String subjectId, String role) {
        try (Keycloak keycloak = keycloak()) {
            var userRoles = keycloak.realm(realm).users().get(subjectId).roles().realmLevel();
            RoleRepresentation customer = keycloak.realm(realm).roles().get("CUSTOMER").toRepresentation();
            RoleRepresentation admin = keycloak.realm(realm).roles().get("ADMIN").toRepresentation();
            List<RoleRepresentation> conflicting = "CUSTOMER".equals(role)
                    ? List.of(admin) : List.of(customer);

            userRoles.remove(conflicting);
            try {
                userRoles.add(List.of("CUSTOMER".equals(role) ? customer : admin));
            } catch (RuntimeException assignmentFailure) {
                userRoles.add(conflicting);
                throw assignmentFailure;
            }
        } catch (NotFoundException ignored) {
            throw new IllegalArgumentException("subjectId", ignored);
        }
    }
}
