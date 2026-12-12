package com.tabletennisbusiness.app.infrastructure.seed;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeComposition;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.equipment.Equipment;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentRatings;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.review.ReviewId;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
import com.tabletennisbusiness.app.domain.port.out.ExpertReviewRepository;
import com.tabletennisbusiness.app.domain.port.out.RubberRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EquipmentDataSeederTest {

    @Test
    void seedsAllBladesAndRubbersFromRealJsonFilesWithoutValidationErrors() {
        List<Blade> savedBlades = new ArrayList<>();
        List<Rubber> savedRubbers = new ArrayList<>();
        List<ExpertReview> savedReviews = new ArrayList<>();

        BladeRepository bladeRepo = new BladeRepository() {
            @Override public Blade save(Blade b) { savedBlades.add(b); return b; }
            @Override public Optional<Blade> findById(BladeId id) { return Optional.empty(); }
            @Override public Optional<Blade> findBySlug(String slug) { return Optional.empty(); }
            @Override public boolean existsBySlugAndIdNot(String s, BladeId id) { return false; }
            @Override public PageResult<Blade> search(String q, String b, EquipmentCategory c, BladeConstruction co, Integer w, int p, int s) { return new PageResult<>(List.of(), 0, 20, 0, 0); }
            @Override public List<Blade> findAll() { return savedBlades; }
            @Override public List<String> findDistinctBrands() { return List.of(); }
            @Override public long count() { return savedBlades.size(); }
        };

        RubberRepository rubberRepo = new RubberRepository() {
            @Override public Rubber save(Rubber r) { savedRubbers.add(r); return r; }
            @Override public Optional<Rubber> findById(RubberId id) { return Optional.empty(); }
            @Override public Optional<Rubber> findBySlug(String s) { return Optional.empty(); }
            @Override public boolean existsBySlugAndIdNot(String s, RubberId id) { return false; }
            @Override public PageResult<Rubber> search(String q, String b, RubberType t, EquipmentCategory c, int p, int s) { return new PageResult<>(List.of(), 0, 20, 0, 0); }
            @Override public List<Rubber> findAll() { return savedRubbers; }
            @Override public List<String> findDistinctBrands() { return List.of(); }
            @Override public long count() { return savedRubbers.size(); }
        };

        ExpertReviewRepository reviewRepo = new ExpertReviewRepository() {
            @Override public List<ExpertReview> findByTarget(EquipmentTargetType t, UUID id) { return List.of(); }
            @Override public Map<UUID, List<ExpertReview>> findByTargets(EquipmentTargetType t, Collection<UUID> ids) { return Map.of(); }
            @Override public Map<UUID, ReviewCounts> countByTargets(EquipmentTargetType t, Collection<UUID> ids) { return Map.of(); }
            @Override public List<ExpertReview> saveAll(List<ExpertReview> reviews) { savedReviews.addAll(reviews); return reviews; }
            @Override public void deleteByIds(Collection<ReviewId> ids) {}
        };

        EquipmentDataSeeder seeder = new EquipmentDataSeeder(bladeRepo, rubberRepo, reviewRepo, new ObjectMapper());
        seeder.run(new DefaultApplicationArguments());

        assertEquals(708, savedBlades.size(), "All 708 blades should seed cleanly");
        assertEquals(636, savedRubbers.size(), "All 636 rubbers should seed cleanly");
        assertTrue(savedReviews.size() >= 1300, "Manufacturer reviews should be generated");
        long withWeight = savedBlades.stream().filter(b -> b.weightGrams() != null).count();
        assertTrue(withWeight >= 350, "Blades should include weight specs from equipment.json");

        long bladesWithSales = savedBlades.stream().filter(b -> b.estimatedSales() != null && b.estimatedSales() > 0).count();
        long rubbersWithSales = savedRubbers.stream().filter(r -> r.estimatedSales() != null && r.estimatedSales() > 0).count();
        long bladesWithRecent = savedBlades.stream().filter(b -> b.recentPopularity() != null && b.recentPopularity() >= 0.0 && b.recentPopularity() <= 10.0).count();
        long rubbersWithRecent = savedRubbers.stream().filter(r -> r.recentPopularity() != null && r.recentPopularity() >= 0.0 && r.recentPopularity() <= 10.0).count();
        assertEquals(708, bladesWithSales, "Every blade should have estimatedSales in metadata");
        assertEquals(636, rubbersWithSales, "Every rubber should have estimatedSales in metadata");
        assertEquals(708, bladesWithRecent, "Every blade should have recentPopularity (0-10) in metadata");
        assertEquals(636, rubbersWithRecent, "Every rubber should have recentPopularity (0-10) in metadata");

        assertTrue(savedBlades.stream().anyMatch(b -> "andro-novacell-off-s".equals(b.slug())),
                "Newly enriched Andro Novacell OFF/S blade should be seeded");
        assertTrue(savedRubbers.stream().anyMatch(r -> "donic-blue-star-a1".equals(r.slug())),
                "Newly enriched Donic Blue Star A1 rubber should be seeded");

        Blade viscaria = savedBlades.stream()
                .filter(b -> "butterfly-viscaria-table-tennis-blade".equals(b.slug()))
                .findFirst()
                .orElseThrow();
        assertTrue(viscaria.estimatedSales() >= 500_000L);
        assertTrue(viscaria.recentPopularity() >= 9.0);

        Rubber zyre03 = savedRubbers.stream()
                .filter(r -> "butterfly-zyre-03-table-tennis-rubber".equals(r.slug()))
                .findFirst()
                .orElseThrow();
        Rubber sriver = savedRubbers.stream()
                .filter(r -> "butterfly-sriver".equals(r.slug()))
                .findFirst()
                .orElseThrow();
        assertTrue(zyre03.recentPopularity() >= 9.0, "Butterfly Zyre 03 should have very high recent popularity");
        assertTrue(zyre03.recentPopularity() > sriver.recentPopularity() + 3.0,
                "Zyre 03 should be much higher than legacy Sriver on last-12-month popularity");
    }

    @Test
    void backfillsEstimatedSalesOnAlreadyPopulatedDatabase() {
        Map<BladeId, Blade> bladeStore = new LinkedHashMap<>();
        Map<RubberId, Rubber> rubberStore = new LinkedHashMap<>();

        Blade existingBlade = new Blade(
                BladeId.newId(), "butterfly-viscaria-table-tennis-blade", "Butterfly", "Viscaria",
                "Shakehand", EquipmentCategory.OFF, BladeComposition.empty(), EquipmentRatings.empty(),
                87, null, List.of("Flared"), null, Map.of("material", "Arylate Carbon")
        );
        Rubber existingRubber = new Rubber(
                RubberId.newId(), "butterfly-dignics-05", "Butterfly", "Dignics 05",
                RubberType.BACKSIDE, EquipmentCategory.OFF_PLUS, "40°", EquipmentRatings.empty(),
                List.of("2.1"), false, null, Map.of("origin", "Japan")
        );
        bladeStore.put(existingBlade.id(), existingBlade);
        rubberStore.put(existingRubber.id(), existingRubber);

        BladeRepository bladeRepo = new BladeRepository() {
            @Override public Blade save(Blade b) { bladeStore.put(b.id(), b); return b; }
            @Override public Optional<Blade> findById(BladeId id) { return Optional.ofNullable(bladeStore.get(id)); }
            @Override public Optional<Blade> findBySlug(String slug) { return Optional.empty(); }
            @Override public boolean existsBySlugAndIdNot(String s, BladeId id) { return false; }
            @Override public PageResult<Blade> search(String q, String b, EquipmentCategory c, BladeConstruction co, Integer w, int p, int s) { return new PageResult<>(List.of(), 0, 20, 0, 0); }
            @Override public List<Blade> findAll() { return new ArrayList<>(bladeStore.values()); }
            @Override public List<String> findDistinctBrands() { return List.of(); }
            @Override public long count() { return bladeStore.size(); }
        };

        RubberRepository rubberRepo = new RubberRepository() {
            @Override public Rubber save(Rubber r) { rubberStore.put(r.id(), r); return r; }
            @Override public Optional<Rubber> findById(RubberId id) { return Optional.ofNullable(rubberStore.get(id)); }
            @Override public Optional<Rubber> findBySlug(String s) { return Optional.empty(); }
            @Override public boolean existsBySlugAndIdNot(String s, RubberId id) { return false; }
            @Override public PageResult<Rubber> search(String q, String b, RubberType t, EquipmentCategory c, int p, int s) { return new PageResult<>(List.of(), 0, 20, 0, 0); }
            @Override public List<Rubber> findAll() { return new ArrayList<>(rubberStore.values()); }
            @Override public List<String> findDistinctBrands() { return List.of(); }
            @Override public long count() { return rubberStore.size(); }
        };

        ExpertReviewRepository reviewRepo = new ExpertReviewRepository() {
            @Override public List<ExpertReview> findByTarget(EquipmentTargetType t, UUID id) { return List.of(); }
            @Override public Map<UUID, List<ExpertReview>> findByTargets(EquipmentTargetType t, Collection<UUID> ids) { return Map.of(); }
            @Override public Map<UUID, ReviewCounts> countByTargets(EquipmentTargetType t, Collection<UUID> ids) { return Map.of(); }
            @Override public List<ExpertReview> saveAll(List<ExpertReview> reviews) { return reviews; }
            @Override public void deleteByIds(Collection<ReviewId> ids) {}
        };

        EquipmentDataSeeder seeder = new EquipmentDataSeeder(bladeRepo, rubberRepo, reviewRepo, new ObjectMapper());
        seeder.run(new DefaultApplicationArguments());

        assertEquals(708, bladeStore.size(), "Existing blade preserved + all missing blades seeded idempotently");
        assertEquals(636, rubberStore.size(), "Existing rubber preserved + all missing rubbers seeded idempotently");
        Blade updatedBlade = bladeStore.get(existingBlade.id());
        Rubber updatedRubber = rubberStore.get(existingRubber.id());
        assertNotNull(updatedBlade.estimatedSales());
        assertTrue(updatedBlade.estimatedSales() >= 500_000L);
        assertNotNull(updatedBlade.recentPopularity());
        assertTrue(updatedBlade.recentPopularity() >= 9.0);
        assertEquals("Arylate Carbon", updatedBlade.metadata().get("material"));
        assertTrue(updatedBlade.metadata().containsKey(Equipment.METADATA_ESTIMATED_SALES));
        assertTrue(updatedBlade.metadata().containsKey(Equipment.METADATA_RECENT_POPULARITY));
        assertNotNull(updatedRubber.estimatedSales());
        assertTrue(updatedRubber.estimatedSales() >= 1_000_000L);
        assertNotNull(updatedRubber.recentPopularity());
        assertTrue(updatedRubber.recentPopularity() >= 9.0);
        assertEquals("Japan", updatedRubber.metadata().get("origin"));
        assertEquals(1, bladeStore.values().stream()
                .filter(b -> "butterfly-viscaria-table-tennis-blade".equals(b.slug())).count(),
                "Existing Viscaria slug must not be duplicated");
        assertEquals(1, rubberStore.values().stream()
                .filter(r -> "butterfly-dignics-05".equals(r.slug())).count(),
                "Existing Dignics 05 slug must not be duplicated");
    }
}
