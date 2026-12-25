package com.tradex.order.dto;

import java.math.BigDecimal;

public record ModifyOrderRequest(
        BigDecimal quantity,
        BigDecimal limitPrice,
        BigDecimal triggerPrice
) {}
