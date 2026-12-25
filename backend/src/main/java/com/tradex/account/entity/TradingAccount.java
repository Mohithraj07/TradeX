package com.tradex.account.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "trading_accounts")
public class TradingAccount {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "account_number", nullable = false, unique = true, length = 32)
    private String accountNumber;

    @Column(name = "account_name", nullable = false, length = 120)
    private String accountName = "Primary Paper Account";

    @Column(name = "account_type", nullable = false, length = 24)
    private String accountType = "PAPER";

    @Column(name = "base_currency", nullable = false, length = 10)
    private String baseCurrency = "INR";

    @Column(name = "initial_capital", nullable = false, precision = 20, scale = 4)
    private BigDecimal initialCapital = new BigDecimal("5000000.0000");

    @Column(name = "available_balance", nullable = false, precision = 20, scale = 4)
    private BigDecimal availableBalance = new BigDecimal("5000000.0000");

    @Column(name = "reserved_balance", nullable = false, precision = 20, scale = 4)
    private BigDecimal reservedBalance = BigDecimal.ZERO;

    @Column(name = "realized_pnl", nullable = false, precision = 20, scale = 4)
    private BigDecimal realizedPnl = BigDecimal.ZERO;

    @Column(name = "leverage_enabled", nullable = false)
    private boolean leverageEnabled = false;

    @Column(name = "margin_enabled", nullable = false)
    private boolean marginEnabled = false;

    @Column(name = "short_sell_enabled", nullable = false)
    private boolean shortSellEnabled = false;

    @Column(name = "derivatives_enabled", nullable = false)
    private boolean derivativesEnabled = false;

    @Column(nullable = false, length = 24)
    private String status = "ACTIVE";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    public void prePersist() {
        if (id == null) id = UUID.randomUUID();
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }
    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }
    public String getAccountType() { return accountType; }
    public void setAccountType(String accountType) { this.accountType = accountType; }
    public String getBaseCurrency() { return baseCurrency; }
    public void setBaseCurrency(String baseCurrency) { this.baseCurrency = baseCurrency; }
    public BigDecimal getInitialCapital() { return initialCapital; }
    public void setInitialCapital(BigDecimal initialCapital) { this.initialCapital = initialCapital; }
    public BigDecimal getAvailableBalance() { return availableBalance; }
    public void setAvailableBalance(BigDecimal availableBalance) { this.availableBalance = availableBalance; }
    public BigDecimal getReservedBalance() { return reservedBalance; }
    public void setReservedBalance(BigDecimal reservedBalance) { this.reservedBalance = reservedBalance; }
    public BigDecimal getRealizedPnl() { return realizedPnl; }
    public void setRealizedPnl(BigDecimal realizedPnl) { this.realizedPnl = realizedPnl; }
    public boolean isLeverageEnabled() { return leverageEnabled; }
    public void setLeverageEnabled(boolean leverageEnabled) { this.leverageEnabled = leverageEnabled; }
    public boolean isMarginEnabled() { return marginEnabled; }
    public void setMarginEnabled(boolean marginEnabled) { this.marginEnabled = marginEnabled; }
    public boolean isShortSellEnabled() { return shortSellEnabled; }
    public void setShortSellEnabled(boolean shortSellEnabled) { this.shortSellEnabled = shortSellEnabled; }
    public boolean isDerivativesEnabled() { return derivativesEnabled; }
    public void setDerivativesEnabled(boolean derivativesEnabled) { this.derivativesEnabled = derivativesEnabled; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
