package com.tradex.execution;

import com.tradex.account.entity.TradingAccount;
import com.tradex.account.repository.TradingAccountRepository;
import com.tradex.auth.dto.AuthResponse;
import com.tradex.auth.dto.RegisterRequest;
import com.tradex.auth.service.AuthService;
import com.tradex.common.enums.OrderSide;
import com.tradex.common.enums.OrderStatus;
import com.tradex.common.enums.OrderType;
import com.tradex.execution.engine.ExecutionEngineService;
import com.tradex.order.dto.PlaceOrderRequest;
import com.tradex.order.entity.Order;
import com.tradex.order.repository.OrderRepository;
import com.tradex.order.repository.TradeRepository;
import com.tradex.portfolio.entity.Holding;
import com.tradex.portfolio.repository.HoldingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Genuine multi-threaded concurrency tests WITHOUT outer @Transactional so competing
 * database transactions exercise pessimistic locking and state-machine guards directly.
 */
@SpringBootTest
@ActiveProfiles("test")
class ExecutionConcurrencyTest {

    @Autowired private AuthService authService;
    @Autowired private ExecutionEngineService executionEngine;
    @Autowired private TradingAccountRepository accountRepository;
    @Autowired private HoldingRepository holdingRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private TradeRepository tradeRepository;

    private AuthResponse newUser(String capital) {
        return authService.register(new RegisterRequest(
                "conc_" + UUID.randomUUID() + "@tradex.local",
                "conc_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "Concurrency Tester", new BigDecimal(capital)
        ));
    }

    @Test
    void concurrentBuysCompetingForSameCashNeverOverspend() throws Exception {
        AuthResponse user = newUser("50000.00");
        UUID uid = user.user().id();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();

        Runnable buyTask = () -> {
            ready.countDown();
            try {
                start.await(5, TimeUnit.SECONDS);
                executionEngine.placeOrder(uid, new PlaceOrderRequest(
                        "TCS", "NSE", OrderSide.BUY, OrderType.MARKET, new BigDecimal("10"), null, null, "DAY", null));
                succeeded.incrementAndGet();
            } catch (Exception ignored) {
                // Expected rejection on losing thread
            }
        };

        Future<?> f1 = pool.submit(buyTask);
        Future<?> f2 = pool.submit(buyTask);
        ready.await(5, TimeUnit.SECONDS);
        start.countDown();
        f1.get(10, TimeUnit.SECONDS);
        f2.get(10, TimeUnit.SECONDS);
        pool.shutdownNow();

        // ₹50,000 can afford only 1 order of 10 TCS (~₹41,200), NEVER 2!
        assertThat(succeeded.get()).isEqualTo(1);
        TradingAccount acc = accountRepository.findFirstByUserIdOrderByCreatedAtAsc(uid).orElseThrow();
        assertThat(acc.getAvailableBalance().compareTo(BigDecimal.ZERO)).isGreaterThanOrEqualTo(0);
    }

    @Test
    void concurrentSellsCompetingForSameHoldingNeverOversell() throws Exception {
        AuthResponse user = newUser("500000.00");
        UUID uid = user.user().id();

        executionEngine.placeOrder(uid, new PlaceOrderRequest(
                "RELIANCE", "NSE", OrderSide.BUY, OrderType.MARKET, new BigDecimal("5"), null, null, "DAY", null));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();

        Runnable sellTask = () -> {
            ready.countDown();
            try {
                start.await(5, TimeUnit.SECONDS);
                executionEngine.placeOrder(uid, new PlaceOrderRequest(
                        "RELIANCE", "NSE", OrderSide.SELL, OrderType.MARKET, new BigDecimal("4"), null, null, "DAY", null));
                succeeded.incrementAndGet();
            } catch (Exception ignored) {
                // Expected rejection on losing thread
            }
        };

        Future<?> f1 = pool.submit(sellTask);
        Future<?> f2 = pool.submit(sellTask);
        ready.await(5, TimeUnit.SECONDS);
        start.countDown();
        f1.get(10, TimeUnit.SECONDS);
        f2.get(10, TimeUnit.SECONDS);
        pool.shutdownNow();

        assertThat(succeeded.get()).isEqualTo(1);
        TradingAccount acc = accountRepository.findFirstByUserIdOrderByCreatedAtAsc(uid).orElseThrow();
        Holding h = holdingRepository.findByUserIdAndAccountIdOrderBySymbolAsc(uid, acc.getId()).get(0);
        assertThat(h.getQuantity()).isEqualByComparingTo("1");
        assertThat(h.getReservedQuantity()).isEqualByComparingTo("0");
    }

    @Test
    void concurrentCancelAndMatchNeverDoubleFillOrDoubleRelease() throws Exception {
        AuthResponse user = newUser("500000.00");
        UUID uid = user.user().id();

        Order open = executionEngine.placeOrder(uid, new PlaceOrderRequest(
                "ITC", "NSE", OrderSide.BUY, OrderType.LIMIT, new BigDecimal("1"),
                new BigDecimal("100.00"), null, "DAY", null));
        assertThat(open.getStatus()).isEqualTo(OrderStatus.OPEN);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Future<?> fCancel = pool.submit(() -> {
            ready.countDown();
            try {
                start.await(5, TimeUnit.SECONDS);
                executionEngine.cancelOrder(uid, open.getId());
            } catch (Exception ignored) {}
        });
        Future<?> fMatch = pool.submit(() -> {
            ready.countDown();
            try {
                start.await(5, TimeUnit.SECONDS);
                executionEngine.matchOpenOrders();
            } catch (Exception ignored) {}
        });

        ready.await(5, TimeUnit.SECONDS);
        start.countDown();
        fCancel.get(10, TimeUnit.SECONDS);
        fMatch.get(10, TimeUnit.SECONDS);
        pool.shutdownNow();

        Order finalOrder = orderRepository.findById(open.getId()).orElseThrow();
        long tradesForOrder = tradeRepository.findAll().stream().filter(t -> t.getOrderId().equals(open.getId())).count();
        assertThat(tradesForOrder).isLessThanOrEqualTo(1);
        assertThat(finalOrder.getReservedAmountInr()).isEqualByComparingTo("0");
    }
}
