package com.tabletennisbusiness.app.domain.model.stats;

public record StatsKpis(
        long totalEstimatedSales,
        Double avgRecentPopularity,
        Double avgWeightGrams,
        Double avgHardnessDegrees,
        int expertReviewCoveragePct
) {}
