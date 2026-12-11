package com.tabletennisbusiness.app.domain.model.player;

public enum ProGrip {
    SHAKEHAND,
    PENHOLD;

    public static ProGrip fromStringOrNull(String raw) {
        if (raw == null || raw.isBlank()) return null;
        return switch (raw.trim().toUpperCase()) {
            case "SHAKEHAND", "SHAKE" -> SHAKEHAND;
            case "PENHOLD", "PENHOLDER", "PEN" -> PENHOLD;
            default -> null;
        };
    }
}
