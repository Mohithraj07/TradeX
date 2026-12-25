package com.tradex.market.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "market_quotes")
public class MarketQuote {

    @Id
    private UUID id;

    @Column(name = "instrument_id", nullable = false, unique = true)
    private UUID instrumentId;

    @Column(nullable = false, length = 32)
    private String symbol;

    @Column(name = "exchange_code", nullable = false, length = 16)
    private String exchangeCode;

    @Column(name = "last_price", nullable = false, precision = 20, scale = 6)
    private BigDecimal lastPrice;

    @Column(name = "previous_close", nullable = false, precision = 20, scale = 6)
    private BigDecimal previousClose;

    @Column(name = "day_open", precision = 20, scale = 6)
    private BigDecimal dayOpen;

    @Column(name = "day_high", precision = 20, scale = 6)
    private BigDecimal dayHigh;

    @Column(name = "day_low", precision = 20, scale = 6)
    private BigDecimal dayLow;

    @Column(name = "change_amount", nullable = false, precision = 20, scale = 6)
    private BigDecimal changeAmount = BigDecimal.ZERO;

    @Column(name = "change_percent", nullable = false, precision = 12, scale = 4)
    private BigDecimal changePercent = BigDecimal.ZERO;

    @Column(nullable = false, precision = 24, scale = 4)
    private BigDecimal volume = BigDecimal.ZERO;

    @Column(name = "bid_price", precision = 20, scale = 6)
    private BigDecimal bidPrice;

    @Column(name = "ask_price", precision = 20, scale = 6)
    private BigDecimal askPrice;

    @Column(name = "bid_qty", precision = 20, scale = 4)
    private BigDecimal bidQty;

    @Column(name = "ask_qty", precision = 20, scale = 4)
    private BigDecimal askQty;

    @Column(nullable = false, length = 24)
    private String freshness = "SIMULATED";

    @Column(nullable = false, length = 64)
    private String source = "SIMULATED";

    @Column(name = "quote_timestamp", nullable = false)
    private Instant quoteTimestamp;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    public void touch() {
        if (id == null) id = UUID.randomUUID();
        Instant now = Instant.now();
        if (quoteTimestamp == null) quoteTimestamp = now;
        updatedAt = now;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getInstrumentId() { return instrumentId; }
    public void setInstrumentId(UUID instrumentId) { this.instrumentId = instrumentId; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getExchangeCode() { return exchangeCode; }
    public void setExchangeCode(String exchangeCode) { this.exchangeCode = exchangeCode; }
    public BigDecimal getLastPrice() { return lastPrice; }
    public void setLastPrice(BigDecimal lastPrice) { this.lastPrice = lastPrice; }
    public BigDecimal getPreviousClose() { return previousClose; }
    public void setPreviousClose(BigDecimal previousClose) { this.previousClose = previousClose; }
    public BigDecimal getDayOpen() { return dayOpen; }
    public void setDayOpen(BigDecimal dayOpen) { this.dayOpen = dayOpen; }
    public BigDecimal getDayHigh() { return dayHigh; }
    public void setDayHigh(BigDecimal dayHigh) { this.dayHigh = dayHigh; }
    public BigDecimal getDayLow() { return dayLow; }
    public void setDayLow(BigDecimal dayLow) { this.dayLow = dayLow; }
    public BigDecimal getChangeAmount() { return changeAmount; }
    public void setChangeAmount(BigDecimal changeAmount) { this.changeAmount = changeAmount; }
    public BigDecimal getChangePercent() { return changePercent; }
    public void setChangePercent(BigDecimal changePercent) { this.changePercent = changePercent; }
    public BigDecimal getVolume() { return volume; }
    public void setVolume(BigDecimal volume) { this.volume = volume; }
    public BigDecimal getBidPrice() { return bidPrice; }
    public void setBidPrice(BigDecimal bidPrice) { this.bidPrice = bidPrice; }
    public BigDecimal getAskPrice() { return askPrice; }
    public void setAskPrice(BigDecimal askPrice) { this.askPrice = askPrice; }
    public BigDecimal getBidQty() { return bidQty; }
    public void setBidQty(BigDecimal bidQty) { this.bidQty = bidQty; }
    public BigDecimal getAskQty() { return askQty; }
    public void setAskQty(BigDecimal askQty) { this.askQty = askQty; }
    public String getFreshness() { return freshness; }
    public void setFreshness(String freshness) { this.freshness = freshness; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public Instant getQuoteTimestamp() { return quoteTimestamp; }
    public void setQuoteTimestamp(Instant quoteTimestamp) { this.quoteTimestamp = quoteTimestamp; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
