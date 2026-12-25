package com.tradex.order.dto;

import com.tradex.common.enums.OrderSide;
import com.tradex.common.enums.OrderType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record PlaceOrderRequest(
        @NotBlank(message = "Symbol is required")
        String symbol,

        @NotBlank(message = "Exchange code is required")
        String exchangeCode,

        @NotNull(message = "Side (BUY/SELL) is required")
        OrderSide side,

        @NotNull(message = "Order type is required")
        OrderType orderType,

        @NotNull(message = "Quantity is required")
        @DecimalMin(value = "0.00000001", message = "Quantity must be greater than zero")
        BigDecimal quantity,

        BigDecimal limitPrice,
        BigDecimal triggerPrice,
        String validity,
        String idempotencyKey
) {}
