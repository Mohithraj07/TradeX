package com.tradex.execution.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "order_book_levels",
        uniqueConstraints = @UniqueConstraint(name = "uq_ob_level", columnNames = {"order_book_id", "side", "level_index"}))
public class OrderBookLevel {

    @Id
    private UUID id;

    @Column(name = "order_book_id", nullable = false)
    private UUID orderBookId;

    @Column(nullable = false, length = 8)
    private String side; // BID, ASK

    @Column(name = "level_index", nullable = false)
    private int levelIndex; // 1..5

    @Column(nullable = false, precision = 20, scale = 6)
    private BigDecimal price;

    @Column(nullable = false, precision = 20, scale = 8)
    private BigDecimal quantity;

    @Column(name = "remaining_quantity", nullable = false, precision = 20, scale = 8)
    private BigDecimal remainingQuantity;

    @Column(name = "order_count", nullable = false)
    private int orderCount = 1;

    @PrePersist
    public void prePersist() {
        if (id == null) id = UUID.randomUUID();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrderBookId() { return orderBookId; }
    public void setOrderBookId(UUID orderBookId) { this.orderBookId = orderBookId; }
    public String getSide() { return side; }
    public void setSide(String side) { this.side = side; }
    public int getLevelIndex() { return levelIndex; }
    public void setLevelIndex(int levelIndex) { this.levelIndex = levelIndex; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getRemainingQuantity() { return remainingQuantity; }
    public void setRemainingQuantity(BigDecimal remainingQuantity) { this.remainingQuantity = remainingQuantity; }
    public int getOrderCount() { return orderCount; }
    public void setOrderCount(int orderCount) { this.orderCount = orderCount; }
}
