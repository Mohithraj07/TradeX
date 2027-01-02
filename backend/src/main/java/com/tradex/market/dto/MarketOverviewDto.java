package com.tradex.market.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record MarketOverviewDto(
        List<MarketMoverItemDto> indianIndices,
        List<MarketMoverItemDto> usIndices,
        List<MarketMoverItemDto> cryptoSummary,
        Map<String, Object> sessions,
        MarketMoversDto movers,
        Instant generatedAt,
        String disclaimer
) {
    public record MarketMoverItemDto(
            String symbol,
            String displayName,
            String exchangeCode,
            String assetClassCode,
            String currency,
            String sector,
            BigDecimal lastPrice,
            BigDecimal previousClose,
            BigDecimal changeAmount,
            BigDecimal changePercent,
            BigDecimal volume,
            String freshness,
            String source,
            Instant quoteTimestamp
    ) {}

    public record MarketMoversDto(
            String exchangeFilter,
            String categoryFilter,
            String status, // OK, INSUFFICIENT_DATA
            int totalEligible,
            List<MarketMoverItemDto> topGainers,
            List<MarketMoverItemDto> topLosers,
            List<MarketMoverItemDto> volumeLeaders,
            List<MarketMoverItemDto> highestMovement,
            Instant generatedAt
    ) {}

    public record InstrumentDetailDto(
            String symbol,
            String displayName,
            String exchangeCode,
            String assetClassCode,
            String currency,
            String sector,
            String industry,
            boolean isIndex,
            boolean tradable,
            BigDecimal lastPrice,
            BigDecimal previousClose,
            BigDecimal dayOpen,
            BigDecimal dayHigh,
            BigDecimal dayLow,
            BigDecimal changeAmount,
            BigDecimal changePercent,
            BigDecimal volume,
            String freshness,
            String source,
            String providerCode,
            Instant quoteTimestamp,
            String sessionStatus,
            boolean tradingAllowed,
            Map<String, Object> depthSummary,
            Map<String, Object> performance,
            String fundamentalsStatus,
            String candleSource,
            List<CandlePointDto> candles
    ) {}

    public record CandlePointDto(
            long time,
            BigDecimal open,
            BigDecimal high,
            BigDecimal low,
            BigDecimal close,
            BigDecimal volume
    ) {}
}
