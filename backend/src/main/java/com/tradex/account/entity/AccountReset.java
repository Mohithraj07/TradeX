package com.tradex.account.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "account_resets")
public class AccountReset {

    @Id
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "previous_capital", nullable = false, precision = 20, scale = 4)
    private BigDecimal previousCapital;

    @Column(name = "previous_available", nullable = false, precision = 20, scale = 4)
    private BigDecimal previousAvailable;

    @Column(name = "new_capital", nullable = false, precision = 20, scale = 4)
    private BigDecimal newCapital;

    @Column(length = 255)
    private String reason;

    @Column(name = "reset_at", nullable = false)
    private Instant resetAt;

    @PrePersist
    public void prePersist() {
        if (id == null) id = UUID.randomUUID();
        if (resetAt == null) resetAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getAccountId() { return accountId; }
    public void setAccountId(UUID accountId) { this.accountId = accountId; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public BigDecimal getPreviousCapital() { return previousCapital; }
    public void setPreviousCapital(BigDecimal previousCapital) { this.previousCapital = previousCapital; }
    public BigDecimal getPreviousAvailable() { return previousAvailable; }
    public void setPreviousAvailable(BigDecimal previousAvailable) { this.previousAvailable = previousAvailable; }
    public BigDecimal getNewCapital() { return newCapital; }
    public void setNewCapital(BigDecimal newCapital) { this.newCapital = newCapital; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Instant getResetAt() { return resetAt; }
    public void setResetAt(Instant resetAt) { this.resetAt = resetAt; }
}
