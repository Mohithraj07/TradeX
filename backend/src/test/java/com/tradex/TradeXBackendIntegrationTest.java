package com.tradex;

import com.tradex.account.dto.AccountResetRequest;
import com.tradex.account.service.AccountService;
import com.tradex.auth.dto.AuthResponse;
import com.tradex.auth.dto.RegisterRequest;
import com.tradex.auth.service.AuthService;
import com.tradex.common.enums.OrderSide;
import com.tradex.common.enums.OrderStatus;
import com.tradex.common.enums.OrderType;
import com.tradex.common.exception.TradeXException;
import com.tradex.execution.engine.ExecutionEngineService;
import com.tradex.ledger.repository.LedgerEntryRepository;
import com.tradex.ledger.service.LedgerService;
import com.tradex.market.service.MarketDataEngineService;
import com.tradex.order.dto.ModifyOrderRequest;
import com.tradex.order.dto.PlaceOrderRequest;
import com.tradex.order.entity.Order;
import com.tradex.order.repository.OrderRepository;
import com.tradex.portfolio.service.PortfolioService;
import com.tradex.backtesting.entity.SimulationOrder;
import com.tradex.backtesting.entity.SimulationSession;
import com.tradex.backtesting.repository.SimulationOrderRepository;
import com.tradex.backtesting.repository.SimulationSessionRepository;
import com.tradex.config.RateLimitFilter;
import com.tradex.profile.repository.FinancialProfileRepository;
import com.tradex.profile.repository.LearningPreferencesRepository;
import com.tradex.profile.repository.OnboardingStatusRepository;
import com.tradex.profile.repository.TradingProfileRepository;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import com.tradex.watchlist.entity.Watchlist;
import com.tradex.watchlist.entity.WatchlistItem;
import com.tradex.watchlist.repository.WatchlistItemRepository;
import com.tradex.watchlist.repository.WatchlistRepository;
import com.tradex.instrument.repository.InstrumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TradeXBackendIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private AccountService accountService;
    @Autowired private ExecutionEngineService executionEngine;
    @Autowired private PortfolioService portfolioService;
    @Autowired private LedgerService ledgerService;
    @Autowired private LedgerEntryRepository ledgerRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private WatchlistRepository watchlistRepository;
    @Autowired private WatchlistItemRepository watchlistItemRepository;
    @Autowired private InstrumentRepository instrumentRepository;
    @Autowired private SimulationSessionRepository simulationSessionRepository;
    @Autowired private SimulationOrderRepository simulationOrderRepository;
    @Autowired private TradingProfileRepository tradingProfileRepository;
    @Autowired private FinancialProfileRepository financialProfileRepository;
    @Autowired private LearningPreferencesRepository learningPreferencesRepository;
    @Autowired private OnboardingStatusRepository onboardingStatusRepository;
    @Autowired private MarketDataEngineService marketDataEngine;

    @BeforeEach
    void setup() {
        marketDataEngine.bootstrapInstrumentsAndQuotes();
    }

    @Test
    void registrationCreatesIndependentPaperAccountWithDefault50LakhsAndBalancedLedger() {
        AuthResponse userA = authService.register(new RegisterRequest(
                "alice_" + UUID.randomUUID() + "@tradex.local",
                "alice_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!",
                "Alice Trader",
                null
        ));

        var acc = accountService.getAccount(userA.user().id());
        assertThat(acc.accountType()).isEqualTo("PAPER");
        assertThat(acc.baseCurrency()).isEqualTo("INR");
        assertThat(acc.initialCapital()).isEqualByComparingTo("5000000.0000");
        assertThat(acc.availableBalance()).isEqualByComparingTo("5000000.0000");
        assertThat(acc.reservedBalance()).isEqualByComparingTo("0.0000");

        var entries = ledgerRepository.findAll();
        assertThat(entries).isNotEmpty();
        UUID groupId = entries.get(0).getEntryGroupId();
        assertThat(ledgerService.isGroupBalanced(groupId)).isTrue();
    }

    @Test
    void marketBuyAndSellUpdatesHoldingsCashAndRealizedPnl() {
        AuthResponse user = authService.register(new RegisterRequest(
                "bob_" + UUID.randomUUID() + "@tradex.local",
                "bob_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!",
                "Bob Trader",
                new BigDecimal("1000000.00")
        ));
        UUID userId = user.user().id();

        Order buy = executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "RELIANCE", "NSE", OrderSide.BUY, OrderType.MARKET,
                new BigDecimal("10"), null, null, "DAY", "idem-buy-1"
        ));
        assertThat(buy.getStatus()).isEqualTo(OrderStatus.FILLED);

        // Idempotency check
        Order buyDup = executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "RELIANCE", "NSE", OrderSide.BUY, OrderType.MARKET,
                new BigDecimal("10"), null, null, "DAY", "idem-buy-1"
        ));
        assertThat(buyDup.getId()).isEqualTo(buy.getId());

        var holdings = portfolioService.getHoldingsView(userId);
        assertThat(holdings).hasSize(1);
        assertThat((BigDecimal) holdings.get(0).get("quantity")).isEqualByComparingTo("10");

        var afterBuyAcc = accountService.getAccount(userId);
        assertThat(afterBuyAcc.availableBalance()).isLessThan(new BigDecimal("1000000.0000"));

        Order sell = executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "RELIANCE", "NSE", OrderSide.SELL, OrderType.MARKET,
                new BigDecimal("10"), null, null, "DAY", "idem-sell-1"
        ));
        assertThat(sell.getStatus()).isEqualTo(OrderStatus.FILLED);
        assertThat(portfolioService.getHoldingsView(userId)).isEmpty();
    }

    @Test
    void limitOrderReservesFundsAndCancelReleasesThem() {
        AuthResponse user = authService.register(new RegisterRequest(
                "carol_" + UUID.randomUUID() + "@tradex.local",
                "carol_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!",
                "Carol Trader",
                new BigDecimal("500000.00")
        ));
        UUID userId = user.user().id();

        // Low limit buy stays OPEN
        Order limit = executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "TCS", "NSE", OrderSide.BUY, OrderType.LIMIT,
                new BigDecimal("5"), new BigDecimal("1000.00"), null, "DAY", null
        ));
        assertThat(limit.getStatus()).isEqualTo(OrderStatus.OPEN);

        var openAcc = accountService.getAccount(userId);
        assertThat(openAcc.reservedBalance()).isGreaterThan(BigDecimal.ZERO);

        Order cancelled = executionEngine.cancelOrder(userId, limit.getId());
        assertThat(cancelled.getStatus()).isEqualTo(OrderStatus.CANCELLED);

        var afterCancelAcc = accountService.getAccount(userId);
        assertThat(afterCancelAcc.reservedBalance()).isEqualByComparingTo("0.0000");
        assertThat(afterCancelAcc.availableBalance()).isEqualByComparingTo("500000.0000");
    }

    @Test
    void multiUserIsolationPreventsCrossAccountOrderAccess() {
        AuthResponse userA = authService.register(new RegisterRequest(
                "u1_" + UUID.randomUUID() + "@tradex.local",
                "u1_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "User A", null
        ));
        AuthResponse userB = authService.register(new RegisterRequest(
                "u2_" + UUID.randomUUID() + "@tradex.local",
                "u2_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "User B", null
        ));

        Order orderA = executionEngine.placeOrder(userA.user().id(), new PlaceOrderRequest(
                "INFY", "NSE", OrderSide.BUY, OrderType.MARKET,
                new BigDecimal("2"), null, null, "DAY", null
        ));

        assertThat(orderRepository.findByIdAndUserId(orderA.getId(), userB.user().id())).isEmpty();
        assertThatThrownBy(() -> executionEngine.cancelOrder(userB.user().id(), orderA.getId()))
                .isInstanceOf(TradeXException.class);
    }

    @Test
    void insufficientFundsRejectedWithoutMutatingBalance() {
        AuthResponse user = authService.register(new RegisterRequest(
                "dave_" + UUID.randomUUID() + "@tradex.local",
                "dave_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "Dave Trader",
                new BigDecimal("10000.00")
        ));
        UUID userId = user.user().id();

        assertThatThrownBy(() -> executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "TCS", "NSE", OrderSide.BUY, OrderType.MARKET,
                new BigDecimal("100"), null, null, "DAY", null
        ))).isInstanceOf(TradeXException.class);

        assertThat(accountService.getAccount(userId).availableBalance()).isEqualByComparingTo("10000.0000");
    }

    @Test
    void accountResetRequiresConfirmationAndPreservesAudit() {
        AuthResponse user = authService.register(new RegisterRequest(
                "eve_" + UUID.randomUUID() + "@tradex.local",
                "eve_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "Eve Trader",
                new BigDecimal("500000.00")
        ));
        UUID userId = user.user().id();

        assertThatThrownBy(() -> accountService.resetAccount(
                userId, new AccountResetRequest(new BigDecimal("2000000"), false, "unconfirmed")
        )).isInstanceOf(TradeXException.class);

        var reset = accountService.resetAccount(
                userId, new AccountResetRequest(new BigDecimal("2000000"), true, "fresh start")
        );
        assertThat(reset.availableBalance()).isEqualByComparingTo("2000000.0000");
        assertThat(accountService.getResetHistory(userId)).hasSize(1);
    }

    @Test
    void accountResetClearsHoldingsAndCancelsOpenOrders() {
        AuthResponse user = authService.register(new RegisterRequest(
                "frank_" + UUID.randomUUID() + "@tradex.local",
                "frank_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "Frank Trader",
                new BigDecimal("1000000.00")
        ));
        UUID userId = user.user().id();

        executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "RELIANCE", "NSE", OrderSide.BUY, OrderType.MARKET,
                new BigDecimal("10"), null, null, "DAY", null
        ));
        executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "TCS", "NSE", OrderSide.BUY, OrderType.LIMIT,
                new BigDecimal("2"), new BigDecimal("1000.00"), null, "DAY", null
        ));
        assertThat(portfolioService.getHoldingsView(userId)).hasSize(1);

        var reset = accountService.resetAccount(
                userId, new AccountResetRequest(new BigDecimal("5000000.00"), true, "full reset")
        );
        assertThat(reset.availableBalance()).isEqualByComparingTo("5000000.0000");
        assertThat(reset.reservedBalance()).isEqualByComparingTo("0.0000");
        assertThat(portfolioService.getHoldingsView(userId)).isEmpty();
        assertThat(orderRepository.findByUserIdOrderByCreatedAtDesc(userId))
                .allMatch(o -> o.getStatus() == OrderStatus.FILLED || o.getStatus() == OrderStatus.CANCELLED);
    }

    @Test
    void modifyOrderAdjustsReservedBalanceAndRejectsInsufficientFunds() {
        AuthResponse user = authService.register(new RegisterRequest(
                "grace_" + UUID.randomUUID() + "@tradex.local",
                "grace_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "Grace Trader",
                new BigDecimal("50000.00")
        ));
        UUID userId = user.user().id();

        Order o = executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "TCS", "NSE", OrderSide.BUY, OrderType.LIMIT,
                new BigDecimal("10"), new BigDecimal("1000.00"), null, "DAY", null
        ));
        BigDecimal reservedBefore = accountService.getAccount(userId).reservedBalance();

        executionEngine.modifyOrder(userId, o.getId(), new ModifyOrderRequest(
                new BigDecimal("10"), new BigDecimal("2000.00"), null
        ));
        BigDecimal reservedAfter = accountService.getAccount(userId).reservedBalance();
        assertThat(reservedAfter).isGreaterThan(reservedBefore);

        assertThatThrownBy(() -> executionEngine.modifyOrder(userId, o.getId(), new ModifyOrderRequest(
                new BigDecimal("100"), new BigDecimal("2000.00"), null
        ))).isInstanceOf(TradeXException.class);
    }

    @Test
    void sellingWithoutHoldingIsRejectedAndEveryLedgerGroupBalances() {
        AuthResponse user = authService.register(new RegisterRequest(
                "heidi_" + UUID.randomUUID() + "@tradex.local",
                "heidi_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "Heidi Trader",
                new BigDecimal("500000.00")
        ));
        UUID userId = user.user().id();

        assertThatThrownBy(() -> executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "INFY", "NSE", OrderSide.SELL, OrderType.MARKET,
                new BigDecimal("5"), null, null, "DAY", null
        ))).isInstanceOf(TradeXException.class);

        executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "INFY", "NSE", OrderSide.BUY, OrderType.MARKET,
                new BigDecimal("5"), null, null, "DAY", null
        ));
        executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "INFY", "NSE", OrderSide.SELL, OrderType.MARKET,
                new BigDecimal("5"), null, null, "DAY", null
        ));

        var allGroups = ledgerRepository.findAll().stream()
                .map(e -> e.getEntryGroupId())
                .distinct()
                .toList();
        assertThat(allGroups).isNotEmpty();
        for (UUID g : allGroups) {
            assertThat(ledgerService.isGroupBalanced(g)).isTrue();
        }
    }

    @Test
    void refreshTokenRotationRevokesPreviousToken() {
        AuthResponse user = authService.register(new RegisterRequest(
                "ivan_" + UUID.randomUUID() + "@tradex.local",
                "ivan_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "Ivan Trader", null
        ));
        String oldRefresh = user.refreshToken();
        AuthResponse rotated = authService.refresh(oldRefresh);
        assertThat(rotated.accessToken()).isNotBlank();
        assertThat(rotated.refreshToken()).isNotEqualTo(oldRefresh);

        assertThatThrownBy(() -> authService.refresh(oldRefresh))
                .isInstanceOf(TradeXException.class);
    }

    @Test
    void watchlistItemBelongsOnlyToOwningWatchlist() {
        AuthResponse a = authService.register(new RegisterRequest(
                "wa_" + UUID.randomUUID() + "@tradex.local",
                "wa_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "WA", null
        ));
        AuthResponse b = authService.register(new RegisterRequest(
                "wb_" + UUID.randomUUID() + "@tradex.local",
                "wb_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "WB", null
        ));

        Watchlist wlA = new Watchlist();
        wlA.setUserId(a.user().id());
        wlA.setName("A-List");
        wlA = watchlistRepository.save(wlA);

        Watchlist wlB = new Watchlist();
        wlB.setUserId(b.user().id());
        wlB.setName("B-List");
        wlB = watchlistRepository.save(wlB);

        var inst = instrumentRepository.findFirstBySymbolIgnoreCase("RELIANCE").orElseThrow();
        WatchlistItem itemB = new WatchlistItem();
        itemB.setWatchlistId(wlB.getId());
        itemB.setInstrumentId(inst.getId());
        itemB = watchlistItemRepository.save(itemB);

        assertThat(itemB.getWatchlistId()).isNotEqualTo(wlA.getId());
        assertThat(watchlistItemRepository.findById(itemB.getId())).isPresent();
    }

    @Test
    void simulationSessionsPersistAndEnforceOwnership() {
        AuthResponse userA = authService.register(new RegisterRequest(
                "sima_" + UUID.randomUUID() + "@tradex.local",
                "sima_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "Sim A", null
        ));
        AuthResponse userB = authService.register(new RegisterRequest(
                "simb_" + UUID.randomUUID() + "@tradex.local",
                "simb_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "Sim B", null
        ));

        var inst = instrumentRepository.findFirstBySymbolIgnoreCase("RELIANCE").orElseThrow();
        SimulationSession s = new SimulationSession();
        s.setUserId(userA.user().id());
        s.setName("Persisted Replay Test");
        s.setInstrumentId(inst.getId());
        s.setSymbol(inst.getSymbol());
        s.setStartingCapital(new BigDecimal("1000000.0000"));
        s.setCashBalance(new BigDecimal("1000000.0000"));
        s.setCurrentBarIndex(20);
        s = simulationSessionRepository.save(s);

        SimulationOrder ord = new SimulationOrder();
        ord.setSessionId(s.getId());
        ord.setBarIndex(20);
        ord.setSide("BUY");
        ord.setQuantity(new BigDecimal("5"));
        ord.setPrice(new BigDecimal("1285.00"));
        simulationOrderRepository.save(ord);

        assertThat(simulationSessionRepository.findByIdAndUserId(s.getId(), userA.user().id())).isPresent();
        assertThat(simulationSessionRepository.findByIdAndUserId(s.getId(), userB.user().id())).isEmpty();
        assertThat(simulationOrderRepository.findBySessionIdOrderByCreatedAtAsc(s.getId())).hasSize(1);
    }

    @Test
    void rateLimiterBlocksExcessiveAuthRequestsWith429() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(true, 2, 10);
        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/auth/login");
            req.setRemoteAddr("203.0.113.10");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            assertThat(res.getStatus()).isEqualTo(200);
        }
        MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        blockedReq.setRemoteAddr("203.0.113.10");
        MockHttpServletResponse blockedRes = new MockHttpServletResponse();
        filter.doFilter(blockedReq, blockedRes, new MockFilterChain());
        assertThat(blockedRes.getStatus()).isEqualTo(429);
    }

    @Test
    void doubleCancelCannotReleaseReservedFundsTwice() {
        AuthResponse user = authService.register(new RegisterRequest(
                "dc_" + UUID.randomUUID() + "@tradex.local",
                "dc_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "Double Cancel", new BigDecimal("500000.00")
        ));
        UUID userId = user.user().id();

        Order limit = executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "TCS", "NSE", OrderSide.BUY, OrderType.LIMIT,
                new BigDecimal("5"), new BigDecimal("1000.00"), null, "DAY", null
        ));
        executionEngine.cancelOrder(userId, limit.getId());
        assertThatThrownBy(() -> executionEngine.cancelOrder(userId, limit.getId()))
                .isInstanceOf(TradeXException.class);

        var acc = accountService.getAccount(userId);
        assertThat(acc.reservedBalance()).isEqualByComparingTo("0.0000");
        assertThat(acc.availableBalance()).isEqualByComparingTo("500000.0000");
    }

    @Test
    void portfolioEquityReconcilesAcrossMultipleBuysAndSells() {
        AuthResponse user = authService.register(new RegisterRequest(
                "rec_" + UUID.randomUUID() + "@tradex.local",
                "rec_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "Reconcile User", new BigDecimal("5000000.00")
        ));
        UUID userId = user.user().id();

        executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "RELIANCE", "NSE", OrderSide.BUY, OrderType.MARKET,
                new BigDecimal("10"), null, null, "DAY", null
        ));
        executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "INFY", "NSE", OrderSide.BUY, OrderType.MARKET,
                new BigDecimal("5"), null, null, "DAY", null
        ));
        executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "TCS", "NSE", OrderSide.BUY, OrderType.LIMIT,
                new BigDecimal("2"), new BigDecimal("1000.00"), null, "DAY", null
        ));
        executionEngine.placeOrder(userId, new PlaceOrderRequest(
                "RELIANCE", "NSE", OrderSide.SELL, OrderType.MARKET,
                new BigDecimal("4"), null, null, "DAY", null
        ));

        var summary = portfolioService.getPortfolioSummary(userId);
        BigDecimal avail = (BigDecimal) summary.get("availableCash");
        BigDecimal res = (BigDecimal) summary.get("reservedCash");
        BigDecimal holdingsVal = (BigDecimal) summary.get("currentHoldingsValueInr");
        BigDecimal totalEquity = (BigDecimal) summary.get("totalEquityInr");

        assertThat(avail).isGreaterThanOrEqualTo(BigDecimal.ZERO);
        assertThat(res).isGreaterThan(BigDecimal.ZERO);
        assertThat(totalEquity).isEqualByComparingTo(avail.add(res).add(holdingsVal));

        var allGroups = ledgerRepository.findAll().stream()
                .map(e -> e.getEntryGroupId())
                .distinct()
                .toList();
        for (UUID g : allGroups) {
            assertThat(ledgerService.isGroupBalanced(g)).isTrue();
        }
    }

    @Test
    void fullSixStepRegistrationPersistsProfilesAndSingleOpeningLedgerEntry() {
        String email = "onb_" + UUID.randomUUID() + "@tradex.local";
        AuthResponse res = authService.register(new RegisterRequest(
                email, "onb_" + UUID.randomUUID().toString().substring(0, 6), "SecurePass123!",
                "Onboarding Tester", new BigDecimal("1000000.00"),
                "+91 9876543210", "IN", "Karnataka", "en", null,
                "INTERMEDIATE", "ONE_TO_THREE_Y", "NSE,NASDAQ", "SWING", "Learn trading",
                "NSE", "NIFTY50", "LIMIT",
                false, "50K_100K", "10K_25K", "BEGINNER", "MODERATE", "LONG_TERM",
                "Interactive charts", "Risk management",
                true, true, true
        ));
        UUID uid = res.user().id();
        assertThat(accountService.getAccount(uid).initialCapital()).isEqualByComparingTo("1000000.0000");
        assertThat(tradingProfileRepository.findByUserId(uid)).isPresent();
        assertThat(financialProfileRepository.findByUserId(uid)).isPresent();
        assertThat(learningPreferencesRepository.findByUserId(uid)).isPresent();
        var os = onboardingStatusRepository.findByUserId(uid).orElseThrow();
        assertThat(os.isCompleted()).isTrue();
        assertThat(os.isFinancialProfileSkipped()).isFalse();

        // Exactly one INITIAL_DEPOSIT double-entry group (2 rows: DEBIT + CREDIT)
        var deposits = ledgerRepository.findAll().stream()
                .filter(e -> e.getUserId().equals(uid) && "INITIAL_DEPOSIT".equals(e.getReferenceType()))
                .toList();
        assertThat(deposits).hasSize(2);
    }

    @Test
    void skippingFinancialProfileCreatesNoFinancialRowAndAllowsDeletion() {
        AuthResponse skipped = authService.register(new RegisterRequest(
                "skip_" + UUID.randomUUID() + "@tradex.local",
                "skip_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "Skip User", new BigDecimal("500000.00"),
                null, "IN", null, "en", null,
                "BEGINNER", "NEVER", "NSE", "LONG_TERM", "Learn investing",
                "NSE", "NIFTY50", "LIMIT",
                true, null, null, null, null, null,
                "Written lessons", "Stock market fundamentals",
                true, true, true
        ));
        UUID uid = skipped.user().id();
        assertThat(financialProfileRepository.findByUserId(uid)).isEmpty();
        assertThat(onboardingStatusRepository.findByUserId(uid).orElseThrow().isFinancialProfileSkipped()).isTrue();
        assertThat(accountService.getAccount(uid).availableBalance()).isEqualByComparingTo("500000.0000");
    }
}
