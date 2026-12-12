package com.tabletennisbusiness.app.domain.model.stats;

import com.tabletennisbusiness.app.domain.model.player.ProGrip;
import com.tabletennisbusiness.app.domain.model.player.ProPlayingStyle;

import java.util.List;
import java.util.UUID;

public record ProStatsPlayerItem(
        UUID id,
        String slug,
        String name,
        String gender,
        String country,
        Integer worldRanking,
        String imagePath,
        ProPlayingStyle playingStyle,
        ProGrip grip,
        List<String> playStyleTags,
        String bladeName,
        String bladeSlug,
        String forehandRubberName,
        String forehandRubberSlug,
        String backhandRubberName,
        String backhandRubberSlug
) {}
