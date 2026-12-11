package com.tabletennisbusiness.app.domain.model.discovery;

import java.util.Objects;
import java.util.UUID;

public record SavedMatchId(UUID value) {
    public SavedMatchId {
        Objects.requireNonNull(value, "SavedMatchId value must not be null");
    }

    public static SavedMatchId newId() {
        return new SavedMatchId(UUID.randomUUID());
    }

    public static SavedMatchId of(UUID value) {
        return new SavedMatchId(value);
    }
}
