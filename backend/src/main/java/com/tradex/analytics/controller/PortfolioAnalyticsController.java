package com.tradex.analytics.controller;

import com.tradex.analytics.dto.PortfolioAnalyticsDto.*;
import com.tradex.analytics.service.DailySnapshotService;
import com.tradex.analytics.service.PortfolioAnalyticsService;
import com.tradex.auth.security.SecurityUtils;
import com.tradex.common.response.ApiResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/**
 * Authenticated REST API for TradeX v1.3.0 Phase 3 — Advanced Portfolio Analytics.
 * Every endpoint strictly scopes queries to SecurityUtils.currentUserId().
 */
@RestController
@RequestMapping("/api/v1/analytics/portfolio")
public class PortfolioAnalyticsController {

    private final PortfolioAnalyticsService analyticsService;
    private final DailySnapshotService snapshotService;

    public PortfolioAnalyticsController(
            PortfolioAnalyticsService analyticsService,
            DailySnapshotService snapshotService) {
        this.analyticsService = analyticsService;
        this.snapshotService = snapshotService;
    }

    @GetMapping("/summary")
    public ApiResponse<PortfolioSummaryAnalyticsDto> summary() {
        return ApiResponse.ok(analyticsService.getSummary(SecurityUtils.currentUserId()));
    }

    @GetMapping("/performance")
    public ApiResponse<PortfolioPerformanceResponseDto> performance(
            @RequestParam(defaultValue = "ALL") String period) {
        return ApiResponse.ok(analyticsService.getPerformance(SecurityUtils.currentUserId(), period));
    }

    @GetMapping("/history")
    public ApiResponse<PortfolioHistoryResponseDto> history(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "365") int limit) {
        return ApiResponse.ok(analyticsService.getHistory(SecurityUtils.currentUserId(), from, to, limit));
    }

    @GetMapping("/returns")
    public ApiResponse<PortfolioReturnsDto> returns() {
        return ApiResponse.ok(analyticsService.getReturns(SecurityUtils.currentUserId()));
    }

    @GetMapping("/allocation")
    public ApiResponse<AllocationResponseDto> allocation() {
        return ApiResponse.ok(analyticsService.getAllocation(SecurityUtils.currentUserId()));
    }

    @GetMapping("/attribution")
    public ApiResponse<AttributionResponseDto> attribution() {
        return ApiResponse.ok(analyticsService.getAttribution(SecurityUtils.currentUserId()));
    }

    @GetMapping("/benchmarks")
    public ApiResponse<BenchmarkComparisonResponseDto> benchmarks(
            @RequestParam(defaultValue = "3M") String period) {
        return ApiResponse.ok(analyticsService.getBenchmarks(SecurityUtils.currentUserId(), period));
    }

    @PostMapping("/snapshots/capture")
    public ApiResponse<SnapshotGenerateResponseDto> captureSnapshot() {
        return ApiResponse.ok(snapshotService.captureSnapshotForUser(SecurityUtils.currentUserId()));
    }
}
