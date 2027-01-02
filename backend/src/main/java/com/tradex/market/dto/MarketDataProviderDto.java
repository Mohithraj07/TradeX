package com.tradex.market.dto;

import java.time.Instant;
import java.util.List;

public record MarketDataProviderDto(
        String code,
        String displayName,
        String category,
        List<String> assetClasses,
        List<String> supportedExchanges,
        String dataClassification,
        boolean enabled,
        String healthStatus,
        int consecutiveFailures,
        Instant lastSuccessAt,
        Instant lastFailureAt,
        String statusMessage,
        String rateLimitNote
) {}
