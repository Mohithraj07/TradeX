package com.tradex.backtesting.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "simulation_sessions")
public class SimulationSession {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 140)
    private String name;

    @Column(name = "instrument_id", nullable = false)
    private UUID instrumentId;

    @Column(nullable = false, length = 32)
    private String symbol;

    @Column(nullable = false, length = 10)
    private String timeframe = "1D";

    @Column(name = "starting_capital", nullable = false, precision = 20, scale = 4)
    private BigDecimal startingCapital = new BigDecimal("1000000.0000");

    @Column(name = "cash_balance", nullable = false, precision = 20, scale = 4)
    private BigDecimal cashBalance = new BigDecimal("1000000.0000");

    @Column(name = "position_qty", nullable = false, precision = 20, scale = 8)
    private BigDecimal positionQty = BigDecimal.ZERO;

    @Column(name = "avg_entry_price", nullable = false, precision = 20, scale = 6)
    private BigDecimal avgEntryPrice = BigDecimal.ZERO;

    @Column(name = "current_bar_index", nullable = false)
    private int currentBarIndex = 20;

    @Column(name = "realized_pnl", nullable = false, precision = 20, scale = 4)
    private BigDecimal realizedPnl = BigDecimal.ZERO;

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
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public UUID getInstrumentId() { return instrumentId; }
    public void setInstrumentId(UUID instrumentId) { this.instrumentId = instrumentId; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getTimeframe() { return timeframe; }
    public void setTimeframe(String timeframe) { this.timeframe = timeframe; }
    public BigDecimal getStartingCapital() { return startingCapital; }
    public void setStartingCapital(BigDecimal startingCapital) { this.startingCapital = startingCapital; }
    public BigDecimal getCashBalance() { return cashBalance; }
    public void setCashBalance(BigDecimal cashBalance) { this.cashBalance = cashBalance; }
    public BigDecimal getPositionQty() { return positionQty; }
    public void setPositionQty(BigDecimal positionQty) { this.positionQty = positionQty; }
    public BigDecimal getAvgEntryPrice() { return avgEntryPrice; }
    public void setAvgEntryPrice(BigDecimal avgEntryPrice) { this.avgEntryPrice = avgEntryPrice; }
    public int getCurrentBarIndex() { return currentBarIndex; }
    public void setCurrentBarIndex(int currentBarIndex) { this.currentBarIndex = currentBarIndex; }
    public BigDecimal getRealizedPnl() { return realizedPnl; }
    public void setRealizedPnl(BigDecimal realizedPnl) { this.realizedPnl = realizedPnl; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
