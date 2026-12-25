package com.tradex.account.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record AccountResetRequest(
        @NotNull(message = "New initial capital is required")
        @DecimalMin(value = "10000.00", message = "Initial capital must be at least 10,000")
        BigDecimal newCapital,
        boolean confirmed,
        String reason
) {}
