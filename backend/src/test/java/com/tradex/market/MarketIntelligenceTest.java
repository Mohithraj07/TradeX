package com.tradex.market;

import com.tradex.common.exception.TradeXException;
import com.tradex.market.dto.MarketOverviewDto;
import com.tradex.market.dto.MarketOverviewDto.InstrumentDetailDto;
import com.tradex.market.dto.MarketOverviewDto.MarketMoversDto;
import com.tradex.market.service.MarketIntelligenceService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MarketIntelligenceTest {

    @Autowired private MarketIntelligenceService intelligenceService;
    @Autowired private MockMvc mockMvc;

    @Test
    void overviewReturnsIndianAndUsIndicesPlusCryptoAndMovers() {
        MarketOverviewDto overview = intelligenceService.getOverview();
        assertThat(overview.indianIndices()).extracting(MarketOverviewDto.MarketMoverItemDto::symbol)
                .contains("NIFTY50", "BANKNIFTY", "SENSEX");
        assertThat(overview.usIndices()).extracting(MarketOverviewDto.MarketMoverItemDto::symbol)
                .contains("SPX", "IXIC", "DJI");
        assertThat(overview.cryptoSummary()).isNotEmpty();
        assertThat(overview.disclaimer()).contains("SIMULATED");
        assertThat(overview.movers()).isNotNull();
    }

    @Test
    void moversValidateFiltersClampLimitAndSortDeterministically() {
        MarketMoversDto nse = intelligenceService.getMovers("NSE", "EQUITY", 50);
        assertThat(nse.exchangeFilter()).isEqualTo("NSE");
        assertThat(nse.status()).isEqualTo("OK");
        assertThat(nse.volumeLeaders().size()).isLessThanOrEqualTo(25);
        for (int i = 0; i < nse.volumeLeaders().size() - 1; i++) {
            assertThat(nse.volumeLeaders().get(i).volume())
                    .isGreaterThanOrEqualTo(nse.volumeLeaders().get(i + 1).volume());
        }

        assertThatThrownBy(() -> intelligenceService.getMovers("INVALID_EX", "ALL", 5))
                .isInstanceOf(TradeXException.class);
        assertThatThrownBy(() -> intelligenceService.getMovers("NSE", "BOGUS_CAT", 5))
                .isInstanceOf(TradeXException.class);
    }

    @Test
    void instrumentDetailReturnsCandlesDepthSummaryAndDistinctExchangeIdentity() {
        InstrumentDetailDto nseRel = intelligenceService.getInstrumentDetail("NSE", "RELIANCE");
        InstrumentDetailDto bseRel = intelligenceService.getInstrumentDetail("BSE", "RELIANCE");
        assertThat(nseRel.exchangeCode()).isEqualTo("NSE");
        assertThat(bseRel.exchangeCode()).isEqualTo("BSE");
        assertThat(nseRel.candles()).isNotEmpty();
        assertThat(nseRel.depthSummary()).containsEntry("source", "SIMULATED_DEPTH");
        assertThat(nseRel.fundamentalsStatus()).isEqualTo("UNAVAILABLE");
        assertThat(nseRel.freshness()).isNotEqualTo("LIVE");

        assertThatThrownBy(() -> intelligenceService.getInstrumentDetail("NSE", "NONEXISTENT"))
                .isInstanceOf(TradeXException.class);
    }

    @Test
    void marketIntelligenceEndpointsReturnValidApiResponseContracts() throws Exception {
        mockMvc.perform(get("/api/v1/markets/overview"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.indianIndices", hasSize(3)))
                .andExpect(jsonPath("$.data.usIndices", hasSize(3)));

        mockMvc.perform(get("/api/v1/markets/movers?exchange=NSE&limit=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.exchangeFilter").value("NSE"));

        mockMvc.perform(get("/api/v1/markets/movers?exchange=BADEX"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(get("/api/v1/markets/instruments/NSE/RELIANCE/detail"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.symbol").value("RELIANCE"))
                .andExpect(jsonPath("$.data.depthSummary.source").value("SIMULATED_DEPTH"));

        mockMvc.perform(get("/api/v1/markets/instruments/NSE/UNKNOWN99/detail"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }
}
