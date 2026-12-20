package com.gx.account.integration;

import com.gx.account.Application;
import com.gx.account.api.PublicDashboardApi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = Application.class)
@AutoConfigureMockMvc
class PublicDashboardIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void publicRouteIsAnonymousAndPreservesRequestId() throws Exception {
        mockMvc.perform(get("/api/public/dashboard-message")
                .header("X-Request-ID", "dashboard-backend-003")
                .accept("application/json"))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith("application/json"))
            .andExpect(jsonPath("$.dashboardMessage").value("Hello, this is GX Bank"))
            .andExpect(header().string("X-Request-ID", "dashboard-backend-003"));
    }

    @Test
    void absentRequestIdGeneratesResponseRequestId() throws Exception {
        mockMvc.perform(get("/api/public/dashboard-message").accept("application/json"))
            .andExpect(status().isOk())
            .andExpect(header().exists("X-Request-ID"));
    }

    @Test
    void contractOperationMatchesGeneratedInterfacePath() {
        assertThat(PublicDashboardApi.PATH_GET_DASHBOARD_MESSAGE)
            .isEqualTo("/api/public/dashboard-message");
    }

    @Test
    void unsupportedPostToPublicPathIsRejected() throws Exception {
        mockMvc.perform(post("/api/public/dashboard-message")
                .header("X-Request-ID", "negative-method-003"))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(header().string("X-Request-ID", "negative-method-003"));
    }

    @Test
    void unknownRouteReturnsNotFoundAndPreservesRequestId() throws Exception {
        mockMvc.perform(get("/api/public/not-a-dashboard-route")
                .header("X-Request-ID", "negative-route-003"))
            .andExpect(status().isNotFound())
            .andExpect(header().string("X-Request-ID", "negative-route-003"));
    }

    @Test
    void protectedAccountRouteRequiresBearerToken() throws Exception {
        mockMvc.perform(get("/api/account/profile")
                .header("X-Request-ID", "protected-negative-013")
                .accept("application/json"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string("X-Request-ID", "protected-negative-013"))
            .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }
}
