package com.tradex.market;

import com.tradex.market.dto.MarketDataProviderDto;
import com.tradex.market.service.MarketDataCacheService;
import com.tradex.market.service.MarketDataProviderRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * P1-L-4: Dedicated MockMvc tests for GET /api/v1/markets/providers.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MarketProvidersControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private MarketDataProviderRegistry providerRegistry;
    @Autowired private MarketDataCacheService cacheService;

    @Test
    void providersEndpointReturnsApiResponseEnvelopeWithAccurateMetadata() throws Exception {
        when(providerRegistry.listProviderCatalog()).thenReturn(List.of(
                new MarketDataProviderDto(
                        "COINBASE_PUBLIC_SPOT", "Coinbase Public Spot", "CRYPTO_SPOT",
                        List.of("CRYPTO"), List.of("CRYPTO"), "LIVE", true, "HEALTHY",
                        0, Instant.parse("2027-01-02T04:00:00Z"), null,
                        "Last retrieval succeeded", "Public spot API"),
                new MarketDataProviderDto(
                        "SIMULATED_ENGINE", "TradeX Simulated Equity Feed", "EQUITY_SIMULATED",
                        List.of("EQUITY", "INDEX"), List.of("NSE", "BSE", "NASDAQ", "NYSE"),
                        "SIMULATED", true, "DEGRADED", 1, null,
                        Instant.parse("2027-01-02T04:05:00Z"),
                        "Partial poll success: 3/5 pairs", null)
        ));

        mockMvc.perform(get("/api/v1/markets/providers"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].code").value("COINBASE_PUBLIC_SPOT"))
                .andExpect(jsonPath("$.data[0].dataClassification").value("LIVE"))
                .andExpect(jsonPath("$.data[0].healthStatus").value("HEALTHY"))
                .andExpect(jsonPath("$.data[1].code").value("SIMULATED_ENGINE"))
                .andExpect(jsonPath("$.data[1].dataClassification").value("SIMULATED"))
                .andExpect(jsonPath("$.data[1].healthStatus").value("DEGRADED"))
                .andExpect(jsonPath("$.data[1].statusMessage", not(containsString("http"))))
                .andExpect(jsonPath("$.data[1].statusMessage", not(containsString("secret"))));
    }

    @Test
    void providersEndpointHandlesEmptyCatalogCleanly() throws Exception {
        when(providerRegistry.listProviderCatalog()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/markets/providers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(0)));
    }
}
