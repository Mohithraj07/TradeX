package com.tradex.auth.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_settings")
public class UserSettings {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(nullable = false, length = 16)
    private String theme = "DARK";

    @Column(name = "accent_color", nullable = false, length = 32)
    private String accentColor = "EMERALD";

    @Column(name = "default_market", nullable = false, length = 16)
    private String defaultMarket = "NSE";

    @Column(name = "show_edu_tips", nullable = false)
    private boolean showEduTips = true;

    @Column(name = "confirm_orders", nullable = false)
    private boolean confirmOrders = true;

    @Column(name = "default_order_type", nullable = false, length = 16)
    private String defaultOrderType = "LIMIT";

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
    public String getTheme() { return theme; }
    public void setTheme(String theme) { this.theme = theme; }
    public String getAccentColor() { return accentColor; }
    public void setAccentColor(String accentColor) { this.accentColor = accentColor; }
    public String getDefaultMarket() { return defaultMarket; }
    public void setDefaultMarket(String defaultMarket) { this.defaultMarket = defaultMarket; }
    public boolean isShowEduTips() { return showEduTips; }
    public void setShowEduTips(boolean showEduTips) { this.showEduTips = showEduTips; }
    public boolean isConfirmOrders() { return confirmOrders; }
    public void setConfirmOrders(boolean confirmOrders) { this.confirmOrders = confirmOrders; }
    public String getDefaultOrderType() { return defaultOrderType; }
    public void setDefaultOrderType(String defaultOrderType) { this.defaultOrderType = defaultOrderType; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
