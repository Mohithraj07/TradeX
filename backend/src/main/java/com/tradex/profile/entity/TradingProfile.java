package com.tradex.profile.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "trading_profiles")
public class TradingProfile {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "experience_level", nullable = false, length = 32)
    private String experienceLevel = "BEGINNER";

    @Column(name = "prior_experience", length = 32)
    private String priorExperience = "NEVER";

    @Column(name = "preferred_markets", length = 255)
    private String preferredMarkets;

    @Column(name = "preferred_styles", length = 255)
    private String preferredStyles;

    @Column(name = "primary_goals", length = 500)
    private String primaryGoals;

    @Column(name = "default_exchange", length = 16)
    private String defaultExchange = "NSE";

    @Column(name = "preferred_benchmark", length = 32)
    private String preferredBenchmark = "NIFTY50";

    @Column(name = "preferred_order_type", length = 20)
    private String preferredOrderType = "LIMIT";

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
    public String getExperienceLevel() { return experienceLevel; }
    public void setExperienceLevel(String experienceLevel) { this.experienceLevel = experienceLevel; }
    public String getPriorExperience() { return priorExperience; }
    public void setPriorExperience(String priorExperience) { this.priorExperience = priorExperience; }
    public String getPreferredMarkets() { return preferredMarkets; }
    public void setPreferredMarkets(String preferredMarkets) { this.preferredMarkets = preferredMarkets; }
    public String getPreferredStyles() { return preferredStyles; }
    public void setPreferredStyles(String preferredStyles) { this.preferredStyles = preferredStyles; }
    public String getPrimaryGoals() { return primaryGoals; }
    public void setPrimaryGoals(String primaryGoals) { this.primaryGoals = primaryGoals; }
    public String getDefaultExchange() { return defaultExchange; }
    public void setDefaultExchange(String defaultExchange) { this.defaultExchange = defaultExchange; }
    public String getPreferredBenchmark() { return preferredBenchmark; }
    public void setPreferredBenchmark(String preferredBenchmark) { this.preferredBenchmark = preferredBenchmark; }
    public String getPreferredOrderType() { return preferredOrderType; }
    public void setPreferredOrderType(String preferredOrderType) { this.preferredOrderType = preferredOrderType; }
    public Instant getUpdatedAt() { return updatedAt; }
}
