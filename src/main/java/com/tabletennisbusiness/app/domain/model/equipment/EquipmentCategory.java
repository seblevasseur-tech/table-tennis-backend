package com.tabletennisbusiness.app.domain.model.equipment;

public enum EquipmentCategory {
    DEF,
    ALL_MINUS,
    ALL,
    ALL_PLUS,
    OFF_MINUS,
    OFF,
    OFF_PLUS;

    public static EquipmentCategory fromStringOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toUpperCase()
                .replace("OFFENSIVE PLUS", "OFF+")
                .replace("OFFENSIVE MINUS", "OFF-")
                .replace("OFFENSIVE", "OFF")
                .replace("ALLROUND PLUS", "ALL+")
                .replace("ALLROUND MINUS", "ALL-")
                .replace("ALLROUND", "ALL")
                .replace("DEFENSIVE", "DEF")
                .replaceAll("\\s+", "");
        return switch (normalized) {
            case "DEF", "DEF-", "DEF+" -> DEF;
            case "ALL-", "ALL_MINUS" -> ALL_MINUS;
            case "ALL" -> ALL;
            case "ALL+", "ALL_PLUS" -> ALL_PLUS;
            case "OFF-", "OFF_MINUS" -> OFF_MINUS;
            case "OFF" -> OFF;
            case "OFF+", "OFF_PLUS", "OFF++" -> OFF_PLUS;
            default -> null;
        };
    }
}
