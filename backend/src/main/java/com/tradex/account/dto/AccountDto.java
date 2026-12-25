package com.tradex.account.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AccountDto(
        UUID id,
        String accountNumber,
        String accountName,
        String accountType,
        String baseCurrency,
        BigDecimal initialCapital,
        BigDecimal availableBalance,
        BigDecimal reservedBalance,
        BigDecimal realizedPnl,
        boolean leverageEnabled,
        boolean marginEnabled,
        boolean shortSellEnabled,
        boolean derivativesEnabled,
        String status,
        Instant createdAt,
        Instant updatedAt
) {}
