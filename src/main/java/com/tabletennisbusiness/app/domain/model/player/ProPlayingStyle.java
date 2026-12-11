package com.tabletennisbusiness.app.domain.model.player;

public enum ProPlayingStyle {
    ATTACK,
    DEFENSE,
    ALLROUND;

    public static ProPlayingStyle fromStringOrNull(String raw) {
        if (raw == null || raw.isBlank()) return null;
        return switch (raw.trim().toUpperCase()) {
            case "ATTACK", "OFFENSIVE", "ATTAQUANT" -> ATTACK;
            case "DEFENSE", "DEFENSIVE", "DEFENSEUR", "CUT" -> DEFENSE;
            case "ALLROUND", "ALL-ROUND" -> ALLROUND;
            default -> null;
        };
    }
}
