package com.tradex.analytics.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * TradeX v1.3.0 Phase 4 — Portfolio Risk Analytics DTOs.
 * Every metric carries explicit calculation status and provenance.
 * Never returns NaN or Infinity.
 */
public final class RiskAnalyticsDto {

    private RiskAnalyticsDto() {}

    public record VolatilityDto(
            String period,
            String status, // OK, INSUFFICIENT_DATA
            int observationCount,
            BigDecimal avgDailyReturnPct,
            BigDecimal dailyStdDevPct,
            BigDecimal annualizedVolatilityPct,
            int annualizationFactor,
            String methodology,
            String provenance,
            String reason,
            List<RollingVolPointDto> rollingVolatility
    ) {}

    public record RollingVolPointDto(
            LocalDate date,
            BigDecimal rollingAnnualizedVolPct
    ) {}

    public record DrawdownPointDto(
            LocalDate date,
            BigDecimal equityInr,
            BigDecimal runningPeakInr,
            BigDecimal drawdownPct
    ) {}

    public record DrawdownDto(
            String period,
            String status, // OK, INSUFFICIENT_DATA
            int observationCount,
            BigDecimal runningPeakInr,
            BigDecimal currentDrawdownPct,
            BigDecimal maxDrawdownPct,
            LocalDate maxDrawdownStartDate,
            LocalDate maxDrawdownTroughDate,
            LocalDate recoveryDate,
            Integer recoveryDurationDays,
            String reason,
            List<DrawdownPointDto> curve
    ) {}

    public record RiskAdjustedReturnsDto(
            String period,
            String sharpeStatus, // OK, INSUFFICIENT_DATA, ZERO_VOLATILITY
            BigDecimal sharpeRatio,
            String sortinoStatus, // OK, INSUFFICIENT_DATA, ZERO_DOWNSIDE_DEVIATION
            BigDecimal sortinoRatio,
            BigDecimal annualizedReturnPct,
            BigDecimal annualizedVolatilityPct,
            BigDecimal downsideDeviationPct,
            BigDecimal riskFreeRateAnnualPct,
            int observationCount,
            String methodology,
            String reason
    ) {}

    public record BenchmarkBetaItemDto(
            String symbol,
            String displayName,
            String exchangeCode,
            String status, // OK, INSUFFICIENT_DATA, UNAVAILABLE
            BigDecimal beta,
            BigDecimal correlation,
            int matchedObservations,
            String benchmarkSource,
            String benchmarkFreshness,
            String reason
    ) {}

    public record BetaResponseDto(
            String period,
            String portfolioDataSource,
            String note,
            List<BenchmarkBetaItemDto> benchmarks,
            Instant generatedAt
    ) {}

    public record ConcentrationBucketDto(
            String key,
            String label,
            BigDecimal valueInr,
            BigDecimal weightPct
    ) {}

    public record ConcentrationDto(
            String status, // OK, EMPTY
            BigDecimal totalPortfolioValueInr,
            BigDecimal cashValueInr,
            BigDecimal cashWeightPct,
            BigDecimal top5HoldingsPct,
            BigDecimal top10HoldingsPct,
            BigDecimal hhiScore, // 0..10000 scale on holdings+cash
            String hhiClassification, // DIVERSIFIED, MODERATELY_CONCENTRATED, HIGHLY_CONCENTRATED
            List<ConcentrationBucketDto> byInstrument,
            List<ConcentrationBucketDto> bySector,
            List<ConcentrationBucketDto> byExchange,
            List<ConcentrationBucketDto> byAssetClass,
            String note,
            Instant generatedAt
    ) {}

    public record ExposureWarningDto(
            String code,
            String severity, // INFO, CAUTION
            String title,
            String description
    ) {}

    public record ExposureDto(
            String status, // OK, EMPTY
            BigDecimal totalPortfolioValueInr,
            BigDecimal equityExposureInr,
            BigDecimal equityExposurePct,
            BigDecimal cryptoExposureInr,
            BigDecimal cryptoExposurePct,
            BigDecimal cashExposureInr,
            BigDecimal cashExposurePct,
            BigDecimal unrealizedLossExposureInr,
            List<ConcentrationBucketDto> byExchange,
            List<ConcentrationBucketDto> bySector,
            List<ExposureWarningDto> educationalWarnings,
            String disclaimer,
            Instant generatedAt
    ) {}

    public record RiskSummaryDto(
            String period,
            String dataProvenance,
            VolatilityDto volatility,
            DrawdownDto drawdown,
            RiskAdjustedReturnsDto riskAdjusted,
            ConcentrationDto concentration,
            ExposureDto exposure,
            String disclaimer,
            Instant generatedAt
    ) {}
}
