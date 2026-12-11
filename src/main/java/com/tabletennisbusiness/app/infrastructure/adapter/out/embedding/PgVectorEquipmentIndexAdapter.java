package com.tabletennisbusiness.app.infrastructure.adapter.out.embedding;

import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.port.out.EquipmentVectorIndexPort;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Component
public class PgVectorEquipmentIndexAdapter implements EquipmentVectorIndexPort {

    private static final Logger log = LoggerFactory.getLogger(PgVectorEquipmentIndexAdapter.class);

    private final JdbcTemplate jdbcTemplate;
    private volatile boolean available;

    public PgVectorEquipmentIndexAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostConstruct
    public void initSchema() {
        try {
            jdbcTemplate.execute("CREATE EXTENSION IF NOT EXISTS vector");
            jdbcTemplate.execute("""
                    CREATE TABLE IF NOT EXISTS equipment_embeddings (
                        target_type VARCHAR(16) NOT NULL,
                        target_id UUID NOT NULL,
                        content_hash VARCHAR(64) NOT NULL,
                        embedding vector(384) NOT NULL,
                        updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                        PRIMARY KEY (target_type, target_id)
                    )
                    """);
            jdbcTemplate.execute("""
                    CREATE INDEX IF NOT EXISTS idx_equipment_embeddings_hnsw
                    ON equipment_embeddings USING hnsw (embedding vector_cosine_ops)
                    """);
            available = true;
            log.info("pgvector equipment_embeddings table & HNSW index ready.");
        } catch (Exception ex) {
            available = false;
            log.warn("pgvector unavailable ({}); semantic vector search disabled, Level 1 remains active.", ex.getMessage());
        }
    }

    @Override
    public boolean isAvailable() {
        return available;
    }

    @Override
    public Map<UUID, String> findContentHashes(EquipmentTargetType targetType) {
        if (!available) return Map.of();
        Map<UUID, String> hashes = new HashMap<>();
        jdbcTemplate.query(
                "SELECT target_id, content_hash FROM equipment_embeddings WHERE target_type = ?",
                rs -> {
                    hashes.put((UUID) rs.getObject("target_id"), rs.getString("content_hash"));
                },
                targetType.name()
        );
        return hashes;
    }

    @Override
    public void upsert(EquipmentTargetType targetType, UUID targetId, String contentHash, float[] embedding) {
        if (!available || embedding == null || embedding.length == 0) return;
        String literal = toVectorLiteral(embedding);
        jdbcTemplate.update(
                """
                INSERT INTO equipment_embeddings (target_type, target_id, content_hash, embedding, updated_at)
                VALUES (?, ?, ?, CAST(? AS vector), NOW())
                ON CONFLICT (target_type, target_id)
                DO UPDATE SET content_hash = EXCLUDED.content_hash,
                              embedding = EXCLUDED.embedding,
                              updated_at = NOW()
                """,
                targetType.name(),
                targetId,
                contentHash,
                literal
        );
    }

    @Override
    public Map<UUID, Double> searchSimilar(EquipmentTargetType targetType, float[] queryEmbedding, int topK) {
        if (!available || queryEmbedding == null || queryEmbedding.length == 0) return Map.of();
        String literal = toVectorLiteral(queryEmbedding);
        Map<UUID, Double> result = new LinkedHashMap<>();
        try {
            jdbcTemplate.query(
                    """
                    SELECT target_id, 1 - (embedding <=> CAST(? AS vector)) AS similarity
                    FROM equipment_embeddings
                    WHERE target_type = ?
                    ORDER BY embedding <=> CAST(? AS vector)
                    LIMIT ?
                    """,
                    rs -> {
                        UUID id = (UUID) rs.getObject("target_id");
                        double sim = rs.getDouble("similarity");
                        result.put(id, Math.max(0.0, Math.min(1.0, sim)));
                    },
                    literal,
                    targetType.name(),
                    literal,
                    topK
            );
        } catch (Exception ex) {
            log.warn("pgvector similarity query failed: {}", ex.getMessage());
        }
        return result;
    }

    private static String toVectorLiteral(float[] vector) {
        StringBuilder sb = new StringBuilder(vector.length * 10);
        sb.append('[');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(vector[i]);
        }
        sb.append(']');
        return sb.toString();
    }
}
