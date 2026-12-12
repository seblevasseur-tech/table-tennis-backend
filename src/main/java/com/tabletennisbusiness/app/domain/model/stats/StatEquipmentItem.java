package com.tabletennisbusiness.app.domain.model.stats;

import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;

import java.util.UUID;

public record StatEquipmentItem(
        UUID id,
        EquipmentTargetType targetType,
        String slug,
        String brand,
        String name,
        EquipmentCategory playStyleCategory,
        String subtitle,
        String imagePath,
        Long estimatedSales,
        Double recentPopularity,
        boolean hasExpertReview
) {}
