package com.tradex.analytics;

import com.tradex.analytics.service.PortfolioReturnCalculator;
import com.tradex.analytics.service.PortfolioReturnCalculator.CashflowPoint;
import com.tradex.analytics.service.PortfolioReturnCalculator.TwrResult;
import com.tradex.analytics.service.PortfolioReturnCalculator.ValuationPoint;
import com.tradex.analytics.service.PortfolioReturnCalculator.XirrResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PortfolioReturnCalculatorTest {

    // --- TWR TESTS ---

    @Test
    void twrComputesSimpleMultiPeriodLinking() {
        // Day 0: 100 -> Day 1: 110 (+10%) -> Day 2: 99 (-10%) => 1.1 * 0.9 - 1 = -1.00%
        List<ValuationPoint> pts = List.of(
                new ValuationPoint(LocalDate.of(2026, 1, 1), new BigDecimal("100000"), BigDecimal.ZERO),
                new ValuationPoint(LocalDate.of(2026, 1, 2), new BigDecimal("110000"), BigDecimal.ZERO),
                new ValuationPoint(LocalDate.of(2026, 1, 3), new BigDecimal("99000"), BigDecimal.ZERO)
        );
        TwrResult res = PortfolioReturnCalculator.calculateTwr(pts);
        assertThat(res.status()).isEqualTo("OK");
        assertThat(res.cumulativeTwrPct().doubleValue()).isCloseTo(-1.0, within(0.01));
    }

    @Test
    void twrIsNeutralToExternalDepositsAndWithdrawals() {
        // Day 0: 100000
        // Day 1: deposit 50000, end value 160000 => gain = 10000 on 100000 (+10%)
        // Day 2: withdraw 30000, end value 146000 => gain = 16000 on 160000 (+10%)
        // Linked: 1.1 * 1.1 - 1 = +21.00%
        List<ValuationPoint> pts = List.of(
                new ValuationPoint(LocalDate.of(2026, 1, 1), new BigDecimal("100000"), BigDecimal.ZERO),
                new ValuationPoint(LocalDate.of(2026, 1, 2), new BigDecimal("160000"), new BigDecimal("50000")),
                new ValuationPoint(LocalDate.of(2026, 1, 3), new BigDecimal("146000"), new BigDecimal("-30000"))
        );
        TwrResult res = PortfolioReturnCalculator.calculateTwr(pts);
        assertThat(res.status()).isEqualTo("OK");
        assertThat(res.cumulativeTwrPct().doubleValue()).isCloseTo(21.0, within(0.01));
    }

    @Test
    void twrHandlesInsufficientDataAndZeroDenominator() {
        assertThat(PortfolioReturnCalculator.calculateTwr(List.of()).status()).isEqualTo("INSUFFICIENT_DATA");
        assertThat(PortfolioReturnCalculator.calculateTwr(List.of(
                new ValuationPoint(LocalDate.of(2026, 1, 1), new BigDecimal("100"), BigDecimal.ZERO)
        )).status()).isEqualTo("INSUFFICIENT_DATA");

        assertThat(PortfolioReturnCalculator.calculateTwr(List.of(
                new ValuationPoint(LocalDate.of(2026, 1, 1), BigDecimal.ZERO, BigDecimal.ZERO),
                new ValuationPoint(LocalDate.of(2026, 1, 2), new BigDecimal("100"), BigDecimal.ZERO)
        )).status()).isEqualTo("INSUFFICIENT_DATA");
    }

    // --- XIRR TESTS (All 9 Required Cases) ---

    @Test
    void xirrCase1SingleInitialInvestmentAndFinalValue() {
        // -100,000 on 2025-01-01, +110,000 on 2026-01-01 => exactly 10.00%
        XirrResult res = PortfolioReturnCalculator.calculateXirr(List.of(
                new CashflowPoint(LocalDate.of(2025, 1, 1), new BigDecimal("-100000")),
                new CashflowPoint(LocalDate.of(2026, 1, 1), new BigDecimal("110000"))
        ));
        assertThat(res.status()).isEqualTo("OK");
        assertThat(res.xirrPct().doubleValue()).isCloseTo(10.0, within(0.05));
    }

    @Test
    void xirrCase2MultipleContributions() {
        // -1000 on 2025-01-01, -1000 on 2025-07-02, +2200 on 2026-01-01 => ~13.5%
        XirrResult res = PortfolioReturnCalculator.calculateXirr(List.of(
                new CashflowPoint(LocalDate.of(2025, 1, 1), new BigDecimal("-1000")),
                new CashflowPoint(LocalDate.of(2025, 7, 2), new BigDecimal("-1000")),
                new CashflowPoint(LocalDate.of(2026, 1, 1), new BigDecimal("2200"))
        ));
        assertThat(res.status()).isEqualTo("OK");
        assertThat(res.xirrPct().doubleValue()).isBetween(12.0, 15.0);
    }

    @Test
    void xirrCase3Withdrawals() {
        XirrResult res = PortfolioReturnCalculator.calculateXirr(List.of(
                new CashflowPoint(LocalDate.of(2025, 1, 1), new BigDecimal("-10000")),
                new CashflowPoint(LocalDate.of(2025, 7, 1), new BigDecimal("3000")),
                new CashflowPoint(LocalDate.of(2026, 1, 1), new BigDecimal("8500"))
        ));
        assertThat(res.status()).isEqualTo("OK");
        assertThat(res.xirrPct().doubleValue()).isBetween(15.0, 20.0);
    }

    @Test
    void xirrCase4IrregularDates() {
        XirrResult res = PortfolioReturnCalculator.calculateXirr(List.of(
                new CashflowPoint(LocalDate.of(2025, 1, 15), new BigDecimal("-5000")),
                new CashflowPoint(LocalDate.of(2025, 3, 28), new BigDecimal("-2500")),
                new CashflowPoint(LocalDate.of(2025, 10, 9), new BigDecimal("1000")),
                new CashflowPoint(LocalDate.of(2026, 2, 11), new BigDecimal("7600"))
        ));
        assertThat(res.status()).isEqualTo("OK");
        assertThat(res.xirrPct().doubleValue()).isBetween(5.0, 25.0);
    }

    @Test
    void xirrCase5NegativePerformance() {
        XirrResult res = PortfolioReturnCalculator.calculateXirr(List.of(
                new CashflowPoint(LocalDate.of(2025, 1, 1), new BigDecimal("-100000")),
                new CashflowPoint(LocalDate.of(2026, 1, 1), new BigDecimal("80000"))
        ));
        assertThat(res.status()).isEqualTo("OK");
        assertThat(res.xirrPct().doubleValue()).isCloseTo(-20.0, within(0.05));
    }

    @Test
    void xirrCase6ZeroReturn() {
        XirrResult res = PortfolioReturnCalculator.calculateXirr(List.of(
                new CashflowPoint(LocalDate.of(2025, 1, 1), new BigDecimal("-100000")),
                new CashflowPoint(LocalDate.of(2026, 1, 1), new BigDecimal("100000"))
        ));
        assertThat(res.status()).isEqualTo("OK");
        assertThat(res.xirrPct().doubleValue()).isCloseTo(0.0, within(0.001));
    }

    @Test
    void xirrCase7NoValidCashflows() {
        XirrResult res = PortfolioReturnCalculator.calculateXirr(List.of(
                new CashflowPoint(LocalDate.of(2025, 1, 1), BigDecimal.ZERO),
                new CashflowPoint(LocalDate.of(2026, 1, 1), BigDecimal.ZERO)
        ));
        assertThat(res.status()).isEqualTo("NO_EXTERNAL_CASHFLOWS");
        assertThat(res.xirrPct()).isNull();
    }

    @Test
    void xirrCase8NoRootSameSignCashflows() {
        XirrResult res = PortfolioReturnCalculator.calculateXirr(List.of(
                new CashflowPoint(LocalDate.of(2025, 1, 1), new BigDecimal("-1000")),
                new CashflowPoint(LocalDate.of(2026, 1, 1), new BigDecimal("-500"))
        ));
        assertThat(res.status()).isEqualTo("NO_ROOT");
        assertThat(res.xirrPct()).isNull();
    }

    @Test
    void xirrCase9InsufficientHistoryAndSameDay() {
        assertThat(PortfolioReturnCalculator.calculateXirr(List.of()).status()).isEqualTo("INSUFFICIENT_DATA");
        assertThat(PortfolioReturnCalculator.calculateXirr(List.of(
                new CashflowPoint(LocalDate.of(2025, 1, 1), new BigDecimal("-1000")),
                new CashflowPoint(LocalDate.of(2025, 1, 1), new BigDecimal("1050"))
        )).status()).isEqualTo("INSUFFICIENT_DATA");
    }
}
