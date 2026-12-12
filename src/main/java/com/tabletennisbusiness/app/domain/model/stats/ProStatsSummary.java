package com.tabletennisbusiness.app.domain.model.stats;

import java.util.List;

public record ProStatsSummary(
        ProStatDimension groupBy,
        ChartHint recommendedChart,
        int totalMatching,
        ProStatsKpis kpis,
        List<StatBucket> buckets,
        List<ProStatsPlayerItem> topPlayers
) {}
