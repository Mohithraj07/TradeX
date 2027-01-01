package com.tradex.execution;

import com.tradex.account.entity.TradingAccount;
import com.tradex.account.repository.TradingAccountRepository;
import com.tradex.auth.dto.AuthResponse;
import com.tradex.auth.dto.RegisterRequest;
import com.tradex.auth.service.AuthService;
import com.tradex.common.enums.OrderSide;
import com.tradex.common.enums.OrderStatus;
import com.tradex.common.enums.OrderType;
import com.tradex.common.exception.TradeXException;
import com.tradex.execution.engine.ExecutionEngineService;
import com.tradex.execution.engine.ExecutionFailureRecorder;
import com.tradex.execution.engine.OrderStateMachine;
import com.tradex.execution.repository.ExecutionDeadLetterRepository;
import com.tradex.instrument.entity.Instrument;
import com.tradex.instrument.repository.InstrumentRepository;
import com.tradex.market.entity.MarketQuote;
import com.tradex.market.repository.MarketQuoteRepository;
import com.tradex.order.dto.ModifyOrderRequest;
import com.tradex.order.dto.PlaceOrderRequest;
import com.tradex.order.entity.Order;
import com.tradex.order.entity.Trade;
import com.tradex.order.repository.OrderRepository;
import com.tradex.order.repository.TradeRepository;
import com.tradex.portfolio.entity.Holding;
import com.tradex.portfolio.repository.HoldingRepository;
import com.tradex.risk.entity.RiskLimit;
import com.tradex.risk.repository.RiskLimitRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ExecutionPhase1SafetyTest {

    @Autowired private AuthService authService;
    @Autowired private ExecutionEngineService executionEngine;
    @Autowired private ExecutionFailureRecorder failureRecorder;
    @Autowired private ExecutionDeadLetterRepository dlqRepository;
    @Autowired private TradingAccountRepository accountRepository;
    @Autowired private InstrumentRepository instrumentRepository;
    @Autowired private MarketQuoteRepository quoteRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private TradeRepository tradeRepository;
    @Autowired private HoldingRepository holdingRepository;
    @Autowired private RiskLimitRepository riskLimitRepository;
    @Autowired private EntityManager entityManager;

    private AuthResponse newUser(String capital) {
        return authService.register(new RegisterRequest(
                "p1_" + UUID.randomUUID() + "@tradex.local",
                "p1_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "Phase 1 Tester", new BigDecimal(capital)
        ));
    }

    private MarketQuote quoteFor(String symbol, String exchange) {
        Instrument inst = instrumentRepository.findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase(symbol, exchange).orElseThrow();
        return quoteRepository.findByInstrumentId(inst.getId()).orElseThrow();
    }

    @Test
    void orderStateMachineEnforcesValidTransitionsAndImmutableTerminals() {
        assertThat(OrderStateMachine.canTransition(OrderStatus.CREATED, OrderStatus.VALIDATED)).isTrue();
        assertThat(OrderStateMachine.canTransition(OrderStatus.TRIGGER_PENDING, OrderStatus.OPEN)).isTrue();
        assertThat(OrderStateMachine.canTransition(OrderStatus.OPEN, OrderStatus.FILLED)).isTrue();
        assertThat(OrderStateMachine.canTransition(OrderStatus.OPEN, OrderStatus.EXPIRED)).isTrue();
        assertThat(OrderStateMachine.canTransition(OrderStatus.FILLED, OrderStatus.CANCELLED)).isFalse();
        assertThat(OrderStateMachine.canTransition(OrderStatus.CANCELLED, OrderStatus.FILLED)).isFalse();
        assertThat(OrderStateMachine.canTransition(OrderStatus.EXPIRED, OrderStatus.OPEN)).isFalse();
    }

    @Test
    void sellModifyAdjustsReservedQuantityAndRejectsOversell() {
        AuthResponse user = newUser("5000000.00");
        UUID uid = user.user().id();
        MarketQuote q = quoteFor("RELIANCE", "NSE");

        // Buy 10 shares first
        executionEngine.placeOrder(uid, new PlaceOrderRequest(
                "RELIANCE", "NSE", OrderSide.BUY, OrderType.MARKET, new BigDecimal("10"), null, null, "DAY", null));

        // Place LIMIT SELL for 4 shares far above LTP so it stays OPEN
        BigDecimal highLimit = q.getLastPrice().multiply(new BigDecimal("1.50"));
        Order sellOrder = executionEngine.placeOrder(uid, new PlaceOrderRequest(
                "RELIANCE", "NSE", OrderSide.SELL, OrderType.LIMIT, new BigDecimal("4"), highLimit, null, "DAY", null));
        assertThat(sellOrder.getStatus()).isEqualTo(OrderStatus.OPEN);

        TradingAccount acc = accountRepository.findFirstByUserIdOrderByCreatedAtAsc(uid).orElseThrow();
        Holding h = holdingRepository.findByAccountIdAndInstrumentId(acc.getId(), sellOrder.getInstrumentId()).orElseThrow();
        assertThat(h.getReservedQuantity()).isEqualByComparingTo("4");

        // Increase SELL to 7 -> reservedQuantity becomes 7
        executionEngine.modifyOrder(uid, sellOrder.getId(), new ModifyOrderRequest(new BigDecimal("7"), highLimit, null));
        h = holdingRepository.findByAccountIdAndInstrumentId(acc.getId(), sellOrder.getInstrumentId()).orElseThrow();
        assertThat(h.getReservedQuantity()).isEqualByComparingTo("7");

        // Try increasing SELL to 12 (> 10 owned) -> must reject!
        assertThatThrownBy(() -> executionEngine.modifyOrder(
                uid, sellOrder.getId(), new ModifyOrderRequest(new BigDecimal("12"), highLimit, null)))
                .isInstanceOf(TradeXException.class)
                .hasMessageContaining("Insufficient sellable quantity");

        // Cancel -> releases exact 7 shares; second cancel must reject!
        executionEngine.cancelOrder(uid, sellOrder.getId());
        h = holdingRepository.findByAccountIdAndInstrumentId(acc.getId(), sellOrder.getInstrumentId()).orElseThrow();
        assertThat(h.getReservedQuantity()).isEqualByComparingTo("0");
        assertThatThrownBy(() -> executionEngine.cancelOrder(uid, sellOrder.getId()))
                .isInstanceOf(TradeXException.class);
    }

    @Test
    void stopLimitRejectsInvalidPriceComboAndLatchesTriggerState() {
        AuthResponse user = newUser("5000000.00");
        UUID uid = user.user().id();
        MarketQuote q = quoteFor("TCS", "NSE");
        BigDecimal ltp = q.getLastPrice();

        // Invalid BUY STOP_LIMIT (limit < trigger) must reject
        assertThatThrownBy(() -> executionEngine.placeOrder(uid, new PlaceOrderRequest(
                "TCS", "NSE", OrderSide.BUY, OrderType.STOP_LIMIT, new BigDecimal("1"),
                ltp.multiply(new BigDecimal("1.05")), ltp.multiply(new BigDecimal("1.10")), "DAY", null)))
                .isInstanceOf(TradeXException.class)
                .hasMessageContaining("limit price must be >= trigger price");

        // Valid BUY STOP_LIMIT placed below LTP trigger so it waits in TRIGGER_PENDING
        BigDecimal trigger = ltp.multiply(new BigDecimal("1.10"));
        BigDecimal limit = ltp.multiply(new BigDecimal("1.15"));
        Order stopLimit = executionEngine.placeOrder(uid, new PlaceOrderRequest(
                "TCS", "NSE", OrderSide.BUY, OrderType.STOP_LIMIT, new BigDecimal("1"),
                limit, trigger, "DAY", null));
        assertThat(stopLimit.getStatus()).isEqualTo(OrderStatus.TRIGGER_PENDING);
        assertThat(stopLimit.getTriggeredAt()).isNull();

        // Move price above trigger (and <= limit) -> triggers & fills!
        q.setLastPrice(ltp.multiply(new BigDecimal("1.12")));
        quoteRepository.save(q);
        executionEngine.processSingleOrder(stopLimit.getId(), stopLimit.getAccountId(), uid);

        Order after = orderRepository.findById(stopLimit.getId()).orElseThrow();
        assertThat(after.getTriggeredAt()).isNotNull();
        assertThat(after.getStatus()).isEqualTo(OrderStatus.FILLED);

        // Calling processSingleOrder again on already FILLED order must NOT create duplicate trade
        long tradesBefore = tradeRepository.findAll().stream().filter(t -> t.getOrderId().equals(stopLimit.getId())).count();
        executionEngine.processSingleOrder(stopLimit.getId(), stopLimit.getAccountId(), uid);
        long tradesAfter = tradeRepository.findAll().stream().filter(t -> t.getOrderId().equals(stopLimit.getId())).count();
        assertThat(tradesBefore).isEqualTo(1);
        assertThat(tradesAfter).isEqualTo(1);
    }

    @Test
    void iocUnfilledCancelsImmediatelyAndDayExpiryReleasesReservation() {
        AuthResponse user = newUser("5000000.00");
        UUID uid = user.user().id();
        MarketQuote q = quoteFor("INFY", "NSE");
        BigDecimal lowLimit = q.getLastPrice().multiply(new BigDecimal("0.50"));

        // IOC BUY far below market cancels immediately with zero reserved balance left
        Order ioc = executionEngine.placeOrder(uid, new PlaceOrderRequest(
                "INFY", "NSE", OrderSide.BUY, OrderType.LIMIT, new BigDecimal("5"), lowLimit, null, "IOC", null));
        assertThat(ioc.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        TradingAccount acc = accountRepository.findFirstByUserIdOrderByCreatedAtAsc(uid).orElseThrow();
        assertThat(acc.getReservedBalance()).isEqualByComparingTo("0");

        // DAY BUY placed and artificially backdated past expiresAt -> expireOrders releases reservation
        Order day = executionEngine.placeOrder(uid, new PlaceOrderRequest(
                "INFY", "NSE", OrderSide.BUY, OrderType.LIMIT, new BigDecimal("5"), lowLimit, null, "DAY", null));
        assertThat(day.getStatus()).isEqualTo(OrderStatus.OPEN);
        day.setExpiresAt(Instant.now().minusSeconds(60));
        orderRepository.save(day);

        int expired = executionEngine.expireOrders();
        assertThat(expired).isGreaterThanOrEqualTo(1);
        Order dayAfter = orderRepository.findById(day.getId()).orElseThrow();
        assertThat(dayAfter.getStatus()).isEqualTo(OrderStatus.EXPIRED);
        assertThat(dayAfter.getReservedAmountInr()).isEqualByComparingTo("0");
    }

    @Test
    void riskLimitsEnforceQuantityOrderValueAndDailyLoss() {
        AuthResponse user = newUser("5000000.00");
        UUID uid = user.user().id();
        TradingAccount acc = accountRepository.findFirstByUserIdOrderByCreatedAtAsc(uid).orElseThrow();

        RiskLimit rl = new RiskLimit();
        rl.setUserId(uid);
        rl.setAccountId(acc.getId());
        rl.setMaxOrderQuantity(new BigDecimal("2"));
        rl.setMaxOrderValueInr(new BigDecimal("50000.0000"));
        rl.setMaxPositionValueInr(new BigDecimal("100000.0000"));
        rl.setMaxDailyLossInr(new BigDecimal("1000.0000"));
        rl.setMaxOpenPositions(1);
        rl.setEnforceLimits(true);
        riskLimitRepository.save(rl);

        // Quantity > 2 rejected
        assertThatThrownBy(() -> executionEngine.placeOrder(uid, new PlaceOrderRequest(
                "SBIN", "NSE", OrderSide.BUY, OrderType.MARKET, new BigDecimal("5"), null, null, "DAY", null)))
                .isInstanceOf(TradeXException.class)
                .hasMessageContaining("exceeds configured limit");

        // Historical loss from yesterday (outside Asia/Kolkata today) must NOT block buying today!
        Trade oldLoss = new Trade();
        oldLoss.setTradeNumber("TRD-OLD-" + UUID.randomUUID().toString().substring(0, 6));
        oldLoss.setOrderId(UUID.randomUUID());
        oldLoss.setUserId(uid);
        oldLoss.setAccountId(acc.getId());
        oldLoss.setInstrumentId(quoteFor("SBIN", "NSE").getInstrumentId());
        oldLoss.setSymbol("SBIN");
        oldLoss.setExchangeCode("NSE");
        oldLoss.setSide(OrderSide.SELL);
        oldLoss.setQuantity(BigDecimal.ONE);
        oldLoss.setPrice(new BigDecimal("800.00"));
        oldLoss.setCurrency("INR");
        oldLoss.setGrossValue(new BigDecimal("800.00"));
        oldLoss.setGrossValueInr(new BigDecimal("800.00"));
        oldLoss.setRealizedPnlInr(new BigDecimal("-5000.0000"));
        oldLoss.setExecutedAt(Instant.now().minusSeconds(48 * 3600));
        tradeRepository.save(oldLoss);

        // Should succeed because yesterday's loss is outside today's IST trading day
        Order allowedToday = executionEngine.placeOrder(uid, new PlaceOrderRequest(
                "SBIN", "NSE", OrderSide.BUY, OrderType.MARKET, new BigDecimal("1"), null, null, "DAY", null));
        assertThat(allowedToday.getStatus()).isEqualTo(OrderStatus.FILLED);

        // Today's realized loss >= 1000 MUST block new BUY orders
        Trade todayLoss = new Trade();
        todayLoss.setTradeNumber("TRD-TDY-" + UUID.randomUUID().toString().substring(0, 6));
        todayLoss.setOrderId(UUID.randomUUID());
        todayLoss.setUserId(uid);
        todayLoss.setAccountId(acc.getId());
        todayLoss.setInstrumentId(quoteFor("SBIN", "NSE").getInstrumentId());
        todayLoss.setSymbol("SBIN");
        todayLoss.setExchangeCode("NSE");
        todayLoss.setSide(OrderSide.SELL);
        todayLoss.setQuantity(BigDecimal.ONE);
        todayLoss.setPrice(new BigDecimal("800.00"));
        todayLoss.setCurrency("INR");
        todayLoss.setGrossValue(new BigDecimal("800.00"));
        todayLoss.setGrossValueInr(new BigDecimal("800.00"));
        todayLoss.setRealizedPnlInr(new BigDecimal("-1500.0000"));
        todayLoss.setExecutedAt(Instant.now());
        tradeRepository.save(todayLoss);

        assertThatThrownBy(() -> executionEngine.placeOrder(uid, new PlaceOrderRequest(
                "SBIN", "NSE", OrderSide.BUY, OrderType.MARKET, new BigDecimal("1"), null, null, "DAY", null)))
                .isInstanceOf(TradeXException.class)
                .hasMessageContaining("daily loss limit");
    }

    @Test
    void stopLimitModifyRejectsInvertedPriceCombinationWithoutChangingState() {
        AuthResponse user = newUser("5000000.00");
        UUID uid = user.user().id();
        MarketQuote q = quoteFor("TCS", "NSE");
        BigDecimal trigger = q.getLastPrice().multiply(new BigDecimal("1.10"));
        BigDecimal limit = q.getLastPrice().multiply(new BigDecimal("1.15"));

        Order stopLimit = executionEngine.placeOrder(uid, new PlaceOrderRequest(
                "TCS", "NSE", OrderSide.BUY, OrderType.STOP_LIMIT, new BigDecimal("1"),
                limit, trigger, "DAY", null));
        BigDecimal origReserved = stopLimit.getReservedAmountInr();

        // Attempt inverting BUY STOP_LIMIT (limit < trigger) -> must reject & preserve state
        BigDecimal invertedLimit = q.getLastPrice().multiply(new BigDecimal("1.05"));
        assertThatThrownBy(() -> executionEngine.modifyOrder(
                uid, stopLimit.getId(), new ModifyOrderRequest(new BigDecimal("1"), invertedLimit, trigger)))
                .isInstanceOf(TradeXException.class)
                .hasMessageContaining("limit price must be >= trigger price");

        Order unchanged = orderRepository.findById(stopLimit.getId()).orElseThrow();
        assertThat(unchanged.getLimitPrice()).isEqualByComparingTo(limit);
        assertThat(unchanged.getReservedAmountInr()).isEqualByComparingTo(origReserved);
    }

    @Test
    void deadLetterRecorderTracksAndResolvesMatcherFailures() {
        AuthResponse user = newUser("5000000.00");
        UUID uid = user.user().id();
        MarketQuote q = quoteFor("ITC", "NSE");
        Order open = executionEngine.placeOrder(uid, new PlaceOrderRequest(
                "ITC", "NSE", OrderSide.BUY, OrderType.LIMIT, new BigDecimal("1"),
                q.getLastPrice().multiply(new BigDecimal("0.50")), null, "DAY", null));

        failureRecorder.recordFailure(open.getId(), "TEST_ERR", "Transient test failure");
        assertThat(failureRecorder.isEligibleForRetry(open.getId())).isFalse(); // in backoff window
        for (int i = 0; i < 4; i++) {
            failureRecorder.recordFailure(open.getId(), "TEST_ERR", "Retry " + i);
        }
        entityManager.clear();
        var entry = dlqRepository.findFirstByOrderIdAndResolvedFalse(open.getId()).orElseThrow();
        assertThat(entry.getAttemptCount()).isEqualTo(ExecutionFailureRecorder.MAX_RETRY_ATTEMPTS);
        assertThat(failureRecorder.isEligibleForRetry(open.getId())).isFalse(); // capped

        failureRecorder.markResolved(open.getId());
        assertThat(dlqRepository.findFirstByOrderIdAndResolvedFalse(open.getId())).isEmpty();
    }
}
