package com.tradex.order.controller;

import com.tradex.auth.security.SecurityUtils;
import com.tradex.common.exception.TradeXException;
import com.tradex.common.response.ApiResponse;
import com.tradex.order.entity.Trade;
import com.tradex.order.repository.TradeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/trades")
public class TradeController {

    private final TradeRepository tradeRepository;

    public TradeController(TradeRepository tradeRepository) {
        this.tradeRepository = tradeRepository;
    }

    @GetMapping
    public ApiResponse<List<Trade>> listTrades() {
        return ApiResponse.ok(tradeRepository.findByUserIdOrderByExecutedAtDesc(SecurityUtils.currentUserId()));
    }

    @GetMapping("/{id}")
    public ApiResponse<Trade> getTrade(@PathVariable UUID id) {
        Trade t = tradeRepository.findByIdAndUserId(id, SecurityUtils.currentUserId())
                .orElseThrow(() -> new TradeXException("Trade not found", HttpStatus.NOT_FOUND));
        return ApiResponse.ok(t);
    }
}
