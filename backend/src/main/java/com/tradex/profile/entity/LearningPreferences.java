package com.tradex.profile.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "learning_preferences")
public class LearningPreferences {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "preferred_methods", length = 255)
    private String preferredMethods;

    @Column(name = "learning_goals", length = 500)
    private String learningGoals;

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
    public String getPreferredMethods() { return preferredMethods; }
    public void setPreferredMethods(String preferredMethods) { this.preferredMethods = preferredMethods; }
    public String getLearningGoals() { return learningGoals; }
    public void setLearningGoals(String learningGoals) { this.learningGoals = learningGoals; }
    public Instant getUpdatedAt() { return updatedAt; }
}
