package com.tabletennisbusiness.app.domain.model.player;

public enum DominantHand {
    RIGHT,
    LEFT;

    public static DominantHand fromStringOrNull(String raw) {
        if (raw == null || raw.isBlank()) return null;
        return switch (raw.trim().toUpperCase()) {
            case "RIGHT", "RIGHTHANDED", "DROITIER" -> RIGHT;
            case "LEFT", "LEFTHANDED", "GAUCHER" -> LEFT;
            default -> null;
        };
    }
}
