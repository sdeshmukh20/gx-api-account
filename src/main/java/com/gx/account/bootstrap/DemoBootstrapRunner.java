package com.gx.account.bootstrap;

import com.gx.account.model.*;
import com.gx.account.repository.*;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

@Component
@Profile({"demo", "local"})
public class DemoBootstrapRunner implements ApplicationRunner {
    private final BankCustomerRepository customers;
    private final AccountRepository accounts;
    private final BeneficiaryRepository beneficiaries;

    public DemoBootstrapRunner(BankCustomerRepository customers, AccountRepository accounts,
                               BeneficiaryRepository beneficiaries) {
        this.customers = customers;
        this.accounts = accounts;
        this.beneficiaries = beneficiaries;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void run(ApplicationArguments args) throws Exception {
        try (InputStream input = new ClassPathResource("bootstrap-demo.yaml").getInputStream()) {
            Map<String, Object> yaml = new Yaml().load(input);

            for (Map<String, Object> row : (List<Map<String, Object>>) yaml.get("customers")) {
                String subjectId = (String) row.get("subjectId");
                if (customers.findById(subjectId).isEmpty()) {
                    customers.save(new BankCustomer(subjectId, (String) row.get("bankingKey"),
                            CustomerRole.valueOf((String) row.get("role"))));
                }
            }

            for (Map<String, Object> row : (List<Map<String, Object>>) yaml.get("accounts")) {
                String accountNumber = (String) row.get("accountNumber");
                if (accounts.findByAccountNumber(accountNumber).isEmpty()) {
                    accounts.save(new AccountEntity(accountNumber, (String) row.get("customerSubjectId")));
                }
            }

            for (Map<String, Object> row : (List<Map<String, Object>>) yaml.get("beneficiaries")) {
                String owner = (String) row.get("ownerSubjectId");
                String accountNumber = (String) row.get("accountNumber");
                if (beneficiaries.findByOwnerSubjectIdAndAccountNumber(owner, accountNumber).isEmpty()) {
                    beneficiaries.save(new BeneficiaryEntity(owner, (String) row.get("beneficiaryName"),
                            (String) row.get("accountHolderName"), accountNumber,
                            (String) row.get("ifsc"), (String) row.get("nickname")));
                }
            }
        }
    }
}
