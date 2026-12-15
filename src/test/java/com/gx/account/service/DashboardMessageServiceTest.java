package com.gx.account.service;

import com.gx.account.model.DashboardMessage;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DashboardMessageServiceTest {
    private final DashboardMessageService service = new DashboardMessageService();

    @Test
    void returnsExactDashboardMessage() {
        DashboardMessage result = service.getDashboardMessage();

        assertThat(result.getDashboardMessage()).isEqualTo("Hello, this is GX Bank");
    }
}
