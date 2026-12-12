package com.tabletennisbusiness.app.domain.model.stats;

public record StatBucket(
        String key,
        String label,
        int count,
        double metricValue,
        double percentage,
        Double avgRecentPopularity,
        long totalEstimatedSales,
        boolean isOther
) {}
