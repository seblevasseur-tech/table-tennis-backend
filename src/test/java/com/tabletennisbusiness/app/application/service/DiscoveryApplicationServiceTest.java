package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeComposition;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.discovery.EquipmentCardMatch;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentRatings;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.review.ReviewAuthorType;
import com.tabletennisbusiness.app.domain.model.review.ReviewId;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;
import com.tabletennisbusiness.app.domain.port.in.DiscoverEquipmentCardsUseCase;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
import com.tabletennisbusiness.app.domain.port.out.ExpertReviewRepository;
import com.tabletennisbusiness.app.domain.port.out.RubberRepository;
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
        Blade innerAlc = new Blade(
                BladeId.newId(), "butterfly-innerforce-alc", "Butterfly", "Innerforce Layer ALC",
                "Shakehand", EquipmentCategory.OFF,
                new BladeComposition(BladeConstruction.INNER_COMPOSITE, 7,
                        List.of("Limba", "Limba", "ALC", "Ayous", "ALC", "Limba", "Limba"), null),
                new EquipmentRatings(88.0, null, 78.0, null), 86, new BigDecimal("6.0"),
                List.of("Flared"), "/api/images/blades/innerforce.jpg", Map.of()
        );
        Blade defWood = new Blade(
                BladeId.newId(), "butterfly-diode-v", "Butterfly", "Diode V",
                "Shakehand", EquipmentCategory.DEF,
                new BladeComposition(BladeConstruction.ALL_WOOD, 5,
                        List.of("Planchonello", "Koto", "Ayous", "Koto", "Planchonello"), null),
                new EquipmentRatings(60.0, null, 92.0, null), 97, new BigDecimal("5.7"),
                List.of("Straight"), "/api/images/blades/diode.jpg", Map.of()
        );

        ExpertReview innerReview = new ExpertReview(
                ReviewId.newId(), EquipmentTargetType.BLADE, innerAlc.id().value(),
                ReviewAuthorType.COACH, "Coach Marc", "DEJEPS", "OFF",
                "- Excellent contrôle et toucher bois grâce au Limba externe\n- Idéal attaquant topspin",
                Instant.now(), Instant.now()
        );

        BladeRepository bladeRepo = new BladeRepository() {
            @Override public Blade save(Blade b) { return b; }
            @Override public Optional<Blade> findById(BladeId id) { return Optional.empty(); }
            @Override public Optional<Blade> findBySlug(String slug) { return Optional.empty(); }
            @Override public boolean existsBySlugAndIdNot(String s, BladeId id) { return false; }
            @Override public PageResult<Blade> search(String q, String b, EquipmentCategory c, BladeConstruction co, Integer w, int p, int s) { return new PageResult<>(List.of(), 0, 20, 0, 0); }
            @Override public List<Blade> findAll() { return List.of(defWood, innerAlc); }
            @Override public List<String> findDistinctBrands() { return List.of("Butterfly"); }
            @Override public long count() { return 2; }
        };
        RubberRepository rubberRepo = new RubberRepository() {
            @Override public Rubber save(Rubber r) { return r; }
            @Override public Optional<Rubber> findById(RubberId id) { return Optional.empty(); }
            @Override public Optional<Rubber> findBySlug(String s) { return Optional.empty(); }
            @Override public boolean existsBySlugAndIdNot(String s, RubberId id) { return false; }
            @Override public PageResult<Rubber> search(String q, String b, RubberType t, EquipmentCategory c, int p, int s) { return new PageResult<>(List.of(), 0, 20, 0, 0); }
            @Override public List<Rubber> findAll() { return List.of(); }
            @Override public List<String> findDistinctBrands() { return List.of(); }
            @Override public long count() { return 0; }
        };
        ExpertReviewRepository reviewRepo = new ExpertReviewRepository() {
            @Override public List<ExpertReview> findByTarget(EquipmentTargetType t, UUID id) { return List.of(); }
            @Override public Map<UUID, List<ExpertReview>> findByTargets(EquipmentTargetType t, Collection<UUID> ids) {
                return Map.of(innerAlc.id().value(), List.of(innerReview));
            }
            @Override public Map<UUID, ReviewCounts> countByTargets(EquipmentTargetType t, Collection<UUID> ids) { return Map.of(); }
            @Override public List<ExpertReview> saveAll(List<ExpertReview> r) { return r; }
            @Override public void deleteByIds(Collection<ReviewId> ids) {}
        };

        DiscoveryApplicationService discovery = new DiscoveryApplicationService(bladeRepo, rubberRepo, reviewRepo);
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
    void rejectsQueryWithoutExplicitExclusiveTargetType() {
        assertThrows(IllegalArgumentException.class, () -> new DiscoverEquipmentCardsUseCase.DiscoverQuery(
                "carbone", null, null, null, null, null, null, Set.of(), 10
        ));
    }
}
