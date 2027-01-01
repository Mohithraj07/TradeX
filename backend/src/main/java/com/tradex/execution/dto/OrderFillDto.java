package com.tradex.execution.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OrderFillDto(
        UUID fillId,
        UUID orderId,
        UUID tradeId,
        UUID orderBookId,
        int fillSeq,
        BigDecimal quantity,
        BigDecimal referencePrice,
        BigDecimal executablePrice,
        BigDecimal executionPrice,
        String liquidityFlag,
        BigDecimal spreadBps,
        BigDecimal slippageBps,
        BigDecimal marketImpactBps,
        BigDecimal chargesInr,
        BigDecimal realizedPnlInr,
        String scenarioCode,
        String source,
        Instant executedAt
) {}
