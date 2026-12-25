package com.tradex.portfolio.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "holdings")
public class Holding {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "instrument_id", nullable = false)
    private UUID instrumentId;

    @Column(nullable = false, length = 32)
    private String symbol;

    @Column(name = "exchange_code", nullable = false, length = 16)
    private String exchangeCode;

    @Column(nullable = false, length = 10)
    private String currency;

    @Column(nullable = false, precision = 20, scale = 8)
    private BigDecimal quantity = BigDecimal.ZERO;

    @Column(name = "reserved_quantity", nullable = false, precision = 20, scale = 8)
    private BigDecimal reservedQuantity = BigDecimal.ZERO;

    @Column(name = "avg_buy_price", nullable = false, precision = 20, scale = 6)
    private BigDecimal avgBuyPrice = BigDecimal.ZERO;

    @Column(name = "avg_buy_fx_rate", nullable = false, precision = 20, scale = 8)
    private BigDecimal avgBuyFxRate = BigDecimal.ONE;

    @Column(name = "invested_amount", nullable = false, precision = 20, scale = 4)
    private BigDecimal investedAmount = BigDecimal.ZERO;

    @Column(name = "invested_amount_inr", nullable = false, precision = 20, scale = 4)
    private BigDecimal investedAmountInr = BigDecimal.ZERO;

    @Column(name = "realized_pnl_inr", nullable = false, precision = 20, scale = 4)
    private BigDecimal realizedPnlInr = BigDecimal.ZERO;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    public void touch() {
        if (id == null) id = UUID.randomUUID();
        updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public UUID getAccountId() { return accountId; }
    public void setAccountId(UUID accountId) { this.accountId = accountId; }
    public UUID getInstrumentId() { return instrumentId; }
    public void setInstrumentId(UUID instrumentId) { this.instrumentId = instrumentId; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getExchangeCode() { return exchangeCode; }
    public void setExchangeCode(String exchangeCode) { this.exchangeCode = exchangeCode; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getReservedQuantity() { return reservedQuantity; }
    public void setReservedQuantity(BigDecimal reservedQuantity) { this.reservedQuantity = reservedQuantity; }
    public BigDecimal getAvgBuyPrice() { return avgBuyPrice; }
    public void setAvgBuyPrice(BigDecimal avgBuyPrice) { this.avgBuyPrice = avgBuyPrice; }
    public BigDecimal getAvgBuyFxRate() { return avgBuyFxRate; }
    public void setAvgBuyFxRate(BigDecimal avgBuyFxRate) { this.avgBuyFxRate = avgBuyFxRate; }
    public BigDecimal getInvestedAmount() { return investedAmount; }
    public void setInvestedAmount(BigDecimal investedAmount) { this.investedAmount = investedAmount; }
    public BigDecimal getInvestedAmountInr() { return investedAmountInr; }
    public void setInvestedAmountInr(BigDecimal investedAmountInr) { this.investedAmountInr = investedAmountInr; }
    public BigDecimal getRealizedPnlInr() { return realizedPnlInr; }
    public void setRealizedPnlInr(BigDecimal realizedPnlInr) { this.realizedPnlInr = realizedPnlInr; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
