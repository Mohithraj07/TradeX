package com.tradex.order.controller;

import com.tradex.auth.security.SecurityUtils;
import com.tradex.common.exception.TradeXException;
import com.tradex.common.response.ApiResponse;
import com.tradex.execution.dto.OrderExecutionSummaryDto;
import com.tradex.execution.dto.OrderFillDto;
import com.tradex.execution.engine.ExecutionEngineService;
import com.tradex.order.dto.ModifyOrderRequest;
import com.tradex.order.dto.PlaceOrderRequest;
import com.tradex.order.entity.Order;
import com.tradex.order.entity.OrderEvent;
import com.tradex.order.repository.OrderEventRepository;
import com.tradex.order.repository.OrderRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final ExecutionEngineService executionEngine;
    private final OrderRepository orderRepository;
    private final OrderEventRepository orderEventRepository;

    public OrderController(
            ExecutionEngineService executionEngine,
            OrderRepository orderRepository,
            OrderEventRepository orderEventRepository) {
        this.executionEngine = executionEngine;
        this.orderRepository = orderRepository;
        this.orderEventRepository = orderEventRepository;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Order>> placeOrder(
            @Valid @RequestBody PlaceOrderRequest req,
            @RequestParam(required = false) String scenario) {
        Order order = executionEngine.placeOrder(SecurityUtils.currentUserId(), req, scenario);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Order " + order.getStatus().name(), order));
    }

    @GetMapping
    public ApiResponse<List<Order>> listOrders() {
        return ApiResponse.ok(orderRepository.findByUserIdOrderByCreatedAtDesc(SecurityUtils.currentUserId()));
    }

    @GetMapping("/{id}")
    public ApiResponse<Order> getOrder(@PathVariable UUID id) {
        Order o = orderRepository.findByIdAndUserId(id, SecurityUtils.currentUserId())
                .orElseThrow(() -> new TradeXException("Order not found", HttpStatus.NOT_FOUND));
        return ApiResponse.ok(o);
    }

    @GetMapping("/{id}/events")
    public ApiResponse<List<OrderEvent>> getOrderEvents(@PathVariable UUID id) {
        orderRepository.findByIdAndUserId(id, SecurityUtils.currentUserId())
                .orElseThrow(() -> new TradeXException("Order not found", HttpStatus.NOT_FOUND));
        return ApiResponse.ok(orderEventRepository.findByOrderIdOrderByCreatedAtAsc(id));
    }

    @GetMapping("/{id}/fills")
    public ApiResponse<List<OrderFillDto>> getOrderFills(@PathVariable UUID id) {
        return ApiResponse.ok(executionEngine.getOrderFills(SecurityUtils.currentUserId(), id));
    }

    @GetMapping("/{id}/execution-summary")
    public ApiResponse<OrderExecutionSummaryDto> getExecutionSummary(@PathVariable UUID id) {
        return ApiResponse.ok(executionEngine.getExecutionSummary(SecurityUtils.currentUserId(), id));
    }

    @PutMapping("/{id}/modify")
    public ApiResponse<Order> modifyOrder(@PathVariable UUID id, @RequestBody ModifyOrderRequest req) {
        return ApiResponse.ok("Order modified",
                executionEngine.modifyOrder(SecurityUtils.currentUserId(), id, req));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<Order> cancelOrder(@PathVariable UUID id) {
        return ApiResponse.ok("Order cancelled",
                executionEngine.cancelOrder(SecurityUtils.currentUserId(), id));
    }
}
