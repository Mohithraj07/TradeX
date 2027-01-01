package com.tradex.risk.service;

import com.tradex.account.entity.TradingAccount;
import com.tradex.common.enums.OrderSide;
import com.tradex.common.exception.TradeXException;
import com.tradex.instrument.entity.Instrument;
import com.tradex.order.repository.TradeRepository;
import com.tradex.portfolio.entity.Holding;
import com.tradex.portfolio.repository.HoldingRepository;
import com.tradex.risk.entity.RiskAuditEvent;
import com.tradex.risk.entity.RiskLimit;
import com.tradex.risk.repository.RiskAuditEventRepository;
import com.tradex.risk.repository.RiskLimitRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Pre-trade risk enforcement integrating existing risk_limits into actual order placement.
 * Uses an explicit Asia/Kolkata trading-day boundary for daily realized loss calculations.
 * Preserves existing user experience when no custom risk_limits row exists or enforce_limits=false.
 */
@Service
public class RiskValidationService {

    public static final ZoneId TRADING_DAY_ZONE = ZoneId.of("Asia/Kolkata");

    private final RiskLimitRepository riskLimitRepository;
    private final RiskAuditEventRepository auditRepository;
    private final HoldingRepository holdingRepository;
    private final TradeRepository tradeRepository;

    public RiskValidationService(RiskLimitRepository riskLimitRepository,
                                 RiskAuditEventRepository auditRepository,
                                 HoldingRepository holdingRepository,
                                 TradeRepository tradeRepository) {
        this.riskLimitRepository = riskLimitRepository;
        this.auditRepository = auditRepository;
        this.holdingRepository = holdingRepository;
        this.tradeRepository = tradeRepository;
    }

    public void validatePreTrade(TradingAccount account,
                                 Instrument instrument,
                                 OrderSide side,
                                 BigDecimal quantity,
                                 BigDecimal grossValueInr,
                                 UUID existingOrderId) {
        Optional<RiskLimit> opt = riskLimitRepository.findByAccountIdAndUserId(account.getId(), account.getUserId());
        if (opt.isEmpty() || !opt.get().isEnforceLimits()) {
            return;
        }
        RiskLimit limit = opt.get();

        // 1. Maximum order quantity
        if (limit.getMaxOrderQuantity() != null && quantity.compareTo(limit.getMaxOrderQuantity()) > 0) {
            reject(account, existingOrderId, "MAX_ORDER_QUANTITY", quantity, limit.getMaxOrderQuantity(),
                    "Order quantity " + quantity.stripTrailingZeros().toPlainString()
                            + " exceeds configured limit " + limit.getMaxOrderQuantity().stripTrailingZeros().toPlainString());
        }

        // 2. Maximum order value (INR)
        if (limit.getMaxOrderValueInr() != null && limit.getMaxOrderValueInr().compareTo(BigDecimal.ZERO) > 0
                && grossValueInr.compareTo(limit.getMaxOrderValueInr()) > 0) {
            reject(account, existingOrderId, "MAX_ORDER_VALUE", grossValueInr, limit.getMaxOrderValueInr(),
                    "Order value ₹" + grossValueInr.setScale(2, RoundingMode.HALF_UP)
                            + " exceeds max order value limit ₹" + limit.getMaxOrderValueInr().setScale(2, RoundingMode.HALF_UP));
        }

        if (side == OrderSide.BUY) {
            // 3. Daily loss limit check using current Asia/Kolkata trading-day realized P&L from trades
            if (limit.getMaxDailyLossInr() != null && limit.getMaxDailyLossInr().compareTo(BigDecimal.ZERO) > 0) {
                Instant startOfTodayIst = LocalDate.now(TRADING_DAY_ZONE).atStartOfDay(TRADING_DAY_ZONE).toInstant();
                BigDecimal todayRealizedPnl = tradeRepository.sumRealizedPnlSince(
                        account.getId(), account.getUserId(), startOfTodayIst);
                BigDecimal todayLoss = todayRealizedPnl != null && todayRealizedPnl.compareTo(BigDecimal.ZERO) < 0
                        ? todayRealizedPnl.abs()
                        : BigDecimal.ZERO;
                if (todayLoss.compareTo(limit.getMaxDailyLossInr()) >= 0) {
                    reject(account, existingOrderId, "DAILY_LOSS_LIMIT", todayLoss, limit.getMaxDailyLossInr(),
                            "Today's realized loss ₹" + todayLoss.setScale(2, RoundingMode.HALF_UP)
                                    + " reached configured daily loss limit ₹" + limit.getMaxDailyLossInr().setScale(2, RoundingMode.HALF_UP));
                }
            }

            List<Holding> holdings = holdingRepository.findByUserIdAndAccountIdOrderBySymbolAsc(account.getUserId(), account.getId());
            long openPositions = holdings.stream().filter(h -> h.getQuantity().compareTo(BigDecimal.ZERO) > 0).count();
            BigDecimal currentSymbolInvested = holdings.stream()
                    .filter(h -> h.getInstrumentId().equals(instrument.getId()))
                    .map(Holding::getInvestedAmountInr)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalInvested = holdings.stream()
                    .map(Holding::getInvestedAmountInr)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // 4. Maximum open positions (only when opening a new symbol)
            if (limit.getMaxOpenPositions() != null && limit.getMaxOpenPositions() > 0
                    && currentSymbolInvested.compareTo(BigDecimal.ZERO) == 0
                    && openPositions >= limit.getMaxOpenPositions()) {
                reject(account, existingOrderId, "MAX_OPEN_POSITIONS",
                        BigDecimal.valueOf(openPositions + 1), BigDecimal.valueOf(limit.getMaxOpenPositions()),
                        "Open positions limit (" + limit.getMaxOpenPositions() + ") reached");
            }

            // 5. Maximum single-position value exposure (INR)
            BigDecimal projectedPos = currentSymbolInvested.add(grossValueInr).setScale(4, RoundingMode.HALF_UP);
            if (limit.getMaxPositionValueInr() != null && limit.getMaxPositionValueInr().compareTo(BigDecimal.ZERO) > 0
                    && projectedPos.compareTo(limit.getMaxPositionValueInr()) > 0) {
                reject(account, existingOrderId, "MAX_POSITION_EXPOSURE", projectedPos, limit.getMaxPositionValueInr(),
                        "Projected position ₹" + projectedPos.setScale(2, RoundingMode.HALF_UP)
                                + " exceeds max position limit ₹" + limit.getMaxPositionValueInr().setScale(2, RoundingMode.HALF_UP));
            }

            // 6. Maximum portfolio exposure %
            BigDecimal equity = account.getAvailableBalance().add(account.getReservedBalance()).add(totalInvested);
            if (limit.getMaxPortfolioExposurePct() != null && equity.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal projectedExposurePct = totalInvested.add(grossValueInr)
                        .multiply(new BigDecimal("100"))
                        .divide(equity, 2, RoundingMode.HALF_UP);
                if (projectedExposurePct.compareTo(limit.getMaxPortfolioExposurePct()) > 0) {
                    reject(account, existingOrderId, "MAX_PORTFOLIO_EXPOSURE_PCT",
                            projectedExposurePct, limit.getMaxPortfolioExposurePct(),
                            "Projected portfolio exposure " + projectedExposurePct + "% exceeds limit "
                                    + limit.getMaxPortfolioExposurePct() + "%");
                }
            }
        }
    }

    private void reject(TradingAccount account, UUID orderId, String ruleCode,
                        BigDecimal measured, BigDecimal limitVal, String message) {
        recordAudit(account.getUserId(), account.getId(), orderId, ruleCode, "REJECT", measured, limitVal, message);
        throw new TradeXException(message, HttpStatus.BAD_REQUEST, "RISK_" + ruleCode);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordAudit(UUID userId, UUID accountId, UUID orderId, String ruleCode,
                            String outcome, BigDecimal measured, BigDecimal limitVal, String message) {
        try {
            RiskAuditEvent ev = new RiskAuditEvent();
            ev.setUserId(userId);
            ev.setAccountId(accountId);
            ev.setOrderId(orderId);
            ev.setRuleCode(ruleCode);
            ev.setOutcome(outcome);
            ev.setMeasuredValue(measured == null ? null : measured.setScale(4, RoundingMode.HALF_UP));
            ev.setLimitValue(limitVal == null ? null : limitVal.setScale(4, RoundingMode.HALF_UP));
            ev.setMessage(message);
            auditRepository.save(ev);
        } catch (Exception ignored) {
            // Never mask the primary domain error if audit logging hits a transient DB issue
        }
    }
}
