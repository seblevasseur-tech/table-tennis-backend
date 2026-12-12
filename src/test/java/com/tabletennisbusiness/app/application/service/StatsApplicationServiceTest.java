package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeComposition;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentRatings;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.player.DominantHand;
import com.tabletennisbusiness.app.domain.model.player.ProEquipmentLink;
import com.tabletennisbusiness.app.domain.model.player.ProGrip;
import com.tabletennisbusiness.app.domain.model.player.ProPlayer;
import com.tabletennisbusiness.app.domain.model.player.ProPlayerId;
import com.tabletennisbusiness.app.domain.model.player.ProPlayingStyle;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterial;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterialId;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterialKind;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.review.ReviewId;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;
import com.tabletennisbusiness.app.domain.model.stats.ChartHint;
import com.tabletennisbusiness.app.domain.model.stats.ProStatDimension;
import com.tabletennisbusiness.app.domain.model.stats.ProStatsFacets;
import com.tabletennisbusiness.app.domain.model.stats.ProStatsPlayerItem;
import com.tabletennisbusiness.app.domain.model.stats.ProStatsSummary;
import com.tabletennisbusiness.app.domain.model.stats.StatDimension;
import com.tabletennisbusiness.app.domain.model.stats.StatEquipmentItem;
import com.tabletennisbusiness.app.domain.model.stats.StatMetric;
import com.tabletennisbusiness.app.domain.model.stats.StatsFacets;
import com.tabletennisbusiness.app.domain.model.stats.StatsSummary;
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase.DrillDownQuery;
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase.ProDrillDownQuery;
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase.ProStatsFilter;
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase.ProStatsQuery;
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase.SortBy;
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase.StatsFilter;
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase.StatsQuery;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
import com.tabletennisbusiness.app.domain.port.out.ExpertReviewRepository;
import com.tabletennisbusiness.app.domain.port.out.PlyMaterialRepository;
import com.tabletennisbusiness.app.domain.port.out.ProPlayerRepository;
import com.tabletennisbusiness.app.domain.port.out.RubberRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatsApplicationServiceTest {

    @Test
    void aggregatesBladesByBrandAndSalesMetricWithOtherBucketAndDrilldown() {
        List<Blade> blades = List.of(
                blade("b1", "Butterfly", "Viscaria", EquipmentCategory.OFF, BladeConstruction.OUTER_COMPOSITE, List.of("Koto", "ALC"), 87, "950000", "9.7"),
                blade("b2", "Butterfly", "Innerforce ALC", EquipmentCategory.OFF, BladeConstruction.INNER_COMPOSITE, List.of("Limba", "ALC"), 86, "420000", "9.0"),
                blade("b3", "Stiga", "Allround Classic", EquipmentCategory.ALL, BladeConstruction.ALL_WOOD, List.of("Limba", "Ayous"), 82, "1200000", "8.1"),
                blade("b4", "Yasaka", "Ma Lin EO", EquipmentCategory.OFF, BladeConstruction.ALL_WOOD, List.of("Walnut", "Ayous"), 86, "520000", "8.6"),
                blade("b5", "Donic", "Appelgren", EquipmentCategory.ALL, BladeConstruction.ALL_WOOD, List.of("Limba", "Ayous"), 80, "340000", "7.0")
        );

        StatsApplicationService svc = new StatsApplicationService(
                bladeRepo(blades), rubberRepo(List.of()), reviewRepo(Map.of()), plyRepo()
        );

        StatsFilter allBlades = new StatsFilter(EquipmentTargetType.BLADE, null, null, null, null, null, null, null, null, null, null, null, null, null);
        StatsSummary summary = svc.computeStats(new StatsQuery(allBlades, StatDimension.BRAND, StatMetric.ESTIMATED_SALES, 3));

        assertEquals(5, summary.totalMatching());
        assertEquals(ChartHint.HORIZONTAL_BAR, summary.recommendedChart());
        assertEquals(3, summary.buckets().size());
        assertEquals("Butterfly", summary.buckets().get(0).key()); // 950k + 420k = 1.37M
        assertEquals("Stiga", summary.buckets().get(1).key()); // 1.2M
        assertEquals(StatsApplicationService.OTHER_BUCKET_KEY, summary.buckets().get(2).key());
        assertTrue(summary.buckets().get(2).isOther());
        assertEquals(2, summary.buckets().get(2).count()); // Yasaka + Donic

        PageResult<StatEquipmentItem> otherDrill = svc.drillDown(new DrillDownQuery(
                allBlades, StatDimension.BRAND, StatMetric.ESTIMATED_SALES,
                StatsApplicationService.OTHER_BUCKET_KEY, 3, SortBy.RECENT_POPULARITY, 0, 10
        ));
        assertEquals(2, otherDrill.totalElements());
        assertEquals("Ma Lin EO", otherDrill.items().get(0).name());
    }

    @Test
    void filtersByWeightConstructionAndOuterPlyAndRecommendsDonutForLowCardinality() {
        List<Blade> blades = List.of(
                blade("b1", "Butterfly", "Viscaria", EquipmentCategory.OFF, BladeConstruction.OUTER_COMPOSITE, List.of("Koto", "ALC"), 88, "950000", "9.7"),
                blade("b2", "Butterfly", "Innerforce ALC", EquipmentCategory.OFF, BladeConstruction.INNER_COMPOSITE, List.of("Limba", "ALC"), 85, "420000", "9.0"),
                blade("b3", "Stiga", "Allround Classic", EquipmentCategory.ALL, BladeConstruction.ALL_WOOD, List.of("Limba", "Ayous"), 82, "1200000", "8.1")
        );

        StatsApplicationService svc = new StatsApplicationService(
                bladeRepo(blades), rubberRepo(List.of()), reviewRepo(Map.of()), plyRepo()
        );

        StatsFilter lightLimba = new StatsFilter(
                EquipmentTargetType.BLADE, null, null, null, null, "Limba",
                null, 86, null, null, null, null, null, null
        );
        StatsSummary summary = svc.computeStats(new StatsQuery(lightLimba, StatDimension.CONSTRUCTION, StatMetric.COUNT, 8));

        assertEquals(2, summary.totalMatching());
        assertEquals(ChartHint.DONUT, summary.recommendedChart());
        assertEquals(2, summary.buckets().size());
        assertNotNull(summary.kpis().avgWeightGrams());
        assertEquals(83.5, summary.kpis().avgWeightGrams());
    }

    @Test
    void aggregatesRubbersByHardnessBucketsAndFacets() {
        List<Rubber> rubbers = List.of(
                rubber("r1", "Butterfly", "Zyre 03", RubberType.BACKSIDE, EquipmentCategory.OFF_PLUS, "44°", false, "460000", "9.4"),
                rubber("r2", "DHS", "Hurricane 3 Neo", RubberType.BACKSIDE, EquipmentCategory.OFF, "52° Hard", true, "4200000", "9.5"),
                rubber("r3", "Butterfly", "Rozena", RubberType.BACKSIDE, EquipmentCategory.OFF_MINUS, "41° Medium-Soft", false, "2600000", "9.1")
        );

        StatsApplicationService svc = new StatsApplicationService(
                bladeRepo(List.of()), rubberRepo(rubbers), reviewRepo(Map.of()), plyRepo()
        );

        StatsFacets facets = svc.getFacets(EquipmentTargetType.RUBBER);
        assertEquals("Butterfly", facets.brands().get(0));
        assertEquals(41.0, facets.minHardnessDegrees());
        assertEquals(52.0, facets.maxHardnessDegrees());

        StatsFilter allRubbers = new StatsFilter(EquipmentTargetType.RUBBER, null, null, null, null, null, null, null, null, null, null, null, null, null);
        StatsSummary summary = svc.computeStats(new StatsQuery(allRubbers, StatDimension.HARDNESS_BUCKET, StatMetric.AVG_RECENT_POPULARITY, 8));

        assertEquals(3, summary.totalMatching());
        assertEquals("40-43", summary.buckets().get(0).key());
        assertEquals("44-47", summary.buckets().get(1).key());
        assertEquals("51+", summary.buckets().get(2).key());
        assertEquals(9.4, summary.buckets().get(1).metricValue());
    }

    @Test
    void filtersProPlayersByTagQueryAndAggregatesPlayedBrandsWithDrilldown() {
        List<ProPlayer> players = List.of(
                proPlayer("p1", "Fan Zhendong", "MALE", "China", 1,
                        List.of("Attaquant", "Topspin forte rotation", "Plaque collante / hybride CD"),
                        "Butterfly Fan Zhendong ALC", "DHS Hurricane 3 Neo", "Butterfly Dignics 09C"),
                proPlayer("p2", "Matsushima Sora", "MALE", "Japan", 2,
                        List.of("Attaquant", "Topspin coup droit puissant", "Topspin forte rotation"),
                        "Butterfly Fan Zhendong ALC", "Butterfly Dignics 09C", "Butterfly Zyre-03"),
                proPlayer("p3", "Ruwen Filus", "MALE", "Germany", 35,
                        List.of("Défenseur", "Défense moderne (chop + contre-attaque)", "Picot long revers"),
                        "Butterfly Diode V", "Butterfly Tenergy 05", "Butterfly Feint Long III")
        );

        StatsApplicationService svc = new StatsApplicationService(
                bladeRepo(List.of()), rubberRepo(List.of()), reviewRepo(Map.of()), plyRepo(), proRepo(players)
        );

        ProStatsFacets facets = svc.getProFacets();
        assertTrue(facets.tags().contains("Topspin forte rotation"));
        assertTrue(facets.brands().contains("Butterfly"));

        // Free-text tag query "rotation coup droit" matches p1 (forte rotation + CD) and p2 (coup droit + forte rotation), excludes defender p3
        ProStatsFilter filter = new ProStatsFilter(null, "rotation coup droit", null, null, null, null, null, null, null, null, null, null, null, null, null);
        ProStatsSummary summary = svc.computeProStats(new ProStatsQuery(filter, ProStatDimension.ALL_BRANDS, 8));

        assertEquals(2, summary.totalMatching());
        assertEquals("Butterfly", summary.buckets().get(0).key());
        assertEquals(2, summary.buckets().get(0).count());
        assertEquals(100.0, summary.buckets().get(0).percentage()); // 100% of matching players play Butterfly
        assertEquals("DHS", summary.buckets().get(1).key());
        assertEquals(1, summary.buckets().get(1).count());
        assertEquals(50.0, summary.buckets().get(1).percentage()); // 50% play DHS

        PageResult<ProStatsPlayerItem> dhsPlayers = svc.drillDownPro(new ProDrillDownQuery(
                filter, ProStatDimension.ALL_BRANDS, "DHS", 8, 0, 10
        ));
        assertEquals(1, dhsPlayers.totalElements());
        assertEquals("Fan Zhendong", dhsPlayers.items().get(0).name());
    }

    @Test
    void filtersProPlayersByBladeModelAndReturnsPlayStyleTagProportions() {
        List<ProPlayer> players = List.of(
                proPlayer("p1", "Player A", "MALE", "China", 1,
                        List.of("Attaquant", "Topspin des deux côtés", "Plaque collante / hybride CD"),
                        "Butterfly Viscaria", "DHS Hurricane 3 Neo", "Butterfly Dignics 09C"),
                proPlayer("p2", "Player B", "MALE", "Japan", 4,
                        List.of("Attaquant", "Topspin des deux côtés", "Revêtement tensor / haute vitesse"),
                        "Butterfly Viscaria", "Butterfly Dignics 05", "Butterfly Dignics 05"),
                proPlayer("p3", "Player C", "MALE", "Germany", 20,
                        List.of("Défenseur", "Picot long revers"),
                        "Butterfly Diode V", "Butterfly Tenergy 05", "Butterfly Feint Long III")
        );

        StatsApplicationService svc = new StatsApplicationService(
                bladeRepo(List.of()), rubberRepo(List.of()), reviewRepo(Map.of()), plyRepo(), proRepo(players)
        );

        ProStatsFacets facets = svc.getProFacets();
        assertEquals("Butterfly Viscaria", facets.bladeModels().get(0));

        // Reverse scenario: Input = Blade "Butterfly Viscaria" -> Output = PLAY_STYLE_TAG proportions
        ProStatsFilter viscariaFilter = new ProStatsFilter(
                null, null, null, null, null, null, null, null,
                null, null, null, null,
                List.of("Butterfly Viscaria"), null, null
        );
        ProStatsSummary tagSummary = svc.computeProStats(new ProStatsQuery(viscariaFilter, ProStatDimension.PLAY_STYLE_TAG, 8));

        assertEquals(2, tagSummary.totalMatching());
        assertEquals(ChartHint.HORIZONTAL_BAR, tagSummary.recommendedChart());
        assertEquals("Attaquant", tagSummary.buckets().get(0).key());
        assertEquals(100.0, tagSummary.buckets().get(0).percentage());
        assertTrue(tagSummary.buckets().stream().anyMatch(b -> b.key().equals("Plaque collante / hybride CD") && b.percentage() == 50.0));
        assertTrue(tagSummary.buckets().stream().noneMatch(b -> b.key().equals("Défenseur")));
    }

    private static Blade blade(String slug, String brand, String name, EquipmentCategory cat,
                               BladeConstruction construction, List<String> plies, int weight,
                               String sales, String recent) {
        return new Blade(
                BladeId.newId(), slug, brand, name, "Shakehand", cat,
                new BladeComposition(construction, plies.size(), plies, null),
                new EquipmentRatings(85.0, null, 80.0, null), weight, new BigDecimal("5.8"),
                List.of("Flared"), "/api/images/blades/" + slug + ".jpg",
                Map.of("estimatedSales", sales, "recentPopularity", recent)
        );
    }

    private static Rubber rubber(String slug, String brand, String name, RubberType type,
                                 EquipmentCategory cat, String hardness, boolean tacky,
                                 String sales, String recent) {
        return new Rubber(
                RubberId.newId(), slug, brand, name, type, cat, hardness,
                new EquipmentRatings(90.0, 92.0, 82.0, null), List.of("2.1"), tacky,
                "/api/images/rubbers/" + slug + ".jpg",
                Map.of("estimatedSales", sales, "recentPopularity", recent)
        );
    }

    private static ProPlayer proPlayer(
            String slug, String name, String gender, String country, int rank,
            List<String> tags, String blade, String fh, String bh
    ) {
        return new ProPlayer(
                ProPlayerId.newId(), slug, name, gender, country, 1998,
                DominantHand.RIGHT, ProGrip.SHAKEHAND, ProPlayingStyle.ATTACK, tags,
                rank, rank, null,
                new ProEquipmentLink(blade, null, null),
                new ProEquipmentLink(fh, null, null),
                new ProEquipmentLink(bh, null, null),
                "HIGH", 2, List.of("tabletennis.guide"), null
        );
    }

    private static ProPlayerRepository proRepo(List<ProPlayer> items) {
        return new ProPlayerRepository() {
            @Override public List<ProPlayer> saveAll(List<ProPlayer> players) { return players; }
            @Override public Optional<ProPlayer> findById(ProPlayerId id) { return Optional.empty(); }
            @Override public Optional<ProPlayer> findBySlug(String slug) { return Optional.empty(); }
            @Override public List<ProPlayer> findAll() { return items; }
            @Override public PageResult<ProPlayer> search(String q, String g, ProPlayingStyle s, ProGrip gr, String c, int p, int sz) { return new PageResult<>(List.of(), 0, 20, 0, 0); }
            @Override public List<String> findDistinctCountries() { return List.of(); }
            @Override public List<ProPlayer> findByLinkedBladeId(BladeId bladeId) { return List.of(); }
            @Override public List<ProPlayer> findByLinkedRubberId(RubberId rubberId) { return List.of(); }
            @Override public long count() { return items.size(); }
        };
    }

    private static PlyMaterialRepository plyRepo() {
        List<PlyMaterial> list = List.of(
                new PlyMaterial(PlyMaterialId.newId(), "limba", "Limba", List.of(), PlyMaterialKind.WOOD, "Soft outer wood", 0.55, 2.5, 10000, 670),
                new PlyMaterial(PlyMaterialId.newId(), "koto", "Koto", List.of(), PlyMaterialKind.WOOD, "Crisp outer wood", 0.62, 3.4, 12000, 900),
                new PlyMaterial(PlyMaterialId.newId(), "walnut", "Walnut", List.of(), PlyMaterialKind.WOOD, "Hard outer wood", 0.65, 4.0, 11500, 1010)
        );
        return new PlyMaterialRepository() {
            @Override public List<PlyMaterial> findAll() { return list; }
            @Override public long count() { return list.size(); }
            @Override public List<PlyMaterial> saveAll(List<PlyMaterial> materials) { return materials; }
        };
    }

    private static BladeRepository bladeRepo(List<Blade> items) {
        return new BladeRepository() {
            @Override public Blade save(Blade b) { return b; }
            @Override public Optional<Blade> findById(BladeId id) { return Optional.empty(); }
            @Override public Optional<Blade> findBySlug(String slug) { return Optional.empty(); }
            @Override public boolean existsBySlugAndIdNot(String s, BladeId id) { return false; }
            @Override public PageResult<Blade> search(String q, String b, EquipmentCategory c, BladeConstruction co, Integer w, int p, int s) { return new PageResult<>(List.of(), 0, 20, 0, 0); }
            @Override public List<Blade> findAll() { return items; }
            @Override public List<String> findDistinctBrands() { return List.of(); }
            @Override public long count() { return items.size(); }
        };
    }

    private static RubberRepository rubberRepo(List<Rubber> items) {
        return new RubberRepository() {
            @Override public Rubber save(Rubber r) { return r; }
            @Override public Optional<Rubber> findById(RubberId id) { return Optional.empty(); }
            @Override public Optional<Rubber> findBySlug(String s) { return Optional.empty(); }
            @Override public boolean existsBySlugAndIdNot(String s, RubberId id) { return false; }
            @Override public PageResult<Rubber> search(String q, String b, RubberType t, EquipmentCategory c, int p, int s) { return new PageResult<>(List.of(), 0, 20, 0, 0); }
            @Override public List<Rubber> findAll() { return items; }
            @Override public List<String> findDistinctBrands() { return List.of(); }
            @Override public long count() { return items.size(); }
        };
    }

    private static ExpertReviewRepository reviewRepo(Map<UUID, ExpertReviewRepository.ReviewCounts> counts) {
        return new ExpertReviewRepository() {
            @Override public List<ExpertReview> findByTarget(EquipmentTargetType t, UUID id) { return List.of(); }
            @Override public Map<UUID, List<ExpertReview>> findByTargets(EquipmentTargetType t, Collection<UUID> ids) { return Map.of(); }
            @Override public Map<UUID, ReviewCounts> countByTargets(EquipmentTargetType t, Collection<UUID> ids) { return counts; }
            @Override public List<ExpertReview> saveAll(List<ExpertReview> r) { return r; }
            @Override public void deleteByIds(Collection<ReviewId> ids) {}
        };
    }
}
