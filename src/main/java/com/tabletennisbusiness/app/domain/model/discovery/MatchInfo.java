package com.tabletennisbusiness.app.domain.model.discovery;

import java.util.List;

public record MatchInfo(
        int matchPercentage,
        List<String> matchedHighlights
) {
    public MatchInfo {
        if (matchPercentage < 0) matchPercentage = 0;
        if (matchPercentage > 100) matchPercentage = 100;
        matchedHighlights = matchedHighlights == null ? List.of() : List.copyOf(matchedHighlights);
    }
}
