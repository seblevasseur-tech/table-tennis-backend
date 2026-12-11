package com.tabletennisbusiness.app.domain.model.player;

import java.util.List;
import java.util.Objects;

public record ProPlayer(
        ProPlayerId id,
        String slug,
        String name,
        String gender,
        String country,
        Integer birthYear,
        DominantHand dominantHand,
        ProGrip grip,
        ProPlayingStyle playingStyle,
        List<String> playStyleTags,
        Integer worldRanking,
        Integer bestWorldRanking,
        String imagePath,
        ProEquipmentLink blade,
        ProEquipmentLink forehandRubber,
        ProEquipmentLink backhandRubber,
        String verificationConfidence,
        int sourceCount,
        List<String> sources,
        String tacticalSummary
) {
    public ProPlayer {
        Objects.requireNonNull(id, "id must not be null");
        if (slug == null || slug.isBlank()) {
            throw new IllegalArgumentException("slug must not be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        playStyleTags = playStyleTags == null ? List.of() : List.copyOf(playStyleTags);
        sources = sources == null ? List.of() : List.copyOf(sources);
    }
}
