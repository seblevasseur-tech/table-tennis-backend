package com.tabletennisbusiness.app.domain.model.review;

import com.tabletennisbusiness.app.domain.exception.InvalidDomainValueException;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record ExpertReview(
        ReviewId id,
        EquipmentTargetType targetType,
        UUID targetId,
        ReviewAuthorType authorType,
        String authorDisplayName,
        String authorCredentials,
        String recommendedPlayStyle,
        String content,
        Instant createdAt,
        Instant updatedAt
) {
    public ExpertReview {
        Objects.requireNonNull(id, "Review id must not be null");
        Objects.requireNonNull(targetType, "targetType must not be null");
        Objects.requireNonNull(targetId, "targetId must not be null");
        authorType = authorType == null ? ReviewAuthorType.REVIEWER : authorType;
        if (authorDisplayName == null || authorDisplayName.isBlank()) {
            authorDisplayName = authorType == ReviewAuthorType.MANUFACTURER ? "Constructeur" : "Expert";
        } else {
            authorDisplayName = authorDisplayName.trim();
        }
        authorCredentials = normalizeOptional(authorCredentials);
        recommendedPlayStyle = normalizeOptional(recommendedPlayStyle);
        if (content == null || content.isBlank()) {
            throw new InvalidDomainValueException("Review content must not be blank");
        }
        content = content.trim();
        if (content.length() > 4000) {
            throw new InvalidDomainValueException("Review content must not exceed 4000 characters");
        }
        Instant now = Instant.now();
        createdAt = createdAt == null ? now : createdAt;
        updatedAt = updatedAt == null ? createdAt : updatedAt;
    }

    private static String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
