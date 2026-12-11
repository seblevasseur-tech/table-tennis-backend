package com.tabletennisbusiness.app.domain.model.equipment;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public interface Equipment {
    String METADATA_ESTIMATED_SALES = "estimatedSales";

    UUID equipmentId();
    EquipmentTargetType targetType();
    String slug();
    String brand();
    String name();
    EquipmentCategory playStyleCategory();
    EquipmentRatings ratings();
    String imagePath();
    Map<String, String> metadata();

    default Long estimatedSales() {
        Map<String, String> meta = metadata();
        if (meta == null) return null;
        return parseEstimatedSales(meta.get(METADATA_ESTIMATED_SALES));
    }

    static Long parseEstimatedSales(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String cleaned = raw.trim().toLowerCase(Locale.ROOT)
                .replace(" ", "")
                .replace("\u00A0", "")
                .replace("_", "")
                .replace("~", "")
                .replace("+", "");
        try {
            if (cleaned.endsWith("m")) {
                double v = Double.parseDouble(cleaned.substring(0, cleaned.length() - 1).replace(',', '.'));
                return v > 0 ? Math.round(v * 1_000_000.0) : null;
            }
            if (cleaned.endsWith("k")) {
                double v = Double.parseDouble(cleaned.substring(0, cleaned.length() - 1).replace(',', '.'));
                return v > 0 ? Math.round(v * 1_000.0) : null;
            }
            String digits = cleaned.replace(",", "").replace(".", "");
            if (digits.isEmpty()) return null;
            long val = Long.parseLong(digits);
            return val > 0 ? val : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
