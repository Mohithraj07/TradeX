package com.tradex.risk.controller;

import com.tradex.common.enums.OrderSide;
import com.tradex.common.response.ApiResponse;
import com.tradex.execution.charges.ChargesCalculationService;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/risk")
public class RiskController {

    private final ChargesCalculationService chargesService;

    public RiskController(ChargesCalculationService chargesService) {
        this.chargesService = chargesService;
    }

    @PostMapping("/calculate")
    public ApiResponse<Map<String, Object>> calculate(@RequestBody Map<String, String> body) {
        BigDecimal entry;
        BigDecimal stopLoss;
        BigDecimal target;
        BigDecimal capital;
        BigDecimal riskPct;
        try {
            entry = new BigDecimal(body.getOrDefault("entryPrice", "0"));
            stopLoss = new BigDecimal(body.getOrDefault("stopLossPrice", "0"));
            target = new BigDecimal(body.getOrDefault("targetPrice", "0"));
            capital = new BigDecimal(body.getOrDefault("accountCapital", "5000000"));
            riskPct = new BigDecimal(body.getOrDefault("riskPercent", "1"));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("All numeric risk calculator fields must be valid decimal numbers");
        }
        if (entry.compareTo(BigDecimal.ZERO) <= 0 || capital.compareTo(BigDecimal.ZERO) <= 0
                || riskPct.compareTo(BigDecimal.ZERO) < 0 || riskPct.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("Entry price and capital must be positive, and riskPercent must be between 0 and 100");
        }
        String exchange = body.getOrDefault("exchangeCode", "NSE");

        BigDecimal riskPerShare = entry.subtract(stopLoss).abs().setScale(4, RoundingMode.HALF_UP);
        BigDecimal rewardPerShare = target.subtract(entry).abs().setScale(4, RoundingMode.HALF_UP);
        BigDecimal maxCapitalAtRisk = capital.multiply(riskPct).divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
        BigDecimal recommendedQty = riskPerShare.compareTo(BigDecimal.ZERO) > 0
                ? maxCapitalAtRisk.divide(riskPerShare, 0, RoundingMode.DOWN)
                : BigDecimal.ZERO;
        BigDecimal positionValue = recommendedQty.multiply(entry).setScale(4, RoundingMode.HALF_UP);
        BigDecimal rrRatio = riskPerShare.compareTo(BigDecimal.ZERO) > 0
                ? rewardPerShare.divide(riskPerShare, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        BigDecimal rewardPct = entry.compareTo(BigDecimal.ZERO) > 0
                ? rewardPerShare.multiply(new BigDecimal("100")).divide(entry, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        BigDecimal lossPct = entry.compareTo(BigDecimal.ZERO) > 0
                ? riskPerShare.multiply(new BigDecimal("100")).divide(entry, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        var estCharges = chargesService.calculate(exchange, OrderSide.BUY, positionValue);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("entryPrice", entry);
        out.put("stopLossPrice", stopLoss);
        out.put("targetPrice", target);
        out.put("riskPerShare", riskPerShare);
        out.put("rewardPerShare", rewardPerShare);
        out.put("maxCapitalAtRisk", maxCapitalAtRisk);
        out.put("recommendedQuantity", recommendedQty);
        out.put("positionValue", positionValue);
        out.put("riskRewardRatio", rrRatio);
        out.put("riskMovePercent", lossPct);
        out.put("rewardMovePercent", rewardPct);
        out.put("estimatedCharges", estCharges.totalCharges());
        out.put("chargesNote", "Simulated educational estimate only.");
        return ApiResponse.ok(out);
    }
}
