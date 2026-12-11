package com.tabletennisbusiness.app.domain.model.review;

import java.util.Objects;
import java.util.UUID;

public record ReviewId(UUID value) {
    public ReviewId {
        Objects.requireNonNull(value, "ReviewId value must not be null");
    }

    public static ReviewId newId() {
        return new ReviewId(UUID.randomUUID());
    }

    public static ReviewId of(UUID value) {
        return new ReviewId(value);
    }
}
