package com.tabletennisbusiness.app.domain.model.rubber;

public enum RubberType {
    BACKSIDE,
    SHORT_PIPS,
    MEDIUM_PIPS,
    LONG_PIPS,
    ANTI_SPIN;

    public static RubberType fromStringOrDefault(String raw) {
        if (raw == null || raw.isBlank()) {
            return BACKSIDE;
        }
        String norm = raw.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        return switch (norm) {
            case "BACKSIDE", "INVERTED", "PIMPLES_IN" -> BACKSIDE;
            case "SHORT_PIPS", "SHORT_PIMPLES" -> SHORT_PIPS;
            case "MEDIUM_PIPS", "MEDIUM_PIMPLES" -> MEDIUM_PIPS;
            case "LONG_PIPS", "LONG_PIMPLES" -> LONG_PIPS;
            case "ANTI_SPIN", "ANTISPIN", "ANTI" -> ANTI_SPIN;
            default -> BACKSIDE;
        };
    }
}
