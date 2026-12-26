package com.tradex.profile.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * Optional, range-only financial profile for educational personalization.
 * NEVER stores exact salary, savings amounts, bank accounts, PAN, Aadhaar, or credentials.
 */
@Entity
@Table(name = "financial_profiles")
public class FinancialProfile {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "monthly_income_range", length = 40)
    private String monthlyIncomeRange;

    @Column(name = "monthly_savings_range", length = 40)
    private String monthlySavingsRange;

    @Column(name = "investing_experience", length = 32)
    private String investingExperience;

    @Column(name = "risk_tolerance", length = 24)
    private String riskTolerance;

    @Column(name = "investment_horizon", length = 24)
    private String investmentHorizon;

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
    public String getMonthlyIncomeRange() { return monthlyIncomeRange; }
    public void setMonthlyIncomeRange(String monthlyIncomeRange) { this.monthlyIncomeRange = monthlyIncomeRange; }
    public String getMonthlySavingsRange() { return monthlySavingsRange; }
    public void setMonthlySavingsRange(String monthlySavingsRange) { this.monthlySavingsRange = monthlySavingsRange; }
    public String getInvestingExperience() { return investingExperience; }
    public void setInvestingExperience(String investingExperience) { this.investingExperience = investingExperience; }
    public String getRiskTolerance() { return riskTolerance; }
    public void setRiskTolerance(String riskTolerance) { this.riskTolerance = riskTolerance; }
    public String getInvestmentHorizon() { return investmentHorizon; }
    public void setInvestmentHorizon(String investmentHorizon) { this.investmentHorizon = investmentHorizon; }
    public Instant getUpdatedAt() { return updatedAt; }
}
