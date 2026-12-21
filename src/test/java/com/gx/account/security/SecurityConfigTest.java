package com.gx.account.security;

import com.gx.account.controller.AccountsController;
import com.gx.account.controller.AdminCustomersController;
import com.gx.account.controller.AdminIfscCodesController;
import com.gx.account.controller.BeneficiariesController;
import com.gx.account.service.BankingService;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.Jwt;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityConfigTest {
    @Test
    void mapsKeycloakRealmRolesToGrantedAuthorities() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("subject-1")
                .claim("realm_access", Map.of("roles", List.of("ADMIN", "CUSTOMER")))
                .build();

        Collection<?> authorities = new SecurityConfig().jwtAuthenticationConverter().convert(jwt).getAuthorities();

        assertThat(authorities)
                .extracting(Object::toString)
                .containsExactlyInAnyOrder("ROLE_ADMIN", "ROLE_CUSTOMER");
    }

    @Test
    void returnsNoRolesWhenRealmAccessIsMissing() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("subject-1")
                .build();

        Collection<?> authorities = new SecurityConfig().jwtAuthenticationConverter().convert(jwt).getAuthorities();

        assertThat(authorities).isEmpty();
    }

    @Test
    void appliesPreAuthorizeOnlyToControllerMethods() {
        assertThat(adminMethods(AdminIfscCodesController.class)).allMatch(this::hasAdminPreAuthorize);
        assertThat(adminMethods(AdminCustomersController.class)).allMatch(this::hasAdminPreAuthorize);
        assertThat(accountMethods(AccountsController.class))
                .extracting(method -> method.getAnnotation(PreAuthorize.class).value())
                .containsExactlyInAnyOrder("hasRole('ADMIN')", "hasRole('CUSTOMER')");
        assertThat(beneficiaryMethods(BeneficiariesController.class))
                .extracting(method -> method.getAnnotation(PreAuthorize.class).value())
                .containsOnly("hasRole('CUSTOMER')");

        for (Method method : BankingService.class.getDeclaredMethods()) {
            assertThat(method.isAnnotationPresent(PreAuthorize.class))
                    .as("Service method %s must not declare HTTP role authorization", method.getName())
                    .isFalse();
        }
    }

    private List<Method> adminMethods(Class<?> controllerClass) {
        return List.of(controllerClass.getDeclaredMethods()).stream()
                .filter(method -> method.isAnnotationPresent(PreAuthorize.class))
                .toList();
    }

    private List<Method> accountMethods(Class<?> controllerClass) {
        return List.of(controllerClass.getDeclaredMethods()).stream()
                .filter(method -> method.isAnnotationPresent(PreAuthorize.class))
                .toList();
    }

    private List<Method> beneficiaryMethods(Class<?> controllerClass) {
        return List.of(controllerClass.getDeclaredMethods()).stream()
                .filter(method -> method.isAnnotationPresent(PreAuthorize.class))
                .toList();
    }

    private boolean hasAdminPreAuthorize(Method method) {
        return "hasRole('ADMIN')".equals(method.getAnnotation(PreAuthorize.class).value());
    }
}
