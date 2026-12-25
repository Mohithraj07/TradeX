package com.tradex.currency.controller;

import com.tradex.common.response.ApiResponse;
import com.tradex.currency.entity.FxRate;
import com.tradex.currency.service.CurrencyConversionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/fx")
public class FxController {

    private final CurrencyConversionService fxService;

    public FxController(CurrencyConversionService fxService) {
        this.fxService = fxService;
    }

    @GetMapping("/rates")
    public ApiResponse<List<FxRate>> rates() {
        return ApiResponse.ok(fxService.getAllRates());
    }
}
