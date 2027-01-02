package com.tradex.analytics.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(
    name = "daily_snapshots",
    uniqueConstraints = @UniqueConstraint(columnNames = {"account_id", "snapshot_date"})
)
public class DailySnapshot {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "snapshot_date", nullable = false)
    private LocalDate snapshotDate;

    @Column(name = "total_equity", nullable = false, precision = 20, scale = 4)
    private BigDecimal totalEquity;

    @Column(name = "cash_balance", nullable = false, precision = 20, scale = 4)
    private BigDecimal cashBalance;

    @Column(name = "reserved_cash", nullable = false, precision = 20, scale = 4)
    private BigDecimal reservedCash = BigDecimal.ZERO;

    @Column(name = "invested_value", nullable = false, precision = 20, scale = 4)
    private BigDecimal investedValue;

    @Column(name = "holdings_value", nullable = false, precision = 20, scale = 4)
    private BigDecimal holdingsValue = BigDecimal.ZERO;

    @Column(name = "unrealized_pnl", nullable = false, precision = 20, scale = 4)
    private BigDecimal unrealizedPnl;

    @Column(name = "realized_pnl", nullable = false, precision = 20, scale = 4)
    private BigDecimal realizedPnl;

    @Column(name = "total_pnl", nullable = false, precision = 20, scale = 4)
    private BigDecimal totalPnl = BigDecimal.ZERO;

    @Column(name = "net_cashflow_inr", nullable = false, precision = 20, scale = 4)
    private BigDecimal netCashflowInr = BigDecimal.ZERO;

    @Column(name = "daily_return_pct", precision = 12, scale = 6)
    private BigDecimal dailyReturnPct;

    @Column(name = "valuation_source", nullable = false, length = 64)
    private String valuationSource = "LIVE_MIXED";

    @Column(name = "is_reconstructed", nullable = false)
    private boolean reconstructed = false;

    @Column(name = "missing_price_count", nullable = false)
    private int missingPriceCount = 0;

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
    public UUID getAccountId() { return accountId; }
    public void setAccountId(UUID accountId) { this.accountId = accountId; }
    public LocalDate getSnapshotDate() { return snapshotDate; }
    public void setSnapshotDate(LocalDate snapshotDate) { this.snapshotDate = snapshotDate; }
    public BigDecimal getTotalEquity() { return totalEquity; }
    public void setTotalEquity(BigDecimal totalEquity) { this.totalEquity = totalEquity; }
    public BigDecimal getCashBalance() { return cashBalance; }
    public void setCashBalance(BigDecimal cashBalance) { this.cashBalance = cashBalance; }
    public BigDecimal getReservedCash() { return reservedCash; }
    public void setReservedCash(BigDecimal reservedCash) { this.reservedCash = reservedCash; }
    public BigDecimal getInvestedValue() { return investedValue; }
    public void setInvestedValue(BigDecimal investedValue) { this.investedValue = investedValue; }
    public BigDecimal getHoldingsValue() { return holdingsValue; }
    public void setHoldingsValue(BigDecimal holdingsValue) { this.holdingsValue = holdingsValue; }
    public BigDecimal getUnrealizedPnl() { return unrealizedPnl; }
    public void setUnrealizedPnl(BigDecimal unrealizedPnl) { this.unrealizedPnl = unrealizedPnl; }
    public BigDecimal getRealizedPnl() { return realizedPnl; }
    public void setRealizedPnl(BigDecimal realizedPnl) { this.realizedPnl = realizedPnl; }
    public BigDecimal getTotalPnl() { return totalPnl; }
    public void setTotalPnl(BigDecimal totalPnl) { this.totalPnl = totalPnl; }
    public BigDecimal getNetCashflowInr() { return netCashflowInr; }
    public void setNetCashflowInr(BigDecimal netCashflowInr) { this.netCashflowInr = netCashflowInr; }
    public BigDecimal getDailyReturnPct() { return dailyReturnPct; }
    public void setDailyReturnPct(BigDecimal dailyReturnPct) { this.dailyReturnPct = dailyReturnPct; }
    public String getValuationSource() { return valuationSource; }
    public void setValuationSource(String valuationSource) { this.valuationSource = valuationSource; }
    public boolean isReconstructed() { return reconstructed; }
    public void setReconstructed(boolean reconstructed) { this.reconstructed = reconstructed; }
    public int getMissingPriceCount() { return missingPriceCount; }
    public void setMissingPriceCount(int missingPriceCount) { this.missingPriceCount = missingPriceCount; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
