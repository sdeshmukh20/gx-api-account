package com.gx.account.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

@EnableMethodSecurity
@Configuration
public class SecurityConfig {
    @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}")
    private String issuerUri;

    @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}")
    private String jwkSetUri;

    @Value("${gx.oidc.audience:gxweb}")
    private String audience;

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Collection<GrantedAuthority> authorities = new ArrayList<>();
            Map<String, Object> realmAccess = jwt.getClaim("realm_access");
            if (realmAccess == null) {
                return authorities;
            }
            Object rawRoles = realmAccess.get("roles");
            if (!(rawRoles instanceof Collection<?> roles)) {
                return authorities;
            }
            for (Object role : roles) {
                if (role != null) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
                }
            }
            return authorities;
        });
        return converter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/api/public/dashboard-message").permitAll()
                .requestMatchers("/api/public/**").permitAll()
                .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                .anyRequest().authenticated()
            )
            .oauth2ResourceServer(oauth -> oauth
                .jwt(jwt -> jwt
                    .decoder(jwtDecoder())
                    .jwtAuthenticationConverter(jwtAuthenticationConverter()))
                .authenticationEntryPoint((request, response, exception) -> {
                    String requestId = request.getHeader("X-Request-ID");
                    if (requestId == null || requestId.isBlank()) {
                        requestId = UUID.randomUUID().toString();
                    }
                    response.setHeader("X-Request-ID", requestId);
                    response.setStatus(HttpStatus.UNAUTHORIZED.value());
                    response.setHeader("Content-Type", "application/json");
                    response.getWriter().write("{\"code\":\"ER_401\",\"message\":\"Authentication required\",\"requestId\":\"" + requestId + "\"}");
                })
                .accessDeniedHandler((request, response, exception) -> {
                    String requestId = request.getHeader("X-Request-ID");
                    if (requestId == null || requestId.isBlank()) {
                        requestId = UUID.randomUUID().toString();
                    }
                    response.setHeader("X-Request-ID", requestId);
                    response.setStatus(HttpStatus.FORBIDDEN.value());
                    response.setHeader("Content-Type", "application/json");
                    response.getWriter().write("{\"code\":\"ER_403\",\"message\":\"Access denied\",\"requestId\":\"" + requestId + "\"}");
                })
            );
        return http.build();
    }

    @Bean
    public JwtDecoder jwtDecoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
        OAuth2TokenValidator<Jwt> withIssuer = JwtValidators.createDefaultWithIssuer(issuerUri);
        OAuth2TokenValidator<Jwt> withAudience = jwt -> {
            Object claim = jwt.getClaims().get("aud");
            Object azp = jwt.getClaims().get("azp");
            boolean valid = audience.equals(azp);
            if (!valid) {
                if (claim instanceof String) {
                    valid = audience.equals(claim);
                } else if (claim instanceof Collection<?> values) {
                    valid = values.contains(audience);
                }
            }
            if (!valid) {
                return OAuth2TokenValidatorResult.failure(new OAuth2Error(
                        "invalid_audience", "The required audience is missing", null));
            }
            return OAuth2TokenValidatorResult.success();
        };
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(withIssuer, withAudience));
        return decoder;
    }
}
