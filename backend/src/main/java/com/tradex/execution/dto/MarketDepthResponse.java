package com.tradex.execution.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MarketDepthResponse(
        UUID bookId,
        String symbol,
        String exchangeCode,
        String source,
        String liquidityTier,
        String scenarioCode,
        long snapshotSeq,
        BigDecimal referencePrice,
        BigDecimal bestBid,
        BigDecimal bestAsk,
        BigDecimal spread,
        BigDecimal spreadBps,
        List<DepthLevelDto> bids,
        List<DepthLevelDto> asks,
        Instant snapshotTime,
        String disclaimer
) {
    public record DepthLevelDto(
            int levelIndex,
            BigDecimal price,
            BigDecimal quantity,
            BigDecimal remainingQuantity,
            int orderCount
    ) {}
}
