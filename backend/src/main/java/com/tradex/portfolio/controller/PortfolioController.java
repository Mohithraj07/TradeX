package com.tradex.portfolio.controller;

import com.tradex.auth.security.SecurityUtils;
import com.tradex.common.response.ApiResponse;
import com.tradex.portfolio.service.PortfolioService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/portfolio")
public class PortfolioController {

    private final PortfolioService portfolioService;

    public PortfolioController(PortfolioService portfolioService) {
        this.portfolioService = portfolioService;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> summary() {
        return ApiResponse.ok(portfolioService.getPortfolioSummary(SecurityUtils.currentUserId()));
    }

    @GetMapping("/holdings")
    public ApiResponse<List<Map<String, Object>>> holdings() {
        return ApiResponse.ok(portfolioService.getHoldingsView(SecurityUtils.currentUserId()));
    }

    @GetMapping("/positions")
    public ApiResponse<List<Map<String, Object>>> positions() {
        return ApiResponse.ok(portfolioService.getHoldingsView(SecurityUtils.currentUserId()));
    }
}
