package com.tradex.execution.charges;

import com.tradex.common.enums.OrderSide;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class ChargesCalculationService {

    public record ChargesBreakdown(
            BigDecimal brokerage,
            BigDecimal stt,
            BigDecimal exchangeTxn,
            BigDecimal sebiFee,
            BigDecimal stampDuty,
            BigDecimal gst,
            BigDecimal taxesAndFees,
            BigDecimal totalCharges
    ) {}

    private final ChargeConfigurationRepository repository;

    public ChargesCalculationService(ChargeConfigurationRepository repository) {
        this.repository = repository;
    }

    public ChargesBreakdown calculate(String exchangeCode, OrderSide side, BigDecimal grossValue) {
        ChargeConfiguration cfg = repository
                .findByExchangeCodeIgnoreCaseAndTradeSegmentIgnoreCase(exchangeCode, "DELIVERY")
                .orElse(null);

        if (cfg == null || grossValue == null || grossValue.compareTo(BigDecimal.ZERO) <= 0) {
            return new ChargesBreakdown(
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        BigDecimal brokerage = grossValue.multiply(cfg.getBrokeragePct()).min(cfg.getBrokerageFlatMax())
                .setScale(4, RoundingMode.HALF_UP);
        BigDecimal stt = grossValue.multiply(side == OrderSide.BUY ? cfg.getSttBuyPct() : cfg.getSttSellPct())
                .setScale(4, RoundingMode.HALF_UP);
        BigDecimal exchangeTxn = grossValue.multiply(cfg.getExchangeTxnPct()).setScale(4, RoundingMode.HALF_UP);
        BigDecimal sebiFee = grossValue.multiply(cfg.getSebiFeePct()).setScale(4, RoundingMode.HALF_UP);
        BigDecimal stampDuty = side == OrderSide.BUY
                ? grossValue.multiply(cfg.getStampDutyBuyPct()).setScale(4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        BigDecimal gst = brokerage.add(exchangeTxn).add(sebiFee)
                .multiply(cfg.getGstPct()).setScale(4, RoundingMode.HALF_UP);
        BigDecimal taxesAndFees = stt.add(exchangeTxn).add(sebiFee).add(stampDuty).add(gst)
                .setScale(4, RoundingMode.HALF_UP);
        BigDecimal total = brokerage.add(taxesAndFees).setScale(4, RoundingMode.HALF_UP);

        return new ChargesBreakdown(brokerage, stt, exchangeTxn, sebiFee, stampDuty, gst, taxesAndFees, total);
    }
}
