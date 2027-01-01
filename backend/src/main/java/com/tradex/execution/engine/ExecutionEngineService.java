package com.tradex.execution.engine;

import com.tradex.account.entity.TradingAccount;
import com.tradex.account.repository.TradingAccountRepository;
import com.tradex.common.enums.OrderSide;
import com.tradex.common.enums.OrderStatus;
import com.tradex.common.enums.OrderType;
import com.tradex.common.exception.TradeXException;
import com.tradex.currency.service.CurrencyConversionService;
import com.tradex.execution.charges.ChargesCalculationService;
import com.tradex.instrument.entity.Instrument;
import com.tradex.instrument.repository.InstrumentRepository;
import com.tradex.ledger.service.LedgerService;
import com.tradex.market.entity.MarketQuote;
import com.tradex.market.repository.MarketQuoteRepository;
import com.tradex.market.service.MarketSessionService;
import com.tradex.order.dto.ModifyOrderRequest;
import com.tradex.order.dto.PlaceOrderRequest;
import com.tradex.order.entity.Order;
import com.tradex.order.entity.OrderEvent;
import com.tradex.order.entity.Trade;
import com.tradex.order.repository.OrderEventRepository;
import com.tradex.order.repository.OrderRepository;
import com.tradex.order.repository.TradeRepository;
import com.tradex.portfolio.entity.Holding;
import com.tradex.portfolio.repository.HoldingRepository;
import com.tradex.risk.service.RiskValidationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.List;
import java.util.UUID;

/**
 * Paper-trading order execution engine with strict lock ordering:
 *   1. trading_accounts (FOR UPDATE)
 *   2. orders (FOR UPDATE / @Version)
 *   3. holdings (FOR UPDATE)
 *
 * Strictly paper-trading only. Zero real-money or broker execution.
 */
@Service
public class ExecutionEngineService {

    private static final Logger log = LoggerFactory.getLogger(ExecutionEngineService.class);
    private static final BigDecimal SLIPPAGE_FACTOR = new BigDecimal("0.0002"); // 2 bps simulated slippage on MARKET

    private final TradingAccountRepository accountRepository;
    private final InstrumentRepository instrumentRepository;
    private final MarketQuoteRepository quoteRepository;
    private final OrderRepository orderRepository;
    private final OrderEventRepository orderEventRepository;
    private final TradeRepository tradeRepository;
    private final HoldingRepository holdingRepository;
    private final ChargesCalculationService chargesService;
    private final CurrencyConversionService fxService;
    private final LedgerService ledgerService;
    private final RiskValidationService riskValidationService;
    private final MarketSessionService marketSessionService;
    private final ExecutionFailureRecorder failureRecorder;
    private final TransactionTemplate requiresNewTx;
    private final boolean enforceMarketSession;

    public ExecutionEngineService(
            TradingAccountRepository accountRepository,
            InstrumentRepository instrumentRepository,
            MarketQuoteRepository quoteRepository,
            OrderRepository orderRepository,
            OrderEventRepository orderEventRepository,
            TradeRepository tradeRepository,
            HoldingRepository holdingRepository,
            ChargesCalculationService chargesService,
            CurrencyConversionService fxService,
            LedgerService ledgerService,
            RiskValidationService riskValidationService,
            MarketSessionService marketSessionService,
            ExecutionFailureRecorder failureRecorder,
            PlatformTransactionManager transactionManager,
            @Value("${tradex.execution.enforce-market-session:false}") boolean enforceMarketSession) {
        this.accountRepository = accountRepository;
        this.instrumentRepository = instrumentRepository;
        this.quoteRepository = quoteRepository;
        this.orderRepository = orderRepository;
        this.orderEventRepository = orderEventRepository;
        this.tradeRepository = tradeRepository;
        this.holdingRepository = holdingRepository;
        this.chargesService = chargesService;
        this.fxService = fxService;
        this.ledgerService = ledgerService;
        this.riskValidationService = riskValidationService;
        this.marketSessionService = marketSessionService;
        this.failureRecorder = failureRecorder;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.enforceMarketSession = enforceMarketSession;
    }

    @Transactional
    public Order placeOrder(UUID userId, PlaceOrderRequest req) {
        if (req.idempotencyKey() != null && !req.idempotencyKey().isBlank()) {
            var existing = orderRepository.findByUserIdAndIdempotencyKey(userId, req.idempotencyKey());
            if (existing.isPresent()) return existing.get();
        }

        Instrument inst = instrumentRepository
                .findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase(req.symbol(), req.exchangeCode())
                .orElseThrow(() -> new TradeXException("Instrument not found: " + req.symbol() + " (" + req.exchangeCode() + ")", HttpStatus.NOT_FOUND));

        if (!inst.isTradable() || inst.isIndex()) {
            throw new TradeXException("This instrument is not directly tradable (index or halted)", HttpStatus.BAD_REQUEST);
        }
        if (req.quantity() == null || req.quantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new TradeXException("Order quantity must be positive", HttpStatus.BAD_REQUEST);
        }
        if (req.quantity().compareTo(inst.getMinQuantity()) < 0) {
            throw new TradeXException("Minimum quantity for " + inst.getSymbol() + " is " + inst.getMinQuantity(), HttpStatus.BAD_REQUEST);
        }
        validateOrderPrices(req);

        String validity = (req.validity() == null || req.validity().isBlank()) ? "DAY" : req.validity().toUpperCase();
        if (!List.of("DAY", "IOC", "GTC", "GTD").contains(validity)) {
            throw new TradeXException("Unsupported order validity: " + validity, HttpStatus.BAD_REQUEST);
        }

        if (enforceMarketSession && req.orderType() == OrderType.MARKET) {
            var session = marketSessionService.getStatus(inst.getExchangeCode());
            if (!session.tradingAllowed()) {
                throw new TradeXException(
                        "Market is currently " + session.status() + " for " + inst.getExchangeCode(),
                        HttpStatus.BAD_REQUEST, "MARKET_CLOSED");
            }
        }

        MarketQuote quote = quoteRepository.findByInstrumentId(inst.getId())
                .orElseThrow(() -> new TradeXException("Market quote unavailable for " + inst.getSymbol(), HttpStatus.SERVICE_UNAVAILABLE));

        // Lock Order #1: trading_accounts
        TradingAccount account = accountRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new TradeXException("Trading account not found", HttpStatus.NOT_FOUND));

        BigDecimal fxRate = fxService.getRateToInr(inst.getCurrency());
        BigDecimal refPrice = determineReferencePrice(req, quote);
        if (req.orderType() == OrderType.MARKET && req.side() == OrderSide.BUY) {
            refPrice = refPrice.multiply(BigDecimal.ONE.add(SLIPPAGE_FACTOR)).setScale(6, RoundingMode.HALF_UP);
        }
        BigDecimal grossValue = refPrice.multiply(req.quantity()).setScale(4, RoundingMode.HALF_UP);
        BigDecimal grossValueInr = grossValue.multiply(fxRate).setScale(4, RoundingMode.HALF_UP);

        // Phase 1D: Pre-trade risk enforcement using existing risk_limits (if configured & enforced)
        riskValidationService.validatePreTrade(account, inst, req.side(), req.quantity(), grossValueInr, null);

        ChargesCalculationService.ChargesBreakdown estCharges = chargesService.calculate(inst.getExchangeCode(), req.side(), grossValue);
        BigDecimal totalEstInr = grossValue.add(estCharges.totalCharges()).multiply(fxRate).setScale(4, RoundingMode.HALF_UP);

        Order order = new Order();
        order.setOrderNumber("ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        order.setUserId(userId);
        order.setAccountId(account.getId());
        order.setInstrumentId(inst.getId());
        order.setSymbol(inst.getSymbol());
        order.setExchangeCode(inst.getExchangeCode());
        order.setCurrency(inst.getCurrency());
        order.setSide(req.side());
        order.setOrderType(req.orderType());
        order.setValidity(validity);
        order.setQuantity(req.quantity().setScale(8, RoundingMode.HALF_UP));
        order.setRemainingQuantity(order.getQuantity());
        order.setLimitPrice(req.limitPrice());
        order.setTriggerPrice(req.triggerPrice());
        order.setFxRateToInr(fxRate);
        order.setEstimatedCharges(estCharges.totalCharges().multiply(fxRate).setScale(4, RoundingMode.HALF_UP));
        order.setIdempotencyKey(req.idempotencyKey());
        order.setStatus(OrderStatus.CREATED);
        if ("DAY".equals(validity)) {
            order.setExpiresAt(computeSessionExpiry(inst.getExchangeCode()));
        }

        if (req.side() == OrderSide.BUY) {
            if (account.getAvailableBalance().compareTo(totalEstInr) < 0) {
                throw new TradeXException("Insufficient available balance. Required: ₹" + totalEstInr.setScale(2, RoundingMode.HALF_UP)
                        + ", Available: ₹" + account.getAvailableBalance().setScale(2, RoundingMode.HALF_UP), HttpStatus.BAD_REQUEST);
            }
            account.setAvailableBalance(account.getAvailableBalance().subtract(totalEstInr));
            account.setReservedBalance(account.getReservedBalance().add(totalEstInr));
            order.setReservedAmountInr(totalEstInr);
            accountRepository.save(account);
        } else {
            // Lock Order #3: holdings
            Holding holding = holdingRepository.findByAccountIdAndInstrumentIdForUpdate(account.getId(), inst.getId())
                    .orElseThrow(() -> new TradeXException("No holding available to sell for " + inst.getSymbol() + " (short selling is disabled)", HttpStatus.BAD_REQUEST));
            BigDecimal sellable = holding.getQuantity().subtract(holding.getReservedQuantity());
            if (sellable.compareTo(order.getQuantity()) < 0) {
                throw new TradeXException("Insufficient sellable quantity. Available: " + sellable, HttpStatus.BAD_REQUEST);
            }
            holding.setReservedQuantity(holding.getReservedQuantity().add(order.getQuantity()));
            holdingRepository.save(holding);
        }

        OrderStateMachine.requireTransition(order.getStatus(), OrderStatus.VALIDATED);
        order.setStatus(OrderStatus.VALIDATED);
        order = orderRepository.save(order);
        recordEvent(order, "CREATED", OrderStatus.CREATED.name(), OrderStatus.VALIDATED.name(), "Order validated and funds/quantity reserved");

        if (isStopOrder(order) && isStopTriggered(order, quote)) {
            latchStopTrigger(order, quote);
        }

        if (isExecutableNow(order, quote)) {
            executeFill(order, account, quote, fxRate);
        } else if ("IOC".equals(order.getValidity())) {
            releaseReservation(order, account);
            transition(order, OrderStatus.CANCELLED, "IOC_CANCELLED", "IOC order could not fill immediately; reservation released");
            orderRepository.save(order);
        } else {
            OrderStatus waitingStatus = (isStopOrder(order) && order.getTriggeredAt() == null)
                    ? OrderStatus.TRIGGER_PENDING : OrderStatus.OPEN;
            if (order.getStatus() != waitingStatus) {
                transition(order, waitingStatus, "QUEUED", "Waiting for market price condition");
                orderRepository.save(order);
            }
        }
        return order;
    }

    @Transactional
    public Order cancelOrder(UUID userId, UUID orderId) {
        // Lock Order #1: trading_accounts
        TradingAccount account = accountRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new TradeXException("Account not found", HttpStatus.NOT_FOUND));
        // Lock Order #2: orders
        Order order = orderRepository.findByIdAndUserIdForUpdate(orderId, userId)
                .orElseThrow(() -> new TradeXException("Order not found", HttpStatus.NOT_FOUND));

        if (!OrderStateMachine.isCancellable(order.getStatus())) {
            throw new TradeXException("Order cannot be cancelled in status: " + order.getStatus(), HttpStatus.BAD_REQUEST);
        }

        releaseReservation(order, account);
        transition(order, OrderStatus.CANCELLED, "CANCELLED", "Order cancelled and reservation released");
        orderRepository.save(order);
        return order;
    }

    @Transactional
    public Order modifyOrder(UUID userId, UUID orderId, ModifyOrderRequest req) {
        // Lock Order #1: trading_accounts
        TradingAccount account = accountRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new TradeXException("Trading account not found", HttpStatus.NOT_FOUND));
        // Lock Order #2: orders
        Order order = orderRepository.findByIdAndUserIdForUpdate(orderId, userId)
                .orElseThrow(() -> new TradeXException("Order not found", HttpStatus.NOT_FOUND));

        if (!OrderStateMachine.isModifiable(order.getStatus())) {
            throw new TradeXException("Only OPEN, TRIGGER_PENDING, or PARTIALLY_FILLED orders can be modified", HttpStatus.BAD_REQUEST);
        }

        BigDecimal newLimit = (req.limitPrice() != null && req.limitPrice().compareTo(BigDecimal.ZERO) > 0)
                ? req.limitPrice() : order.getLimitPrice();
        BigDecimal newTrigger = (req.triggerPrice() != null && req.triggerPrice().compareTo(BigDecimal.ZERO) > 0)
                ? req.triggerPrice() : order.getTriggerPrice();
        BigDecimal newQty = (req.quantity() != null && req.quantity().compareTo(BigDecimal.ZERO) > 0)
                ? req.quantity().setScale(8, RoundingMode.HALF_UP) : order.getQuantity();

        if (newQty.compareTo(order.getFilledQuantity()) < 0) {
            throw new TradeXException("Modified quantity cannot be less than already filled quantity (" + order.getFilledQuantity() + ")", HttpStatus.BAD_REQUEST);
        }

        // Phase 1.1 MAJOR-3 FIX: Re-validate STOP_LIMIT trigger/limit price invariants before mutating state
        validateStopLimitInvariant(order.getSide(), order.getOrderType(), newLimit, newTrigger);

        BigDecimal newRemaining = newQty.subtract(order.getFilledQuantity()).max(BigDecimal.ZERO);
        BigDecimal fxRate = fxService.getRateToInr(order.getCurrency());
        BigDecimal refPrice = newLimit != null ? newLimit : BigDecimal.ZERO;

        if (order.getSide() == OrderSide.BUY && newLimit != null) {
            BigDecimal newGross = newLimit.multiply(newRemaining).setScale(4, RoundingMode.HALF_UP);
            BigDecimal newGrossInr = newGross.multiply(fxRate).setScale(4, RoundingMode.HALF_UP);
            Instrument inst = instrumentRepository.findById(order.getInstrumentId()).orElse(null);
            if (inst != null) {
                riskValidationService.validatePreTrade(account, inst, OrderSide.BUY, newRemaining, newGrossInr, order.getId());
            }
            ChargesCalculationService.ChargesBreakdown newCharges = chargesService.calculate(order.getExchangeCode(), OrderSide.BUY, newGross);
            BigDecimal newReservedInr = newGross.add(newCharges.totalCharges()).multiply(fxRate).setScale(4, RoundingMode.HALF_UP);
            BigDecimal oldReservedInr = order.getReservedAmountInr();
            BigDecimal diff = newReservedInr.subtract(oldReservedInr);
            if (diff.compareTo(BigDecimal.ZERO) > 0 && account.getAvailableBalance().compareTo(diff) < 0) {
                throw new TradeXException("Insufficient available balance to increase order value", HttpStatus.BAD_REQUEST);
            }
            account.setAvailableBalance(account.getAvailableBalance().subtract(diff));
            account.setReservedBalance(account.getReservedBalance().add(diff).max(BigDecimal.ZERO));
            order.setReservedAmountInr(newReservedInr);
            order.setEstimatedCharges(newCharges.totalCharges().multiply(fxRate).setScale(4, RoundingMode.HALF_UP));
            accountRepository.save(account);
        } else if (order.getSide() == OrderSide.SELL) {
            // Phase 1B FIX: Lock holding and validate/adjust reservedQuantity on SELL modification
            Holding holding = holdingRepository.findByAccountIdAndInstrumentIdForUpdate(account.getId(), order.getInstrumentId())
                    .orElseThrow(() -> new TradeXException("Holding not found for SELL order modification", HttpStatus.NOT_FOUND));
            BigDecimal oldRemaining = order.getRemainingQuantity();
            BigDecimal qtyDiff = newRemaining.subtract(oldRemaining);
            if (qtyDiff.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal availableToReserve = holding.getQuantity().subtract(holding.getReservedQuantity());
                if (availableToReserve.compareTo(qtyDiff) < 0) {
                    throw new TradeXException("Insufficient sellable quantity to increase SELL order. Available: " + availableToReserve, HttpStatus.BAD_REQUEST);
                }
            }
            holding.setReservedQuantity(holding.getReservedQuantity().add(qtyDiff).max(BigDecimal.ZERO));
            holdingRepository.save(holding);

            if (refPrice.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal newGross = refPrice.multiply(newRemaining).setScale(4, RoundingMode.HALF_UP);
                ChargesCalculationService.ChargesBreakdown newCharges = chargesService.calculate(order.getExchangeCode(), OrderSide.SELL, newGross);
                order.setEstimatedCharges(newCharges.totalCharges().multiply(fxRate).setScale(4, RoundingMode.HALF_UP));
            }
        }

        order.setQuantity(newQty);
        order.setRemainingQuantity(newRemaining);
        order.setLimitPrice(newLimit);
        order.setTriggerPrice(newTrigger);
        order = orderRepository.save(order);
        recordEvent(order, "MODIFIED", order.getStatus().name(), order.getStatus().name(), "Order parameters and reservations updated");
        return order;
    }

    @Scheduled(fixedDelay = 5000)
    public void matchOpenOrders() {
        List<Order> pending = orderRepository.findByStatusIn(
                List.of(OrderStatus.OPEN, OrderStatus.TRIGGER_PENDING, OrderStatus.PARTIALLY_FILLED));
        for (Order candidate : pending) {
            if (!failureRecorder.isEligibleForRetry(candidate.getId())) {
                continue;
            }
            try {
                // Phase 1.1 MAJOR-1 FIX: Execute inside an explicit REQUIRES_NEW TransactionTemplate
                // (avoids Spring @Transactional self-invocation proxy bypass).
                requiresNewTx.executeWithoutResult(status ->
                        processSingleOrder(candidate.getId(), candidate.getAccountId(), candidate.getUserId()));
            } catch (Exception ex) {
                log.error("Matcher failed for orderId={} orderNumber={}: {}",
                        candidate.getId(), candidate.getOrderNumber(), ex.getMessage(), ex);
                failureRecorder.recordFailure(candidate.getId(), ex.getClass().getSimpleName(), ex.getMessage());
            }
        }
        try {
            requiresNewTx.executeWithoutResult(status -> expireOrders());
        } catch (Exception ex) {
            log.error("Order expiry sweep failed: {}", ex.getMessage(), ex);
        }
    }

    @Transactional
    public void processSingleOrder(UUID orderId, UUID accountId, UUID userId) {
        // Lock Order #1: trading_accounts
        TradingAccount account = accountRepository.findByIdAndUserIdForUpdate(accountId, userId).orElse(null);
        if (account == null) return;
        // Lock Order #2: orders
        Order order = orderRepository.findByIdForUpdate(orderId).orElse(null);
        if (order == null || OrderStateMachine.isTerminal(order.getStatus())) return;

        MarketQuote quote = quoteRepository.findByInstrumentId(order.getInstrumentId()).orElse(null);
        if (quote == null) return;

        if (enforceMarketSession) {
            var session = marketSessionService.getStatus(order.getExchangeCode());
            if (!session.tradingAllowed()) return;
        }

        // Phase 1E: Latch STOP / STOP_LIMIT trigger idempotently
        if (order.getStatus() == OrderStatus.TRIGGER_PENDING && isStopTriggered(order, quote)) {
            latchStopTrigger(order, quote);
            orderRepository.save(order);
        }

        if (isExecutableNow(order, quote)) {
            BigDecimal fx = fxService.getRateToInr(order.getCurrency());
            executeFill(order, account, quote, fx);
            failureRecorder.markResolved(order.getId());
        }
    }

    @Transactional
    public int expireOrders() {
        List<Order> expired = orderRepository.findExpiredOrders(
                List.of(OrderStatus.OPEN, OrderStatus.TRIGGER_PENDING, OrderStatus.PARTIALLY_FILLED),
                Instant.now());
        int count = 0;
        for (Order candidate : expired) {
            TradingAccount account = accountRepository.findByIdAndUserIdForUpdate(candidate.getAccountId(), candidate.getUserId()).orElse(null);
            if (account == null) continue;
            Order order = orderRepository.findByIdForUpdate(candidate.getId()).orElse(null);
            if (order == null || OrderStateMachine.isTerminal(order.getStatus())) continue;
            if (!OrderStateMachine.canTransition(order.getStatus(), OrderStatus.EXPIRED)) continue;

            releaseReservation(order, account);
            transition(order, OrderStatus.EXPIRED, "EXPIRED", "Order expired and remaining reservation released");
            orderRepository.save(order);
            count++;
        }
        return count;
    }

    private void releaseReservation(Order order, TradingAccount account) {
        if (order.getSide() == OrderSide.BUY && order.getReservedAmountInr().compareTo(BigDecimal.ZERO) > 0) {
            account.setReservedBalance(account.getReservedBalance().subtract(order.getReservedAmountInr()).max(BigDecimal.ZERO));
            account.setAvailableBalance(account.getAvailableBalance().add(order.getReservedAmountInr()));
            order.setReservedAmountInr(BigDecimal.ZERO);
            accountRepository.save(account);
        } else if (order.getSide() == OrderSide.SELL && order.getRemainingQuantity().compareTo(BigDecimal.ZERO) > 0) {
            holdingRepository.findByAccountIdAndInstrumentIdForUpdate(account.getId(), order.getInstrumentId()).ifPresent(h -> {
                h.setReservedQuantity(h.getReservedQuantity().subtract(order.getRemainingQuantity()).max(BigDecimal.ZERO));
                holdingRepository.save(h);
            });
        }
    }

    private void latchStopTrigger(Order order, MarketQuote quote) {
        if (order.getTriggeredAt() != null) return;
        order.setTriggeredAt(Instant.now());
        String prev = order.getStatus().name();
        if (OrderStateMachine.canTransition(order.getStatus(), OrderStatus.OPEN)) {
            order.setStatus(OrderStatus.OPEN);
        }
        recordEvent(order, "TRIGGERED", prev, order.getStatus().name(),
                "Stop triggered at LTP " + quote.getLastPrice() + " (trigger " + order.getTriggerPrice() + ")");
    }

    private void executeFill(Order order, TradingAccount account, MarketQuote quote, BigDecimal fxRate) {
        OrderStateMachine.requireTransition(order.getStatus(), OrderStatus.FILLED);

        BigDecimal execPrice = calculateExecutionPrice(order, quote);
        BigDecimal qty = order.getRemainingQuantity();
        BigDecimal grossValue = execPrice.multiply(qty).setScale(4, RoundingMode.HALF_UP);
        BigDecimal grossValueInr = grossValue.multiply(fxRate).setScale(4, RoundingMode.HALF_UP);

        ChargesCalculationService.ChargesBreakdown charges = chargesService.calculate(order.getExchangeCode(), order.getSide(), grossValue);
        BigDecimal totalChargesInr = charges.totalCharges().multiply(fxRate).setScale(4, RoundingMode.HALF_UP);
        BigDecimal realizedPnlInr = BigDecimal.ZERO;

        if (order.getSide() == OrderSide.BUY) {
            BigDecimal actualDebitInr = grossValueInr.add(totalChargesInr);
            BigDecimal reserved = order.getReservedAmountInr();
            account.setReservedBalance(account.getReservedBalance().subtract(reserved).max(BigDecimal.ZERO));
            BigDecimal refundOrDiff = reserved.subtract(actualDebitInr);
            account.setAvailableBalance(account.getAvailableBalance().add(refundOrDiff));
            if (account.getAvailableBalance().compareTo(BigDecimal.ZERO) < 0) {
                throw new TradeXException("Insufficient balance to cover execution slippage/charges", HttpStatus.BAD_REQUEST);
            }
            order.setReservedAmountInr(BigDecimal.ZERO);

            Holding h = holdingRepository.findByAccountIdAndInstrumentIdForUpdate(account.getId(), order.getInstrumentId())
                    .orElseGet(() -> {
                        Holding nh = new Holding();
                        nh.setUserId(order.getUserId());
                        nh.setAccountId(account.getId());
                        nh.setInstrumentId(order.getInstrumentId());
                        nh.setSymbol(order.getSymbol());
                        nh.setExchangeCode(order.getExchangeCode());
                        nh.setCurrency(order.getCurrency());
                        return nh;
                    });
            BigDecimal newQty = h.getQuantity().add(qty);
            BigDecimal newInvested = h.getInvestedAmount().add(grossValue);
            BigDecimal newInvestedInr = h.getInvestedAmountInr().add(grossValueInr);
            h.setQuantity(newQty);
            h.setInvestedAmount(newInvested);
            h.setInvestedAmountInr(newInvestedInr);
            h.setAvgBuyPrice(newInvested.divide(newQty, 6, RoundingMode.HALF_UP));
            h.setAvgBuyFxRate(newInvestedInr.divide(newInvested, 8, RoundingMode.HALF_UP));
            holdingRepository.save(h);

            ledgerService.recordDoubleEntry(account.getId(), order.getUserId(), "TRADE_BUY", order.getId(),
                    "HOLDINGS_ASSET", "CASH_AVAILABLE", grossValueInr, "INR",
                    "BUY " + qty.stripTrailingZeros().toPlainString() + " " + order.getSymbol() + " @ " + execPrice);
            if (totalChargesInr.compareTo(BigDecimal.ZERO) > 0) {
                ledgerService.recordDoubleEntry(account.getId(), order.getUserId(), "TRADE_CHARGES", order.getId(),
                        "TRADING_CHARGES_EXPENSE", "CASH_AVAILABLE", totalChargesInr, "INR",
                        "Simulated charges for BUY " + order.getSymbol());
            }
        } else {
            Holding h = holdingRepository.findByAccountIdAndInstrumentIdForUpdate(account.getId(), order.getInstrumentId())
                    .orElseThrow(() -> new TradeXException("Holding not found during sell execution", HttpStatus.INTERNAL_SERVER_ERROR));
            BigDecimal costBasisInr = h.getInvestedAmountInr()
                    .multiply(qty)
                    .divide(h.getQuantity(), 4, RoundingMode.HALF_UP);
            BigDecimal costBasisNative = h.getInvestedAmount()
                    .multiply(qty)
                    .divide(h.getQuantity(), 4, RoundingMode.HALF_UP);

            realizedPnlInr = grossValueInr.subtract(totalChargesInr).subtract(costBasisInr).setScale(4, RoundingMode.HALF_UP);
            BigDecimal netProceedsInr = grossValueInr.subtract(totalChargesInr);

            h.setQuantity(h.getQuantity().subtract(qty).max(BigDecimal.ZERO));
            h.setReservedQuantity(h.getReservedQuantity().subtract(qty).max(BigDecimal.ZERO));
            h.setInvestedAmount(h.getInvestedAmount().subtract(costBasisNative).max(BigDecimal.ZERO));
            h.setInvestedAmountInr(h.getInvestedAmountInr().subtract(costBasisInr).max(BigDecimal.ZERO));
            h.setRealizedPnlInr(h.getRealizedPnlInr().add(realizedPnlInr));
            if (h.getQuantity().compareTo(BigDecimal.ZERO) == 0) {
                h.setAvgBuyPrice(BigDecimal.ZERO);
            }
            holdingRepository.save(h);

            account.setAvailableBalance(account.getAvailableBalance().add(netProceedsInr));
            account.setRealizedPnl(account.getRealizedPnl().add(realizedPnlInr));

            ledgerService.recordDoubleEntry(account.getId(), order.getUserId(), "TRADE_SELL_COST", order.getId(),
                    "CASH_AVAILABLE", "HOLDINGS_ASSET", costBasisInr, "INR",
                    "SELL cost basis release for " + qty.stripTrailingZeros().toPlainString() + " " + order.getSymbol());
            BigDecimal grossGainOrLoss = grossValueInr.subtract(costBasisInr).setScale(4, RoundingMode.HALF_UP);
            if (grossGainOrLoss.compareTo(BigDecimal.ZERO) > 0) {
                ledgerService.recordDoubleEntry(account.getId(), order.getUserId(), "TRADE_SELL_GAIN", order.getId(),
                        "CASH_AVAILABLE", "REALIZED_PNL", grossGainOrLoss, "INR",
                        "Realized gain on SELL " + order.getSymbol() + " @ " + execPrice);
            } else if (grossGainOrLoss.compareTo(BigDecimal.ZERO) < 0) {
                ledgerService.recordDoubleEntry(account.getId(), order.getUserId(), "TRADE_SELL_LOSS", order.getId(),
                        "REALIZED_PNL", "CASH_AVAILABLE", grossGainOrLoss.abs(), "INR",
                        "Realized loss on SELL " + order.getSymbol() + " @ " + execPrice);
            }
            if (totalChargesInr.compareTo(BigDecimal.ZERO) > 0) {
                ledgerService.recordDoubleEntry(account.getId(), order.getUserId(), "TRADE_CHARGES", order.getId(),
                        "TRADING_CHARGES_EXPENSE", "CASH_AVAILABLE", totalChargesInr, "INR",
                        "Simulated charges for SELL " + order.getSymbol());
            }
        }

        accountRepository.save(account);

        Trade trade = new Trade();
        trade.setTradeNumber("TRD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        trade.setOrderId(order.getId());
        trade.setUserId(order.getUserId());
        trade.setAccountId(account.getId());
        trade.setInstrumentId(order.getInstrumentId());
        trade.setSymbol(order.getSymbol());
        trade.setExchangeCode(order.getExchangeCode());
        trade.setSide(order.getSide());
        trade.setQuantity(qty);
        trade.setPrice(execPrice);
        trade.setCurrency(order.getCurrency());
        trade.setFxRateToInr(fxRate);
        trade.setGrossValue(grossValue);
        trade.setGrossValueInr(grossValueInr);
        trade.setBrokerage(charges.brokerage());
        trade.setTaxesAndFees(charges.taxesAndFees());
        trade.setTotalChargesInr(totalChargesInr);
        trade.setRealizedPnlInr(realizedPnlInr);
        trade.setSlippageAmount(execPrice.subtract(quote.getLastPrice()).abs());
        trade.setExecutionMode(quote.getFreshness());
        tradeRepository.save(trade);

        order.setFilledQuantity(order.getQuantity());
        order.setRemainingQuantity(BigDecimal.ZERO);
        order.setAverageFillPrice(execPrice);
        order.setActualCharges(totalChargesInr);
        transition(order, OrderStatus.FILLED, "FILLED",
                "Executed " + qty.stripTrailingZeros().toPlainString() + " @ " + execPrice + " " + order.getCurrency());
        orderRepository.save(order);
    }

    private void validateOrderPrices(PlaceOrderRequest req) {
        if ((req.orderType() == OrderType.LIMIT || req.orderType() == OrderType.STOP_LIMIT || req.orderType() == OrderType.GTT)
                && (req.limitPrice() == null || req.limitPrice().compareTo(BigDecimal.ZERO) <= 0)) {
            throw new TradeXException("Limit price is required for " + req.orderType() + " orders", HttpStatus.BAD_REQUEST);
        }
        if ((req.orderType() == OrderType.STOP_LOSS || req.orderType() == OrderType.STOP_LIMIT)
                && (req.triggerPrice() == null || req.triggerPrice().compareTo(BigDecimal.ZERO) <= 0)) {
            throw new TradeXException("Trigger price is required for " + req.orderType() + " orders", HttpStatus.BAD_REQUEST);
        }
        validateStopLimitInvariant(req.side(), req.orderType(), req.limitPrice(), req.triggerPrice());
    }

    private void validateStopLimitInvariant(OrderSide side, OrderType orderType, BigDecimal limitPrice, BigDecimal triggerPrice) {
        if (orderType == OrderType.STOP_LIMIT && limitPrice != null && triggerPrice != null) {
            if (side == OrderSide.BUY && limitPrice.compareTo(triggerPrice) < 0) {
                throw new TradeXException("For BUY STOP_LIMIT orders, limit price must be >= trigger price", HttpStatus.BAD_REQUEST);
            }
            if (side == OrderSide.SELL && limitPrice.compareTo(triggerPrice) > 0) {
                throw new TradeXException("For SELL STOP_LIMIT orders, limit price must be <= trigger price", HttpStatus.BAD_REQUEST);
            }
        }
    }

    private boolean isStopOrder(Order order) {
        return order.getOrderType() == OrderType.STOP_LOSS || order.getOrderType() == OrderType.STOP_LIMIT;
    }

    private boolean isStopTriggered(Order order, MarketQuote quote) {
        if (order.getTriggerPrice() == null) return false;
        BigDecimal ltp = quote.getLastPrice();
        return order.getSide() == OrderSide.BUY
                ? ltp.compareTo(order.getTriggerPrice()) >= 0
                : ltp.compareTo(order.getTriggerPrice()) <= 0;
    }

    private BigDecimal determineReferencePrice(PlaceOrderRequest req, MarketQuote quote) {
        if (req.orderType() == OrderType.LIMIT || req.orderType() == OrderType.STOP_LIMIT || req.orderType() == OrderType.GTT) {
            return req.limitPrice();
        }
        return req.side() == OrderSide.BUY
                ? (quote.getAskPrice() != null ? quote.getAskPrice() : quote.getLastPrice())
                : (quote.getBidPrice() != null ? quote.getBidPrice() : quote.getLastPrice());
    }

    private boolean isExecutableNow(Order order, MarketQuote quote) {
        BigDecimal ltp = quote.getLastPrice();
        return switch (order.getOrderType()) {
            case MARKET -> true;
            case LIMIT, GTT -> order.getSide() == OrderSide.BUY
                    ? ltp.compareTo(order.getLimitPrice()) <= 0
                    : ltp.compareTo(order.getLimitPrice()) >= 0;
            case STOP_LOSS -> order.getTriggeredAt() != null || isStopTriggered(order, quote);
            case STOP_LIMIT -> {
                if (order.getTriggeredAt() == null && !isStopTriggered(order, quote)) {
                    yield false;
                }
                yield order.getSide() == OrderSide.BUY
                        ? ltp.compareTo(order.getLimitPrice()) <= 0
                        : ltp.compareTo(order.getLimitPrice()) >= 0;
            }
        };
    }

    private BigDecimal calculateExecutionPrice(Order order, MarketQuote quote) {
        if (order.getOrderType() == OrderType.MARKET || order.getOrderType() == OrderType.STOP_LOSS) {
            BigDecimal base = order.getSide() == OrderSide.BUY
                    ? (quote.getAskPrice() != null ? quote.getAskPrice() : quote.getLastPrice())
                    : (quote.getBidPrice() != null ? quote.getBidPrice() : quote.getLastPrice());
            BigDecimal slip = base.multiply(SLIPPAGE_FACTOR);
            return (order.getSide() == OrderSide.BUY ? base.add(slip) : base.subtract(slip))
                    .setScale(4, RoundingMode.HALF_UP);
        }
        return order.getLimitPrice() != null ? order.getLimitPrice() : quote.getLastPrice();
    }

    private Instant computeSessionExpiry(String exchangeCode) {
        String code = exchangeCode.toUpperCase();
        if ("CRYPTO".equals(code)) {
            return Instant.now().plus(Duration.ofHours(24));
        }
        ZoneId zone = ("NSE".equals(code) || "BSE".equals(code)) ? ZoneId.of("Asia/Kolkata") : ZoneId.of("America/New_York");
        LocalTime close = ("NSE".equals(code) || "BSE".equals(code)) ? LocalTime.of(15, 30) : LocalTime.of(16, 0);
        ZonedDateTime now = ZonedDateTime.now(zone);
        ZonedDateTime expiry = now.toLocalDate().atTime(close).atZone(zone);
        if (!expiry.isAfter(now)) {
            expiry = expiry.plusDays(1);
        }
        while (expiry.getDayOfWeek() == DayOfWeek.SATURDAY || expiry.getDayOfWeek() == DayOfWeek.SUNDAY) {
            expiry = expiry.plusDays(1);
        }
        return expiry.toInstant();
    }

    private void transition(Order order, OrderStatus next, String eventType, String msg) {
        OrderStatus prev = order.getStatus();
        OrderStateMachine.requireTransition(prev, next);
        order.setStatus(next);
        recordEvent(order, eventType, prev == null ? null : prev.name(), next.name(), msg);
    }

    private void recordEvent(Order order, String type, String prev, String next, String msg) {
        OrderEvent e = new OrderEvent();
        e.setOrderId(order.getId());
        e.setEventType(type);
        e.setPreviousStatus(prev);
        e.setNewStatus(next);
        e.setMessage(msg);
        orderEventRepository.save(e);
    }
}
