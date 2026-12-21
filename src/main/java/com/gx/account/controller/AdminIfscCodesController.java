package com.gx.account.controller;

import com.gx.account.api.AdminIfscCodesApi;
import com.gx.account.model.CreateIfscCodeRequest;
import com.gx.account.model.IfscCode;
import com.gx.account.service.BankingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class AdminIfscCodesController implements AdminIfscCodesApi {
    private final BankingService bankingService;

    public AdminIfscCodesController(BankingService bankingService) {
        this.bankingService = bankingService;
    }

    private Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<IfscCode>> listAdminIfscCodes() {
        List<IfscCode> result = bankingService.listAdminIfscCodes(authentication()).stream()
                .map(entity -> new IfscCode(entity.getIfscCode(), entity.getCity(), entity.getState()))
                .toList();
        return ResponseEntity.ok(result);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<IfscCode> createAdminIfscCode(CreateIfscCodeRequest request) {
        com.gx.account.model.IfscCodeEntity entity = bankingService.createAdminIfscCode(
                authentication(), request.getIfscCode(), request.getCity(), request.getState());
        IfscCode result = new IfscCode(entity.getIfscCode(), entity.getCity(), entity.getState());
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }
}
