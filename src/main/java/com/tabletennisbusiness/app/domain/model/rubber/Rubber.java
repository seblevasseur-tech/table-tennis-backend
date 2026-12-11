package com.tabletennisbusiness.app.domain.model.rubber;

import com.tabletennisbusiness.app.domain.exception.InvalidDomainValueException;
import com.tabletennisbusiness.app.domain.model.equipment.Equipment;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentRatings;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record Rubber(
        RubberId id,
        String slug,
        String brand,
        String name,
        RubberType type,
        EquipmentCategory playStyleCategory,
        String hardness,
        EquipmentRatings ratings,
        List<String> availableThicknesses,
        boolean tacky,
        String imagePath,
        Map<String, String> metadata
) implements Equipment {

    public Rubber {
        Objects.requireNonNull(id, "Rubber id must not be null");
        slug = requireNonBlank(slug, "slug").toLowerCase();
        brand = requireNonBlank(brand, "brand");
        name = requireNonBlank(name, "name");
        type = type == null ? RubberType.BACKSIDE : type;
        hardness = normalizeOptional(hardness);
        ratings = ratings == null ? EquipmentRatings.empty() : ratings;
        List<String> cleanedThicknesses = availableThicknesses == null
                ? List.of()
                : availableThicknesses.stream().filter(t -> t != null && !t.isBlank()).map(String::trim).distinct().toList();
        if (type == RubberType.BACKSIDE && cleanedThicknesses.stream().anyMatch(t -> "OX".equalsIgnoreCase(t))) {
            throw new InvalidDomainValueException("BACKSIDE rubber cannot have OX (no sponge) thickness");
        }
        availableThicknesses = cleanedThicknesses;
        imagePath = normalizeOptional(imagePath);
        metadata = sanitizeMetadata(metadata);
    }

    @Override
    public UUID equipmentId() {
        return id.value();
    }

    @Override
    public EquipmentTargetType targetType() {
        return EquipmentTargetType.RUBBER;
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
