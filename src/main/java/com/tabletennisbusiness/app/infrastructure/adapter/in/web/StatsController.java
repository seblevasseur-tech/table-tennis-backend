package com.tabletennisbusiness.app.infrastructure.adapter.in.web;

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
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase;
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase.DrillDownQuery;
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase.ProDrillDownQuery;
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase.ProStatsFilter;
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase.ProStatsQuery;
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase.SortBy;
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase.StatsFilter;
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase.StatsQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final EquipmentStatsUseCase statsUseCase;

    public StatsController(EquipmentStatsUseCase statsUseCase) {
        this.statsUseCase = statsUseCase;
    }

    @GetMapping("/facets")
    public StatsFacets getFacets(@RequestParam EquipmentTargetType targetType) {
        return statsUseCase.getFacets(targetType);
    }

    @GetMapping("/summary")
    public StatsSummary getSummary(
            @RequestParam EquipmentTargetType targetType,
            @RequestParam(defaultValue = "BRAND") StatDimension groupBy,
            @RequestParam(defaultValue = "COUNT") StatMetric metric,
            @RequestParam(defaultValue = "8") int maxBuckets,
            @RequestParam(required = false) List<String> brands,
            @RequestParam(required = false) List<EquipmentCategory> categories,
            @RequestParam(required = false) List<BladeConstruction> constructions,
            @RequestParam(required = false) List<String> gripCategories,
            @RequestParam(required = false) String outerPly,
            @RequestParam(required = false) Integer minWeightGrams,
            @RequestParam(required = false) Integer maxWeightGrams,
            @RequestParam(required = false) List<RubberType> rubberTypes,
            @RequestParam(required = false) Boolean tacky,
            @RequestParam(required = false) Double minHardnessDegrees,
            @RequestParam(required = false) Double maxHardnessDegrees,
            @RequestParam(required = false) Double minRecentPopularity,
            @RequestParam(required = false) Boolean onlyWithExpertReviews
    ) {
        StatsFilter filter = new StatsFilter(
                targetType, brands, categories, constructions, gripCategories, outerPly,
                minWeightGrams, maxWeightGrams, rubberTypes, tacky,
                minHardnessDegrees, maxHardnessDegrees, minRecentPopularity, onlyWithExpertReviews
        );
        return statsUseCase.computeStats(new StatsQuery(filter, groupBy, metric, maxBuckets));
    }

    @GetMapping("/drilldown")
    public PageResult<StatEquipmentItem> drillDown(
            @RequestParam EquipmentTargetType targetType,
            @RequestParam(defaultValue = "BRAND") StatDimension groupBy,
            @RequestParam(defaultValue = "COUNT") StatMetric metric,
            @RequestParam(required = false) String bucketKey,
            @RequestParam(defaultValue = "8") int maxBuckets,
            @RequestParam(defaultValue = "RECENT_POPULARITY") SortBy sortBy,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            @RequestParam(required = false) List<String> brands,
            @RequestParam(required = false) List<EquipmentCategory> categories,
            @RequestParam(required = false) List<BladeConstruction> constructions,
            @RequestParam(required = false) List<String> gripCategories,
            @RequestParam(required = false) String outerPly,
            @RequestParam(required = false) Integer minWeightGrams,
            @RequestParam(required = false) Integer maxWeightGrams,
            @RequestParam(required = false) List<RubberType> rubberTypes,
            @RequestParam(required = false) Boolean tacky,
            @RequestParam(required = false) Double minHardnessDegrees,
            @RequestParam(required = false) Double maxHardnessDegrees,
            @RequestParam(required = false) Double minRecentPopularity,
            @RequestParam(required = false) Boolean onlyWithExpertReviews
    ) {
        StatsFilter filter = new StatsFilter(
                targetType, brands, categories, constructions, gripCategories, outerPly,
                minWeightGrams, maxWeightGrams, rubberTypes, tacky,
                minHardnessDegrees, maxHardnessDegrees, minRecentPopularity, onlyWithExpertReviews
        );
        return statsUseCase.drillDown(new DrillDownQuery(
                filter, groupBy, metric, bucketKey, maxBuckets, sortBy, page, size
        ));
    }

    @GetMapping("/pro/facets")
    public ProStatsFacets getProFacets() {
        return statsUseCase.getProFacets();
    }

    @GetMapping("/pro/summary")
    public ProStatsSummary getProSummary(
            @RequestParam(defaultValue = "ALL_BRANDS") ProStatDimension groupBy,
            @RequestParam(defaultValue = "8") int maxBuckets,
            @RequestParam(required = false) List<String> tags,
            @RequestParam(required = false) String tagQuery,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) List<String> countries,
            @RequestParam(required = false) ProPlayingStyle playingStyle,
            @RequestParam(required = false) ProGrip grip,
            @RequestParam(required = false) DominantHand dominantHand,
            @RequestParam(required = false) Integer maxWorldRanking,
            @RequestParam(required = false) List<String> brands,
            @RequestParam(required = false) List<String> bladeBrands,
            @RequestParam(required = false) List<String> fhBrands,
            @RequestParam(required = false) List<String> bhBrands,
            @RequestParam(required = false) List<String> bladeModels,
            @RequestParam(required = false) List<String> fhRubberModels,
            @RequestParam(required = false) List<String> bhRubberModels
    ) {
        ProStatsFilter filter = new ProStatsFilter(
                tags, tagQuery, gender, countries, playingStyle, grip, dominantHand, maxWorldRanking,
                brands, bladeBrands, fhBrands, bhBrands, bladeModels, fhRubberModels, bhRubberModels
        );
        return statsUseCase.computeProStats(new ProStatsQuery(filter, groupBy, maxBuckets));
    }

    @GetMapping("/pro/drilldown")
    public PageResult<ProStatsPlayerItem> drillDownPro(
            @RequestParam(defaultValue = "ALL_BRANDS") ProStatDimension groupBy,
            @RequestParam(required = false) String bucketKey,
            @RequestParam(defaultValue = "8") int maxBuckets,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            @RequestParam(required = false) List<String> tags,
            @RequestParam(required = false) String tagQuery,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) List<String> countries,
            @RequestParam(required = false) ProPlayingStyle playingStyle,
            @RequestParam(required = false) ProGrip grip,
            @RequestParam(required = false) DominantHand dominantHand,
            @RequestParam(required = false) Integer maxWorldRanking,
            @RequestParam(required = false) List<String> brands,
            @RequestParam(required = false) List<String> bladeBrands,
            @RequestParam(required = false) List<String> fhBrands,
            @RequestParam(required = false) List<String> bhBrands,
            @RequestParam(required = false) List<String> bladeModels,
            @RequestParam(required = false) List<String> fhRubberModels,
            @RequestParam(required = false) List<String> bhRubberModels
    ) {
        ProStatsFilter filter = new ProStatsFilter(
                tags, tagQuery, gender, countries, playingStyle, grip, dominantHand, maxWorldRanking,
                brands, bladeBrands, fhBrands, bhBrands, bladeModels, fhRubberModels, bhRubberModels
        );
        return statsUseCase.drillDownPro(new ProDrillDownQuery(
                filter, groupBy, bucketKey, maxBuckets, page, size
        ));
    }
}
