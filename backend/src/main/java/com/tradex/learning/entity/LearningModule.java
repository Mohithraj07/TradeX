package com.tradex.learning.entity;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "learning_modules")
public class LearningModule {
    @Id
    private UUID id;
    @Column(nullable = false, unique = true, length = 80)
    private String slug;
    @Column(nullable = false, length = 160)
    private String title;
    @Column(nullable = false, length = 64)
    private String category;
    @Column(nullable = false, length = 24)
    private String difficulty;
    @Column(name = "duration_min", nullable = false)
    private int durationMin;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String summary;
    @Column(name = "content_md", nullable = false, columnDefinition = "TEXT")
    private String contentMd;
    @Column(name = "related_feature", length = 64)
    private String relatedFeature;
    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    public UUID getId() { return id; }
    public String getSlug() { return slug; }
    public String getTitle() { return title; }
    public String getCategory() { return category; }
    public String getDifficulty() { return difficulty; }
    public int getDurationMin() { return durationMin; }
    public String getSummary() { return summary; }
    public String getContentMd() { return contentMd; }
    public String getRelatedFeature() { return relatedFeature; }
    public int getSortOrder() { return sortOrder; }
}
