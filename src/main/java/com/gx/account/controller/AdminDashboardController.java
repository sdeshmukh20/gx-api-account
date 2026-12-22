package com.gx.account.controller;

import com.gx.account.api.AdminDashboardApi;
import com.gx.account.model.AdminDashboardSummary;
import com.gx.account.model.IfscAccountCount;
import com.gx.account.service.BankingService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class AdminDashboardController implements AdminDashboardApi {
    private final BankingService bankingService;

    public AdminDashboardController(BankingService bankingService) {
        this.bankingService = bankingService;
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AdminDashboardSummary> getAdminDashboard() {
        BankingService.AdminDashboardData data = bankingService.getAdminDashboard(
                SecurityContextHolder.getContext().getAuthentication());
        List<IfscAccountCount> counts = data.ifscCounts().stream()
                .map(item -> new IfscAccountCount(
                        item.ifscCode(), item.city(), item.state(), item.accountCount()))
                .toList();
        AdminDashboardSummary summary = new AdminDashboardSummary(
                Math.toIntExact(data.totalCustomers()), data.totalAccounts(), counts);
        return ResponseEntity.ok(summary);
    }
}
