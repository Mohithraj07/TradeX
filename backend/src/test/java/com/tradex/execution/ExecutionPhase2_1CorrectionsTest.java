package com.tradex.execution;

import com.tradex.common.exception.TradeXException;
import com.tradex.execution.dto.MarketDepthResponse;
import com.tradex.execution.entity.OrderBookLevel;
import com.tradex.execution.entity.SimulatedOrderBook;
import com.tradex.execution.repository.OrderBookLevelRepository;
import com.tradex.execution.repository.SimulatedOrderBookRepository;
import com.tradex.execution.service.MarketDepthService;
import com.tradex.instrument.entity.Instrument;
import com.tradex.instrument.repository.InstrumentRepository;
import com.tradex.market.entity.MarketQuote;
import com.tradex.market.repository.MarketQuoteRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class ExecutionPhase2_1CorrectionsTest {

    @Autowired private MarketDepthService marketDepthService;
    @Autowired private InstrumentRepository instrumentRepository;
    @Autowired private MarketQuoteRepository quoteRepository;
    @Autowired private SimulatedOrderBookRepository orderBookRepository;
    @Autowired private OrderBookLevelRepository levelRepository;

    @Test
    void m1DepletedBookPreservesStateInCooldownThenReplenishesAfterInterval() {
        Instrument inst = instrumentRepository.findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase("HDFCBANK", "NSE").orElseThrow();
        MarketQuote quote = quoteRepository.findByInstrumentId(inst.getId()).orElseThrow();

        // Generate fresh book and drain all ASK levels
        SimulatedOrderBook book = marketDepthService.generateSnapshot(inst, quote, marketDepthService.resolveScenario("NORMAL"));
        List<OrderBookLevel> asks = levelRepository.findByOrderBookIdAndSideOrderByLevelIndexAsc(book.getId(), "ASK");
        for (OrderBookLevel a : asks) {
            a.setRemainingQuantity(BigDecimal.ZERO);
        }
        levelRepository.saveAll(asks);

        // Within cooldown window -> MUST return the same depleted book (no immediate replenishment!)
        SimulatedOrderBook duringCooldown = marketDepthService.getOrCreateActiveBook(inst, quote, "NORMAL");
        assertThat(duringCooldown.getId()).isEqualTo(book.getId());

        // Move snapshotTime past the 30s cooldown interval -> MUST replenish deterministically!
        book.setSnapshotTime(Instant.now().minusSeconds(60));
        orderBookRepository.saveAndFlush(book);

        SimulatedOrderBook replenished = marketDepthService.getOrCreateActiveBook(inst, quote, "NORMAL");
        assertThat(replenished.getId()).isNotEqualTo(book.getId());
        assertThat(replenished.getSnapshotSeq()).isGreaterThan(book.getSnapshotSeq());
        assertThat(replenished.getSource()).isEqualTo("SIMULATED_DEPTH");
        List<OrderBookLevel> newAsks = levelRepository.findByOrderBookIdAndSideOrderByLevelIndexAsc(replenished.getId(), "ASK");
        assertThat(newAsks).hasSize(5);
        assertThat(newAsks).allMatch(a -> a.getRemainingQuantity().compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    void m2UniqueConstraintRejectsDuplicateInstrumentSnapshotSeq() {
        Instrument inst = instrumentRepository.findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase("ICICIBANK", "NSE").orElseThrow();
        MarketQuote quote = quoteRepository.findByInstrumentId(inst.getId()).orElseThrow();

        SimulatedOrderBook first = marketDepthService.generateSnapshot(inst, quote, marketDepthService.resolveScenario("NORMAL"));

        SimulatedOrderBook dup = new SimulatedOrderBook();
        dup.setInstrumentId(inst.getId());
        dup.setSymbol(inst.getSymbol());
        dup.setExchangeCode(inst.getExchangeCode());
        dup.setSnapshotSeq(first.getSnapshotSeq());
        dup.setReferencePrice(quote.getLastPrice());
        dup.setBestBid(quote.getLastPrice().subtract(BigDecimal.ONE));
        dup.setBestAsk(quote.getLastPrice().add(BigDecimal.ONE));
        dup.setSpreadBps(new BigDecimal("10.0000"));
        dup.setLiquidityTier("HIGH");
        dup.setScenarioCode("NORMAL");
        dup.setSource("SIMULATED_DEPTH");

        assertThatThrownBy(() -> orderBookRepository.saveAndFlush(dup))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void m3ScenarioScopedLookupsAndHistoryIsolateScenarios() {
        MarketDepthResponse normal = marketDepthService.getDepth("SBIN", "NSE", "NORMAL");
        MarketDepthResponse thin = marketDepthService.getDepth("SBIN", "NSE", "THIN_LIQUIDITY");

        assertThat(normal.scenarioCode()).isEqualTo("NORMAL");
        assertThat(thin.scenarioCode()).isEqualTo("THIN_LIQUIDITY");
        assertThat(normal.bookId()).isNotEqualTo(thin.bookId());

        // Switching back to NORMAL must still return the NORMAL book, NOT the THIN_LIQUIDITY book
        MarketDepthResponse normalAgain = marketDepthService.getDepth("SBIN", "NSE", "NORMAL");
        assertThat(normalAgain.bookId()).isEqualTo(normal.bookId());

        // History filtered strictly by scenario
        List<MarketDepthResponse> thinHistory = marketDepthService.getDepthHistory("SBIN", "NSE", "THIN_LIQUIDITY", 10);
        assertThat(thinHistory).isNotEmpty();
        assertThat(thinHistory).allMatch(h -> "THIN_LIQUIDITY".equals(h.scenarioCode()));

        List<MarketDepthResponse> normalHistory = marketDepthService.getDepthHistory("SBIN", "NSE", "NORMAL", 10);
        assertThat(normalHistory).isNotEmpty();
        assertThat(normalHistory).allMatch(h -> "NORMAL".equals(h.scenarioCode()));

        // Unknown scenario explicitly rejected
        assertThatThrownBy(() -> marketDepthService.getDepthHistory("SBIN", "NSE", "BOGUS_SCENARIO", 10))
                .isInstanceOf(TradeXException.class);
    }
}
