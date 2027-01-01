package com.tradex.execution.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record OrderExecutionSummaryDto(
        UUID orderId,
        String orderNumber,
        String symbol,
        String exchangeCode,
        String side,
        String orderType,
        String status,
        BigDecimal orderedQuantity,
        BigDecimal filledQuantity,
        BigDecimal remainingQuantity,
        BigDecimal fillPct,
        BigDecimal averageFillPrice,
        BigDecimal totalChargesInr,
        BigDecimal totalRealizedPnlInr,
        BigDecimal weightedSpreadBps,
        BigDecimal weightedSlippageBps,
        BigDecimal weightedImpactBps,
        int fillCount,
        String source,
        String rejectionReason
) {}
