package com.tradex.analytics;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tradex.analytics.repository.DailySnapshotRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PortfolioAnalyticsIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private DailySnapshotRepository snapshotRepository;

    private String registerAndGetToken(String email, String username) throws Exception {
        String body = """
                {
                  "email": "%s",
                  "username": "%s",
                  "fullName": "Analytics Test User",
                  "password": "Password123!",
                  "initialCapital": 1000000
                }
                """.formatted(email, username);
        MvcResult res = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return root.path("data").path("accessToken").asText();
    }

    @Test
    void unauthenticatedRequestsAreRejectedWith401() throws Exception {
        mockMvc.perform(get("/api/v1/analytics/portfolio/summary"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/analytics/portfolio/snapshots/capture"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void portfolioAnalyticsEndpointsWorkAndSnapshotCaptureIsIdempotent() throws Exception {
        String token = registerAndGetToken("pa_test_1@tradex.local", "pa_test_user1");
        String auth = "Bearer " + token;

        // 1. Summary
        mockMvc.perform(get("/api/v1/analytics/portfolio/summary").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalEquityInr").value(1000000.0))
                .andExpect(jsonPath("$.data.baseCurrency").value("INR"));

        // 2. Capture snapshot twice => idempotent (first created=true, second created=false)
        mockMvc.perform(post("/api/v1/analytics/portfolio/snapshots/capture").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.created").value(true))
                .andExpect(jsonPath("$.data.timezone").value("Asia/Kolkata"));

        long countAfterFirst = snapshotRepository.count();

        mockMvc.perform(post("/api/v1/analytics/portfolio/snapshots/capture").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.created").value(false));

        assertThat(snapshotRepository.count()).isEqualTo(countAfterFirst);

        // 3. History, returns, allocation, attribution, benchmarks, performance
        mockMvc.perform(get("/api/v1/analytics/portfolio/history").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INSUFFICIENT_DATA"))
                .andExpect(jsonPath("$.data.pointCount").value(1));

        mockMvc.perform(get("/api/v1/analytics/portfolio/returns").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.twrStatus").value("INSUFFICIENT_DATA"))
                .andExpect(jsonPath("$.data.externalCashflowCount").value(1));

        mockMvc.perform(get("/api/v1/analytics/portfolio/allocation").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OK"))
                .andExpect(jsonPath("$.data.reconciledPctSum").value(100.0));

        mockMvc.perform(get("/api/v1/analytics/portfolio/attribution").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("EMPTY"));

        mockMvc.perform(get("/api/v1/analytics/portfolio/benchmarks?period=3M").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.period").value("3M"))
                .andExpect(jsonPath("$.data.benchmarks").isArray());

        mockMvc.perform(get("/api/v1/analytics/portfolio/benchmarks?period=ALL").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.period").value("ALL"))
                .andExpect(jsonPath("$.data.benchmarks[0].status").value("OK"));

        mockMvc.perform(get("/api/v1/analytics/portfolio/performance?period=1M").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.selectedPeriod.period").value("1M"));

        // 4. Existing trading analytics endpoint unaffected
        mockMvc.perform(get("/api/v1/analytics/performance").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 5. Validation errors
        mockMvc.perform(get("/api/v1/analytics/portfolio/performance?period=INVALID").header("Authorization", auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(get("/api/v1/analytics/portfolio/history?from=2027-02-01&to=2027-01-01").header("Authorization", auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void usersCannotSeeEachOthersPortfolioAnalytics() throws Exception {
        String tokenA = registerAndGetToken("pa_iso_a@tradex.local", "pa_iso_user_a");
        String tokenB = registerAndGetToken("pa_iso_b@tradex.local", "pa_iso_user_b");

        MvcResult resA = mockMvc.perform(get("/api/v1/analytics/portfolio/summary")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk()).andReturn();
        MvcResult resB = mockMvc.perform(get("/api/v1/analytics/portfolio/summary")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk()).andReturn();

        String accA = objectMapper.readTree(resA.getResponse().getContentAsString()).path("data").path("accountNumber").asText();
        String accB = objectMapper.readTree(resB.getResponse().getContentAsString()).path("data").path("accountNumber").asText();
        assertThat(accA).isNotEqualTo(accB);
    }
}
