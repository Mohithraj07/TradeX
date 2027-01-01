package com.tradex.risk.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "risk_limits")
public class RiskLimit {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "account_id", nullable = false, unique = true)
    private UUID accountId;

    @Column(name = "max_order_value_inr", nullable = false, precision = 20, scale = 4)
    private BigDecimal maxOrderValueInr = new BigDecimal("1000000.0000");

    @Column(name = "max_position_value_inr", nullable = false, precision = 20, scale = 4)
    private BigDecimal maxPositionValueInr = new BigDecimal("2000000.0000");

    @Column(name = "max_daily_loss_inr", nullable = false, precision = 20, scale = 4)
    private BigDecimal maxDailyLossInr = new BigDecimal("250000.0000");

    @Column(name = "max_portfolio_exposure_pct", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxPortfolioExposurePct = new BigDecimal("95.00");

    @Column(name = "max_order_quantity", precision = 20, scale = 8)
    private BigDecimal maxOrderQuantity;

    @Column(name = "max_open_positions")
    private Integer maxOpenPositions;

    @Column(name = "enforce_limits", nullable = false)
    private boolean enforceLimits = true;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    public void touch() {
        if (id == null) id = UUID.randomUUID();
        updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public UUID getAccountId() { return accountId; }
    public void setAccountId(UUID accountId) { this.accountId = accountId; }
    public BigDecimal getMaxOrderValueInr() { return maxOrderValueInr; }
    public void setMaxOrderValueInr(BigDecimal maxOrderValueInr) { this.maxOrderValueInr = maxOrderValueInr; }
    public BigDecimal getMaxPositionValueInr() { return maxPositionValueInr; }
    public void setMaxPositionValueInr(BigDecimal maxPositionValueInr) { this.maxPositionValueInr = maxPositionValueInr; }
    public BigDecimal getMaxDailyLossInr() { return maxDailyLossInr; }
    public void setMaxDailyLossInr(BigDecimal maxDailyLossInr) { this.maxDailyLossInr = maxDailyLossInr; }
    public BigDecimal getMaxPortfolioExposurePct() { return maxPortfolioExposurePct; }
    public void setMaxPortfolioExposurePct(BigDecimal maxPortfolioExposurePct) { this.maxPortfolioExposurePct = maxPortfolioExposurePct; }
    public BigDecimal getMaxOrderQuantity() { return maxOrderQuantity; }
    public void setMaxOrderQuantity(BigDecimal maxOrderQuantity) { this.maxOrderQuantity = maxOrderQuantity; }
    public Integer getMaxOpenPositions() { return maxOpenPositions; }
    public void setMaxOpenPositions(Integer maxOpenPositions) { this.maxOpenPositions = maxOpenPositions; }
    public boolean isEnforceLimits() { return enforceLimits; }
    public void setEnforceLimits(boolean enforceLimits) { this.enforceLimits = enforceLimits; }
    public Instant getUpdatedAt() { return updatedAt; }
}
