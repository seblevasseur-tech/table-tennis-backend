package com.tabletennisbusiness.app.domain.model.blade;

import com.tabletennisbusiness.app.domain.exception.InvalidDomainValueException;
import com.tabletennisbusiness.app.domain.model.equipment.Equipment;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentRatings;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record Blade(
        BladeId id,
        String slug,
        String brand,
        String name,
        String gripCategory,
        EquipmentCategory playStyleCategory,
        BladeComposition composition,
        EquipmentRatings ratings,
        Integer weightGrams,
        BigDecimal thicknessMm,
        List<String> availableHandles,
        String imagePath,
        Map<String, String> metadata
) implements Equipment {

    public Blade {
        Objects.requireNonNull(id, "Blade id must not be null");
        slug = requireNonBlank(slug, "slug").toLowerCase();
        brand = requireNonBlank(brand, "brand");
        name = requireNonBlank(name, "name");
        gripCategory = normalizeOptional(gripCategory);
        composition = composition == null ? BladeComposition.empty() : composition;
        ratings = ratings == null ? EquipmentRatings.empty() : ratings;
        if (weightGrams != null && (weightGrams < 30 || weightGrams > 220)) {
            throw new InvalidDomainValueException("weightGrams must be between 30 and 220");
        }
        if (thicknessMm != null && (thicknessMm.doubleValue() < 2.5 || thicknessMm.doubleValue() > 20.0)) {
            throw new InvalidDomainValueException("thicknessMm must be between 2.5 and 20.0");
        }
        availableHandles = availableHandles == null
                ? List.of()
                : availableHandles.stream().filter(h -> h != null && !h.isBlank()).map(String::trim).distinct().toList();
        imagePath = normalizeOptional(imagePath);
        metadata = sanitizeMetadata(metadata);
    }

    @Override
    public UUID equipmentId() {
        return id.value();
    }

    @Override
    public EquipmentTargetType targetType() {
        return EquipmentTargetType.BLADE;
    }

    private static String requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new InvalidDomainValueException(field + " must not be blank");
        }
        return value.trim();
    }

    private static String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static Map<String, String> sanitizeMetadata(Map<String, String> raw) {
        if (raw == null || raw.isEmpty()) {
            return Map.of();
        }
        Map<String, String> clean = new LinkedHashMap<>();
        raw.forEach((k, v) -> {
            if (k != null && !k.isBlank() && v != null && !v.isBlank()) {
                clean.put(k.trim(), v.trim());
            }
        });
        return Collections.unmodifiableMap(clean);
    }
}
