package com.tradex.alert.controller;

import com.tradex.alert.entity.AlertEvent;
import com.tradex.alert.entity.PriceAlert;
import com.tradex.alert.service.AlertEngineService;
import com.tradex.alert.service.AlertEngineService.CreateAlertRequest;
import com.tradex.alert.service.AlertEngineService.UpdateAlertRequest;
import com.tradex.auth.security.SecurityUtils;
import com.tradex.common.response.ApiResponse;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/alerts")
public class AlertController {

    private final AlertEngineService alertService;

    public AlertController(AlertEngineService alertService) {
        this.alertService = alertService;
    }

    @GetMapping
    public ApiResponse<List<PriceAlert>> list() {
        return ApiResponse.ok(alertService.listAlerts(SecurityUtils.currentUserId()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PriceAlert> create(@RequestBody CreateAlertRequest req) {
        return ApiResponse.ok("Alert created", alertService.createAlert(SecurityUtils.currentUserId(), req));
    }

    @GetMapping("/{id}")
    public ApiResponse<PriceAlert> get(@PathVariable UUID id) {
        return ApiResponse.ok(alertService.getAlert(SecurityUtils.currentUserId(), id));
    }

    @PatchMapping("/{id}")
    public ApiResponse<PriceAlert> update(@PathVariable UUID id, @RequestBody UpdateAlertRequest req) {
        return ApiResponse.ok("Alert updated", alertService.updateAlert(SecurityUtils.currentUserId(), id, req));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        alertService.deleteAlert(SecurityUtils.currentUserId(), id);
        return ApiResponse.ok("Alert deleted", null);
    }

    @GetMapping("/history")
    public ApiResponse<Page<AlertEvent>> history(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(alertService.getHistory(SecurityUtils.currentUserId(), page, size));
    }
}
