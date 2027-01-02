package com.tradex.analytics.service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

/**
 * Pure, stateless financial mathematics engine for TradeX v1.3.0 Phase 3.
 *
 * <p><b>Time-Weighted Return (TWR) Methodology:</b>
 * Each sub-period return between consecutive valuations V_{i-1} and V_i with
 * external investor cashflow CF_i (positive = deposit/inflow, negative = withdrawal)
 * is computed as:
 * <pre>
 *   r_i = (V_i - V_{i-1} - CF_i) / V_{i-1}
 * </pre>
 * Sub-period returns are geometrically linked:
 * <pre>
 *   TWR = product(1 + r_i) - 1
 * </pre>
 * Internal trades (BUY/SELL/charges) are NEVER treated as external cashflows.
 *
 * <p><b>Money-Weighted Return (XIRR) Methodology:</b>
 * Solves for annual rate r in:
 * <pre>
 *   NPV(r) = sum(CF_k / (1 + r)^((d_k - d_0) / 365)) = 0
 * </pre>
 * Investor perspective: deposits/contributions are negative; withdrawals and
 * terminal portfolio value are positive. Uses Newton-Raphson with bounded
 * bisection fallback (tolerance 1e-9, max 100 iterations, bracket [-0.9999, 100.0]).
 * Never returns NaN or Infinity.
 */
public final class PortfolioReturnCalculator {

    private static final MathContext MC = new MathContext(16, RoundingMode.HALF_UP);
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final double XIRR_TOLERANCE = 1e-9;
    private static final int XIRR_MAX_ITERATIONS = 100;
    private static final double XIRR_MIN_RATE = -0.9999;
    private static final double XIRR_MAX_RATE = 100.0;

    private PortfolioReturnCalculator() {}

    public record ValuationPoint(LocalDate date, BigDecimal equity, BigDecimal netCashflow) {}

    public record CashflowPoint(LocalDate date, BigDecimal amount) {}

    public record TwrResult(String status, BigDecimal cumulativeTwrPct, BigDecimal annualizedTwrPct, String reason) {
        public static TwrResult insufficient(String reason) {
            return new TwrResult("INSUFFICIENT_DATA", null, null, reason);
        }
    }

    public record XirrResult(String status, BigDecimal xirrPct, String reason) {
        public static XirrResult status(String status, String reason) {
            return new XirrResult(status, null, reason);
        }
    }

    /**
     * Computes cumulative and (when history >= 365 days) annualized Time-Weighted Return.
     */
    public static TwrResult calculateTwr(List<ValuationPoint> rawPoints) {
        if (rawPoints == null || rawPoints.size() < 2) {
            return TwrResult.insufficient("At least two daily snapshots are required to calculate TWR.");
        }

        List<ValuationPoint> points = rawPoints.stream()
                .sorted(Comparator.comparing(ValuationPoint::date))
                .toList();

        BigDecimal growthFactor = BigDecimal.ONE;
        int validSubPeriods = 0;

        for (int i = 1; i < points.size(); i++) {
            ValuationPoint prev = points.get(i - 1);
            ValuationPoint curr = points.get(i);
            BigDecimal prevEq = prev.equity();
            BigDecimal currEq = curr.equity();
            BigDecimal cf = curr.netCashflow() == null ? BigDecimal.ZERO : curr.netCashflow();

            if (prevEq == null || currEq == null || prevEq.compareTo(BigDecimal.ZERO) <= 0) {
                return TwrResult.insufficient("Non-positive or missing prior valuation encountered on " + prev.date() + ".");
            }

            BigDecimal subPeriodReturn = currEq.subtract(prevEq, MC)
                    .subtract(cf, MC)
                    .divide(prevEq, MC);
            BigDecimal periodFactor = BigDecimal.ONE.add(subPeriodReturn, MC);
            if (periodFactor.compareTo(BigDecimal.ZERO) < 0) {
                return TwrResult.insufficient("Total loss sub-period factor below zero on " + curr.date() + ".");
            }
            growthFactor = growthFactor.multiply(periodFactor, MC);
            validSubPeriods++;
        }

        if (validSubPeriods == 0) {
            return TwrResult.insufficient("No valid sub-periods available for TWR.");
        }

        BigDecimal cumulativePct = growthFactor.subtract(BigDecimal.ONE, MC)
                .multiply(ONE_HUNDRED, MC)
                .setScale(4, RoundingMode.HALF_UP);

        BigDecimal annualizedPct = null;
        long totalDays = ChronoUnit.DAYS.between(points.get(0).date(), points.get(points.size() - 1).date());
        if (totalDays >= 365 && growthFactor.compareTo(BigDecimal.ZERO) > 0) {
            double ann = Math.pow(growthFactor.doubleValue(), 365.0 / totalDays) - 1.0;
            if (Double.isFinite(ann)) {
                annualizedPct = BigDecimal.valueOf(ann * 100.0).setScale(4, RoundingMode.HALF_UP);
            }
        }

        return new TwrResult("OK", cumulativePct, annualizedPct, "Calculated from " + validSubPeriods + " sub-periods.");
    }

    /**
     * Computes sub-period simple return adjusted for net external cashflow.
     */
    public static BigDecimal calculatePeriodReturnPct(BigDecimal startEquity, BigDecimal endEquity, BigDecimal netCashflow) {
        if (startEquity == null || endEquity == null || startEquity.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        BigDecimal cf = netCashflow == null ? BigDecimal.ZERO : netCashflow;
        return endEquity.subtract(startEquity, MC)
                .subtract(cf, MC)
                .multiply(ONE_HUNDRED, MC)
                .divide(startEquity, 4, RoundingMode.HALF_UP);
    }

    /**
     * Computes XIRR using Newton-Raphson with bounded bisection fallback.
     * Investor perspective: contributions negative, withdrawals and terminal value positive.
     */
    public static XirrResult calculateXirr(List<CashflowPoint> rawCashflows) {
        if (rawCashflows == null || rawCashflows.size() < 2) {
            return XirrResult.status("INSUFFICIENT_DATA", "At least two dated cashflows (contribution and terminal value) are required.");
        }

        List<CashflowPoint> flows = rawCashflows.stream()
                .filter(cf -> cf.date() != null && cf.amount() != null && cf.amount().compareTo(BigDecimal.ZERO) != 0)
                .sorted(Comparator.comparing(CashflowPoint::date))
                .toList();

        if (flows.size() < 2) {
            return XirrResult.status("NO_EXTERNAL_CASHFLOWS", "No valid non-zero external cashflows available.");
        }

        boolean hasPositive = flows.stream().anyMatch(f -> f.amount().compareTo(BigDecimal.ZERO) > 0);
        boolean hasNegative = flows.stream().anyMatch(f -> f.amount().compareTo(BigDecimal.ZERO) < 0);
        if (!hasPositive || !hasNegative) {
            return XirrResult.status("NO_ROOT", "Cashflows must include both negative (outflow) and positive (inflow/terminal) entries.");
        }

        LocalDate baseDate = flows.get(0).date();
        LocalDate lastDate = flows.get(flows.size() - 1).date();
        long spanDays = ChronoUnit.DAYS.between(baseDate, lastDate);
        if (spanDays <= 0) {
            return XirrResult.status("INSUFFICIENT_DATA", "Cashflows span zero days; annualized XIRR is undefined.");
        }

        double[] amounts = new double[flows.size()];
        double[] years = new double[flows.size()];
        for (int i = 0; i < flows.size(); i++) {
            amounts[i] = flows.get(i).amount().doubleValue();
            years[i] = ChronoUnit.DAYS.between(baseDate, flows.get(i).date()) / 365.0;
        }

        // Exact zero-return shortcut
        if (Math.abs(npv(0.0, amounts, years)) < XIRR_TOLERANCE) {
            return new XirrResult("OK", BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP), "Converged at 0% return.");
        }

        // 1. Try Newton-Raphson from initial guesses
        double[] guesses = {0.10, 0.0, -0.25, 0.50, -0.50};
        for (double guess : guesses) {
            Double root = newtonRaphson(guess, amounts, years);
            if (root != null && Double.isFinite(root) && root > XIRR_MIN_RATE && root < XIRR_MAX_RATE) {
                return new XirrResult("OK",
                        BigDecimal.valueOf(root * 100.0).setScale(4, RoundingMode.HALF_UP),
                        "Converged via Newton-Raphson (tol=1e-9).");
            }
        }

        // 2. Fallback: bracketed bisection scan
        Double bracketRoot = bisectionScan(amounts, years);
        if (bracketRoot != null && Double.isFinite(bracketRoot)) {
            return new XirrResult("OK",
                    BigDecimal.valueOf(bracketRoot * 100.0).setScale(4, RoundingMode.HALF_UP),
                    "Converged via bracketed bisection fallback (tol=1e-9).");
        }

        return XirrResult.status("NON_CONVERGENT", "XIRR solver did not converge within safe rate bounds [-99.99%, 10000%].");
    }

    private static Double newtonRaphson(double initialGuess, double[] amounts, double[] years) {
        double rate = initialGuess;
        for (int i = 0; i < XIRR_MAX_ITERATIONS; i++) {
            if (rate <= XIRR_MIN_RATE || rate >= XIRR_MAX_RATE || !Double.isFinite(rate)) {
                return null;
            }
            double f = npv(rate, amounts, years);
            if (!Double.isFinite(f)) return null;
            if (Math.abs(f) < XIRR_TOLERANCE) {
                return rate;
            }
            double df = npvDerivative(rate, amounts, years);
            if (!Double.isFinite(df) || Math.abs(df) < 1e-12) {
                return null;
            }
            double next = rate - (f / df);
            if (!Double.isFinite(next)) return null;
            if (Math.abs(next - rate) < XIRR_TOLERANCE && Math.abs(npv(next, amounts, years)) < 1e-6) {
                return next;
            }
            rate = next;
        }
        return null;
    }

    private static Double bisectionScan(double[] amounts, double[] years) {
        double[] grid = {-0.99, -0.90, -0.75, -0.50, -0.25, -0.10, 0.0, 0.10, 0.25, 0.50, 1.0, 2.0, 5.0, 10.0, 50.0, 99.0};
        for (int i = 0; i < grid.length - 1; i++) {
            double lo = grid[i];
            double hi = grid[i + 1];
            double fLo = npv(lo, amounts, years);
            double fHi = npv(hi, amounts, years);
            if (!Double.isFinite(fLo) || !Double.isFinite(fHi)) continue;
            if (Math.abs(fLo) < XIRR_TOLERANCE) return lo;
            if (Math.abs(fHi) < XIRR_TOLERANCE) return hi;
            if (fLo * fHi < 0.0) {
                for (int iter = 0; iter < XIRR_MAX_ITERATIONS; iter++) {
                    double mid = (lo + hi) / 2.0;
                    double fMid = npv(mid, amounts, years);
                    if (!Double.isFinite(fMid)) break;
                    if (Math.abs(fMid) < XIRR_TOLERANCE || (hi - lo) / 2.0 < XIRR_TOLERANCE) {
                        return mid;
                    }
                    if (fLo * fMid < 0.0) {
                        hi = mid;
                        fHi = fMid;
                    } else {
                        lo = mid;
                        fLo = fMid;
                    }
                }
            }
        }
        return null;
    }

    private static double npv(double rate, double[] amounts, double[] years) {
        double sum = 0.0;
        double base = 1.0 + rate;
        if (base <= 0.0) return Double.NaN;
        for (int i = 0; i < amounts.length; i++) {
            sum += amounts[i] / Math.pow(base, years[i]);
        }
        return sum;
    }

    private static double npvDerivative(double rate, double[] amounts, double[] years) {
        double sum = 0.0;
        double base = 1.0 + rate;
        if (base <= 0.0) return Double.NaN;
        for (int i = 0; i < amounts.length; i++) {
            if (years[i] == 0.0) continue;
            sum -= (years[i] * amounts[i]) / Math.pow(base, years[i] + 1.0);
        }
        return sum;
    }
}
