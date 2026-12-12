package com.tabletennisbusiness.app.domain.port.in;

import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.player.DominantHand;
import com.tabletennisbusiness.app.domain.model.player.ProGrip;
import com.tabletennisbusiness.app.domain.model.player.ProPlayingStyle;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;
import com.tabletennisbusiness.app.domain.model.stats.ProStatDimension;
import com.tabletennisbusiness.app.domain.model.stats.ProStatsFacets;
import com.tabletennisbusiness.app.domain.model.stats.ProStatsPlayerItem;
import com.tabletennisbusiness.app.domain.model.stats.ProStatsSummary;
import com.tabletennisbusiness.app.domain.model.stats.StatDimension;
import com.tabletennisbusiness.app.domain.model.stats.StatEquipmentItem;
import com.tabletennisbusiness.app.domain.model.stats.StatMetric;
import com.tabletennisbusiness.app.domain.model.stats.StatsFacets;
import com.tabletennisbusiness.app.domain.model.stats.StatsSummary;

import java.util.List;

public interface EquipmentStatsUseCase {

    StatsFacets getFacets(EquipmentTargetType targetType);

    StatsSummary computeStats(StatsQuery query);

    PageResult<StatEquipmentItem> drillDown(DrillDownQuery query);

    ProStatsFacets getProFacets();

    ProStatsSummary computeProStats(ProStatsQuery query);

    PageResult<ProStatsPlayerItem> drillDownPro(ProDrillDownQuery query);

    enum SortBy {
        RECENT_POPULARITY,
        ESTIMATED_SALES,
        NAME
    }

    record StatsFilter(
            EquipmentTargetType targetType,
            List<String> brands,
            List<EquipmentCategory> categories,
            List<BladeConstruction> constructions,
            List<String> gripCategories,
            String outerPly,
            Integer minWeightGrams,
            Integer maxWeightGrams,
            List<RubberType> rubberTypes,
            Boolean tacky,
            Double minHardnessDegrees,
            Double maxHardnessDegrees,
            Double minRecentPopularity,
            Boolean onlyWithExpertReviews
    ) {
        public StatsFilter {
            if (targetType == null) {
                throw new IllegalArgumentException("targetType must not be null");
            }
            brands = brands == null ? List.of() : brands.stream().filter(s -> s != null && !s.isBlank()).map(String::trim).toList();
            categories = categories == null ? List.of() : List.copyOf(categories);
            constructions = constructions == null ? List.of() : List.copyOf(constructions);
            gripCategories = gripCategories == null ? List.of() : gripCategories.stream().filter(s -> s != null && !s.isBlank()).map(String::trim).toList();
            outerPly = (outerPly == null || outerPly.isBlank()) ? null : outerPly.trim();
            rubberTypes = rubberTypes == null ? List.of() : List.copyOf(rubberTypes);
        }
    }

    record StatsQuery(
            StatsFilter filter,
            StatDimension groupBy,
            StatMetric metric,
            int maxBuckets
    ) {
        public StatsQuery {
            if (filter == null) throw new IllegalArgumentException("filter must not be null");
            groupBy = groupBy == null ? StatDimension.BRAND : groupBy;
            metric = metric == null ? StatMetric.COUNT : metric;
            maxBuckets = Math.max(3, Math.min(20, maxBuckets <= 0 ? 8 : maxBuckets));
        }
    }

    record DrillDownQuery(
            StatsFilter filter,
            StatDimension groupBy,
            StatMetric metric,
            String bucketKey,
            int maxBuckets,
            SortBy sortBy,
            int page,
            int size
    ) {
        public DrillDownQuery {
            if (filter == null) throw new IllegalArgumentException("filter must not be null");
            groupBy = groupBy == null ? StatDimension.BRAND : groupBy;
            metric = metric == null ? StatMetric.COUNT : metric;
            maxBuckets = Math.max(3, Math.min(20, maxBuckets <= 0 ? 8 : maxBuckets));
            sortBy = sortBy == null ? SortBy.RECENT_POPULARITY : sortBy;
            page = Math.max(0, page);
            size = Math.max(1, Math.min(50, size <= 0 ? 15 : size));
        }
    }

    record ProStatsFilter(
            List<String> tags,
            String tagQuery,
            String gender,
            List<String> countries,
            ProPlayingStyle playingStyle,
            ProGrip grip,
            DominantHand dominantHand,
            Integer maxWorldRanking,
            List<String> brands,
            List<String> bladeBrands,
            List<String> fhBrands,
            List<String> bhBrands,
            List<String> bladeModels,
            List<String> fhRubberModels,
            List<String> bhRubberModels
    ) {
        public ProStatsFilter {
            tags = cleanList(tags);
            tagQuery = (tagQuery == null || tagQuery.isBlank()) ? null : tagQuery.trim();
            gender = (gender == null || gender.isBlank()) ? null : gender.trim().toUpperCase();
            countries = cleanList(countries);
            brands = cleanList(brands);
            bladeBrands = cleanList(bladeBrands);
            fhBrands = cleanList(fhBrands);
            bhBrands = cleanList(bhBrands);
            bladeModels = cleanList(bladeModels);
            fhRubberModels = cleanList(fhRubberModels);
            bhRubberModels = cleanList(bhRubberModels);
        }

        private static List<String> cleanList(List<String> raw) {
            return raw == null ? List.of() : raw.stream().filter(s -> s != null && !s.isBlank()).map(String::trim).toList();
        }

        public static ProStatsFilter empty() {
            return new ProStatsFilter(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
        }
    }

    record ProStatsQuery(
            ProStatsFilter filter,
            ProStatDimension groupBy,
            int maxBuckets
    ) {
        public ProStatsQuery {
            filter = filter == null ? ProStatsFilter.empty() : filter;
            groupBy = groupBy == null ? ProStatDimension.ALL_BRANDS : groupBy;
            maxBuckets = Math.max(3, Math.min(20, maxBuckets <= 0 ? 8 : maxBuckets));
        }
    }

    record ProDrillDownQuery(
            ProStatsFilter filter,
            ProStatDimension groupBy,
            String bucketKey,
            int maxBuckets,
            int page,
            int size
    ) {
        public ProDrillDownQuery {
            filter = filter == null ? ProStatsFilter.empty() : filter;
            groupBy = groupBy == null ? ProStatDimension.ALL_BRANDS : groupBy;
            maxBuckets = Math.max(3, Math.min(20, maxBuckets <= 0 ? 8 : maxBuckets));
            page = Math.max(0, page);
            size = Math.max(1, Math.min(50, size <= 0 ? 15 : size));
        }
    }
}
