package com.tradex.execution.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "order_fills",
        uniqueConstraints = @UniqueConstraint(name = "uq_order_fill_seq", columnNames = {"order_id", "fill_seq"}))
public class OrderFill {

    @Id
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "trade_id")
    private UUID tradeId;

    @Column(name = "order_book_id")
    private UUID orderBookId;

    @Column(name = "fill_seq", nullable = false)
    private int fillSeq;

    @Column(nullable = false, precision = 20, scale = 8)
    private BigDecimal quantity;

    @Column(name = "reference_price", nullable = false, precision = 20, scale = 6)
    private BigDecimal referencePrice;

    @Column(name = "executable_price", nullable = false, precision = 20, scale = 6)
    private BigDecimal executablePrice;

    @Column(name = "execution_price", nullable = false, precision = 20, scale = 6)
    private BigDecimal executionPrice;

    @Column(name = "liquidity_flag", nullable = false, length = 16)
    private String liquidityFlag = "TAKER";

    @Column(name = "spread_bps", nullable = false, precision = 12, scale = 4)
    private BigDecimal spreadBps = BigDecimal.ZERO;

    @Column(name = "slippage_bps", nullable = false, precision = 12, scale = 4)
    private BigDecimal slippageBps = BigDecimal.ZERO;

    @Column(name = "market_impact_bps", nullable = false, precision = 12, scale = 4)
    private BigDecimal marketImpactBps = BigDecimal.ZERO;

    @Column(name = "charges_inr", nullable = false, precision = 20, scale = 4)
    private BigDecimal chargesInr = BigDecimal.ZERO;

    @Column(name = "realized_pnl_inr", nullable = false, precision = 20, scale = 4)
    private BigDecimal realizedPnlInr = BigDecimal.ZERO;

    @Column(name = "scenario_code", nullable = false, length = 32)
    private String scenarioCode = "NORMAL";

    @Column(nullable = false, length = 32)
    private String source = SimulatedOrderBook.SOURCE_SIMULATED_DEPTH;

    @Column(name = "executed_at", nullable = false)
    private Instant executedAt;

    @PrePersist
    public void prePersist() {
        if (id == null) id = UUID.randomUUID();
        if (executedAt == null) executedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrderId() { return orderId; }
    public void setOrderId(UUID orderId) { this.orderId = orderId; }
    public UUID getTradeId() { return tradeId; }
    public void setTradeId(UUID tradeId) { this.tradeId = tradeId; }
    public UUID getOrderBookId() { return orderBookId; }
    public void setOrderBookId(UUID orderBookId) { this.orderBookId = orderBookId; }
    public int getFillSeq() { return fillSeq; }
    public void setFillSeq(int fillSeq) { this.fillSeq = fillSeq; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getReferencePrice() { return referencePrice; }
    public void setReferencePrice(BigDecimal referencePrice) { this.referencePrice = referencePrice; }
    public BigDecimal getExecutablePrice() { return executablePrice; }
    public void setExecutablePrice(BigDecimal executablePrice) { this.executablePrice = executablePrice; }
    public BigDecimal getExecutionPrice() { return executionPrice; }
    public void setExecutionPrice(BigDecimal executionPrice) { this.executionPrice = executionPrice; }
    public String getLiquidityFlag() { return liquidityFlag; }
    public void setLiquidityFlag(String liquidityFlag) { this.liquidityFlag = liquidityFlag; }
    public BigDecimal getSpreadBps() { return spreadBps; }
    public void setSpreadBps(BigDecimal spreadBps) { this.spreadBps = spreadBps; }
    public BigDecimal getSlippageBps() { return slippageBps; }
    public void setSlippageBps(BigDecimal slippageBps) { this.slippageBps = slippageBps; }
    public BigDecimal getMarketImpactBps() { return marketImpactBps; }
    public void setMarketImpactBps(BigDecimal marketImpactBps) { this.marketImpactBps = marketImpactBps; }
    public BigDecimal getChargesInr() { return chargesInr; }
    public void setChargesInr(BigDecimal chargesInr) { this.chargesInr = chargesInr; }
    public BigDecimal getRealizedPnlInr() { return realizedPnlInr; }
    public void setRealizedPnlInr(BigDecimal realizedPnlInr) { this.realizedPnlInr = realizedPnlInr; }
    public String getScenarioCode() { return scenarioCode; }
    public void setScenarioCode(String scenarioCode) { this.scenarioCode = scenarioCode; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public Instant getExecutedAt() { return executedAt; }
    public void setExecutedAt(Instant executedAt) { this.executedAt = executedAt; }
}
