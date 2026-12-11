package com.tabletennisbusiness.app.infrastructure.seed;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

        assertEquals(649, savedBlades.size(), "All 649 blades should seed cleanly");
        assertEquals(602, savedRubbers.size(), "All 602 rubbers should seed cleanly");
        assertTrue(savedReviews.size() >= 1200, "Manufacturer reviews should be generated");
        long withWeight = savedBlades.stream().filter(b -> b.weightGrams() != null).count();
        assertTrue(withWeight >= 350, "Blades should include weight specs from equipment.json");
    }
}
