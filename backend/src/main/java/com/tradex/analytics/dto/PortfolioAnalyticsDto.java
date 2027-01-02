package com.tradex.analytics.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * TradeX v1.3.0 Phase 3 — Advanced Portfolio Analytics DTOs.
 * All monetary values are BigDecimal in INR unless explicitly noted.
 * Unavailable calculations return explicit status values rather than fabricated zeroes.
 */
public final class PortfolioAnalyticsDto {

    private PortfolioAnalyticsDto() {}

    public record PortfolioSummaryAnalyticsDto(
            String accountNumber,
            String baseCurrency,
            BigDecimal initialCapitalInr,
            BigDecimal totalEquityInr,
            BigDecimal availableCashInr,
            BigDecimal reservedCashInr,
            BigDecimal investedCostBasisInr,
            BigDecimal holdingsMarketValueInr,
            BigDecimal realizedPnlInr,
            BigDecimal unrealizedPnlInr,
            BigDecimal totalPnlInr,
            BigDecimal totalReturnPct,
            BigDecimal totalChargesInr,
            int holdingsCount,
            int snapshotCount,
            int missingPriceCount,
            String valuationSource,
            String freshness,
            Instant generatedAt,
            String disclaimer
    ) {}

    public record PortfolioSnapshotPointDto(
            LocalDate snapshotDate,
            BigDecimal totalEquityInr,
            BigDecimal cashBalanceInr,
            BigDecimal reservedCashInr,
            BigDecimal holdingsValueInr,
            BigDecimal investedValueInr,
            BigDecimal realizedPnlInr,
            BigDecimal unrealizedPnlInr,
            BigDecimal totalPnlInr,
            BigDecimal netCashflowInr,
            BigDecimal dailyReturnPct,
            String valuationSource,
            boolean reconstructed,
            int missingPriceCount
    ) {}

    public record PortfolioHistoryResponseDto(
            String status, // OK, INSUFFICIENT_DATA
            LocalDate fromDate,
            LocalDate toDate,
            String timezone,
            int pointCount,
            String note,
            List<PortfolioSnapshotPointDto> points,
            Instant generatedAt
    ) {}

    public record PeriodReturnDto(
            String period, // TODAY, 1W, 1M, 3M, 6M, 1Y, ALL
            String status, // OK, INSUFFICIENT_DATA
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal startEquityInr,
            BigDecimal endEquityInr,
            BigDecimal netCashflowInr,
            BigDecimal absolutePnlInr,
            BigDecimal simpleReturnPct,
            BigDecimal twrPct,
            String reason
    ) {}

    public record PortfolioReturnsDto(
            String twrStatus, // OK, INSUFFICIENT_DATA
            BigDecimal cumulativeTwrPct,
            BigDecimal annualizedTwrPct,
            List<MonthlyReturnPointDto> monthlyTwr,
            String twrMethodology,
            String xirrStatus, // OK, INSUFFICIENT_DATA, NO_ROOT, NON_CONVERGENT, NO_EXTERNAL_CASHFLOWS
            BigDecimal xirrPct,
            int externalCashflowCount,
            String xirrMethodology,
            String cashflowNote,
            List<PeriodReturnDto> periodReturns,
            Instant generatedAt
    ) {}

    public record MonthlyReturnPointDto(
            String month, // YYYY-MM
            BigDecimal returnPct,
            int snapshotCount
    ) {}

    public record AllocationBucketDto(
            String key,
            String label,
            BigDecimal marketValueInr,
            BigDecimal costBasisInr,
            BigDecimal allocationPct,
            BigDecimal unrealizedPnlInr,
            BigDecimal realizedPnlInr,
            BigDecimal returnPct,
            int holdingCount
    ) {}

    public record AllocationResponseDto(
            String status, // OK, EMPTY
            BigDecimal totalPortfolioValueInr,
            BigDecimal holdingsValueInr,
            BigDecimal totalCashInr,
            BigDecimal reconciledPctSum,
            List<AllocationBucketDto> byAssetClass,
            List<AllocationBucketDto> byExchange,
            List<AllocationBucketDto> bySector,
            List<AllocationBucketDto> byInstrument,
            String note,
            Instant generatedAt
    ) {}

    public record AttributionItemDto(
            String key,
            String label,
            String exchangeCode,
            String sector,
            String assetClassCode,
            BigDecimal costBasisInr,
            BigDecimal marketValueInr,
            BigDecimal unrealizedPnlInr,
            BigDecimal realizedPnlInr,
            BigDecimal totalPnlInr,
            BigDecimal holdingReturnPct,
            BigDecimal portfolioContributionPct,
            BigDecimal portfolioWeightPct
    ) {}

    public record AttributionResponseDto(
            String status, // OK, EMPTY
            BigDecimal totalEquityBasisInr,
            BigDecimal portfolioTotalPnlInr,
            BigDecimal attributedPnlTotalInr,
            BigDecimal totalChargesInr,
            BigDecimal reconciliationDiffInr,
            String reconciliationNote,
            List<AttributionItemDto> topPositiveContributors,
            List<AttributionItemDto> topNegativeContributors,
            List<AttributionItemDto> byInstrument,
            List<AttributionItemDto> bySector,
            List<AttributionItemDto> byExchange,
            List<AttributionItemDto> byAssetClass,
            Instant generatedAt
    ) {}

    public record BenchmarkPointDto(
            LocalDate date,
            BigDecimal closePrice,
            BigDecimal indexedValue, // base 100
            BigDecimal returnPct
    ) {}

    public record BenchmarkSeriesDto(
            String symbol,
            String displayName,
            String exchangeCode,
            String currency,
            String source,
            String freshness,
            String status, // OK, INSUFFICIENT_DATA, UNAVAILABLE
            BigDecimal periodReturnPct,
            String reason,
            List<BenchmarkPointDto> points
    ) {}

    public record BenchmarkComparisonResponseDto(
            String period,
            String portfolioStatus,
            BigDecimal portfolioReturnPct,
            String note,
            List<BenchmarkPointDto> portfolioSeries,
            List<BenchmarkSeriesDto> benchmarks,
            Instant generatedAt
    ) {}

    public record SnapshotGenerateResponseDto(
            LocalDate snapshotDate,
            String timezone,
            boolean created,
            BigDecimal totalEquityInr,
            BigDecimal cashBalanceInr,
            BigDecimal holdingsValueInr,
            BigDecimal netCashflowInr,
            String valuationSource,
            int missingPriceCount,
            Instant capturedAt
    ) {}

    public record PortfolioPerformanceResponseDto(
            PortfolioSummaryAnalyticsDto summary,
            PeriodReturnDto selectedPeriod,
            Map<String, Object> tradeStats,
            Instant generatedAt
    ) {}
}
