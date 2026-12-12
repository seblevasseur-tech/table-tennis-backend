package com.tabletennisbusiness.app.domain.model.stats;

public record ProStatsKpis(
        int totalPlayers,
        int rankedPlayers,
        int withFullRacketPct,
        Double avgAge
) {}
