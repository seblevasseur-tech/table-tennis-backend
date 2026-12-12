package com.tabletennisbusiness.app.domain.model.stats;

import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;

import java.util.List;

public record StatsFacets(
        EquipmentTargetType targetType,
        List<String> brands,
        List<String> gripCategories,
        List<String> outerPlies,
        Integer minWeightGrams,
        Integer maxWeightGrams,
        Double minHardnessDegrees,
        Double maxHardnessDegrees
) {}
