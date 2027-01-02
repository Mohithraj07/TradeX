package com.tradex.market.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "market_data_providers")
public class MarketDataProviderRecord {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(name = "display_name", nullable = false, length = 80)
    private String displayName;

    @Column(nullable = false, length = 32)
    private String category;

    @Column(name = "asset_classes", nullable = false, length = 120)
    private String assetClasses;

    @Column(name = "supported_exchanges", nullable = false, length = 120)
    private String supportedExchanges;

    @Column(name = "data_classification", nullable = false, length = 24)
    private String dataClassification; // LIVE, DELAYED, HISTORICAL, SIMULATED

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "health_status", nullable = false, length = 24)
    private String healthStatus = "UNKNOWN"; // HEALTHY, DEGRADED, UNAVAILABLE, DISABLED, UNKNOWN

    @Column(name = "consecutive_failures", nullable = false)
    private int consecutiveFailures = 0;

    @Column(name = "last_success_at")
    private Instant lastSuccessAt;

    @Column(name = "last_failure_at")
    private Instant lastFailureAt;

    @Column(name = "backoff_until")
    private Instant backoffUntil;

    @Column(name = "last_error_summary", length = 255)
    private String lastErrorSummary;

    @Column(name = "rate_limit_note", length = 160)
    private String rateLimitNote;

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
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getAssetClasses() { return assetClasses; }
    public void setAssetClasses(String assetClasses) { this.assetClasses = assetClasses; }
    public String getSupportedExchanges() { return supportedExchanges; }
    public void setSupportedExchanges(String supportedExchanges) { this.supportedExchanges = supportedExchanges; }
    public String getDataClassification() { return dataClassification; }
    public void setDataClassification(String dataClassification) { this.dataClassification = dataClassification; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getHealthStatus() { return healthStatus; }
    public void setHealthStatus(String healthStatus) { this.healthStatus = healthStatus; }
    public int getConsecutiveFailures() { return consecutiveFailures; }
    public void setConsecutiveFailures(int consecutiveFailures) { this.consecutiveFailures = consecutiveFailures; }
    public Instant getLastSuccessAt() { return lastSuccessAt; }
    public void setLastSuccessAt(Instant lastSuccessAt) { this.lastSuccessAt = lastSuccessAt; }
    public Instant getLastFailureAt() { return lastFailureAt; }
    public void setLastFailureAt(Instant lastFailureAt) { this.lastFailureAt = lastFailureAt; }
    public Instant getBackoffUntil() { return backoffUntil; }
    public void setBackoffUntil(Instant backoffUntil) { this.backoffUntil = backoffUntil; }
    public String getLastErrorSummary() { return lastErrorSummary; }
    public void setLastErrorSummary(String lastErrorSummary) { this.lastErrorSummary = lastErrorSummary; }
    public String getRateLimitNote() { return rateLimitNote; }
    public void setRateLimitNote(String rateLimitNote) { this.rateLimitNote = rateLimitNote; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
