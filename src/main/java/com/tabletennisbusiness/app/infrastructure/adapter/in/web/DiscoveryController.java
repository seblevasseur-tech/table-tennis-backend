package com.tabletennisbusiness.app.infrastructure.adapter.in.web;

import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;
import com.tabletennisbusiness.app.domain.port.in.DiscoverEquipmentCardsUseCase;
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

    public DiscoveryController(DiscoverEquipmentCardsUseCase discoverUseCase) {
        this.discoverUseCase = discoverUseCase;
    }

    @GetMapping
    public List<EquipmentCardMatchResponse> discover(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) EquipmentTargetType targetType,
            @RequestParam(required = false) String brand,
            @RequestParam(required = false) EquipmentCategory category,
            @RequestParam(required = false) BladeConstruction construction,
            @RequestParam(required = false) RubberType rubberType,
            @RequestParam(required = false) Integer maxWeightGrams,
            @RequestParam(required = false) Set<UUID> excludeIds,
            @RequestParam(defaultValue = "20") int limit
    ) {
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
                .map(EquipmentCardMatchResponse::from)
                .toList();
    }
}
