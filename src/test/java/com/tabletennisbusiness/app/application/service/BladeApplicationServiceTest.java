package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.exception.InvalidDomainValueException;
import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeComposition;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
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
import com.tabletennisbusiness.app.domain.port.in.BladeAdminUseCase;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
import com.tabletennisbusiness.app.domain.port.out.ExpertReviewRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BladeApplicationServiceTest {

    private final Map<UUID, Blade> bladeStore = new HashMap<>();
    private final Map<UUID, ExpertReview> reviewStore = new HashMap<>();

    private final BladeRepository bladeRepo = new BladeRepository() {
        @Override public Blade save(Blade blade) { bladeStore.put(blade.id().value(), blade); return blade; }
        @Override public Optional<Blade> findById(BladeId id) { return Optional.ofNullable(bladeStore.get(id.value())); }
        @Override public Optional<Blade> findBySlug(String slug) { return bladeStore.values().stream().filter(b -> b.slug().equals(slug)).findFirst(); }
        @Override public boolean existsBySlugAndIdNot(String slug, BladeId excludedId) { return bladeStore.values().stream().anyMatch(b -> b.slug().equals(slug) && !b.id().equals(excludedId)); }
        @Override public PageResult<Blade> search(String q, String brand, EquipmentCategory cat, BladeConstruction c, Integer maxW, int page, int size) {
            List<Blade> all = new ArrayList<>(bladeStore.values());
            return new PageResult<>(all, page, size, all.size(), 1);
        }
        @Override public List<Blade> findAll() { return new ArrayList<>(bladeStore.values()); }
        @Override public List<String> findDistinctBrands() { return bladeStore.values().stream().map(Blade::brand).distinct().sorted().toList(); }
        @Override public long count() { return bladeStore.size(); }
    };

    private final ExpertReviewRepository reviewRepo = new ExpertReviewRepository() {
        @Override public List<ExpertReview> findByTarget(EquipmentTargetType type, UUID targetId) {
            return reviewStore.values().stream().filter(r -> r.targetType() == type && r.targetId().equals(targetId)).toList();
        }
        @Override public Map<UUID, List<ExpertReview>> findByTargets(EquipmentTargetType type, Collection<UUID> ids) {
            Map<UUID, List<ExpertReview>> m = new HashMap<>();
            for (UUID id : ids) m.put(id, findByTarget(type, id));
            return m;
        }
        @Override public Map<UUID, ReviewCounts> countByTargets(EquipmentTargetType type, Collection<UUID> ids) {
            return Map.of();
        }
        @Override public List<ExpertReview> saveAll(List<ExpertReview> reviews) {
            reviews.forEach(r -> reviewStore.put(r.id().value(), r));
            return reviews;
        }
        @Override public void deleteByIds(Collection<ReviewId> ids) {
            ids.forEach(id -> reviewStore.remove(id.value()));
        }
    };

    private final BladeApplicationService service = new BladeApplicationService(bladeRepo, reviewRepo);

    @Test
    void savesBladeMetadataAndSynchronizesReviewsAtomically() {
        BladeAdminUseCase.BladeDetail created = service.save(new BladeAdminUseCase.SaveBladeCommand(
                null,
                "butterfly-viscaria",
                "Butterfly",
                "Viscaria",
                "Shakehand",
                EquipmentCategory.OFF,
                new BladeComposition(BladeConstruction.OUTER_COMPOSITE, 7,
                        List.of("Koto", "ALC", "Limba", "Kiri", "Limba", "ALC", "Koto"), null),
                new EquipmentRatings(92.0, null, 70.0, null),
                86,
                new BigDecimal("5.8"),
                List.of("Flared", "Straight"),
                "/api/images/blades/butterfly-viscaria.jpg",
                Map.of("origin", "Japan", "headSize", "157x150mm"),
                List.of(
                        new BladeAdminUseCase.ReviewInput(null, ReviewAuthorType.MANUFACTURER, "Butterfly", "Constructeur", "OFF", "- Bois ALC de référence"),
                        new BladeAdminUseCase.ReviewInput(null, ReviewAuthorType.COACH, "Coach Alex", "DEJEPS", "OFF", "- Excellent équilibre vitesse/contrôle")
                )
        ));

        assertEquals(2, created.reviews().size());
        assertEquals(ReviewAuthorType.COACH, created.reviews().get(0).authorType());
        assertEquals("Japan", created.blade().metadata().get("origin"));

        // Update: remove metadata key 'headSize', delete coach review, edit manufacturer review
        UUID manufId = created.reviews().get(1).id().value();
        BladeAdminUseCase.BladeDetail updated = service.save(new BladeAdminUseCase.SaveBladeCommand(
                created.blade().id().value(),
                "butterfly-viscaria",
                "Butterfly",
                "Viscaria",
                "Shakehand",
                EquipmentCategory.OFF,
                created.blade().composition(),
                created.blade().ratings(),
                87,
                new BigDecimal("5.8"),
                List.of("Flared"),
                "/api/images/blades/butterfly-viscaria.jpg",
                Map.of("origin", "Japan"),
                List.of(
                        new BladeAdminUseCase.ReviewInput(manufId, ReviewAuthorType.MANUFACTURER, "Butterfly", "Constructeur", "OFF", "- Avis mis à jour")
                )
        ));

        assertEquals(87, updated.blade().weightGrams());
        assertEquals(1, updated.blade().metadata().size());
        assertEquals(1, updated.reviews().size());
        assertEquals("- Avis mis à jour", updated.reviews().get(0).content());
    }

    @Test
    void rejectsBacksideRubberWithOxThickness() {
        assertThrows(InvalidDomainValueException.class, () -> new Rubber(
                RubberId.newId(), "test-backside", "Butterfly", "Tenergy 05",
                RubberType.BACKSIDE, EquipmentCategory.OFF, "Medium",
                EquipmentRatings.empty(), List.of("OX", "2.1"), false, null, Map.of()
        ));
        Rubber longPips = new Rubber(
                RubberId.newId(), "test-lp", "Dr. Neubauer", "Viper",
                RubberType.LONG_PIPS, EquipmentCategory.DEF, "Soft",
                EquipmentRatings.empty(), List.of("OX"), false, null, Map.of()
        );
        assertTrue(longPips.availableThicknesses().contains("OX"));
    }
}
