package com.gx.accountservice;

import com.gx.accountservice.api.DashboardApi;
import com.gx.accountservice.model.DashboardMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DashboardController implements DashboardApi {

    private final String dashboardMessage;

    public DashboardController(@Value("${app.public.dashboard-message}") String dashboardMessage) {
        this.dashboardMessage = dashboardMessage;
    }

    @Override
    public ResponseEntity<DashboardMessage> getDashboardMessage() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new DashboardMessage(dashboardMessage));
    }
}
