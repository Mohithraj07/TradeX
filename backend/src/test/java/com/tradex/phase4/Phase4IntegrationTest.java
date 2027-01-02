package com.tradex.phase4;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tradex.alert.service.AlertEngineService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase4IntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AlertEngineService alertEngineService;

    private String register(String email, String username) throws Exception {
        String body = """
                {"email":"%s","username":"%s","fullName":"P4 User","password":"Password123!","initialCapital":1000000}
                """.formatted(email, username);
        MvcResult res = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("accessToken").asText();
    }

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/v1/analytics/risk/summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/alerts")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/notifications")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/journal/insights")).andExpect(status().isUnauthorized());
    }

    @Test
    void alertsEvaluationIsIdempotentAndIsolatedAcrossUsers() throws Exception {
        String authA = "Bearer " + register("p4_a@tradex.local", "p4_user_a");
        String authB = "Bearer " + register("p4_b@tradex.local", "p4_user_b");

        // Alert designed to trigger immediately (PRICE_ABOVE 1 INR for RELIANCE)
        MvcResult created = mockMvc.perform(post("/api/v1/alerts")
                        .header("Authorization", authA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"symbol":"RELIANCE","exchangeCode":"NSE","alertType":"PRICE_ABOVE","thresholdValue":1,"triggerMode":"ONCE"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String alertId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asText();

        // User B cannot see or delete User A's alert (404)
        mockMvc.perform(get("/api/v1/alerts/" + alertId).header("Authorization", authB))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/alerts/" + alertId).header("Authorization", authB))
                .andExpect(status().isNotFound());

        // Evaluate twice -> triggers only ONCE (idempotent!)
        int first = alertEngineService.evaluateEnabledAlerts();
        int second = alertEngineService.evaluateEnabledAlerts();
        assertThat(first).isGreaterThanOrEqualTo(1);
        assertThat(second).isEqualTo(0);

        // User A sees notification, User B sees 0
        mockMvc.perform(get("/api/v1/notifications/unread-count").header("Authorization", authA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(1));
        mockMvc.perform(get("/api/v1/notifications/unread-count").header("Authorization", authB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(0));

        // Mark all read
        mockMvc.perform(post("/api/v1/notifications/read-all").header("Authorization", authA))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/notifications/unread-count").header("Authorization", authA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(0));

        // Negative price threshold rejected
        mockMvc.perform(post("/api/v1/alerts")
                        .header("Authorization", authA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"symbol":"RELIANCE","exchangeCode":"NSE","alertType":"PRICE_ABOVE","thresholdValue":-5}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void watchlistReorderAndJournalInsightsAndRiskEndpointsWork() throws Exception {
        String auth = "Bearer " + register("p4_wl@tradex.local", "p4_wl_user");

        // Create watchlist & add 2 items
        MvcResult wlRes = mockMvc.perform(post("/api/v1/watchlists")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Nifty Leaders"}
                                """))
                .andExpect(status().isOk()).andReturn();
        String wlId = objectMapper.readTree(wlRes.getResponse().getContentAsString()).path("data").path("id").asText();

        String item1 = objectMapper.readTree(mockMvc.perform(post("/api/v1/watchlists/" + wlId + "/items")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"symbol":"RELIANCE","exchangeCode":"NSE"}
                                """))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String item2 = objectMapper.readTree(mockMvc.perform(post("/api/v1/watchlists/" + wlId + "/items")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"symbol":"TCS","exchangeCode":"NSE"}
                                """))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        // Reorder valid
        mockMvc.perform(post("/api/v1/watchlists/" + wlId + "/items/reorder")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"itemIds":["%s","%s"]}
                                """.formatted(item2, item1)))
                .andExpect(status().isOk());

        // Reject cross-watchlist / bogus ID injection
        mockMvc.perform(post("/api/v1/watchlists/" + wlId + "/items/reorder")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"itemIds":["%s","%s"]}
                                """.formatted(item2, UUID.randomUUID())))
                .andExpect(status().isBadRequest());

        // Journal entry + insights
        mockMvc.perform(post("/api/v1/journal")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"symbol":"RELIANCE","strategy":"Breakout","mistakeTags":"FOMO, Late Entry","rating":4,"reviewStatus":"REVIEWED"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/journal/insights").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalEntries").value(1))
                .andExpect(jsonPath("$.data.reviewedEntries").value(1));
        mockMvc.perform(get("/api/v1/journal/insights/mistakes").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        // Risk endpoints
        mockMvc.perform(get("/api/v1/analytics/risk/summary?period=3M").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.concentration.cashWeightPct").value(100.0));
        mockMvc.perform(get("/api/v1/analytics/risk/beta?period=3M").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.benchmarks").isArray());
    }
}
