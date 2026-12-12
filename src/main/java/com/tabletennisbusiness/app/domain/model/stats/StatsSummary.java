package com.tabletennisbusiness.app.domain.model.stats;

import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;

import java.util.List;

public record StatsSummary(
        EquipmentTargetType targetType,
        StatDimension groupBy,
        StatMetric metric,
        ChartHint recommendedChart,
        int totalMatching,
        StatsKpis kpis,
        List<StatBucket> buckets,
        List<StatEquipmentItem> topItems
) {}
