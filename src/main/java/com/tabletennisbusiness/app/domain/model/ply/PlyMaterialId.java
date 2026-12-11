package com.tabletennisbusiness.app.domain.model.ply;

import java.util.Objects;
import java.util.UUID;

public record PlyMaterialId(UUID value) {

    public PlyMaterialId {
        Objects.requireNonNull(value, "PlyMaterialId value is required");
    }

    public static PlyMaterialId newId() {
        return new PlyMaterialId(UUID.randomUUID());
    }

    public static PlyMaterialId of(UUID value) {
        return new PlyMaterialId(value);
    }
}
