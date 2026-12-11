package com.tabletennisbusiness.app.domain.model.rubber;

import java.util.Objects;
import java.util.UUID;

public record RubberId(UUID value) {
    public RubberId {
        Objects.requireNonNull(value, "RubberId value must not be null");
    }

    public static RubberId newId() {
        return new RubberId(UUID.randomUUID());
    }

    public static RubberId of(UUID value) {
        return new RubberId(value);
    }
}
