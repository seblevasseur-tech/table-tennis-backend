package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence;

import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.review.ReviewAuthorType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "expert_reviews", indexes = {
        @Index(name = "idx_reviews_target", columnList = "target_type, target_id")
})
public class ExpertReviewJpaEntity {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 20)
    private EquipmentTargetType targetType;

    @Column(name = "target_id", nullable = false)
    private UUID targetId;

    @Enumerated(EnumType.STRING)
    @Column(name = "author_type", nullable = false, length = 30)
    private ReviewAuthorType authorType;

    @Column(name = "author_display_name", nullable = false, length = 150)
    private String authorDisplayName;

    @Column(name = "author_credentials", length = 200)
    private String authorCredentials;

    @Column(name = "recommended_play_style", length = 100)
    private String recommendedPlayStyle;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public EquipmentTargetType getTargetType() { return targetType; }
    public void setTargetType(EquipmentTargetType targetType) { this.targetType = targetType; }
    public UUID getTargetId() { return targetId; }
    public void setTargetId(UUID targetId) { this.targetId = targetId; }
    public ReviewAuthorType getAuthorType() { return authorType; }
    public void setAuthorType(ReviewAuthorType authorType) { this.authorType = authorType; }
    public String getAuthorDisplayName() { return authorDisplayName; }
    public void setAuthorDisplayName(String authorDisplayName) { this.authorDisplayName = authorDisplayName; }
    public String getAuthorCredentials() { return authorCredentials; }
    public void setAuthorCredentials(String authorCredentials) { this.authorCredentials = authorCredentials; }
    public String getRecommendedPlayStyle() { return recommendedPlayStyle; }
    public void setRecommendedPlayStyle(String recommendedPlayStyle) { this.recommendedPlayStyle = recommendedPlayStyle; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
