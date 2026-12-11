package com.tabletennisbusiness.app.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeComposition;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.discovery.EquipmentCardMatch;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentRatings;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterial;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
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
import com.tabletennisbusiness.app.infrastructure.seed.PlyMaterialDataSeeder;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlyMaterialSearchTest {

    @Test
    void seedsAllPlyMaterialsFromStervinouGlossaryAndEnrichesBladeRecommendations() throws Exception {
        List<PlyMaterial> store = new ArrayList<>();
        PlyMaterialRepository plyRepo = new PlyMaterialRepository() {
            @Override public List<PlyMaterial> findAll() { return store; }
            @Override public List<PlyMaterial> saveAll(List<PlyMaterial> materials) { store.addAll(materials); return materials; }
            @Override public long count() { return store.size(); }
        };

        PlyMaterialDataSeeder seeder = new PlyMaterialDataSeeder(plyRepo, new ObjectMapper());
        seeder.run(new DefaultApplicationArguments());

        assertTrue(store.size() >= 90, "Expected >= 90 ply materials seeded from stervinou glossary, got " + store.size());

        Blade ayousBlade = new Blade(
                BladeId.newId(), "blade-ayous", "TestBrand", "Alpha Five", "Shakehand", EquipmentCategory.ALL_PLUS,
                new BladeComposition(BladeConstruction.ALL_WOOD, 5, List.of("Limba", "Ayous", "Ayous", "Ayous", "Limba"), null),
                new EquipmentRatings(78.0, null, 85.0, null), 82, new BigDecimal("5.7"),
                List.of("Flared"), "/api/images/blades/a.jpg", Map.of()
        );
        Blade ebonyBlade = new Blade(
                BladeId.newId(), "blade-ebony", "TestBrand", "Beta Ebony", "Shakehand", EquipmentCategory.OFF,
                new BladeComposition(BladeConstruction.ALL_WOOD, 5, List.of("Ebony", "Spruce", "Kiri", "Spruce", "Ebony"), null),
                new EquipmentRatings(90.0, null, 72.0, null), 92, new BigDecimal("6.2"),
                List.of("Flared"), "/api/images/blades/b.jpg", Map.of()
        );

        DiscoveryApplicationService discovery = new DiscoveryApplicationService(
                bladeRepo(List.of(ebonyBlade, ayousBlade)),
                rubberRepo(),
                emptyReviewRepo(),
                plyRepo,
                TextEmbeddingPort.disabled(),
                EquipmentVectorIndexPort.noop()
        );

        // 1. Alias resolution ("Abachi" -> Ayous) + lightweight & flexible mechanical traits
        List<EquipmentCardMatch> aliasResults = discovery.discover(new DiscoverEquipmentCardsUseCase.DiscoverQuery(
                "Bois Abachi leger flexible toucher doux",
                EquipmentTargetType.BLADE, null, null, null, null, null, Set.of(), 5
        ));
        assertEquals("Alpha Five", aliasResults.get(0).equipment().name());
        assertTrue(aliasResults.get(0).matchInfo().matchPercentage() > aliasResults.get(1).matchInfo().matchPercentage() + 20);

        // 2. Embedding document enrichment automatically includes Limba & Ayous properties
        String doc = EquipmentEmbeddingIndexer.buildDocument(ayousBlade, List.of(), store);
        assertTrue(doc.contains("Outer ply Limba"), "Expected outer ply Limba in embedding passage: " + doc);
        assertTrue(doc.contains("Ply Ayous"), "Expected Ayous in embedding passage: " + doc);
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

    private static RubberRepository rubberRepo() {
        return new RubberRepository() {
            @Override public Rubber save(Rubber r) { return r; }
            @Override public Optional<Rubber> findById(RubberId id) { return Optional.empty(); }
            @Override public Optional<Rubber> findBySlug(String s) { return Optional.empty(); }
            @Override public boolean existsBySlugAndIdNot(String s, RubberId id) { return false; }
            @Override public PageResult<Rubber> search(String q, String b, RubberType t, EquipmentCategory c, int p, int s) { return new PageResult<>(List.of(), 0, 20, 0, 0); }
            @Override public List<Rubber> findAll() { return List.of(); }
            @Override public List<String> findDistinctBrands() { return List.of(); }
            @Override public long count() { return 0; }
        };
    }

    private static ExpertReviewRepository emptyReviewRepo() {
        return new ExpertReviewRepository() {
            @Override public List<ExpertReview> findByTarget(EquipmentTargetType t, UUID id) { return List.of(); }
            @Override public Map<UUID, List<ExpertReview>> findByTargets(EquipmentTargetType t, Collection<UUID> ids) { return Map.of(); }
            @Override public Map<UUID, ReviewCounts> countByTargets(EquipmentTargetType t, Collection<UUID> ids) { return Map.of(); }
            @Override public List<ExpertReview> saveAll(List<ExpertReview> r) { return r; }
            @Override public void deleteByIds(Collection<ReviewId> ids) {}
        };
    }
}
