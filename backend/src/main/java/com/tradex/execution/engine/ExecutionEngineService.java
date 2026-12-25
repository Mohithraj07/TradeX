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
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
public class ExecutionEngineService {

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
            LedgerService ledgerService) {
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
        if (req.quantity().compareTo(inst.getMinQuantity()) < 0) {
            throw new TradeXException("Minimum quantity for " + inst.getSymbol() + " is " + inst.getMinQuantity(), HttpStatus.BAD_REQUEST);
        }
        if ((req.orderType() == OrderType.LIMIT || req.orderType() == OrderType.STOP_LIMIT || req.orderType() == OrderType.GTT)
                && (req.limitPrice() == null || req.limitPrice().compareTo(BigDecimal.ZERO) <= 0)) {
            throw new TradeXException("Limit price is required for " + req.orderType() + " orders", HttpStatus.BAD_REQUEST);
        }
        if ((req.orderType() == OrderType.STOP_LOSS || req.orderType() == OrderType.STOP_LIMIT)
                && (req.triggerPrice() == null || req.triggerPrice().compareTo(BigDecimal.ZERO) <= 0)) {
            throw new TradeXException("Trigger price is required for " + req.orderType() + " orders", HttpStatus.BAD_REQUEST);
        }

        MarketQuote quote = quoteRepository.findByInstrumentId(inst.getId())
                .orElseThrow(() -> new TradeXException("Market quote unavailable for " + inst.getSymbol(), HttpStatus.SERVICE_UNAVAILABLE));

        TradingAccount account = accountRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new TradeXException("Trading account not found", HttpStatus.NOT_FOUND));

        BigDecimal fxRate = fxService.getRateToInr(inst.getCurrency());
        BigDecimal refPrice = determineReferencePrice(req, quote);
        if (req.orderType() == OrderType.MARKET && req.side() == OrderSide.BUY) {
            // Reserve 2 bps slippage buffer so exact-balance market buys never fail at fill time
            refPrice = refPrice.multiply(BigDecimal.ONE.add(SLIPPAGE_FACTOR)).setScale(6, RoundingMode.HALF_UP);
        }
        BigDecimal grossValue = refPrice.multiply(req.quantity()).setScale(4, RoundingMode.HALF_UP);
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
        order.setValidity(req.validity() == null || req.validity().isBlank() ? "DAY" : req.validity().toUpperCase());
        order.setQuantity(req.quantity().setScale(8, RoundingMode.HALF_UP));
        order.setRemainingQuantity(order.getQuantity());
        order.setLimitPrice(req.limitPrice());
        order.setTriggerPrice(req.triggerPrice());
        order.setFxRateToInr(fxRate);
        order.setEstimatedCharges(estCharges.totalCharges().multiply(fxRate).setScale(4, RoundingMode.HALF_UP));
        order.setIdempotencyKey(req.idempotencyKey());
        order.setStatus(OrderStatus.CREATED);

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
            Holding holding = holdingRepository.findByAccountIdAndInstrumentId(account.getId(), inst.getId())
                    .orElseThrow(() -> new TradeXException("No holding available to sell for " + inst.getSymbol() + " (short selling is disabled)", HttpStatus.BAD_REQUEST));
            BigDecimal sellable = holding.getQuantity().subtract(holding.getReservedQuantity());
            if (sellable.compareTo(order.getQuantity()) < 0) {
                throw new TradeXException("Insufficient sellable quantity. Available: " + sellable, HttpStatus.BAD_REQUEST);
            }
            holding.setReservedQuantity(holding.getReservedQuantity().add(order.getQuantity()));
            holdingRepository.save(holding);
        }

        order.setStatus(OrderStatus.VALIDATED);
        order = orderRepository.save(order);
        recordEvent(order, "CREATED", null, OrderStatus.VALIDATED.name(), "Order validated and funds/quantity reserved");

        if (shouldExecuteImmediately(order, quote)) {
            executeFill(order, account, quote, fxRate);
        } else {
            OrderStatus waitingStatus = (order.getOrderType() == OrderType.STOP_LOSS || order.getOrderType() == OrderType.STOP_LIMIT)
                    ? OrderStatus.TRIGGER_PENDING : OrderStatus.OPEN;
            String prev = order.getStatus().name();
            order.setStatus(waitingStatus);
            orderRepository.save(order);
            recordEvent(order, "QUEUED", prev, waitingStatus.name(), "Waiting for market price condition");
        }
        return order;
    }

    @Transactional
    public Order cancelOrder(UUID userId, UUID orderId) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new TradeXException("Order not found", HttpStatus.NOT_FOUND));
        if (order.getStatus() == OrderStatus.FILLED || order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.REJECTED) {
            throw new TradeXException("Order cannot be cancelled in status: " + order.getStatus(), HttpStatus.BAD_REQUEST);
        }

        TradingAccount account = accountRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new TradeXException("Account not found", HttpStatus.NOT_FOUND));

        if (order.getSide() == OrderSide.BUY && order.getReservedAmountInr().compareTo(BigDecimal.ZERO) > 0) {
            account.setReservedBalance(account.getReservedBalance().subtract(order.getReservedAmountInr()).max(BigDecimal.ZERO));
            account.setAvailableBalance(account.getAvailableBalance().add(order.getReservedAmountInr()));
            order.setReservedAmountInr(BigDecimal.ZERO);
            accountRepository.save(account);
        } else if (order.getSide() == OrderSide.SELL && order.getRemainingQuantity().compareTo(BigDecimal.ZERO) > 0) {
            holdingRepository.findByAccountIdAndInstrumentId(account.getId(), order.getInstrumentId()).ifPresent(h -> {
                h.setReservedQuantity(h.getReservedQuantity().subtract(order.getRemainingQuantity()).max(BigDecimal.ZERO));
                holdingRepository.save(h);
            });
        }

        String prev = order.getStatus().name();
        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);
        recordEvent(order, "CANCELLED", prev, OrderStatus.CANCELLED.name(), "Order cancelled and reservation released");
        return order;
    }

    @Transactional
    public Order modifyOrder(UUID userId, UUID orderId, ModifyOrderRequest req) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new TradeXException("Order not found", HttpStatus.NOT_FOUND));
        if (order.getStatus() != OrderStatus.OPEN && order.getStatus() != OrderStatus.TRIGGER_PENDING) {
            throw new TradeXException("Only OPEN or TRIGGER_PENDING orders can be modified", HttpStatus.BAD_REQUEST);
        }
        BigDecimal newLimit = (req.limitPrice() != null && req.limitPrice().compareTo(BigDecimal.ZERO) > 0)
                ? req.limitPrice() : order.getLimitPrice();
        BigDecimal newTrigger = (req.triggerPrice() != null && req.triggerPrice().compareTo(BigDecimal.ZERO) > 0)
                ? req.triggerPrice() : order.getTriggerPrice();
        BigDecimal newQty = (req.quantity() != null && req.quantity().compareTo(BigDecimal.ZERO) > 0)
                ? req.quantity().setScale(8, RoundingMode.HALF_UP) : order.getQuantity();

        if (order.getSide() == OrderSide.BUY && newLimit != null) {
            TradingAccount account = accountRepository.findByUserIdForUpdate(userId)
                    .orElseThrow(() -> new TradeXException("Trading account not found", HttpStatus.NOT_FOUND));
            BigDecimal fxRate = fxService.getRateToInr(order.getCurrency());
            BigDecimal newGross = newLimit.multiply(newQty).setScale(4, RoundingMode.HALF_UP);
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
        }

        order.setQuantity(newQty);
        order.setRemainingQuantity(newQty.subtract(order.getFilledQuantity()).max(BigDecimal.ZERO));
        order.setLimitPrice(newLimit);
        order.setTriggerPrice(newTrigger);
        order = orderRepository.save(order);
        recordEvent(order, "MODIFIED", order.getStatus().name(), order.getStatus().name(), "Order parameters and reservations updated");
        return order;
    }

    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void matchOpenOrders() {
        List<Order> pending = orderRepository.findByStatusIn(List.of(OrderStatus.OPEN, OrderStatus.TRIGGER_PENDING));
        for (Order order : pending) {
            try {
                quoteRepository.findByInstrumentId(order.getInstrumentId()).ifPresent(quote -> {
                    if (shouldExecuteImmediately(order, quote)) {
                        TradingAccount account = accountRepository.findByIdAndUserIdForUpdate(order.getAccountId(), order.getUserId()).orElse(null);
                        if (account != null) {
                            BigDecimal fx = fxService.getRateToInr(order.getCurrency());
                            executeFill(order, account, quote, fx);
                        }
                    }
                });
            } catch (Exception ignored) {
                // Continue matching other orders
            }
        }
    }

    private void executeFill(Order order, TradingAccount account, MarketQuote quote, BigDecimal fxRate) {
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
            // Release reservation & debit actual
            account.setReservedBalance(account.getReservedBalance().subtract(reserved).max(BigDecimal.ZERO));
            BigDecimal refundOrDiff = reserved.subtract(actualDebitInr);
            account.setAvailableBalance(account.getAvailableBalance().add(refundOrDiff));
            if (account.getAvailableBalance().compareTo(BigDecimal.ZERO) < 0) {
                throw new TradeXException("Insufficient balance to cover execution slippage/charges", HttpStatus.BAD_REQUEST);
            }
            order.setReservedAmountInr(BigDecimal.ZERO);

            Holding h = holdingRepository.findByAccountIdAndInstrumentId(account.getId(), order.getInstrumentId())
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
            Holding h = holdingRepository.findByAccountIdAndInstrumentId(account.getId(), order.getInstrumentId())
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

            // Proper double-entry ledger split:
            // 1. Move cost basis from HOLDINGS_ASSET to CASH_AVAILABLE
            ledgerService.recordDoubleEntry(account.getId(), order.getUserId(), "TRADE_SELL_COST", order.getId(),
                    "CASH_AVAILABLE", "HOLDINGS_ASSET", costBasisInr, "INR",
                    "SELL cost basis release for " + qty.stripTrailingZeros().toPlainString() + " " + order.getSymbol());
            // 2. Record gross gain or loss against REALIZED_PNL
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
            // 3. Record simulated charges expense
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

        String prev = order.getStatus().name();
        order.setFilledQuantity(order.getQuantity());
        order.setRemainingQuantity(BigDecimal.ZERO);
        order.setAverageFillPrice(execPrice);
        order.setActualCharges(totalChargesInr);
        order.setStatus(OrderStatus.FILLED);
        orderRepository.save(order);
        recordEvent(order, "FILLED", prev, OrderStatus.FILLED.name(),
                "Executed " + qty.stripTrailingZeros().toPlainString() + " @ " + execPrice + " " + order.getCurrency());
    }

    private BigDecimal determineReferencePrice(PlaceOrderRequest req, MarketQuote quote) {
        if (req.orderType() == OrderType.LIMIT || req.orderType() == OrderType.STOP_LIMIT) {
            return req.limitPrice();
        }
        return req.side() == OrderSide.BUY
                ? (quote.getAskPrice() != null ? quote.getAskPrice() : quote.getLastPrice())
                : (quote.getBidPrice() != null ? quote.getBidPrice() : quote.getLastPrice());
    }

    private boolean shouldExecuteImmediately(Order order, MarketQuote quote) {
        BigDecimal ltp = quote.getLastPrice();
        return switch (order.getOrderType()) {
            case MARKET -> true;
            case LIMIT -> order.getSide() == OrderSide.BUY
                    ? ltp.compareTo(order.getLimitPrice()) <= 0
                    : ltp.compareTo(order.getLimitPrice()) >= 0;
            case STOP_LOSS -> order.getSide() == OrderSide.BUY
                    ? ltp.compareTo(order.getTriggerPrice()) >= 0
                    : ltp.compareTo(order.getTriggerPrice()) <= 0;
            case STOP_LIMIT -> {
                boolean triggered = order.getSide() == OrderSide.BUY
                        ? ltp.compareTo(order.getTriggerPrice()) >= 0
                        : ltp.compareTo(order.getTriggerPrice()) <= 0;
                boolean limitOk = order.getSide() == OrderSide.BUY
                        ? ltp.compareTo(order.getLimitPrice()) <= 0
                        : ltp.compareTo(order.getLimitPrice()) >= 0;
                yield triggered && limitOk;
            }
            case GTT -> order.getLimitPrice() != null && (order.getSide() == OrderSide.BUY
                    ? ltp.compareTo(order.getLimitPrice()) <= 0
                    : ltp.compareTo(order.getLimitPrice()) >= 0);
        };
    }

    private BigDecimal calculateExecutionPrice(Order order, MarketQuote quote) {
        if (order.getOrderType() == OrderType.MARKET) {
            BigDecimal base = order.getSide() == OrderSide.BUY
                    ? (quote.getAskPrice() != null ? quote.getAskPrice() : quote.getLastPrice())
                    : (quote.getBidPrice() != null ? quote.getBidPrice() : quote.getLastPrice());
            BigDecimal slip = base.multiply(SLIPPAGE_FACTOR);
            return (order.getSide() == OrderSide.BUY ? base.add(slip) : base.subtract(slip))
                    .setScale(4, RoundingMode.HALF_UP);
        }
        return order.getLimitPrice() != null ? order.getLimitPrice() : quote.getLastPrice();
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
