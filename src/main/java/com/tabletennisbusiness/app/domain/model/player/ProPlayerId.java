package com.tabletennisbusiness.app.domain.model.player;

import java.util.Objects;
import java.util.UUID;

public record ProPlayerId(UUID value) {
    public ProPlayerId {
        Objects.requireNonNull(value, "ProPlayerId value must not be null");
    }

    public static ProPlayerId newId() {
        return new ProPlayerId(UUID.randomUUID());
    }

    public static ProPlayerId of(UUID value) {
        return new ProPlayerId(value);
    }
}
