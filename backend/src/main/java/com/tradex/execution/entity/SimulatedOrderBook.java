package com.tradex.execution.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "simulated_order_books",
        uniqueConstraints = @UniqueConstraint(name = "uq_sim_ob_inst_seq", columnNames = {"instrument_id", "snapshot_seq"}))
public class SimulatedOrderBook {

    public static final String SOURCE_SIMULATED_DEPTH = "SIMULATED_DEPTH";

    @Id
    private UUID id;

    @Column(name = "instrument_id", nullable = false)
    private UUID instrumentId;

    @Column(nullable = false, length = 32)
    private String symbol;

    @Column(name = "exchange_code", nullable = false, length = 16)
    private String exchangeCode;

    @Column(name = "snapshot_seq", nullable = false)
    private long snapshotSeq;

    @Column(name = "reference_price", nullable = false, precision = 20, scale = 6)
    private BigDecimal referencePrice;

    @Column(name = "best_bid", nullable = false, precision = 20, scale = 6)
    private BigDecimal bestBid;

    @Column(name = "best_ask", nullable = false, precision = 20, scale = 6)
    private BigDecimal bestAsk;

    @Column(name = "spread_bps", nullable = false, precision = 12, scale = 4)
    private BigDecimal spreadBps;

    @Column(name = "liquidity_tier", nullable = false, length = 16)
    private String liquidityTier;

    @Column(name = "scenario_code", nullable = false, length = 32)
    private String scenarioCode = "NORMAL";

    @Column(nullable = false, length = 32)
    private String source = SOURCE_SIMULATED_DEPTH;

    @Column(name = "snapshot_time", nullable = false)
    private Instant snapshotTime;

    @PrePersist
    public void prePersist() {
        if (id == null) id = UUID.randomUUID();
        if (source == null) source = SOURCE_SIMULATED_DEPTH;
        if (snapshotTime == null) snapshotTime = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getInstrumentId() { return instrumentId; }
    public void setInstrumentId(UUID instrumentId) { this.instrumentId = instrumentId; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getExchangeCode() { return exchangeCode; }
    public void setExchangeCode(String exchangeCode) { this.exchangeCode = exchangeCode; }
    public long getSnapshotSeq() { return snapshotSeq; }
    public void setSnapshotSeq(long snapshotSeq) { this.snapshotSeq = snapshotSeq; }
    public BigDecimal getReferencePrice() { return referencePrice; }
    public void setReferencePrice(BigDecimal referencePrice) { this.referencePrice = referencePrice; }
    public BigDecimal getBestBid() { return bestBid; }
    public void setBestBid(BigDecimal bestBid) { this.bestBid = bestBid; }
    public BigDecimal getBestAsk() { return bestAsk; }
    public void setBestAsk(BigDecimal bestAsk) { this.bestAsk = bestAsk; }
    public BigDecimal getSpreadBps() { return spreadBps; }
    public void setSpreadBps(BigDecimal spreadBps) { this.spreadBps = spreadBps; }
    public String getLiquidityTier() { return liquidityTier; }
    public void setLiquidityTier(String liquidityTier) { this.liquidityTier = liquidityTier; }
    public String getScenarioCode() { return scenarioCode; }
    public void setScenarioCode(String scenarioCode) { this.scenarioCode = scenarioCode; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public Instant getSnapshotTime() { return snapshotTime; }
    public void setSnapshotTime(Instant snapshotTime) { this.snapshotTime = snapshotTime; }
}
