package com.tradex.journal.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "trading_journal")
public class JournalEntry {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "trade_id")
    private UUID tradeId;

    @Column(name = "order_id")
    private UUID orderId;

    @Column(name = "entry_type", nullable = false, length = 32)
    private String entryType = "TRADE_REVIEW";

    @Column(length = 32)
    private String symbol;

    @Column(name = "exchange_code", length = 16)
    private String exchangeCode;

    @Column(length = 80)
    private String strategy;

    @Column(name = "setup_description", columnDefinition = "TEXT")
    private String setupDescription;

    @Column(name = "entry_reason", columnDefinition = "TEXT")
    private String entryReason;

    @Column(name = "exit_reason", columnDefinition = "TEXT")
    private String exitReason;

    @Column(name = "target_price", precision = 20, scale = 6)
    private BigDecimal targetPrice;

    @Column(name = "stop_loss", precision = 20, scale = 6)
    private BigDecimal stopLoss;

    @Column(name = "actual_pnl_inr", precision = 20, scale = 4)
    private BigDecimal actualPnlInr;

    @Column(columnDefinition = "TEXT")
    private String mistakes;

    @Column(name = "mistake_tags", length = 255)
    private String mistakeTags;

    @Column(name = "emotion_tags", length = 120)
    private String emotionTags;

    @Column(name = "rating")
    private Integer rating;

    @Column(name = "review_status", nullable = false, length = 24)
    private String reviewStatus = "OPEN";

    @Column(name = "lessons_learned", columnDefinition = "TEXT")
    private String lessonsLearned;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(length = 24)
    private String sentiment;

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
    public UUID getTradeId() { return tradeId; }
    public void setTradeId(UUID tradeId) { this.tradeId = tradeId; }
    public UUID getOrderId() { return orderId; }
    public void setOrderId(UUID orderId) { this.orderId = orderId; }
    public String getEntryType() { return entryType; }
    public void setEntryType(String entryType) { this.entryType = entryType; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getExchangeCode() { return exchangeCode; }
    public void setExchangeCode(String exchangeCode) { this.exchangeCode = exchangeCode; }
    public String getStrategy() { return strategy; }
    public void setStrategy(String strategy) { this.strategy = strategy; }
    public String getSetupDescription() { return setupDescription; }
    public void setSetupDescription(String setupDescription) { this.setupDescription = setupDescription; }
    public String getEntryReason() { return entryReason; }
    public void setEntryReason(String entryReason) { this.entryReason = entryReason; }
    public String getExitReason() { return exitReason; }
    public void setExitReason(String exitReason) { this.exitReason = exitReason; }
    public BigDecimal getTargetPrice() { return targetPrice; }
    public void setTargetPrice(BigDecimal targetPrice) { this.targetPrice = targetPrice; }
    public BigDecimal getStopLoss() { return stopLoss; }
    public void setStopLoss(BigDecimal stopLoss) { this.stopLoss = stopLoss; }
    public BigDecimal getActualPnlInr() { return actualPnlInr; }
    public void setActualPnlInr(BigDecimal actualPnlInr) { this.actualPnlInr = actualPnlInr; }
    public String getMistakes() { return mistakes; }
    public void setMistakes(String mistakes) { this.mistakes = mistakes; }
    public String getMistakeTags() { return mistakeTags; }
    public void setMistakeTags(String mistakeTags) { this.mistakeTags = mistakeTags; }
    public String getEmotionTags() { return emotionTags; }
    public void setEmotionTags(String emotionTags) { this.emotionTags = emotionTags; }
    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }
    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
    public String getLessonsLearned() { return lessonsLearned; }
    public void setLessonsLearned(String lessonsLearned) { this.lessonsLearned = lessonsLearned; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getSentiment() { return sentiment; }
    public void setSentiment(String sentiment) { this.sentiment = sentiment; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
