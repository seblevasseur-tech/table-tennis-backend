package com.tabletennisbusiness.app.domain.model.equipment;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public interface Equipment {
    String METADATA_ESTIMATED_SALES = "estimatedSales";
    String METADATA_RECENT_POPULARITY = "recentPopularity";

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

    default Double recentPopularity() {
        Map<String, String> meta = metadata();
        if (meta == null) return null;
        return parseRecentPopularity(meta.get(METADATA_RECENT_POPULARITY));
    }

    static Double parseRecentPopularity(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String cleaned = raw.trim().toLowerCase(Locale.ROOT)
                .replace("/10", "")
                .replace(" ", "")
                .replace(',', '.');
        try {
            double val = Double.parseDouble(cleaned);
            if (Double.isNaN(val) || Double.isInfinite(val) || val < 0.0 || val > 10.0) {
                return null;
            }
            return Math.round(val * 10.0) / 10.0;
        } catch (NumberFormatException ignored) {
            return null;
        }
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
