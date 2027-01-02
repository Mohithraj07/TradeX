package com.tradex.analytics.service;

import com.tradex.analytics.dto.RiskAnalyticsDto.DrawdownPointDto;
import com.tradex.analytics.dto.RiskAnalyticsDto.RollingVolPointDto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pure, deterministic risk mathematics engine for TradeX v1.3.0 Phase 4.
 * Uses 252 trading-day annualization where appropriate and guards strictly
 * against zero denominators, insufficient sample sizes, NaN, and Infinity.
 */
public final class RiskAnalyticsCalculator {

    public static final int TRADING_DAYS_PER_YEAR = 252;
    public static final int MIN_VOL_RETURNS = 5;
    public static final int MIN_BETA_RETURNS = 5;
    public static final int ROLLING_WINDOW = 10;

    private RiskAnalyticsCalculator() {}

    public record DatedEquity(LocalDate date, BigDecimal equity, BigDecimal netCashflow) {}

    public record DatedReturn(LocalDate date, double returnRatio) {}

    public record VolatilityStats(
            String status,
            int observationCount,
            BigDecimal avgDailyReturnPct,
            BigDecimal dailyStdDevPct,
            BigDecimal annualizedVolatilityPct,
            String reason,
            List<RollingVolPointDto> rolling
    ) {}

    public record DrawdownStats(
            String status,
            int observationCount,
            BigDecimal runningPeak,
            BigDecimal currentDrawdownPct,
            BigDecimal maxDrawdownPct,
            LocalDate maxDrawdownStart,
            LocalDate maxDrawdownTrough,
            LocalDate recoveryDate,
            Integer recoveryDurationDays,
            String reason,
            List<DrawdownPointDto> curve
    ) {}

    public record RatioStats(
            String sharpeStatus,
            BigDecimal sharpeRatio,
            String sortinoStatus,
            BigDecimal sortinoRatio,
            BigDecimal annualizedReturnPct,
            BigDecimal annualizedVolPct,
            BigDecimal downsideDevPct,
            String reason
    ) {}

    public record BetaStats(
            String status,
            BigDecimal beta,
            BigDecimal correlation,
            int matchedObservations,
            String reason
    ) {}

    public static List<DatedReturn> computeDailyReturns(List<DatedEquity> rawPoints) {
        if (rawPoints == null || rawPoints.size() < 2) return List.of();
        List<DatedEquity> pts = rawPoints.stream().sorted(Comparator.comparing(DatedEquity::date)).toList();
        List<DatedReturn> out = new ArrayList<>();
        for (int i = 1; i < pts.size(); i++) {
            BigDecimal prev = pts.get(i - 1).equity();
            BigDecimal curr = pts.get(i).equity();
            BigDecimal cf = pts.get(i).netCashflow() == null ? BigDecimal.ZERO : pts.get(i).netCashflow();
            if (prev == null || curr == null || prev.compareTo(BigDecimal.ZERO) <= 0) continue;
            double r = curr.subtract(prev).subtract(cf).doubleValue() / prev.doubleValue();
            if (Double.isFinite(r)) {
                out.add(new DatedReturn(pts.get(i).date(), r));
            }
        }
        return out;
    }

    public static VolatilityStats computeVolatility(List<DatedReturn> returns) {
        if (returns == null || returns.size() < MIN_VOL_RETURNS) {
            return new VolatilityStats(
                    "INSUFFICIENT_DATA", returns == null ? 0 : returns.size(),
                    null, null, null,
                    "At least " + MIN_VOL_RETURNS + " daily return observations (6+ snapshots) are required for volatility.",
                    List.of()
            );
        }
        double mean = mean(returns.stream().mapToDouble(DatedReturn::returnRatio).toArray());
        double std = sampleStdDev(returns.stream().mapToDouble(DatedReturn::returnRatio).toArray(), mean);
        double annVol = std * Math.sqrt(TRADING_DAYS_PER_YEAR);

        List<RollingVolPointDto> rolling = new ArrayList<>();
        if (returns.size() >= ROLLING_WINDOW) {
            for (int i = ROLLING_WINDOW - 1; i < returns.size(); i++) {
                double[] window = new double[ROLLING_WINDOW];
                for (int j = 0; j < ROLLING_WINDOW; j++) {
                    window[j] = returns.get(i - ROLLING_WINDOW + 1 + j).returnRatio();
                }
                double wMean = mean(window);
                double wStd = sampleStdDev(window, wMean);
                double wAnn = wStd * Math.sqrt(TRADING_DAYS_PER_YEAR);
                rolling.add(new RollingVolPointDto(returns.get(i).date(), scalePct(wAnn * 100.0)));
            }
        }

        return new VolatilityStats(
                "OK", returns.size(),
                scalePct(mean * 100.0),
                scalePct(std * 100.0),
                scalePct(annVol * 100.0),
                "Sample standard deviation annualized using 252 trading-day factor (sqrt(252)).",
                rolling
        );
    }

    public static DrawdownStats computeDrawdown(List<DatedEquity> rawPoints) {
        if (rawPoints == null || rawPoints.size() < 2) {
            return new DrawdownStats(
                    "INSUFFICIENT_DATA", rawPoints == null ? 0 : rawPoints.size(),
                    null, null, null, null, null, null, null,
                    "At least 2 daily snapshots are required to compute drawdown.",
                    List.of()
            );
        }
        List<DatedEquity> pts = rawPoints.stream().sorted(Comparator.comparing(DatedEquity::date)).toList();
        BigDecimal peak = BigDecimal.ZERO;
        LocalDate peakDate = null;
        BigDecimal maxDdPct = BigDecimal.ZERO;
        LocalDate maxDdStart = null;
        LocalDate maxDdTrough = null;
        LocalDate recoveryDate = null;
        Integer recoveryDays = null;
        boolean trackingRecovery = false;

        List<DrawdownPointDto> curve = new ArrayList<>(pts.size());
        for (DatedEquity p : pts) {
            BigDecimal eq = p.equity() == null ? BigDecimal.ZERO : p.equity();
            if (eq.compareTo(peak) >= 0) {
                if (trackingRecovery && eq.compareTo(peak) >= 0 && recoveryDate == null && maxDdStart != null) {
                    recoveryDate = p.date();
                    recoveryDays = (int) ChronoUnit.DAYS.between(maxDdStart, recoveryDate);
                    trackingRecovery = false;
                }
                peak = eq;
                peakDate = p.date();
            }
            BigDecimal ddPct = peak.compareTo(BigDecimal.ZERO) > 0
                    ? eq.subtract(peak).multiply(new BigDecimal("100")).divide(peak, 4, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            if (ddPct.compareTo(maxDdPct) < 0) {
                maxDdPct = ddPct;
                maxDdStart = peakDate;
                maxDdTrough = p.date();
                recoveryDate = null;
                recoveryDays = null;
                trackingRecovery = true;
            }
            curve.add(new DrawdownPointDto(p.date(), eq, peak, ddPct));
        }

        BigDecimal currentDd = curve.get(curve.size() - 1).drawdownPct();
        return new DrawdownStats(
                "OK", pts.size(),
                peak.setScale(4, RoundingMode.HALF_UP),
                currentDd,
                maxDdPct,
                maxDdStart,
                maxDdTrough,
                recoveryDate,
                recoveryDays,
                "Running peak drawdown computed over verified daily snapshots.",
                curve
        );
    }

    public static RatioStats computeSharpeAndSortino(List<DatedReturn> returns, BigDecimal annualRiskFreeRatePct) {
        if (returns == null || returns.size() < MIN_VOL_RETURNS) {
            return new RatioStats(
                    "INSUFFICIENT_DATA", null,
                    "INSUFFICIENT_DATA", null,
                    null, null, null,
                    "At least " + MIN_VOL_RETURNS + " daily return observations are required for Sharpe/Sortino ratios."
            );
        }
        double[] arr = returns.stream().mapToDouble(DatedReturn::returnRatio).toArray();
        double rfAnnual = annualRiskFreeRatePct.doubleValue() / 100.0;
        double rfDaily = rfAnnual / TRADING_DAYS_PER_YEAR;
        double meanDaily = mean(arr);
        double stdDaily = sampleStdDev(arr, meanDaily);
        double annRet = meanDaily * TRADING_DAYS_PER_YEAR;
        double annVol = stdDaily * Math.sqrt(TRADING_DAYS_PER_YEAR);

        String sharpeStatus;
        BigDecimal sharpe = null;
        if (stdDaily <= 1e-12) {
            sharpeStatus = "ZERO_VOLATILITY";
        } else {
            double sr = (meanDaily - rfDaily) / stdDaily * Math.sqrt(TRADING_DAYS_PER_YEAR);
            if (Double.isFinite(sr)) {
                sharpeStatus = "OK";
                sharpe = BigDecimal.valueOf(sr).setScale(4, RoundingMode.HALF_UP);
            } else {
                sharpeStatus = "ZERO_VOLATILITY";
            }
        }

        // Downside deviation against daily risk-free threshold (MAR)
        double sumSqDown = 0.0;
        for (double r : arr) {
            double diff = r - rfDaily;
            if (diff < 0.0) {
                sumSqDown += diff * diff;
            }
        }
        double downDevDaily = Math.sqrt(sumSqDown / arr.length);
        double downDevAnn = downDevDaily * Math.sqrt(TRADING_DAYS_PER_YEAR);
        String sortinoStatus;
        BigDecimal sortino = null;
        if (downDevDaily <= 1e-12) {
            sortinoStatus = "ZERO_DOWNSIDE_DEVIATION";
        } else {
            double so = (meanDaily - rfDaily) / downDevDaily * Math.sqrt(TRADING_DAYS_PER_YEAR);
            if (Double.isFinite(so)) {
                sortinoStatus = "OK";
                sortino = BigDecimal.valueOf(so).setScale(4, RoundingMode.HALF_UP);
            } else {
                sortinoStatus = "ZERO_DOWNSIDE_DEVIATION";
            }
        }

        return new RatioStats(
                sharpeStatus, sharpe,
                sortinoStatus, sortino,
                scalePct(annRet * 100.0),
                scalePct(annVol * 100.0),
                scalePct(downDevAnn * 100.0),
                "Annualized using 252 trading-day factor; assumed annual risk-free rate = " + annualRiskFreeRatePct + "%."
        );
    }

    public static BetaStats computeBetaAndCorrelation(double[] portfolioReturns, double[] benchmarkReturns) {
        if (portfolioReturns == null || benchmarkReturns == null
                || portfolioReturns.length != benchmarkReturns.length
                || portfolioReturns.length < MIN_BETA_RETURNS) {
            return new BetaStats("INSUFFICIENT_DATA", null, null,
                    portfolioReturns == null ? 0 : Math.min(portfolioReturns.length, benchmarkReturns == null ? 0 : benchmarkReturns.length),
                    "At least " + MIN_BETA_RETURNS + " date-matched return observations are required for beta/correlation.");
        }
        double meanP = mean(portfolioReturns);
        double meanB = mean(benchmarkReturns);
        double cov = 0.0;
        double varB = 0.0;
        double varP = 0.0;
        int n = portfolioReturns.length;
        for (int i = 0; i < n; i++) {
            double dp = portfolioReturns[i] - meanP;
            double db = benchmarkReturns[i] - meanB;
            cov += dp * db;
            varB += db * db;
            varP += dp * dp;
        }
        if (varB <= 1e-16) {
            return new BetaStats("ZERO_BENCHMARK_VARIANCE", null, null, n, "Benchmark variance is zero over matched dates.");
        }
        double beta = cov / varB;
        BigDecimal corrBd = null;
        if (varP > 1e-16) {
            double corr = cov / Math.sqrt(varP * varB);
            if (Double.isFinite(corr)) {
                corrBd = BigDecimal.valueOf(Math.max(-1.0, Math.min(1.0, corr))).setScale(4, RoundingMode.HALF_UP);
            }
        }
        return new BetaStats(
                Double.isFinite(beta) ? "OK" : "INSUFFICIENT_DATA",
                Double.isFinite(beta) ? BigDecimal.valueOf(beta).setScale(4, RoundingMode.HALF_UP) : null,
                corrBd, n,
                "Computed over " + n + " date-matched daily return observations."
        );
    }

    /**
     * HHI on 0..10000 scale using percentage weights summing to ~100.
     */
    public static BigDecimal computeHhi(List<BigDecimal> weightPcts) {
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal w : weightPcts) {
            if (w == null) continue;
            sum = sum.add(w.multiply(w));
        }
        return sum.setScale(2, RoundingMode.HALF_UP);
    }

    public static String classifyHhi(BigDecimal hhi) {
        if (hhi == null) return "UNKNOWN";
        if (hhi.compareTo(new BigDecimal("1500")) < 0) return "DIVERSIFIED";
        if (hhi.compareTo(new BigDecimal("2500")) <= 0) return "MODERATELY_CONCENTRATED";
        return "HIGHLY_CONCENTRATED";
    }

    private static double mean(double[] arr) {
        double s = 0.0;
        for (double v : arr) s += v;
        return s / arr.length;
    }

    private static double sampleStdDev(double[] arr, double mean) {
        if (arr.length < 2) return 0.0;
        double sumSq = 0.0;
        for (double v : arr) {
            double d = v - mean;
            sumSq += d * d;
        }
        return Math.sqrt(sumSq / (arr.length - 1));
    }

    private static BigDecimal scalePct(double val) {
        if (!Double.isFinite(val)) return BigDecimal.ZERO;
        return BigDecimal.valueOf(val).setScale(4, RoundingMode.HALF_UP);
    }
}
