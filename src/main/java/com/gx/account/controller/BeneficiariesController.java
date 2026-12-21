package com.gx.account.controller;

import com.gx.account.api.BeneficiariesApi;
import com.gx.account.model.Beneficiary;
import com.gx.account.model.BeneficiaryEntity;
import com.gx.account.model.CreateBeneficiaryRequest;
import com.gx.account.service.BankingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class BeneficiariesController implements BeneficiariesApi {
    private final BankingService bankingService;

    public BeneficiariesController(BankingService bankingService) {
        this.bankingService = bankingService;
    }

    private Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    @Override
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<Beneficiary> addBeneficiary(CreateBeneficiaryRequest request) {
        BeneficiaryEntity entity = bankingService.addBeneficiary(authentication(),
                request.getBeneficiaryName(), request.getAccountHolderName(), request.getAccountNumber(),
                request.getIfscCode(), request.getNickname());
        return ResponseEntity.status(HttpStatus.CREATED).body(toContract(entity));
    }

    @Override
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<List<Beneficiary>> getCustomerBeneficiaries() {
        List<Beneficiary> result = bankingService.getCustomerBeneficiaries(authentication()).stream()
                .map(BeneficiariesController::toContract).toList();
        return ResponseEntity.ok(result);
    }

    private static Beneficiary toContract(BeneficiaryEntity entity) {
        return new Beneficiary(entity.getBeneficiaryName(), entity.getAccountHolderName(),
                entity.getAccountNumber(), entity.getIfscCode(), entity.getNickname());
    }
}
