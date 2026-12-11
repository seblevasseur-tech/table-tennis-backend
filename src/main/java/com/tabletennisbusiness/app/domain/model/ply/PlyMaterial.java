package com.tabletennisbusiness.app.domain.model.ply;

import java.util.List;
import java.util.Objects;

/**
 * Référentiel fiable des matériaux de plis de bois de tennis de table (essences de bois naturel et fibres composites),
 * enrichi avec leurs propriétés physiques/mécaniques (densité, dureté Monnin/Janka, module d'élasticité)
 * et leur description orientée sensations ping.
 */
public record PlyMaterial(
        PlyMaterialId id,
        String slug,
        String name,
        List<String> aliases,
        PlyMaterialKind kind,
        String description,
        Double specificGravity,
        Double monninHardness,
        Integer elasticityMpa,
        Integer jankaLbf
) {
    public PlyMaterial {
        Objects.requireNonNull(id, "id is required");
        if (slug == null || slug.isBlank()) throw new IllegalArgumentException("slug is required");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name is required");
        Objects.requireNonNull(kind, "kind is required");
        aliases = aliases == null ? List.of() : List.copyOf(aliases);
        description = description == null ? "" : description.trim();
    }

    public boolean isLightweight() {
        return specificGravity != null && specificGravity < 0.55;
    }

    public boolean isHeavy() {
        return specificGravity != null && specificGravity >= 0.72;
    }

    public boolean isSoft() {
        if (monninHardness != null) return monninHardness < 3.0;
        if (jankaLbf != null) return jankaLbf < 750;
        return false;
    }

    public boolean isHard() {
        if (monninHardness != null) return monninHardness >= 5.5;
        if (jankaLbf != null) return jankaLbf >= 1200;
        return false;
    }

    public boolean isFlexible() {
        return elasticityMpa != null && elasticityMpa < 10500;
    }

    public boolean isRigid() {
        return elasticityMpa != null && elasticityMpa >= 14500;
    }

    /**
     * Concise, high-signal summary injected into blade semantic embeddings (pgvector).
     */
    public String summaryForEmbedding() {
        StringBuilder sb = new StringBuilder();
        sb.append(name).append(" (").append(kind == PlyMaterialKind.WOOD ? "wood" : "composite");
        if (isLightweight()) sb.append(", lightweight");
        else if (isHeavy()) sb.append(", heavy dense");
        if (isSoft()) sb.append(", soft feel");
        else if (isHard()) sb.append(", hard crisp");
        if (isFlexible()) sb.append(", flexible");
        else if (isRigid()) sb.append(", rigid stiff");
        sb.append(")");
        if (!description.isBlank()) {
            // Strip binomial/also-known-as lines to keep ping gameplay traits front and center
            String cleaned = description
                    .replaceAll("(?im)^Binomial names?:.*$", "")
                    .replaceAll("(?im)^Also known as.*$", "")
                    .replaceAll("(?im)^Common names?:.*$", "")
                    .replaceAll("\\s+", " ")
                    .trim();
            if (!cleaned.isBlank()) {
                sb.append(": ").append(cleaned.length() > 260 ? cleaned.substring(0, 260) : cleaned);
            }
        }
        return sb.toString();
    }
}
