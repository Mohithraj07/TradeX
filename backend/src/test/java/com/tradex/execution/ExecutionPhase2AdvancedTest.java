package com.tradex.execution;

import com.tradex.account.entity.TradingAccount;
import com.tradex.account.repository.TradingAccountRepository;
import com.tradex.auth.dto.RegisterRequest;
import com.tradex.auth.service.AuthService;
import com.tradex.common.enums.OrderSide;
import com.tradex.common.enums.OrderStatus;
import com.tradex.common.enums.OrderType;
import com.tradex.common.exception.TradeXException;
import com.tradex.execution.dto.MarketDepthResponse;
import com.tradex.execution.dto.OrderExecutionSummaryDto;
import com.tradex.execution.dto.OrderFillDto;
import com.tradex.execution.engine.ExecutionEngineService;
import com.tradex.execution.engine.MarketImpactModel;
import com.tradex.execution.entity.ExecutionScenario;
import com.tradex.execution.entity.OrderBookLevel;
import com.tradex.execution.entity.OrderFill;
import com.tradex.execution.entity.SimulatedOrderBook;
import com.tradex.execution.repository.ExecutionEventRepository;
import com.tradex.execution.repository.OrderBookLevelRepository;
import com.tradex.execution.repository.OrderFillRepository;
import com.tradex.execution.repository.SimulatedOrderBookRepository;
import com.tradex.execution.service.MarketDepthService;
import com.tradex.instrument.entity.Instrument;
import com.tradex.instrument.repository.InstrumentRepository;
import com.tradex.ledger.repository.LedgerTransactionRepository;
import com.tradex.ledger.service.LedgerService;
import com.tradex.market.entity.MarketQuote;
import com.tradex.market.repository.MarketQuoteRepository;
import com.tradex.market.service.MarketHolidayCalendar;
import com.tradex.order.dto.PlaceOrderRequest;
import com.tradex.order.entity.Order;
import com.tradex.order.repository.OrderRepository;
import com.tradex.portfolio.entity.Holding;
import com.tradex.portfolio.repository.HoldingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class ExecutionPhase2AdvancedTest {

    @Autowired private AuthService authService;
    @Autowired private ExecutionEngineService executionEngine;
    @Autowired private MarketDepthService marketDepthService;
    @Autowired private MarketImpactModel impactModel;
    @Autowired private MarketHolidayCalendar holidayCalendar;
    @Autowired private InstrumentRepository instrumentRepository;
    @Autowired private MarketQuoteRepository quoteRepository;
    @Autowired private TradingAccountRepository accountRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private HoldingRepository holdingRepository;
    @Autowired private SimulatedOrderBookRepository orderBookRepository;
    @Autowired private OrderBookLevelRepository levelRepository;
    @Autowired private OrderFillRepository orderFillRepository;
    @Autowired private ExecutionEventRepository executionEventRepository;
    @Autowired private LedgerService ledgerService;
    @Autowired private LedgerTransactionRepository ledgerTransactionRepository;

    private UUID registerUser(String tag) {
        String email = "p2-" + tag + "-" + UUID.randomUUID().toString().substring(0, 8) + "@tradex.local";
        var resp = authService.register(new RegisterRequest("P2 Tester " + tag, email, "StrongPass@123", null, null));
        return resp.user().id();
    }

    private SimulatedOrderBook seedCustomBook(Instrument inst, BigDecimal refPrice,
                                              BigDecimal[] askPrices, BigDecimal[] askQtys,
                                              BigDecimal[] bidPrices, BigDecimal[] bidQtys) {
        long nextSeq = orderBookRepository.findFirstByInstrumentIdOrderBySnapshotSeqDesc(inst.getId())
                .map(b -> b.getSnapshotSeq() + 1L).orElse(1L);
        SimulatedOrderBook book = new SimulatedOrderBook();
        book.setInstrumentId(inst.getId());
        book.setSymbol(inst.getSymbol());
        book.setExchangeCode(inst.getExchangeCode());
        book.setSnapshotSeq(nextSeq);
        book.setReferencePrice(refPrice);
        book.setBestBid(bidPrices[0]);
        book.setBestAsk(askPrices[0]);
        book.setSpreadBps(impactModel.computeSpreadBps(bidPrices[0], askPrices[0], refPrice));
        book.setLiquidityTier("THIN");
        book.setScenarioCode("NORMAL");
        book.setSource("SIMULATED_DEPTH");
        book = orderBookRepository.save(book);

        for (int i = 0; i < 5; i++) {
            OrderBookLevel ask = new OrderBookLevel();
            ask.setOrderBookId(book.getId());
            ask.setSide("ASK");
            ask.setLevelIndex(i + 1);
            ask.setPrice(askPrices[i]);
            ask.setQuantity(askQtys[i]);
            ask.setRemainingQuantity(askQtys[i]);
            ask.setOrderCount(2 + i);
            levelRepository.save(ask);

            OrderBookLevel bid = new OrderBookLevel();
            bid.setOrderBookId(book.getId());
            bid.setSide("BID");
            bid.setLevelIndex(i + 1);
            bid.setPrice(bidPrices[i]);
            bid.setQuantity(bidQtys[i]);
            bid.setRemainingQuantity(bidQtys[i]);
            bid.setOrderCount(2 + i);
            levelRepository.save(bid);
        }
        return book;
    }

    @Test
    void syntheticDepthReturnsFiveLevelsAndExplicitSimulatedSource() {
        MarketDepthResponse depth = marketDepthService.getDepth("RELIANCE", "NSE", "NORMAL");

        assertThat(depth.source()).isEqualTo("SIMULATED_DEPTH");
        assertThat(depth.bids()).hasSize(5);
        assertThat(depth.asks()).hasSize(5);
        assertThat(depth.bestAsk()).isGreaterThan(depth.bestBid());
        assertThat(depth.spreadBps()).isGreaterThan(BigDecimal.ZERO);
        assertThat(depth.disclaimer()).containsIgnoringCase("synthetic");

        // Bids descending, asks ascending
        for (int i = 0; i < 4; i++) {
            assertThat(depth.bids().get(i).price()).isGreaterThanOrEqualTo(depth.bids().get(i + 1).price());
            assertThat(depth.asks().get(i).price()).isLessThanOrEqualTo(depth.asks().get(i + 1).price());
        }
    }

    @Test
    void squareRootImpactModelCapsAndEnforcesLimitProtection() {
        ExecutionScenario volatileScenario = marketDepthService.resolveScenario("VOLATILE");
        ExecutionScenario zeroScenario = marketDepthService.resolveScenario("ZERO_SLIPPAGE");

        BigDecimal ref = new BigDecimal("1000.00");
        BigDecimal bestBid = new BigDecimal("999.00");
        BigDecimal bestAsk = new BigDecimal("1001.00");

        var volImpact = impactModel.computeImpact(
                OrderSide.BUY, ref, bestAsk, bestBid, bestAsk,
                new BigDecimal("500"), new BigDecimal("100"), null, volatileScenario);
        assertThat(volImpact.marketImpactBps()).isGreaterThan(BigDecimal.ZERO);
        assertThat(volImpact.marketImpactBps()).isLessThanOrEqualTo(volatileScenario.getMaxImpactBps());
        assertThat(volImpact.executionPrice()).isGreaterThan(volImpact.executablePrice());
        assertThat(volImpact.slippageBps()).isGreaterThan(BigDecimal.ZERO);

        var zeroImpact = impactModel.computeImpact(
                OrderSide.BUY, ref, bestAsk, bestBid, bestAsk,
                new BigDecimal("500"), new BigDecimal("100"), null, zeroScenario);
        assertThat(zeroImpact.marketImpactBps()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(zeroImpact.executionPrice()).isEqualByComparingTo(bestAsk);

        // Limit protection prevents BUY execution above limit price
        var limitProtected = impactModel.computeImpact(
                OrderSide.BUY, ref, bestAsk, bestBid, bestAsk,
                new BigDecimal("500"), new BigDecimal("100"), new BigDecimal("1001.50"), volatileScenario);
        assertThat(limitProtected.executionPrice()).isLessThanOrEqualTo(new BigDecimal("1001.50"));
    }

    @Test
    void multiLevelPartialFillsWalkOrderBookAndComputeWeightedAverage() {
        UUID userId = registerUser("multilevel");
        Instrument inst = instrumentRepository.findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase("INFY", "NSE").orElseThrow();
        MarketQuote quote = quoteRepository.findByInstrumentId(inst.getId()).orElseThrow();
        BigDecimal ref = quote.getLastPrice().setScale(6, RoundingMode.HALF_UP);

        seedCustomBook(inst, ref,
                new BigDecimal[]{ref.add(BigDecimal.ONE), ref.add(new BigDecimal("2")), ref.add(new BigDecimal("3")), ref.add(new BigDecimal("4")), ref.add(new BigDecimal("5"))},
                new BigDecimal[]{new BigDecimal("5"), new BigDecimal("5"), new BigDecimal("5"), new BigDecimal("5"), new BigDecimal("5")},
                new BigDecimal[]{ref.subtract(BigDecimal.ONE), ref.subtract(new BigDecimal("2")), ref.subtract(new BigDecimal("3")), ref.subtract(new BigDecimal("4")), ref.subtract(new BigDecimal("5"))},
                new BigDecimal[]{new BigDecimal("5"), new BigDecimal("5"), new BigDecimal("5"), new BigDecimal("5"), new BigDecimal("5")});

        // BUY 12 shares -> should consume Level 1 (5), Level 2 (5), Level 3 (2) = 3 fills
        Order order = executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "INFY", "NSE", OrderSide.BUY, OrderType.MARKET,
                new BigDecimal("12"), null, null, "DAY", "idem-p2-multi-" + UUID.randomUUID()));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.FILLED);
        assertThat(order.getFilledQuantity()).isEqualByComparingTo(new BigDecimal("12"));
        assertThat(order.getRemainingQuantity()).isEqualByComparingTo(BigDecimal.ZERO);

        List<OrderFillDto> fills = executionEngine.getOrderFills(userId, order.getId());
        assertThat(fills).hasSize(3);
        assertThat(fills.get(0).quantity()).isEqualByComparingTo(new BigDecimal("5"));
        assertThat(fills.get(1).quantity()).isEqualByComparingTo(new BigDecimal("5"));
        assertThat(fills.get(2).quantity()).isEqualByComparingTo(new BigDecimal("2"));
        assertThat(fills.get(0).source()).isEqualTo("SIMULATED_DEPTH");

        // Verify weighted average fill price equals sum(qty * price) / sum(qty)
        BigDecimal totalQty = fills.stream().map(OrderFillDto::quantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalNotional = fills.stream().map(f -> f.quantity().multiply(f.executionPrice())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal expectedAvg = totalNotional.divide(totalQty, 6, RoundingMode.HALF_UP);
        assertThat(order.getAverageFillPrice()).isEqualByComparingTo(expectedAvg);

        // Verify cross-user isolation on fills & execution summary
        UUID otherUser = registerUser("intruder");
        assertThatThrownBy(() -> executionEngine.getOrderFills(otherUser, order.getId()))
                .isInstanceOf(TradeXException.class);
        assertThatThrownBy(() -> executionEngine.getExecutionSummary(otherUser, order.getId()))
                .isInstanceOf(TradeXException.class);
    }

    @Test
    void marketOrderLiquidityExhaustionPreservesFillsAndCancelsRemainder() {
        UUID userId = registerUser("exhaust");
        Instrument inst = instrumentRepository.findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase("TCS", "NSE").orElseThrow();
        MarketQuote quote = quoteRepository.findByInstrumentId(inst.getId()).orElseThrow();
        BigDecimal ref = quote.getLastPrice().setScale(6, RoundingMode.HALF_UP);
        TradingAccount before = accountRepository.findFirstByUserIdOrderByCreatedAtAsc(userId).orElseThrow();

        // Only 10 total shares across all 5 ask levels
        seedCustomBook(inst, ref,
                new BigDecimal[]{ref.add(new BigDecimal("0.50")), ref.add(BigDecimal.ONE), ref.add(new BigDecimal("1.50")), ref.add(new BigDecimal("2")), ref.add(new BigDecimal("2.50"))},
                new BigDecimal[]{new BigDecimal("2"), new BigDecimal("2"), new BigDecimal("2"), new BigDecimal("2"), new BigDecimal("2")},
                new BigDecimal[]{ref.subtract(new BigDecimal("0.50")), ref.subtract(BigDecimal.ONE), ref.subtract(new BigDecimal("1.50")), ref.subtract(new BigDecimal("2")), ref.subtract(new BigDecimal("2.50"))},
                new BigDecimal[]{new BigDecimal("2"), new BigDecimal("2"), new BigDecimal("2"), new BigDecimal("2"), new BigDecimal("2")});

        // Request 25 shares via MARKET order -> executes 10, cancels 15 remainder, status=CANCELLED
        Order order = executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "TCS", "NSE", OrderSide.BUY, OrderType.MARKET,
                new BigDecimal("25"), null, null, "DAY", "idem-p2-exhaust-" + UUID.randomUUID()));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getFilledQuantity()).isEqualByComparingTo(new BigDecimal("10"));
        assertThat(order.getRemainingQuantity()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(order.getReservedAmountInr()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(order.getRejectionReason()).containsIgnoringCase("exhausted");

        TradingAccount after = accountRepository.findFirstByUserIdOrderByCreatedAtAsc(userId).orElseThrow();
        assertThat(after.getReservedBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(after.getAvailableBalance()).isLessThan(before.getAvailableBalance());

        OrderExecutionSummaryDto summary = executionEngine.getExecutionSummary(userId, order.getId());
        assertThat(summary.fillCount()).isEqualTo(5);
        assertThat(summary.filledQuantity()).isEqualByComparingTo(new BigDecimal("10"));
        assertThat(summary.remainingQuantity()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(summary.source()).isEqualTo("SIMULATED_DEPTH");

        assertThat(executionEventRepository.findByOrderIdOrderByCreatedAtAsc(order.getId()))
                .anyMatch(e -> "LIQUIDITY_EXHAUSTED".equals(e.getEventType()));

        Holding h = holdingRepository.findByAccountIdAndInstrumentId(after.getId(), inst.getId()).orElseThrow();
        assertThat(h.getQuantity()).isEqualByComparingTo(new BigDecimal("10"));

        // Replenish a fresh default snapshot so subsequent tests see normal synthetic depth for TCS
        marketDepthService.generateSnapshot(inst, quote, marketDepthService.resolveScenario("NORMAL"));
    }

    @Test
    void limitOrderPartialFillRespectsPriceProtectionAndCancelReleasesRemainderOnly() {
        UUID userId = registerUser("limitpartial");
        Instrument inst = instrumentRepository.findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase("SBIN", "NSE").orElseThrow();
        MarketQuote quote = quoteRepository.findByInstrumentId(inst.getId()).orElseThrow();
        BigDecimal ref = quote.getLastPrice().setScale(6, RoundingMode.HALF_UP);
        BigDecimal limitPrice = ref.add(new BigDecimal("1.00"));

        // Level 1 (3 @ ref+0.50) and Level 2 (4 @ ref+1.00) are within limit; Levels 3..5 are ABOVE limit!
        seedCustomBook(inst, ref,
                new BigDecimal[]{ref.add(new BigDecimal("0.50")), ref.add(new BigDecimal("1.00")), ref.add(new BigDecimal("3.00")), ref.add(new BigDecimal("5.00")), ref.add(new BigDecimal("7.00"))},
                new BigDecimal[]{new BigDecimal("3"), new BigDecimal("4"), new BigDecimal("10"), new BigDecimal("10"), new BigDecimal("10")},
                new BigDecimal[]{ref.subtract(new BigDecimal("0.50")), ref.subtract(new BigDecimal("1.00")), ref.subtract(new BigDecimal("3.00")), ref.subtract(new BigDecimal("5.00")), ref.subtract(new BigDecimal("7.00"))},
                new BigDecimal[]{new BigDecimal("3"), new BigDecimal("4"), new BigDecimal("10"), new BigDecimal("10"), new BigDecimal("10")});

        // BUY LIMIT 15 @ ref+1.00 -> fills 7, leaves 8 in PARTIALLY_FILLED
        Order order = executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "SBIN", "NSE", OrderSide.BUY, OrderType.LIMIT,
                new BigDecimal("15"), limitPrice, null, "DAY", "idem-p2-lim-" + UUID.randomUUID()));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PARTIALLY_FILLED);
        assertThat(order.getFilledQuantity()).isEqualByComparingTo(new BigDecimal("7"));
        assertThat(order.getRemainingQuantity()).isEqualByComparingTo(new BigDecimal("8"));
        assertThat(order.getReservedAmountInr()).isGreaterThan(BigDecimal.ZERO);

        List<OrderFill> fills = orderFillRepository.findByOrderIdOrderByFillSeqAsc(order.getId());
        assertThat(fills).hasSize(2);
        assertThat(fills).allMatch(f -> f.getExecutionPrice().compareTo(limitPrice) <= 0);

        // Cancel remaining 8 shares -> preserves 7 filled shares and releases remaining reservation
        Order cancelled = executionEngine.cancelOrder(userId, order.getId());
        assertThat(cancelled.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(cancelled.getFilledQuantity()).isEqualByComparingTo(new BigDecimal("7"));
        assertThat(cancelled.getRemainingQuantity()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(cancelled.getReservedAmountInr()).isEqualByComparingTo(BigDecimal.ZERO);

        TradingAccount acc = accountRepository.findFirstByUserIdOrderByCreatedAtAsc(userId).orElseThrow();
        assertThat(acc.getReservedBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(holdingRepository.findByAccountIdAndInstrumentId(acc.getId(), inst.getId()).orElseThrow().getQuantity())
                .isEqualByComparingTo(new BigDecimal("7"));

        // Repeated cancel rejected
        assertThatThrownBy(() -> executionEngine.cancelOrder(userId, order.getId()))
                .isInstanceOf(TradeXException.class);
    }

    @Test
    void idempotentLedgerTransactionPreventsDuplicatePosting() {
        UUID userId = registerUser("idemledger");
        TradingAccount acc = accountRepository.findFirstByUserIdOrderByCreatedAtAsc(userId).orElseThrow();
        String key = "FILL:" + UUID.randomUUID() + ":TEST";

        UUID g1 = ledgerService.recordIdempotentDoubleEntry(
                key, acc.getId(), userId, "TRADE_BUY", UUID.randomUUID(),
                "HOLDINGS_ASSET", "CASH_AVAILABLE", new BigDecimal("1000.00"), "INR", "First post");
        UUID g2 = ledgerService.recordIdempotentDoubleEntry(
                key, acc.getId(), userId, "TRADE_BUY", UUID.randomUUID(),
                "HOLDINGS_ASSET", "CASH_AVAILABLE", new BigDecimal("1000.00"), "INR", "Duplicate post");

        assertThat(g2).isEqualTo(g1);
        assertThat(ledgerService.isGroupBalanced(g1)).isTrue();
        assertThat(ledgerTransactionRepository.existsByIdempotencyKey(key)).isTrue();
    }

    @Test
    void officialExchangeHolidayCalendarCoversUsEquityMarkets() {
        assertThat(holidayCalendar.isOfficialHoliday("NYSE", LocalDate.of(2026, 12, 25))).isTrue();
        assertThat(holidayCalendar.isOfficialHoliday("NASDAQ", LocalDate.of(2027, 1, 1))).isTrue();
        assertThat(holidayCalendar.isTradingDay("NYSE", LocalDate.of(2026, 12, 25))).isFalse();
        assertThat(holidayCalendar.isTradingDay("CRYPTO", LocalDate.of(2026, 12, 25))).isTrue();
    }
}
