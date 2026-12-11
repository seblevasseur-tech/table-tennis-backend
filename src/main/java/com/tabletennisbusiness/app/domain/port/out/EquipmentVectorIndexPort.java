package com.tabletennisbusiness.app.domain.port.out;

import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface EquipmentVectorIndexPort {

    boolean isAvailable();

    Map<UUID, String> findContentHashes(EquipmentTargetType targetType);

    Optional<float[]> findEmbedding(EquipmentTargetType targetType, UUID targetId);

    void upsert(EquipmentTargetType targetType, UUID targetId, String contentHash, float[] embedding);

    /**
     * Returns top-K matching equipment IDs mapped to cosine similarity in [0.0 .. 1.0].
     */
    Map<UUID, Double> searchSimilar(EquipmentTargetType targetType, float[] queryEmbedding, int topK);

    static EquipmentVectorIndexPort noop() {
        return new EquipmentVectorIndexPort() {
            @Override public boolean isAvailable() { return false; }
            @Override public Map<UUID, String> findContentHashes(EquipmentTargetType t) { return Map.of(); }
            @Override public Optional<float[]> findEmbedding(EquipmentTargetType t, UUID id) { return Optional.empty(); }
            @Override public void upsert(EquipmentTargetType t, UUID id, String h, float[] e) {}
            @Override public Map<UUID, Double> searchSimilar(EquipmentTargetType t, float[] q, int topK) { return Map.of(); }
        };
    }
}
