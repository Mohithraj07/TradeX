package com.tradex.execution.engine;

import com.tradex.common.enums.OrderSide;
import com.tradex.execution.entity.ExecutionScenario;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Transparent square-root market impact model for TradeX Phase 2 simulated execution.
 *
 * Formulas:
 *   spreadBps       = ((bestAsk - bestBid) / referencePrice) * 10,000
 *   sizeRatio       = sliceQty / avgLevelQty
 *   rawImpactBps    = impactCoefficientK * 10,000 * volatilityMultiplier * sqrt(sizeRatio)
 *   marketImpactBps = min(maxImpactBps, rawImpactBps)
 *   executionPrice  = BUY  ? executablePrice * (1 + marketImpactBps / 10,000)
 *                          : executablePrice * (1 - marketImpactBps / 10,000)
 *   slippageBps     = BUY  ? ((executionPrice - referencePrice) / referencePrice) * 10,000
 *                          : ((referencePrice - executionPrice) / referencePrice) * 10,000
 */
@Component
public class MarketImpactModel {

    private static final BigDecimal BPS = new BigDecimal("10000");

    public record ImpactResult(
            BigDecimal referencePrice,
            BigDecimal executablePrice,
            BigDecimal executionPrice,
            BigDecimal spreadBps,
            BigDecimal marketImpactBps,
            BigDecimal slippageBps
    ) {}

    public BigDecimal computeSpreadBps(BigDecimal bestBid, BigDecimal bestAsk, BigDecimal referencePrice) {
        if (referencePrice == null || referencePrice.compareTo(BigDecimal.ZERO) <= 0
                || bestBid == null || bestAsk == null) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return bestAsk.subtract(bestBid)
                .max(BigDecimal.ZERO)
                .multiply(BPS)
                .divide(referencePrice, 4, RoundingMode.HALF_UP);
    }

    public ImpactResult computeImpact(
            OrderSide side,
            BigDecimal referencePrice,
            BigDecimal executablePrice,
            BigDecimal bestBid,
            BigDecimal bestAsk,
            BigDecimal sliceQty,
            BigDecimal avgLevelQty,
            BigDecimal limitPrice,
            ExecutionScenario scenario) {

        BigDecimal ref = referencePrice.setScale(6, RoundingMode.HALF_UP);
        BigDecimal execBase = executablePrice.setScale(6, RoundingMode.HALF_UP);
        BigDecimal spreadBps = computeSpreadBps(bestBid, bestAsk, ref);

        BigDecimal k = scenario.getImpactCoefficientK();
        BigDecimal volMult = scenario.getVolatilityMultiplier();
        BigDecimal maxImpactBps = scenario.getMaxImpactBps();

        BigDecimal impactBps = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        if (k.compareTo(BigDecimal.ZERO) > 0
                && volMult.compareTo(BigDecimal.ZERO) > 0
                && sliceQty != null && sliceQty.compareTo(BigDecimal.ZERO) > 0
                && avgLevelQty != null && avgLevelQty.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal ratio = sliceQty.divide(avgLevelQty, MathContext.DECIMAL64);
            BigDecimal sqrtRatio = ratio.sqrt(MathContext.DECIMAL64);
            BigDecimal rawImpactBps = k.multiply(BPS)
                    .multiply(volMult)
                    .multiply(sqrtRatio)
                    .setScale(4, RoundingMode.HALF_UP);
            impactBps = rawImpactBps.min(maxImpactBps).max(BigDecimal.ZERO);
        }

        BigDecimal impactFrac = impactBps.divide(BPS, 8, RoundingMode.HALF_UP);
        BigDecimal executionPrice = side == OrderSide.BUY
                ? execBase.multiply(BigDecimal.ONE.add(impactFrac))
                : execBase.multiply(BigDecimal.ONE.subtract(impactFrac));
        executionPrice = executionPrice.max(new BigDecimal("0.000001")).setScale(6, RoundingMode.HALF_UP);

        // Enforce strict limit-price protection for limit-bounded fills
        if (limitPrice != null && limitPrice.compareTo(BigDecimal.ZERO) > 0) {
            if (side == OrderSide.BUY && executionPrice.compareTo(limitPrice) > 0) {
                executionPrice = limitPrice.setScale(6, RoundingMode.HALF_UP);
            } else if (side == OrderSide.SELL && executionPrice.compareTo(limitPrice) < 0) {
                executionPrice = limitPrice.setScale(6, RoundingMode.HALF_UP);
            }
        }

        BigDecimal slippageBps = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        if (ref.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal diff = side == OrderSide.BUY
                    ? executionPrice.subtract(ref)
                    : ref.subtract(executionPrice);
            slippageBps = diff.multiply(BPS).divide(ref, 4, RoundingMode.HALF_UP);
        }

        return new ImpactResult(ref, execBase, executionPrice, spreadBps, impactBps, slippageBps);
    }
}
