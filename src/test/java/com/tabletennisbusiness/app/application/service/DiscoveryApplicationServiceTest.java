package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeComposition;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.discovery.EquipmentCardMatch;
import com.tabletennisbusiness.app.domain.model.discovery.SimilarityModifier;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentRatings;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterial;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterialId;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterialKind;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.review.ReviewAuthorType;
import com.tabletennisbusiness.app.domain.model.review.ReviewId;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;
import com.tabletennisbusiness.app.domain.port.in.DiscoverEquipmentCardsUseCase;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
import com.tabletennisbusiness.app.domain.port.out.EquipmentVectorIndexPort;
import com.tabletennisbusiness.app.domain.port.out.ExpertReviewRepository;
import com.tabletennisbusiness.app.domain.port.out.PlyMaterialRepository;
import com.tabletennisbusiness.app.domain.port.out.RubberRepository;
import com.tabletennisbusiness.app.domain.port.out.TextEmbeddingPort;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiscoveryApplicationServiceTest {

    @Test
    void ranksMatchingInnerCarbonBladeAboveDefensiveAllWoodBlade() {
        Blade innerAlc = blade("butterfly-innerforce-alc", "Butterfly", "Innerforce Layer ALC",
                EquipmentCategory.OFF, BladeConstruction.INNER_COMPOSITE,
                List.of("Limba", "Limba", "ALC", "Ayous", "ALC", "Limba", "Limba"), 86);
        Blade defWood = blade("butterfly-diode-v", "Butterfly", "Diode V",
                EquipmentCategory.DEF, BladeConstruction.ALL_WOOD,
                List.of("Planchonello", "Koto", "Ayous", "Koto", "Planchonello"), 97);

        ExpertReview innerReview = new ExpertReview(
                ReviewId.newId(), EquipmentTargetType.BLADE, innerAlc.id().value(),
                ReviewAuthorType.COACH, "Coach Marc", "DEJEPS", "OFF",
                "- Excellent contrôle et toucher bois grâce au Limba externe\n- Idéal attaquant topspin",
                Instant.now(), Instant.now()
        );

        DiscoveryApplicationService discovery = new DiscoveryApplicationService(
                bladeRepo(List.of(defWood, innerAlc)),
                rubberRepo(List.of()),
                reviewRepo(Map.of(innerAlc.id().value(), List.of(innerReview)))
        );
        List<EquipmentCardMatch> cards = discovery.discover(new DiscoverEquipmentCardsUseCase.DiscoverQuery(
                "Bois carbone interne autour de 86g avec bon contrôle pour attaquant topspin Limba",
                EquipmentTargetType.BLADE, null, null, null, null, null, Set.of(), 10
        ));

        assertEquals(2, cards.size());
        assertEquals("Innerforce Layer ALC", cards.get(0).equipment().name());
        assertTrue(cards.get(0).matchInfo().matchPercentage() > cards.get(1).matchInfo().matchPercentage());
        assertFalse(cards.get(0).reviews().isEmpty());
    }

    @Test
    void respectsNegationsAndWeightUpperBound() {
        Blade fastCarbon = blade("viscaria-super-alc", "Butterfly", "Viscaria Super ALC",
                EquipmentCategory.OFF_PLUS, BladeConstruction.OUTER_COMPOSITE,
                List.of("Koto", "SALC", "Limba", "Kiri", "Limba", "SALC", "Koto"), 91);
        Blade lightWood = blade("stiga-allround-classic", "Stiga", "Allround Classic",
                EquipmentCategory.ALL, BladeConstruction.ALL_WOOD,
                List.of("Limba", "Ayous", "Ayous", "Ayous", "Limba"), 82);

        DiscoveryApplicationService discovery = new DiscoveryApplicationService(
                bladeRepo(List.of(fastCarbon, lightWood)),
                rubberRepo(List.of()),
                reviewRepo(Map.of())
        );

        List<EquipmentCardMatch> cards = discovery.discover(new DiscoverEquipmentCardsUseCase.DiscoverQuery(
                "Bois sans carbone pas trop rapide moins de 85g toucher",
                EquipmentTargetType.BLADE, null, null, null, null, null, Set.of(), 10
        ));

        assertEquals("Allround Classic", cards.get(0).equipment().name());
        assertTrue(cards.get(0).matchInfo().matchPercentage() > cards.get(1).matchInfo().matchPercentage() + 25);
        assertTrue(cards.get(0).matchInfo().matchedHighlights().stream().anyMatch(h -> h.contains("Sans carbone") || h.contains("82g")));
    }

    @Test
    void handlesFrenchPingSynonymsHardnessDegreesAndTypoTolerance() {
        Rubber forgivingBackhand = new Rubber(
                RubberId.newId(), "butterfly-rozena", "Butterfly", "Rozena",
                RubberType.BACKSIDE, EquipmentCategory.OFF_MINUS, "42.5° Medium-Soft",
                new EquipmentRatings(83.0, 86.0, 90.0, null), List.of("1.9", "2.1"),
                false, "/api/images/rubbers/rozena.jpg", Map.of()
        );
        Rubber hardChinese = new Rubber(
                RubberId.newId(), "dhs-hurricane-3", "DHS", "Hurricane 3 Neo",
                RubberType.BACKSIDE, EquipmentCategory.OFF_PLUS, "52° Hard",
                new EquipmentRatings(88.0, 95.0, 72.0, null), List.of("2.15"),
                true, "/api/images/rubbers/h3.jpg", Map.of()
        );

        ExpertReview rozenaReview = new ExpertReview(
                ReviewId.newId(), EquipmentTargetType.RUBBER, forgivingBackhand.id().value(),
                ReviewAuthorType.MANUFACTURER, "Butterfly", "Fiche constructeur", "OFF-",
                "- Forgiving rubber with high throw angle and easy backhand topspin control",
                Instant.now(), Instant.now()
        );

        DiscoveryApplicationService discovery = new DiscoveryApplicationService(
                bladeRepo(List.of()),
                rubberRepo(List.of(hardChinese, forgivingBackhand)),
                reviewRepo(Map.of(forgivingBackhand.id().value(), List.of(rozenaReview)))
        );

        List<EquipmentCardMatch> cards = discovery.discover(new DiscoverEquipmentCardsUseCase.DiscoverQuery(
                "Backside non collant rejet haut tolerant 42.5° pour revers buterfly",
                EquipmentTargetType.RUBBER, null, null, null, null, null, Set.of(), 10
        ));

        assertEquals("Rozena", cards.get(0).equipment().name());
        assertTrue(cards.get(0).matchInfo().matchPercentage() > cards.get(1).matchInfo().matchPercentage() + 20);
    }

    @Test
    void fusesVectorSimilarityIntoHybridRanking() {
        Blade b1 = blade("blade-a", "BrandA", "Model A", EquipmentCategory.ALL_PLUS, BladeConstruction.ALL_WOOD, List.of("Limba"), 85);
        Blade b2 = blade("blade-b", "BrandB", "Model B", EquipmentCategory.ALL_PLUS, BladeConstruction.ALL_WOOD, List.of("Limba"), 85);

        TextEmbeddingPort fakeEmbedding = new TextEmbeddingPort() {
            @Override public boolean isEnabled() { return true; }
            @Override public int dimensions() { return 4; }
            @Override public float[] embedQuery(String q) { return new float[]{1f, 0f, 0f, 0f}; }
            @Override public float[] embedPassage(String p) { return new float[]{1f, 0f, 0f, 0f}; }
        };
        EquipmentVectorIndexPort fakeIndex = new EquipmentVectorIndexPort() {
            @Override public boolean isAvailable() { return true; }
            @Override public Map<UUID, String> findContentHashes(EquipmentTargetType t) { return Map.of(); }
            @Override public Optional<float[]> findEmbedding(EquipmentTargetType t, UUID id) { return Optional.empty(); }
            @Override public void upsert(EquipmentTargetType t, UUID id, String h, float[] e) {}
            @Override public Map<UUID, Double> searchSimilar(EquipmentTargetType t, float[] q, int topK) {
                return Map.of(b2.id().value(), 0.89, b1.id().value(), 0.73);
            }
        };

        DiscoveryApplicationService discovery = new DiscoveryApplicationService(
                bladeRepo(List.of(b1, b2)), rubberRepo(List.of()), reviewRepo(Map.of()),
                fakeEmbedding, fakeIndex
        );

        List<EquipmentCardMatch> cards = discovery.discover(new DiscoverEquipmentCardsUseCase.DiscoverQuery(
                "equilibre polyvalent", EquipmentTargetType.BLADE, null, null, null, null, null, Set.of(), 10
        ));

        assertEquals("Model B", cards.get(0).equipment().name());
        assertTrue(cards.get(0).matchInfo().matchedHighlights().contains("Pertinence sémantique"));
    }

    @Test
    void estimatedSalesInfluencesMatchRankingAndScoreWithoutOverridingConstraints() {
        Blade bestsellerAlc = new Blade(
                BladeId.newId(), "bestseller-alc", "BrandX", "Pro ALC Classic",
                "Shakehand", EquipmentCategory.OFF,
                new BladeComposition(BladeConstruction.OUTER_COMPOSITE, 7, List.of("Koto", "ALC", "Limba", "Kiri", "Limba", "ALC", "Koto"), "5+2 ALC"),
                new EquipmentRatings(90.0, null, 80.0, null), 87, new BigDecimal("5.8"),
                List.of("Flared"), "/api/images/blades/bestseller-alc.jpg",
                Map.of("estimatedSales", "950000")
        );
        Blade nicheAlc = new Blade(
                BladeId.newId(), "niche-alc", "BrandY", "Niche ALC Model",
                "Shakehand", EquipmentCategory.OFF,
                new BladeComposition(BladeConstruction.OUTER_COMPOSITE, 7, List.of("Koto", "ALC", "Limba", "Kiri", "Limba", "ALC", "Koto"), "5+2 ALC"),
                new EquipmentRatings(90.0, null, 80.0, null), 87, new BigDecimal("5.8"),
                List.of("Flared"), "/api/images/blades/niche-alc.jpg",
                Map.of("estimatedSales", "4500")
        );
        Blade nicheAllWood = new Blade(
                BladeId.newId(), "niche-wood", "BrandZ", "Niche Pure Wood",
                "Shakehand", EquipmentCategory.ALL,
                new BladeComposition(BladeConstruction.ALL_WOOD, 5, List.of("Limba", "Ayous", "Ayous", "Ayous", "Limba"), "5 Wood"),
                new EquipmentRatings(74.0, null, 92.0, null), 82, new BigDecimal("5.5"),
                List.of("Flared"), "/api/images/blades/niche-wood.jpg",
                Map.of("estimatedSales", "6000")
        );

        DiscoveryApplicationService discovery = new DiscoveryApplicationService(
                bladeRepo(List.of(nicheAlc, bestsellerAlc, nicheAllWood)),
                rubberRepo(List.of()),
                reviewRepo(Map.of())
        );

        // 1. Equal technical specs: higher estimatedSales wins and gets Best-seller badge
        List<EquipmentCardMatch> alcCards = discovery.discover(new DiscoverEquipmentCardsUseCase.DiscoverQuery(
                "Bois carbone externe ALC OFF", EquipmentTargetType.BLADE, null, null, null, null, null, Set.of(), 10
        ));
        assertEquals("Pro ALC Classic", alcCards.get(0).equipment().name());
        assertEquals("Niche ALC Model", alcCards.get(1).equipment().name());
        assertTrue(alcCards.get(0).matchInfo().matchPercentage() > alcCards.get(1).matchInfo().matchPercentage());
        assertTrue(alcCards.get(0).matchInfo().matchedHighlights().contains("Best-seller"));

        // 2. Explicit negation ("sans carbone"): technical constraint still beats high sales
        List<EquipmentCardMatch> woodCards = discovery.discover(new DiscoverEquipmentCardsUseCase.DiscoverQuery(
                "Bois sans carbone moins de 85g ALL", EquipmentTargetType.BLADE, null, null, null, null, null, Set.of(), 10
        ));
        assertEquals("Niche Pure Wood", woodCards.get(0).equipment().name());
        assertTrue(woodCards.get(0).matchInfo().matchPercentage() > woodCards.get(1).matchInfo().matchPercentage() + 20);
    }

    @Test
    void estimatedSalesInfluencesRubberRanking() {
        Rubber popular = new Rubber(
                RubberId.newId(), "popular-off", "BrandA", "Top Spin Pro",
                RubberType.BACKSIDE, EquipmentCategory.OFF, "47.5°",
                new EquipmentRatings(90.0, 92.0, 82.0, null), List.of("2.1"),
                false, "/api/images/rubbers/a.jpg", Map.of("estimatedSales", "3200000")
        );
        Rubber obscure = new Rubber(
                RubberId.newId(), "obscure-off", "BrandB", "Unknown Spin Pro",
                RubberType.BACKSIDE, EquipmentCategory.OFF, "47.5°",
                new EquipmentRatings(90.0, 92.0, 82.0, null), List.of("2.1"),
                false, "/api/images/rubbers/b.jpg", Map.of("estimatedSales", "12000")
        );

        DiscoveryApplicationService discovery = new DiscoveryApplicationService(
                bladeRepo(List.of()),
                rubberRepo(List.of(obscure, popular)),
                reviewRepo(Map.of())
        );

        List<EquipmentCardMatch> cards = discovery.discover(new DiscoverEquipmentCardsUseCase.DiscoverQuery(
                "Backside offensif 47.5°", EquipmentTargetType.RUBBER, null, null, null, null, null, Set.of(), 10
        ));
        assertEquals("Top Spin Pro", cards.get(0).equipment().name());
        assertTrue(cards.get(0).matchInfo().matchPercentage() > cards.get(1).matchInfo().matchPercentage());
    }

    @Test
    void recentPopularityBoostsTrendingNewReleaseAboveDecliningLegacyClassic() {
        Rubber zyre = new Rubber(
                RubberId.newId(), "butterfly-zyre-03", "Butterfly", "Zyre 03",
                RubberType.BACKSIDE, EquipmentCategory.OFF_PLUS, "44°",
                new EquipmentRatings(94.0, 95.0, 80.0, null), List.of("2.5", "2.7"),
                false, "/api/images/rubbers/zyre.jpg",
                Map.of("estimatedSales", "460000", "recentPopularity", "9.4")
        );
        Rubber legacy = new Rubber(
                RubberId.newId(), "butterfly-legacy-off", "Butterfly", "Legacy Classic",
                RubberType.BACKSIDE, EquipmentCategory.OFF_PLUS, "44°",
                new EquipmentRatings(94.0, 95.0, 80.0, null), List.of("2.5", "2.7"),
                false, "/api/images/rubbers/legacy.jpg",
                Map.of("estimatedSales", "12000000", "recentPopularity", "4.3")
        );

        DiscoveryApplicationService discovery = new DiscoveryApplicationService(
                bladeRepo(List.of()),
                rubberRepo(List.of(legacy, zyre)),
                reviewRepo(Map.of())
        );

        List<EquipmentCardMatch> cards = discovery.discover(new DiscoverEquipmentCardsUseCase.DiscoverQuery(
                "Backside OFF+ tendance Butterfly", EquipmentTargetType.RUBBER, null, null, null, null, null, Set.of(), 10
        ));
        assertEquals("Zyre 03", cards.get(0).equipment().name());
        assertTrue(cards.get(0).matchInfo().matchPercentage() > cards.get(1).matchInfo().matchPercentage());
        assertTrue(cards.get(0).matchInfo().matchedHighlights().contains("Tendance 12m"));
    }

    @Test
    void penalizesAndCapsBladesMissingExplicitlyRequestedPlyMaterial() {
        PlyMaterial hinoki = new PlyMaterial(
                PlyMaterialId.newId(), "hinoki", "Hinoki", List.of("Japanese Cypress", "Kiso Hinoki"),
                PlyMaterialKind.WOOD, "Japanese cypress prized for soft feel and speed.", 0.43, null, null, 550
        );
        PlyMaterial limba = new PlyMaterial(
                PlyMaterialId.newId(), "limba", "Limba", List.of("Korina"),
                PlyMaterialKind.WOOD, "Classic European topspin wood.", 0.55, 2.4, 10490, 670
        );
        PlyMaterialRepository plyRepo = new PlyMaterialRepository() {
            @Override public List<PlyMaterial> findAll() { return List.of(hinoki, limba); }
            @Override public List<PlyMaterial> saveAll(List<PlyMaterial> m) { return m; }
            @Override public long count() { return 2; }
        };

        Blade limbaAllround = new Blade(
                BladeId.newId(), "joola-baseline-allround", "JOOLA", "JOOLA BASEline Allround",
                "Shakehand", EquipmentCategory.ALL,
                new BladeComposition(BladeConstruction.ALL_WOOD, 5, List.of("Limba", "Ayous", "Ayous", "Ayous", "Limba"), "5 Wood"),
                new EquipmentRatings(75.0, null, 90.0, null), 83, new BigDecimal("6.5"),
                List.of("Flared"), "/api/images/blades/joola.jpg",
                Map.of("estimatedSales", "36000", "recentPopularity", "6.2")
        );
        Blade hinokiBlade = new Blade(
                BladeId.newId(), "nittaku-hinoki-allplus", "Nittaku", "Nittaku Hinoki Allround",
                "Shakehand", EquipmentCategory.ALL_PLUS,
                new BladeComposition(BladeConstruction.ALL_WOOD, 5, List.of("Hinoki", "Ayous", "Ayous", "Ayous", "Hinoki"), "5 Wood"),
                new EquipmentRatings(80.0, null, 88.0, null), 82, new BigDecimal("6.0"),
                List.of("Flared"), "/api/images/blades/hinoki.jpg", Map.of()
        );

        Blade hinokiOffPlusNullCategory = new Blade(
                BladeId.newId(), "victas-koki-niwa-zc-inner", "Victas", "Victas Koki Niwa ZC Inner", "Shakehand", null,
                new BladeComposition(BladeConstruction.COMPOSITE, 5, List.of("Hinoki", "Zexion", "Kiri", "Zexion", "Hinoki"), null),
                new EquipmentRatings(null, null, null, null), 89, null,
                List.of("Flared"), "/api/images/blades/victas.jpg",
                Map.of("bladeType", "Offensive shakehand racket", "estimatedSales", "56000", "recentPopularity", "8.1")
        );

        DiscoveryApplicationService discovery = new DiscoveryApplicationService(
                bladeRepo(List.of(limbaAllround, hinokiOffPlusNullCategory, hinokiBlade)),
                rubberRepo(List.of()),
                reviewRepo(Map.of()),
                plyRepo,
                TextEmbeddingPort.disabled(),
                EquipmentVectorIndexPort.noop()
        );

        List<EquipmentCardMatch> cards = discovery.discover(new DiscoverEquipmentCardsUseCase.DiscoverQuery(
                "hinoki allround", EquipmentTargetType.BLADE, null, null, null, null, null, Set.of(), 10
        ));

        assertEquals("Nittaku Hinoki Allround", cards.get(0).equipment().name());
        assertTrue(cards.get(0).matchInfo().matchPercentage() >= 75,
                "Expected real Hinoki Allround blade to score high, got " + cards.get(0).matchInfo().matchPercentage());
        assertTrue(cards.get(1).matchInfo().matchPercentage() <= 52,
                "Expected mismatched candidate (missing Hinoki or OFF instead of ALL) to be capped <= 52%, got " + cards.get(1).matchInfo().matchPercentage());
        assertTrue(cards.get(2).matchInfo().matchPercentage() <= 52,
                "Expected mismatched candidate (missing Hinoki or OFF instead of ALL) to be capped <= 52%, got " + cards.get(2).matchInfo().matchPercentage());
    }

    @Test
    void rejectsQueryWithoutExplicitExclusiveTargetType() {
        assertThrows(IllegalArgumentException.class, () -> new DiscoverEquipmentCardsUseCase.DiscoverQuery(
                "carbone", null, null, null, null, null, null, Set.of(), 10
        ));
    }

    @Test
    void findsSimilarBladesWithLighterAndMoreControlModifiers() {
        Blade source = new Blade(
                BladeId.newId(), "viscaria", "Butterfly", "Viscaria", "Shakehand", EquipmentCategory.OFF,
                new BladeComposition(BladeConstruction.OUTER_COMPOSITE, 7, List.of("Koto", "ALC", "Limba", "Kiri", "Limba", "ALC", "Koto"), null),
                new EquipmentRatings(92.0, null, 70.0, null), 90, new BigDecimal("5.8"),
                List.of("Flared"), "/api/images/blades/viscaria.jpg", Map.of()
        );
        Blade lighterControl = new Blade(
                BladeId.newId(), "innerforce-alc-light", "Butterfly", "Innerforce Layer ALC S", "Shakehand", EquipmentCategory.OFF_MINUS,
                new BladeComposition(BladeConstruction.INNER_COMPOSITE, 7, List.of("Limba", "Limba", "ALC", "Ayous", "ALC", "Limba", "Limba"), null),
                new EquipmentRatings(84.0, null, 85.0, null), 82, new BigDecimal("5.6"),
                List.of("Flared"), "/api/images/blades/inner.jpg", Map.of()
        );
        Blade fasterHeavy = new Blade(
                BladeId.newId(), "primorac-carbon", "Butterfly", "Primorac Carbon", "Shakehand", EquipmentCategory.OFF_PLUS,
                new BladeComposition(BladeConstruction.OUTER_COMPOSITE, 5, List.of("Hinoki", "T5000", "Kiri", "T5000", "Hinoki"), null),
                new EquipmentRatings(99.0, null, 58.0, null), 95, new BigDecimal("6.9"),
                List.of("Flared"), "/api/images/blades/primorac.jpg", Map.of()
        );

        BladeRepository repo = new BladeRepository() {
            final List<Blade> all = List.of(source, lighterControl, fasterHeavy);
            @Override public Blade save(Blade b) { return b; }
            @Override public Optional<Blade> findById(BladeId id) {
                return all.stream().filter(b -> b.id().equals(id)).findFirst();
            }
            @Override public Optional<Blade> findBySlug(String slug) { return Optional.empty(); }
            @Override public boolean existsBySlugAndIdNot(String s, BladeId id) { return false; }
            @Override public PageResult<Blade> search(String q, String b, EquipmentCategory c, BladeConstruction co, Integer w, int p, int s) { return new PageResult<>(List.of(), 0, 20, 0, 0); }
            @Override public List<Blade> findAll() { return all; }
            @Override public List<String> findDistinctBrands() { return List.of("Butterfly"); }
            @Override public long count() { return all.size(); }
        };

        DiscoveryApplicationService discovery = new DiscoveryApplicationService(repo, rubberRepo(List.of()), reviewRepo(Map.of()));

        List<EquipmentCardMatch> moreControl = discovery.findSimilar(new DiscoverEquipmentCardsUseCase.SimilarQuery(
                EquipmentTargetType.BLADE, source.id().value(), SimilarityModifier.MORE_CONTROL, 10
        ));
        assertEquals(2, moreControl.size());
        assertEquals("Innerforce Layer ALC S", moreControl.get(0).equipment().name());

        List<EquipmentCardMatch> faster = discovery.findSimilar(new DiscoverEquipmentCardsUseCase.SimilarQuery(
                EquipmentTargetType.BLADE, source.id().value(), SimilarityModifier.FASTER, 10
        ));
        assertEquals("Primorac Carbon", faster.get(0).equipment().name());

        List<EquipmentCardMatch> lighter = discovery.findSimilar(new DiscoverEquipmentCardsUseCase.SimilarQuery(
                EquipmentTargetType.BLADE, source.id().value(), SimilarityModifier.LIGHTER, 10
        ));
        assertEquals("Innerforce Layer ALC S", lighter.get(0).equipment().name());
    }

    private static Blade blade(String slug, String brand, String name, EquipmentCategory cat,
                               BladeConstruction construction, List<String> plies, int weight) {
        return new Blade(
                BladeId.newId(), slug, brand, name, "Shakehand", cat,
                new BladeComposition(construction, plies.size(), plies, null),
                new EquipmentRatings(80.0, null, 80.0, null), weight, new BigDecimal("5.8"),
                List.of("Flared"), "/api/images/blades/" + slug + ".jpg", Map.of()
        );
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

    private static ExpertReviewRepository reviewRepo(Map<UUID, List<ExpertReview>> reviewsById) {
        return new ExpertReviewRepository() {
            @Override public List<ExpertReview> findByTarget(EquipmentTargetType t, UUID id) { return reviewsById.getOrDefault(id, List.of()); }
            @Override public Map<UUID, List<ExpertReview>> findByTargets(EquipmentTargetType t, Collection<UUID> ids) { return reviewsById; }
            @Override public Map<UUID, ReviewCounts> countByTargets(EquipmentTargetType t, Collection<UUID> ids) { return Map.of(); }
            @Override public List<ExpertReview> saveAll(List<ExpertReview> r) { return r; }
            @Override public void deleteByIds(Collection<ReviewId> ids) {}
        };
    }
}
