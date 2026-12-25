package com.tradex.order.entity;

import com.tradex.common.enums.OrderSide;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "trades")
public class Trade {

    @Id
    private UUID id;

    @Column(name = "trade_number", nullable = false, unique = true, length = 40)
    private String tradeNumber;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private OrderSide side;

    @Column(nullable = false, precision = 20, scale = 8)
    private BigDecimal quantity;

    @Column(nullable = false, precision = 20, scale = 6)
    private BigDecimal price;

    @Column(nullable = false, length = 10)
    private String currency;

    @Column(name = "fx_rate_to_inr", nullable = false, precision = 20, scale = 8)
    private BigDecimal fxRateToInr = BigDecimal.ONE;

    @Column(name = "gross_value", nullable = false, precision = 20, scale = 4)
    private BigDecimal grossValue;

    @Column(name = "gross_value_inr", nullable = false, precision = 20, scale = 4)
    private BigDecimal grossValueInr;

    @Column(nullable = false, precision = 20, scale = 4)
    private BigDecimal brokerage = BigDecimal.ZERO;

    @Column(name = "taxes_and_fees", nullable = false, precision = 20, scale = 4)
    private BigDecimal taxesAndFees = BigDecimal.ZERO;

    @Column(name = "total_charges_inr", nullable = false, precision = 20, scale = 4)
    private BigDecimal totalChargesInr = BigDecimal.ZERO;

    @Column(name = "realized_pnl_inr", nullable = false, precision = 20, scale = 4)
    private BigDecimal realizedPnlInr = BigDecimal.ZERO;

    @Column(name = "slippage_amount", nullable = false, precision = 20, scale = 6)
    private BigDecimal slippageAmount = BigDecimal.ZERO;

    @Column(name = "execution_mode", nullable = false, length = 24)
    private String executionMode = "SIMULATED";

    @Column(name = "executed_at", nullable = false)
    private Instant executedAt;

    @PrePersist
    public void prePersist() {
        if (id == null) id = UUID.randomUUID();
        if (executedAt == null) executedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getTradeNumber() { return tradeNumber; }
    public void setTradeNumber(String tradeNumber) { this.tradeNumber = tradeNumber; }
    public UUID getOrderId() { return orderId; }
    public void setOrderId(UUID orderId) { this.orderId = orderId; }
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
    public OrderSide getSide() { return side; }
    public void setSide(OrderSide side) { this.side = side; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getFxRateToInr() { return fxRateToInr; }
    public void setFxRateToInr(BigDecimal fxRateToInr) { this.fxRateToInr = fxRateToInr; }
    public BigDecimal getGrossValue() { return grossValue; }
    public void setGrossValue(BigDecimal grossValue) { this.grossValue = grossValue; }
    public BigDecimal getGrossValueInr() { return grossValueInr; }
    public void setGrossValueInr(BigDecimal grossValueInr) { this.grossValueInr = grossValueInr; }
    public BigDecimal getBrokerage() { return brokerage; }
    public void setBrokerage(BigDecimal brokerage) { this.brokerage = brokerage; }
    public BigDecimal getTaxesAndFees() { return taxesAndFees; }
    public void setTaxesAndFees(BigDecimal taxesAndFees) { this.taxesAndFees = taxesAndFees; }
    public BigDecimal getTotalChargesInr() { return totalChargesInr; }
    public void setTotalChargesInr(BigDecimal totalChargesInr) { this.totalChargesInr = totalChargesInr; }
    public BigDecimal getRealizedPnlInr() { return realizedPnlInr; }
    public void setRealizedPnlInr(BigDecimal realizedPnlInr) { this.realizedPnlInr = realizedPnlInr; }
    public BigDecimal getSlippageAmount() { return slippageAmount; }
    public void setSlippageAmount(BigDecimal slippageAmount) { this.slippageAmount = slippageAmount; }
    public String getExecutionMode() { return executionMode; }
    public void setExecutionMode(String executionMode) { this.executionMode = executionMode; }
    public Instant getExecutedAt() { return executedAt; }
    public void setExecutedAt(Instant executedAt) { this.executedAt = executedAt; }
}
