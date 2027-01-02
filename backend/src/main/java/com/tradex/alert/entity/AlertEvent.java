package com.tradex.alert.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "alert_events",
    uniqueConstraints = @UniqueConstraint(columnNames = {"alert_id", "event_dedup_key"})
)
public class AlertEvent {

    @Id
    private UUID id;

    @Column(name = "alert_id", nullable = false)
    private UUID alertId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 32)
    private String symbol;

    @Column(name = "exchange_code", nullable = false, length = 16)
    private String exchangeCode;

    @Column(name = "alert_type", nullable = false, length = 32)
    private String alertType;

    @Column(name = "threshold_value", nullable = false, precision = 20, scale = 6)
    private BigDecimal thresholdValue;

    @Column(name = "observed_value", nullable = false, precision = 20, scale = 6)
    private BigDecimal observedValue;

    @Column(name = "data_source", nullable = false, length = 64)
    private String dataSource;

    @Column(name = "data_freshness", nullable = false, length = 24)
    private String dataFreshness;

    @Column(name = "event_dedup_key", nullable = false, length = 160)
    private String eventDedupKey;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "triggered_at", nullable = false)
    private Instant triggeredAt;

    @PrePersist
    public void prePersist() {
        if (id == null) id = UUID.randomUUID();
        if (triggeredAt == null) triggeredAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getAlertId() { return alertId; }
    public void setAlertId(UUID alertId) { this.alertId = alertId; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getExchangeCode() { return exchangeCode; }
    public void setExchangeCode(String exchangeCode) { this.exchangeCode = exchangeCode; }
    public String getAlertType() { return alertType; }
    public void setAlertType(String alertType) { this.alertType = alertType; }
    public BigDecimal getThresholdValue() { return thresholdValue; }
    public void setThresholdValue(BigDecimal thresholdValue) { this.thresholdValue = thresholdValue; }
    public BigDecimal getObservedValue() { return observedValue; }
    public void setObservedValue(BigDecimal observedValue) { this.observedValue = observedValue; }
    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
    public String getDataFreshness() { return dataFreshness; }
    public void setDataFreshness(String dataFreshness) { this.dataFreshness = dataFreshness; }
    public String getEventDedupKey() { return eventDedupKey; }
    public void setEventDedupKey(String eventDedupKey) { this.eventDedupKey = eventDedupKey; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public Instant getTriggeredAt() { return triggeredAt; }
}
