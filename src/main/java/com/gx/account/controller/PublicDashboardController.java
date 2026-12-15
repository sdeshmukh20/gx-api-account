package com.gx.account.controller;

import com.gx.account.api.PublicDashboardApi;
import com.gx.account.model.DashboardMessage;
import com.gx.account.service.DashboardMessageService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PublicDashboardController implements PublicDashboardApi {
    private final DashboardMessageService dashboardMessageService;

    public PublicDashboardController(DashboardMessageService dashboardMessageService) {
        this.dashboardMessageService = dashboardMessageService;
    }

    @Override
    public ResponseEntity<DashboardMessage> getDashboardMessage() {
        return ResponseEntity.ok(dashboardMessageService.getDashboardMessage());
    }
}
