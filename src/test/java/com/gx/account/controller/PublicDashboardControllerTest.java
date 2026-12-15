package com.gx.account.controller;

import com.gx.account.api.PublicDashboardApi;
import com.gx.account.model.DashboardMessage;
import com.gx.account.service.DashboardMessageService;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

class PublicDashboardControllerTest {
    @Test
    void implementsGeneratedContractAndDelegatesToService() {
        PublicDashboardController controller = new PublicDashboardController(new DashboardMessageService());

        assertThat(controller).isInstanceOf(PublicDashboardApi.class);
        ResponseEntity<DashboardMessage> response = controller.getDashboardMessage();

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getDashboardMessage()).isEqualTo("Hello, this is GX Bank");
    }
}
