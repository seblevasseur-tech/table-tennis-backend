package com.tabletennisbusiness.app.infrastructure.adapter.in.web;

import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.discovery.SimilarityModifier;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterial;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;
import com.tabletennisbusiness.app.domain.port.in.DiscoverEquipmentCardsUseCase;
import com.tabletennisbusiness.app.domain.port.out.PlyMaterialRepository;
import com.tabletennisbusiness.app.infrastructure.adapter.in.web.EquipmentWebDtos.EquipmentCardMatchResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/discover")
public class DiscoveryController {

    private final DiscoverEquipmentCardsUseCase discoverUseCase;
    private final PlyMaterialRepository plyMaterialRepository;

    public DiscoveryController(
            DiscoverEquipmentCardsUseCase discoverUseCase,
            PlyMaterialRepository plyMaterialRepository
    ) {
        this.discoverUseCase = discoverUseCase;
        this.plyMaterialRepository = plyMaterialRepository;
    }

    @GetMapping
    public List<EquipmentCardMatchResponse> discover(
            @RequestParam(required = false) String query,
            @RequestParam EquipmentTargetType targetType,
            @RequestParam(required = false) String brand,
            @RequestParam(required = false) EquipmentCategory category,
            @RequestParam(required = false) BladeConstruction construction,
            @RequestParam(required = false) RubberType rubberType,
            @RequestParam(required = false) Integer maxWeightGrams,
            @RequestParam(required = false) Set<UUID> excludeIds,
            @RequestParam(defaultValue = "20") int limit
    ) {
        List<PlyMaterial> plyCatalog = targetType == EquipmentTargetType.BLADE
                ? plyMaterialRepository.findAll() : List.of();
        return discoverUseCase.discover(new DiscoverEquipmentCardsUseCase.DiscoverQuery(
                        query,
                        targetType,
                        brand,
                        category,
                        construction,
                        rubberType,
                        maxWeightGrams,
                        excludeIds,
                        limit
                ))
                .stream()
                .map(card -> EquipmentCardMatchResponse.from(card, plyCatalog))
                .toList();
    }

    @GetMapping("/similar")
    public List<EquipmentCardMatchResponse> findSimilar(
            @RequestParam EquipmentTargetType targetType,
            @RequestParam UUID id,
            @RequestParam(defaultValue = "SIMILAR") SimilarityModifier modifier,
            @RequestParam(defaultValue = "20") int limit
    ) {
        List<PlyMaterial> plyCatalog = targetType == EquipmentTargetType.BLADE
                ? plyMaterialRepository.findAll() : List.of();
        return discoverUseCase.findSimilar(new DiscoverEquipmentCardsUseCase.SimilarQuery(
                        targetType,
                        id,
                        modifier,
                        limit
                ))
                .stream()
                .map(card -> EquipmentCardMatchResponse.from(card, plyCatalog))
                .toList();
    }
}
