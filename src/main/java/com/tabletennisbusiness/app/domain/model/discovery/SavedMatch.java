package com.tabletennisbusiness.app.domain.model.discovery;

import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.user.UserId;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record SavedMatch(
        SavedMatchId id,
        UserId userId,
        String searchQuery,
        EquipmentTargetType targetType,
        UUID targetId,
        int matchPercentage,
        List<String> matchedHighlights,
        Instant savedAt
) {
    public SavedMatch {
        Objects.requireNonNull(id, "SavedMatch id must not be null");
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(targetType, "targetType must not be null");
        Objects.requireNonNull(targetId, "targetId must not be null");
        searchQuery = searchQuery == null ? "" : searchQuery.trim();
        if (matchPercentage < 0) matchPercentage = 0;
        if (matchPercentage > 100) matchPercentage = 100;
        matchedHighlights = matchedHighlights == null ? List.of() : List.copyOf(matchedHighlights);
        savedAt = savedAt == null ? Instant.now() : savedAt;
    }
}
