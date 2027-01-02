package com.tradex.analytics;

import com.tradex.analytics.service.RiskAnalyticsCalculator;
import com.tradex.analytics.service.RiskAnalyticsCalculator.BetaStats;
import com.tradex.analytics.service.RiskAnalyticsCalculator.DatedEquity;
import com.tradex.analytics.service.RiskAnalyticsCalculator.DatedReturn;
import com.tradex.analytics.service.RiskAnalyticsCalculator.DrawdownStats;
import com.tradex.analytics.service.RiskAnalyticsCalculator.RatioStats;
import com.tradex.analytics.service.RiskAnalyticsCalculator.VolatilityStats;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class RiskAnalyticsCalculatorTest {

    @Test
    void volatilityAndSharpeSortinoHandleValidAndInsufficientSamples() {
        assertThat(RiskAnalyticsCalculator.computeVolatility(List.of()).status()).isEqualTo("INSUFFICIENT_DATA");

        List<DatedReturn> returns = List.of(
                new DatedReturn(LocalDate.of(2026, 1, 2), 0.01),
                new DatedReturn(LocalDate.of(2026, 1, 3), -0.005),
                new DatedReturn(LocalDate.of(2026, 1, 4), 0.02),
                new DatedReturn(LocalDate.of(2026, 1, 5), -0.01),
                new DatedReturn(LocalDate.of(2026, 1, 6), 0.015),
                new DatedReturn(LocalDate.of(2026, 1, 7), 0.005)
        );
        VolatilityStats vol = RiskAnalyticsCalculator.computeVolatility(returns);
        assertThat(vol.status()).isEqualTo("OK");
        assertThat(vol.dailyStdDevPct().doubleValue()).isGreaterThan(0.0);
        assertThat(vol.annualizedVolatilityPct().doubleValue()).isGreaterThan(vol.dailyStdDevPct().doubleValue());

        RatioStats ratios = RiskAnalyticsCalculator.computeSharpeAndSortino(returns, new BigDecimal("6.75"));
        assertThat(ratios.sharpeStatus()).isEqualTo("OK");
        assertThat(ratios.sortinoStatus()).isEqualTo("OK");
        assertThat(ratios.sharpeRatio()).isNotNull();
    }

    @Test
    void sharpeHandlesZeroVolatilityWithoutNaNOrInfinity() {
        List<DatedReturn> flat = List.of(
                new DatedReturn(LocalDate.of(2026, 1, 2), 0.0),
                new DatedReturn(LocalDate.of(2026, 1, 3), 0.0),
                new DatedReturn(LocalDate.of(2026, 1, 4), 0.0),
                new DatedReturn(LocalDate.of(2026, 1, 5), 0.0),
                new DatedReturn(LocalDate.of(2026, 1, 6), 0.0)
        );
        RatioStats ratios = RiskAnalyticsCalculator.computeSharpeAndSortino(flat, new BigDecimal("6.75"));
        assertThat(ratios.sharpeStatus()).isEqualTo("ZERO_VOLATILITY");
        assertThat(ratios.sharpeRatio()).isNull();
    }

    @Test
    void drawdownComputesPeakTroughAndRecovery() {
        List<DatedEquity> pts = List.of(
                new DatedEquity(LocalDate.of(2026, 1, 1), new BigDecimal("100"), BigDecimal.ZERO),
                new DatedEquity(LocalDate.of(2026, 1, 2), new BigDecimal("120"), BigDecimal.ZERO),
                new DatedEquity(LocalDate.of(2026, 1, 3), new BigDecimal("90"), BigDecimal.ZERO),  // -25% from 120
                new DatedEquity(LocalDate.of(2026, 1, 4), new BigDecimal("120"), BigDecimal.ZERO)  // recovered in 2 days
        );
        DrawdownStats dd = RiskAnalyticsCalculator.computeDrawdown(pts);
        assertThat(dd.status()).isEqualTo("OK");
        assertThat(dd.maxDrawdownPct().doubleValue()).isCloseTo(-25.0, within(0.01));
        assertThat(dd.maxDrawdownStart()).isEqualTo(LocalDate.of(2026, 1, 2));
        assertThat(dd.maxDrawdownTrough()).isEqualTo(LocalDate.of(2026, 1, 3));
        assertThat(dd.recoveryDate()).isEqualTo(LocalDate.of(2026, 1, 4));
        assertThat(dd.recoveryDurationDays()).isEqualTo(2);
    }

    @Test
    void betaCorrelationAndHhiAreMathematicallyExact() {
        double[] b = {0.01, -0.02, 0.03, -0.01, 0.02};
        double[] p = {0.02, -0.04, 0.06, -0.02, 0.04}; // exact 2x benchmark
        BetaStats bs = RiskAnalyticsCalculator.computeBetaAndCorrelation(p, b);
        assertThat(bs.status()).isEqualTo("OK");
        assertThat(bs.beta().doubleValue()).isCloseTo(2.0, within(0.001));
        assertThat(bs.correlation().doubleValue()).isCloseTo(1.0, within(0.001));

        BigDecimal hhi = RiskAnalyticsCalculator.computeHhi(List.of(new BigDecimal("50"), new BigDecimal("50")));
        assertThat(hhi.doubleValue()).isCloseTo(5000.0, within(0.01));
        assertThat(RiskAnalyticsCalculator.classifyHhi(hhi)).isEqualTo("HIGHLY_CONCENTRATED");
        assertThat(RiskAnalyticsCalculator.classifyHhi(new BigDecimal("1200"))).isEqualTo("DIVERSIFIED");
    }
}
