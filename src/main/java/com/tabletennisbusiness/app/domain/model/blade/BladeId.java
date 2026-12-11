package com.tabletennisbusiness.app.domain.model.blade;

import java.util.Objects;
import java.util.UUID;

public record BladeId(UUID value) {
    public BladeId {
        Objects.requireNonNull(value, "BladeId value must not be null");
    }

    public static BladeId newId() {
        return new BladeId(UUID.randomUUID());
    }

    public static BladeId of(UUID value) {
        return new BladeId(value);
    }
}
