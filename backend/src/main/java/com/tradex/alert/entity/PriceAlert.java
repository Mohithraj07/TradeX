package com.tradex.alert.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "price_alerts")
public class PriceAlert {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "instrument_id", nullable = false)
    private UUID instrumentId;

    @Column(nullable = false, length = 32)
    private String symbol;

    @Column(name = "exchange_code", nullable = false, length = 16)
    private String exchangeCode;

    @Column(name = "alert_type", nullable = false, length = 32)
    private String alertType; // PRICE_ABOVE, PRICE_BELOW, PERCENT_CHANGE_ABOVE, PERCENT_CHANGE_BELOW

    @Column(name = "threshold_value", nullable = false, precision = 20, scale = 6)
    private BigDecimal thresholdValue;

    @Column(name = "trigger_mode", nullable = false, length = 16)
    private String triggerMode = "ONCE"; // ONCE, REPEAT_ON_RESET

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "triggered_once", nullable = false)
    private boolean triggeredOnce = false;

    @Column(name = "condition_met_last", nullable = false)
    private boolean conditionMetLast = false;

    @Column(name = "trigger_count", nullable = false)
    private int triggerCount = 0;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "last_triggered_at")
    private Instant lastTriggeredAt;

    @Column(name = "last_evaluated_at")
    private Instant lastEvaluatedAt;

    @Column(name = "last_observed_price", precision = 20, scale = 6)
    private BigDecimal lastObservedPrice;

    @Column(name = "last_data_source", length = 64)
    private String lastDataSource;

    @Column(length = 255)
    private String notes;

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
    public UUID getInstrumentId() { return instrumentId; }
    public void setInstrumentId(UUID instrumentId) { this.instrumentId = instrumentId; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getExchangeCode() { return exchangeCode; }
    public void setExchangeCode(String exchangeCode) { this.exchangeCode = exchangeCode; }
    public String getAlertType() { return alertType; }
    public void setAlertType(String alertType) { this.alertType = alertType; }
    public BigDecimal getThresholdValue() { return thresholdValue; }
    public void setThresholdValue(BigDecimal thresholdValue) { this.thresholdValue = thresholdValue; }
    public String getTriggerMode() { return triggerMode; }
    public void setTriggerMode(String triggerMode) { this.triggerMode = triggerMode; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isTriggeredOnce() { return triggeredOnce; }
    public void setTriggeredOnce(boolean triggeredOnce) { this.triggeredOnce = triggeredOnce; }
    public boolean isConditionMetLast() { return conditionMetLast; }
    public void setConditionMetLast(boolean conditionMetLast) { this.conditionMetLast = conditionMetLast; }
    public int getTriggerCount() { return triggerCount; }
    public void setTriggerCount(int triggerCount) { this.triggerCount = triggerCount; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
    public Instant getLastTriggeredAt() { return lastTriggeredAt; }
    public void setLastTriggeredAt(Instant lastTriggeredAt) { this.lastTriggeredAt = lastTriggeredAt; }
    public Instant getLastEvaluatedAt() { return lastEvaluatedAt; }
    public void setLastEvaluatedAt(Instant lastEvaluatedAt) { this.lastEvaluatedAt = lastEvaluatedAt; }
    public BigDecimal getLastObservedPrice() { return lastObservedPrice; }
    public void setLastObservedPrice(BigDecimal lastObservedPrice) { this.lastObservedPrice = lastObservedPrice; }
    public String getLastDataSource() { return lastDataSource; }
    public void setLastDataSource(String lastDataSource) { this.lastDataSource = lastDataSource; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
