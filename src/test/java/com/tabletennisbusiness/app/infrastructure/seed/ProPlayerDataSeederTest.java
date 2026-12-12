package com.tabletennisbusiness.app.infrastructure.seed;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tabletennisbusiness.app.application.service.ProPlayerApplicationService;
import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeComposition;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentRatings;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.player.ProGrip;
import com.tabletennisbusiness.app.domain.model.player.ProPlayer;
import com.tabletennisbusiness.app.domain.model.player.ProPlayerId;
import com.tabletennisbusiness.app.domain.model.player.ProPlayingStyle;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;
import com.tabletennisbusiness.app.domain.port.in.ProPlayerQueryUseCase;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
import com.tabletennisbusiness.app.domain.port.out.ProPlayerRepository;
import com.tabletennisbusiness.app.domain.port.out.RubberRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProPlayerDataSeederTest {

    @Test
    void seedsAllProPlayersAndResolvesCatalogEquipmentLinks() {
        Blade viscaria = new Blade(
                BladeId.newId(), "butterfly-viscaria-table-tennis-blade", "Butterfly", "Butterfly Viscaria",
                "Shakehand", EquipmentCategory.OFF,
                new BladeComposition(BladeConstruction.OUTER_COMPOSITE, 7, List.of("Koto", "ALC", "Limba", "Kiri", "Limba", "ALC", "Koto"), null),
                new EquipmentRatings(90.0, null, 75.0, null), 88, new BigDecimal("5.8"),
                List.of("Flared"), "/api/images/blades/viscaria.jpg", Map.of()
        );
        Blade novacell = new Blade(
                BladeId.newId(), "andro-novacell-off-s", "Andro", "Andro Novacell OFF/S",
                "Shakehand", EquipmentCategory.OFF_PLUS,
                new BladeComposition(BladeConstruction.ALL_WOOD, 5, List.of(), "5"),
                EquipmentRatings.empty(), null, null,
                List.of("Flared", "Straight"), "/api/images/blades/andro-novacell-off-s.jpg", Map.of()
        );
        List<Blade> stubBlades = List.of(viscaria, novacell);
        Rubber hybridK3Pro = new Rubber(
                RubberId.newId(), "tibhar-hybrid-k3-pro", "Tibhar", "Tibhar Hybrid K3 Pro",
                RubberType.BACKSIDE, EquipmentCategory.OFF,
                "55°", new EquipmentRatings(94.0, 96.0, 80.0, null), List.of("2.0", "MAX"), true,
                "/api/images/rubbers/hybrid-k3-pro.jpg", Map.of()
        );
        Rubber abs3Pro = new Rubber(
                RubberId.newId(), "dr-neubauer-abs-3-pro-anti-spin-rubber", "Dr. Neubauer", "Dr. Neubauer ABS 3 Pro - Anti Spin - Table Tennis Rubber",
                RubberType.ANTI_SPIN, EquipmentCategory.DEF,
                null, new EquipmentRatings(40.0, 10.0, 92.0, null), List.of("1.3", "1.7"), false,
                "/api/images/rubbers/dr-neubauer-abs-3-pro-anti-spin-rubber.jpg", Map.of()
        );
        List<Rubber> stubRubbers = List.of(hybridK3Pro, abs3Pro);

        List<ProPlayer> stored = new ArrayList<>();
        ProPlayerRepository playerRepo = new ProPlayerRepository() {
            @Override public List<ProPlayer> saveAll(List<ProPlayer> players) { stored.addAll(players); return players; }
            @Override public Optional<ProPlayer> findById(ProPlayerId id) { return stored.stream().filter(p -> p.id().equals(id)).findFirst(); }
            @Override public Optional<ProPlayer> findBySlug(String slug) { return stored.stream().filter(p -> p.slug().equals(slug)).findFirst(); }
            @Override public List<ProPlayer> findAll() { return stored; }
            @Override public PageResult<ProPlayer> search(String q, String gender, ProPlayingStyle s, ProGrip g, String c, int p, int sz) { return new PageResult<>(stored, 0, sz, stored.size(), 1); }
            @Override public List<String> findDistinctCountries() { return List.of(); }
            @Override public List<ProPlayer> findByLinkedBladeId(BladeId id) { return List.of(); }
            @Override public List<ProPlayer> findByLinkedRubberId(RubberId id) { return List.of(); }
            @Override public long count() { return stored.size(); }
        };

        BladeRepository bladeRepo = new BladeRepository() {
            @Override public Blade save(Blade b) { return b; }
            @Override public Optional<Blade> findById(BladeId id) { return stubBlades.stream().filter(b -> b.id().equals(id)).findFirst(); }
            @Override public Optional<Blade> findBySlug(String slug) { return stubBlades.stream().filter(b -> b.slug().equals(slug)).findFirst(); }
            @Override public boolean existsBySlugAndIdNot(String s, BladeId id) { return false; }
            @Override public PageResult<Blade> search(String q, String b, EquipmentCategory c, BladeConstruction co, Integer w, int p, int s) { return new PageResult<>(List.of(), 0, 20, 0, 0); }
            @Override public List<Blade> findAll() { return stubBlades; }
            @Override public List<String> findDistinctBrands() { return List.of("Butterfly", "Andro"); }
            @Override public long count() { return stubBlades.size(); }
        };

        RubberRepository rubberRepo = new RubberRepository() {
            @Override public Rubber save(Rubber r) { return r; }
            @Override public Optional<Rubber> findById(RubberId id) { return stubRubbers.stream().filter(r -> r.id().equals(id)).findFirst(); }
            @Override public Optional<Rubber> findBySlug(String slug) { return stubRubbers.stream().filter(r -> r.slug().equals(slug)).findFirst(); }
            @Override public boolean existsBySlugAndIdNot(String s, RubberId id) { return false; }
            @Override public PageResult<Rubber> search(String q, String b, RubberType t, EquipmentCategory c, int p, int s) { return new PageResult<>(List.of(), 0, 20, 0, 0); }
            @Override public List<Rubber> findAll() { return stubRubbers; }
            @Override public List<String> findDistinctBrands() { return List.of("Tibhar", "Dr. Neubauer"); }
            @Override public long count() { return stubRubbers.size(); }
        };

        ProPlayerDataSeeder seeder = new ProPlayerDataSeeder(playerRepo, bladeRepo, rubberRepo, new ObjectMapper());
        seeder.run(new DefaultApplicationArguments());

        assertTrue(stored.size() >= 450, "Expected >= 450 pro players seeded, got " + stored.size());

        ProPlayerApplicationService service = new ProPlayerApplicationService(playerRepo, bladeRepo, rubberRepo);
        ProPlayerQueryUseCase.ProPlayerDetail felix = service.getBySlug("felix-lebrun");
        assertEquals("Felix Lebrun", felix.player().name());
        assertEquals(ProGrip.PENHOLD, felix.player().grip());
        assertEquals(2, felix.player().bestWorldRanking());
        assertNotNull(felix.player().imagePath());
        assertTrue(felix.player().imagePath().startsWith("/api/images/players/"));
        assertNotNull(felix.linkedForehandRubber());
        assertEquals("tibhar-hybrid-k3-pro", felix.linkedForehandRubber().slug());

        ProPlayerQueryUseCase.ProPlayerDetail sabine = service.getBySlug("sabine-winter");
        assertEquals(11, sabine.player().worldRanking());
        assertEquals(8, sabine.player().bestWorldRanking());
        assertNotNull(sabine.linkedBlade());
        assertEquals("andro-novacell-off-s", sabine.linkedBlade().slug());
        assertNotNull(sabine.linkedBackhandRubber());
        assertEquals("dr-neubauer-abs-3-pro-anti-spin-rubber", sabine.linkedBackhandRubber().slug());
        assertTrue(sabine.player().playStyleTags().contains("Antitop revers (Glanti)"));
    }
}
