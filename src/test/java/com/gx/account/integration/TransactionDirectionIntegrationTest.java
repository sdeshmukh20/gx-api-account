package com.gx.account.integration;

import com.gx.account.model.AccountEntity;
import com.gx.account.model.BankCustomer;
import com.gx.account.model.CustomerRole;
import com.gx.account.model.PaymentEntity;
import com.gx.account.repository.AccountRepository;
import com.gx.account.repository.BankCustomerRepository;
import com.gx.account.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TransactionDirectionIntegrationTest {
    @Autowired private MockMvc mvc;
    @Autowired private BankCustomerRepository customers;
    @Autowired private AccountRepository accounts;
    @Autowired private PaymentRepository payments;

    private JwtRequestPostProcessor customer(String subject) {
        return jwt().jwt(token -> token.subject(subject)
                        .claim("realm_access", Map.of("roles", List.of("CUSTOMER"))))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }

    @Test
    void bothParticipantsSeeTheirDirectionAndUnrelatedCustomerSeesNothing() throws Exception {
        for (String subject : List.of("sender", "recipient", "unrelated")) {
            customers.save(new BankCustomer(subject, subject, CustomerRole.CUSTOMER));
        }
        accounts.save(new AccountEntity("111111111111", "sender", "MUMB"));
        accounts.save(new AccountEntity("222222222222", "recipient", "AHMD"));
        payments.saveAndFlush(new PaymentEntity(UUID.randomUUID().toString(), "sender", "111111111111",
                "222222222222", "AHMD", new BigDecimal("59.00")));

        mvc.perform(get("/api/payments").with(customer("sender")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].direction").value("OUTGOING"));
        mvc.perform(get("/api/payments").with(customer("recipient")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].direction").value("INCOMING"));
        mvc.perform(get("/api/payments").with(customer("unrelated")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void transferBetweenOwnedAccountsAppearsOnceAsSelfTransfer() throws Exception {
        customers.save(new BankCustomer("self", "self", CustomerRole.CUSTOMER));
        accounts.save(new AccountEntity("333333333333", "self", "MUMB"));
        accounts.save(new AccountEntity("444444444444", "self", "BANG"));
        payments.saveAndFlush(new PaymentEntity(UUID.randomUUID().toString(), "self", "333333333333",
                "444444444444", "BANG", new BigDecimal("10.00")));
        mvc.perform(get("/api/payments").with(customer("self")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].direction").value("SELF_TRANSFER"));
    }
}