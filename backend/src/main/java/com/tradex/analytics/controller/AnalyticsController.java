package com.tradex.analytics.controller;

import com.tradex.auth.security.SecurityUtils;
import com.tradex.common.response.ApiResponse;
import com.tradex.order.entity.Trade;
import com.tradex.order.repository.TradeRepository;
import com.tradex.portfolio.service.PortfolioService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {

    private final TradeRepository tradeRepository;
    private final PortfolioService portfolioService;

    public AnalyticsController(TradeRepository tradeRepository, PortfolioService portfolioService) {
        this.tradeRepository = tradeRepository;
        this.portfolioService = portfolioService;
    }

    @GetMapping("/performance")
    public ApiResponse<Map<String, Object>> performance() {
        UUID userId = SecurityUtils.currentUserId();
        List<Trade> trades = tradeRepository.findByUserIdOrderByExecutedAtDesc(userId);
        List<Trade> closedSells = trades.stream()
                .filter(t -> t.getRealizedPnlInr().compareTo(BigDecimal.ZERO) != 0)
                .toList();

        long wins = closedSells.stream().filter(t -> t.getRealizedPnlInr().compareTo(BigDecimal.ZERO) > 0).count();
        long losses = closedSells.stream().filter(t -> t.getRealizedPnlInr().compareTo(BigDecimal.ZERO) < 0).count();
        BigDecimal grossProfit = closedSells.stream()
                .map(Trade::getRealizedPnlInr)
                .filter(p -> p.compareTo(BigDecimal.ZERO) > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal grossLoss = closedSells.stream()
                .map(Trade::getRealizedPnlInr)
                .filter(p -> p.compareTo(BigDecimal.ZERO) < 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .abs();

        BigDecimal totalCharges = trades.stream()
                .map(Trade::getTotalChargesInr)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal winRate = closedSells.isEmpty() ? BigDecimal.ZERO
                : BigDecimal.valueOf(wins).multiply(new BigDecimal("100"))
                    .divide(BigDecimal.valueOf(closedSells.size()), 2, RoundingMode.HALF_UP);
        BigDecimal profitFactor = grossLoss.compareTo(BigDecimal.ZERO) > 0
                ? grossProfit.divide(grossLoss, 2, RoundingMode.HALF_UP)
                : (grossProfit.compareTo(BigDecimal.ZERO) > 0 ? new BigDecimal("99.99") : BigDecimal.ZERO);

        Map<String, BigDecimal> marketVolume = trades.stream()
                .collect(Collectors.groupingBy(
                        Trade::getExchangeCode,
                        Collectors.reducing(BigDecimal.ZERO, Trade::getGrossValueInr, BigDecimal::add)
                ));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalTrades", trades.size());
        out.put("closedTrades", closedSells.size());
        out.put("winningTrades", wins);
        out.put("losingTrades", losses);
        out.put("winRatePct", winRate);
        out.put("grossProfitInr", grossProfit);
        out.put("grossLossInr", grossLoss);
        out.put("profitFactor", profitFactor);
        out.put("totalChargesInr", totalCharges);
        out.put("marketVolumeInr", marketVolume);
        out.put("portfolioSummary", portfolioService.getPortfolioSummary(userId));
        return ApiResponse.ok(out);
    }

    @GetMapping("/coach")
    public ApiResponse<Map<String, Object>> coach() {
        UUID userId = SecurityUtils.currentUserId();
        List<Trade> trades = tradeRepository.findByUserIdOrderByExecutedAtDesc(userId);
        Map<String, Object> summary = portfolioService.getPortfolioSummary(userId);

        List<Map<String, String>> insights = new ArrayList<>();
        if (trades.isEmpty()) {
            insights.add(Map.of(
                    "severity", "INFO",
                    "title", "Start with small, planned paper trades",
                    "message", "Place your first order in the Trading Terminal and log your thesis in the Trading Journal so the Performance Coach can analyze your habits."
            ));
        } else {
            BigDecimal initialCap = (BigDecimal) summary.get("initialCapital");
            BigDecimal invested = (BigDecimal) summary.get("investedValueInr");
            if (initialCap.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal exposurePct = invested.multiply(new BigDecimal("100"))
                        .divide(initialCap, 2, RoundingMode.HALF_UP);
                if (exposurePct.compareTo(new BigDecimal("80")) > 0) {
                    insights.add(Map.of(
                            "severity", "WARNING",
                            "title", "High Capital Exposure (" + exposurePct + "%)",
                            "message", "You have deployed over 80% of your starting capital. Keeping cash reserves helps manage volatility and unexpected drawdowns."
                    ));
                }
            }
            long totalCharges = trades.stream().map(Trade::getTotalChargesInr).reduce(BigDecimal.ZERO, BigDecimal::add).longValue();
            if (trades.size() >= 10) {
                insights.add(Map.of(
                        "severity", "TIP",
                        "title", "Monitor Transaction Charges",
                        "message", "You have executed " + trades.size() + " trades with approximately ₹" + totalCharges + " in simulated fees. Frequent trading erodes returns."
                ));
            }
            long uniqueExchanges = trades.stream().map(Trade::getExchangeCode).distinct().count();
            if (uniqueExchanges == 1) {
                insights.add(Map.of(
                        "severity", "INFO",
                        "title", "Single-Market Concentration",
                        "message", "All your trades are in one exchange. Consider exploring US equities or Crypto spot markets to learn multi-currency diversification."
                ));
            }
        }
        return ApiResponse.ok(Map.of(
                "engine", "LOCAL_RULE_BASED_COACH",
                "disclaimer", "Educational analysis only — not financial advice or a guarantee of profitability.",
                "insights", insights
        ));
    }
}
