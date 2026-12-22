package com.gx.account.integration;

import com.gx.account.model.AccountEntity;
import com.gx.account.model.BankCustomer;
import com.gx.account.model.CustomerRole;
import com.gx.account.repository.AccountRepository;
import com.gx.account.repository.BankCustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BeneficiaryIntegrationTest {
    private static final String REQUEST = """
            {"accountNumber":"123456789012","ifscCode":"MUMB","nickname":"Other customer"}
            """;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private BankCustomerRepository customers;
    @Autowired
    private AccountRepository accounts;

    @BeforeEach
    void setUp() {
        customers.save(new BankCustomer("hotfix-owner", "hotfix-owner", CustomerRole.CUSTOMER));
        customers.save(new BankCustomer("hotfix-other", "hotfix-other", CustomerRole.CUSTOMER));
        accounts.save(new AccountEntity("123456789012", "hotfix-other", "MUMB"));
    }

    private JwtRequestPostProcessor customer(String subject) {
        return jwt().jwt(token -> token.subject(subject)
                        .claim("realm_access", Map.of("roles", List.of("CUSTOMER"))))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }

    @Test
    void crossCustomerBeneficiaryPersistsOnlyInTheOwnersList() throws Exception {
        mvc.perform(post("/api/beneficiaries").with(customer("hotfix-owner"))
                        .contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountNumber").value("123456789012"))
                .andExpect(jsonPath("$.ifscCode").value("MUMB"));

        mvc.perform(get("/api/beneficiaries").with(customer("hotfix-owner")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/beneficiaries").with(customer("hotfix-other")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mvc.perform(post("/api/beneficiaries").with(customer("hotfix-owner"))
                        .contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidIfscAndUnauthorizedRequestsDoNotCreateBeneficiaries() throws Exception {
        mvc.perform(post("/api/beneficiaries").with(customer("hotfix-owner"))
                        .contentType(MediaType.APPLICATION_JSON).content(REQUEST.replace("MUMB", "BANG")))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/beneficiaries").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/beneficiaries").with(jwt()
                        .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/beneficiaries").with(customer("hotfix-owner")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}