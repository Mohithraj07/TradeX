package com.tradex.execution.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "execution_scenarios")
public class ExecutionScenario {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 32)
    private String code;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "spread_multiplier", nullable = false, precision = 10, scale = 4)
    private BigDecimal spreadMultiplier = BigDecimal.ONE;

    @Column(name = "impact_coefficient_k", nullable = false, precision = 10, scale = 6)
    private BigDecimal impactCoefficientK = new BigDecimal("0.000500");

    @Column(name = "depth_qty_multiplier", nullable = false, precision = 10, scale = 4)
    private BigDecimal depthQtyMultiplier = BigDecimal.ONE;

    @Column(name = "volatility_multiplier", nullable = false, precision = 10, scale = 4)
    private BigDecimal volatilityMultiplier = BigDecimal.ONE;

    @Column(name = "max_impact_bps", nullable = false, precision = 10, scale = 4)
    private BigDecimal maxImpactBps = new BigDecimal("150.0000");

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    public void prePersist() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getSpreadMultiplier() { return spreadMultiplier; }
    public void setSpreadMultiplier(BigDecimal spreadMultiplier) { this.spreadMultiplier = spreadMultiplier; }
    public BigDecimal getImpactCoefficientK() { return impactCoefficientK; }
    public void setImpactCoefficientK(BigDecimal impactCoefficientK) { this.impactCoefficientK = impactCoefficientK; }
    public BigDecimal getDepthQtyMultiplier() { return depthQtyMultiplier; }
    public void setDepthQtyMultiplier(BigDecimal depthQtyMultiplier) { this.depthQtyMultiplier = depthQtyMultiplier; }
    public BigDecimal getVolatilityMultiplier() { return volatilityMultiplier; }
    public void setVolatilityMultiplier(BigDecimal volatilityMultiplier) { this.volatilityMultiplier = volatilityMultiplier; }
    public BigDecimal getMaxImpactBps() { return maxImpactBps; }
    public void setMaxImpactBps(BigDecimal maxImpactBps) { this.maxImpactBps = maxImpactBps; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
