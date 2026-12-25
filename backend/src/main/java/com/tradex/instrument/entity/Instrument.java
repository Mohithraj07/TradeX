package com.tradex.instrument.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "instruments")
public class Instrument {

    @Id
    private UUID id;

    @Column(nullable = false, length = 32)
    private String symbol;

    @Column(name = "display_name", nullable = false, length = 160)
    private String displayName;

    @Column(name = "exchange_code", nullable = false, length = 16)
    private String exchangeCode;

    @Column(name = "asset_class_code", nullable = false, length = 32)
    private String assetClassCode;

    @Column(nullable = false, length = 10)
    private String currency;

    @Column(length = 80)
    private String sector;

    @Column(length = 120)
    private String industry;

    @Column(length = 32)
    private String isin;

    @Column(name = "lot_size", nullable = false)
    private int lotSize = 1;

    @Column(name = "tick_size", nullable = false, precision = 12, scale = 6)
    private BigDecimal tickSize = new BigDecimal("0.05");

    @Column(name = "min_quantity", nullable = false, precision = 20, scale = 8)
    private BigDecimal minQuantity = BigDecimal.ONE;

    @Column(name = "decimal_precision", nullable = false)
    private int decimalPrecision = 2;

    @Column(name = "is_index", nullable = false)
    private boolean index = false;

    @Column(nullable = false)
    private boolean tradable = true;

    @Column(name = "trading_status", nullable = false, length = 24)
    private String tradingStatus = "ACTIVE";

    @Column(name = "reference_price", nullable = false, precision = 20, scale = 6)
    private BigDecimal referencePrice = BigDecimal.ZERO;

    @Column(name = "previous_close", nullable = false, precision = 20, scale = 6)
    private BigDecimal previousClose = BigDecimal.ZERO;

    @Column(name = "market_cap_usd", precision = 24, scale = 2)
    private BigDecimal marketCapUsd;

    @Column(name = "data_provider", nullable = false, length = 64)
    private String dataProvider = "SIMULATED";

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
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getExchangeCode() { return exchangeCode; }
    public void setExchangeCode(String exchangeCode) { this.exchangeCode = exchangeCode; }
    public String getAssetClassCode() { return assetClassCode; }
    public void setAssetClassCode(String assetClassCode) { this.assetClassCode = assetClassCode; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getSector() { return sector; }
    public void setSector(String sector) { this.sector = sector; }
    public String getIndustry() { return industry; }
    public void setIndustry(String industry) { this.industry = industry; }
    public String getIsin() { return isin; }
    public void setIsin(String isin) { this.isin = isin; }
    public int getLotSize() { return lotSize; }
    public void setLotSize(int lotSize) { this.lotSize = lotSize; }
    public BigDecimal getTickSize() { return tickSize; }
    public void setTickSize(BigDecimal tickSize) { this.tickSize = tickSize; }
    public BigDecimal getMinQuantity() { return minQuantity; }
    public void setMinQuantity(BigDecimal minQuantity) { this.minQuantity = minQuantity; }
    public int getDecimalPrecision() { return decimalPrecision; }
    public void setDecimalPrecision(int decimalPrecision) { this.decimalPrecision = decimalPrecision; }
    public boolean isIndex() { return index; }
    public void setIndex(boolean index) { this.index = index; }
    public boolean isTradable() { return tradable; }
    public void setTradable(boolean tradable) { this.tradable = tradable; }
    public String getTradingStatus() { return tradingStatus; }
    public void setTradingStatus(String tradingStatus) { this.tradingStatus = tradingStatus; }
    public BigDecimal getReferencePrice() { return referencePrice; }
    public void setReferencePrice(BigDecimal referencePrice) { this.referencePrice = referencePrice; }
    public BigDecimal getPreviousClose() { return previousClose; }
    public void setPreviousClose(BigDecimal previousClose) { this.previousClose = previousClose; }
    public BigDecimal getMarketCapUsd() { return marketCapUsd; }
    public void setMarketCapUsd(BigDecimal marketCapUsd) { this.marketCapUsd = marketCapUsd; }
    public String getDataProvider() { return dataProvider; }
    public void setDataProvider(String dataProvider) { this.dataProvider = dataProvider; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
