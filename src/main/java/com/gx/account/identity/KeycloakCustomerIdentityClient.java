package com.gx.account.identity;

import jakarta.ws.rs.NotFoundException;
import org.keycloak.OAuth2Constants;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.KeycloakBuilder;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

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

    @Override
    public Optional<CustomerIdentity> findBySubjectId(String subjectId) {
        try (Keycloak keycloak = KeycloakBuilder.builder()
                .serverUrl(serverUrl)
                .realm(adminRealm)
                .username(adminUsername)
                .password(adminPassword)
                .clientId("admin-cli")
                .grantType(OAuth2Constants.PASSWORD)
                .build()) {
            try {
                UserRepresentation user = keycloak.realm(realm).users().get(subjectId).toRepresentation();
                List<String> realmRoles = user.getRealmRoles();
                boolean customerRole = realmRoles != null && realmRoles.contains("CUSTOMER")
                        && !realmRoles.contains("ADMIN");
                boolean enabled = Boolean.TRUE.equals(user.isEnabled());
                return Optional.of(new CustomerIdentity(user.getId(), customerRole, enabled, !enabled));
            } catch (NotFoundException ignored) {
                return Optional.empty();
            }
        }
    }
}
