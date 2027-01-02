package com.tradex.analytics.controller;

import com.tradex.analytics.dto.RiskAnalyticsDto.*;
import com.tradex.analytics.service.RiskAnalyticsService;
import com.tradex.auth.security.SecurityUtils;
import com.tradex.common.response.ApiResponse;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/analytics/risk")
public class RiskAnalyticsController {

    private final RiskAnalyticsService riskService;

    public RiskAnalyticsController(RiskAnalyticsService riskService) {
        this.riskService = riskService;
    }

    @GetMapping("/summary")
    public ApiResponse<RiskSummaryDto> summary(@RequestParam(defaultValue = "3M") String period) {
        return ApiResponse.ok(riskService.getSummary(SecurityUtils.currentUserId(), period));
    }

    @GetMapping("/volatility")
    public ApiResponse<VolatilityDto> volatility(@RequestParam(defaultValue = "3M") String period) {
        return ApiResponse.ok(riskService.getVolatility(SecurityUtils.currentUserId(), period));
    }

    @GetMapping("/drawdown")
    public ApiResponse<DrawdownDto> drawdown(@RequestParam(defaultValue = "3M") String period) {
        return ApiResponse.ok(riskService.getDrawdown(SecurityUtils.currentUserId(), period));
    }

    @GetMapping("/sharpe")
    public ApiResponse<RiskAdjustedReturnsDto> sharpe(@RequestParam(defaultValue = "3M") String period) {
        return ApiResponse.ok(riskService.getSharpe(SecurityUtils.currentUserId(), period));
    }

    @GetMapping("/beta")
    public ApiResponse<BetaResponseDto> beta(@RequestParam(defaultValue = "3M") String period) {
        return ApiResponse.ok(riskService.getBeta(SecurityUtils.currentUserId(), period));
    }

    @GetMapping("/concentration")
    public ApiResponse<ConcentrationDto> concentration() {
        return ApiResponse.ok(riskService.getConcentration(SecurityUtils.currentUserId()));
    }

    @GetMapping("/exposure")
    public ApiResponse<ExposureDto> exposure() {
        return ApiResponse.ok(riskService.getExposure(SecurityUtils.currentUserId()));
    }
}
