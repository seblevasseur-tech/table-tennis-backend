package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.equipment.Equipment;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterial;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
import com.tabletennisbusiness.app.domain.port.out.EquipmentVectorIndexPort;
import com.tabletennisbusiness.app.domain.port.out.ExpertReviewRepository;
import com.tabletennisbusiness.app.domain.port.out.PlyMaterialRepository;
import com.tabletennisbusiness.app.domain.port.out.RubberRepository;
import com.tabletennisbusiness.app.domain.port.out.TextEmbeddingPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Indexe les fiches techniques et avis (constructeur + experts) dans pgvector via le modèle ONNX local.
 * Utilise un hash SHA-256 par matériel pour rester 100 % idempotent et instantané aux redémarrages.
 */
public class EquipmentEmbeddingIndexer {

    private static final Logger log = LoggerFactory.getLogger(EquipmentEmbeddingIndexer.class);

    private final BladeRepository bladeRepository;
    private final RubberRepository rubberRepository;
    private final ExpertReviewRepository reviewRepository;
    private final PlyMaterialRepository plyMaterialRepository;
    private final TextEmbeddingPort embeddingPort;
    private final EquipmentVectorIndexPort vectorIndexPort;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "pingmatch-embedding-indexer");
        t.setDaemon(true);
        return t;
    });

    public EquipmentEmbeddingIndexer(
            BladeRepository bladeRepository,
            RubberRepository rubberRepository,
            ExpertReviewRepository reviewRepository,
            PlyMaterialRepository plyMaterialRepository,
            TextEmbeddingPort embeddingPort,
            EquipmentVectorIndexPort vectorIndexPort
    ) {
        this.bladeRepository = bladeRepository;
        this.rubberRepository = rubberRepository;
        this.reviewRepository = reviewRepository;
        this.plyMaterialRepository = plyMaterialRepository != null ? plyMaterialRepository : PlyMaterialRepository.empty();
        this.embeddingPort = embeddingPort;
        this.vectorIndexPort = vectorIndexPort;
    }

    public void reindexMissingOrChangedAsync() {
        if (!embeddingPort.isEnabled() || !vectorIndexPort.isAvailable()) {
            log.info("Vector indexing skipped (embeddingEnabled={}, vectorIndexAvailable={}).",
                    embeddingPort.isEnabled(), vectorIndexPort.isAvailable());
            return;
        }
        executor.submit(this::reindexAllInternal);
    }

    public void reindexBladeAsync(BladeId bladeId) {
        if (!embeddingPort.isEnabled() || !vectorIndexPort.isAvailable() || bladeId == null) return;
        executor.submit(() -> bladeRepository.findById(bladeId).ifPresent(blade -> {
            try {
                List<ExpertReview> reviews = reviewRepository.findByTarget(EquipmentTargetType.BLADE, blade.id().value());
                List<PlyMaterial> plyMaterials = plyMaterialRepository.findAll();
                String doc = buildDocument(blade, reviews, plyMaterials);
                String hash = sha256(doc);
                float[] vec = embeddingPort.embedPassage(doc);
                if (vec.length > 0) {
                    vectorIndexPort.upsert(EquipmentTargetType.BLADE, blade.id().value(), hash, vec);
                }
            } catch (Exception ex) {
                log.warn("Failed to reindex blade {}: {}", bladeId.value(), ex.getMessage());
            }
        }));
    }

    public void reindexRubberAsync(RubberId rubberId) {
        if (!embeddingPort.isEnabled() || !vectorIndexPort.isAvailable() || rubberId == null) return;
        executor.submit(() -> rubberRepository.findById(rubberId).ifPresent(rubber -> {
            try {
                List<ExpertReview> reviews = reviewRepository.findByTarget(EquipmentTargetType.RUBBER, rubber.id().value());
                String doc = buildDocument(rubber, reviews);
                String hash = sha256(doc);
                float[] vec = embeddingPort.embedPassage(doc);
                if (vec.length > 0) {
                    vectorIndexPort.upsert(EquipmentTargetType.RUBBER, rubber.id().value(), hash, vec);
                }
            } catch (Exception ex) {
                log.warn("Failed to reindex rubber {}: {}", rubberId.value(), ex.getMessage());
            }
        }));
    }

    private void reindexAllInternal() {
        long start = System.currentTimeMillis();
        try {
            int bladesIndexed = indexBlades();
            int rubbersIndexed = indexRubbers();
            long elapsed = System.currentTimeMillis() - start;
            log.info("pgvector indexing complete in {} ms (updated {} blades, {} rubbers).",
                    elapsed, bladesIndexed, rubbersIndexed);
        } catch (Exception ex) {
            log.error("pgvector background indexing failed: {}", ex.getMessage(), ex);
        }
    }

    private int indexBlades() {
        List<Blade> blades = bladeRepository.findAll();
        if (blades.isEmpty()) return 0;

        List<PlyMaterial> plyMaterials = plyMaterialRepository.findAll();
        Map<UUID, String> existingHashes = vectorIndexPort.findContentHashes(EquipmentTargetType.BLADE);
        List<UUID> ids = blades.stream().map(b -> b.id().value()).toList();
        Map<UUID, List<ExpertReview>> reviewsByBlade = reviewRepository.findByTargets(EquipmentTargetType.BLADE, ids);

        int count = 0;
        for (Blade b : blades) {
            String doc = buildDocument(b, reviewsByBlade.getOrDefault(b.id().value(), List.of()), plyMaterials);
            String hash = sha256(doc);
            if (hash.equals(existingHashes.get(b.id().value()))) continue;
            float[] vec = embeddingPort.embedPassage(doc);
            if (vec.length > 0) {
                vectorIndexPort.upsert(EquipmentTargetType.BLADE, b.id().value(), hash, vec);
                count++;
            }
        }
        return count;
    }

    private int indexRubbers() {
        List<Rubber> rubbers = rubberRepository.findAll();
        if (rubbers.isEmpty()) return 0;

        Map<UUID, String> existingHashes = vectorIndexPort.findContentHashes(EquipmentTargetType.RUBBER);
        List<UUID> ids = rubbers.stream().map(r -> r.id().value()).toList();
        Map<UUID, List<ExpertReview>> reviewsByRubber = reviewRepository.findByTargets(EquipmentTargetType.RUBBER, ids);

        int count = 0;
        for (Rubber r : rubbers) {
            String doc = buildDocument(r, reviewsByRubber.getOrDefault(r.id().value(), List.of()));
            String hash = sha256(doc);
            if (hash.equals(existingHashes.get(r.id().value()))) continue;
            float[] vec = embeddingPort.embedPassage(doc);
            if (vec.length > 0) {
                vectorIndexPort.upsert(EquipmentTargetType.RUBBER, r.id().value(), hash, vec);
                count++;
            }
        }
        return count;
    }

    public static String buildDocument(Equipment eq, List<ExpertReview> reviews) {
        return buildDocument(eq, reviews, List.of());
    }

    public static String buildDocument(Equipment eq, List<ExpertReview> reviews, List<PlyMaterial> plyMaterials) {
        StringBuilder sb = new StringBuilder();
        if (eq instanceof Blade b) {
            sb.append("Table tennis blade ").append(b.brand()).append(' ').append(b.name()).append(". ");
            if (b.playStyleCategory() != null) {
                sb.append("Category: ").append(b.playStyleCategory().name().replace("_MINUS", "-").replace("_PLUS", "+")).append(". ");
            }
            if (b.composition().construction() != null) {
                sb.append("Construction: ").append(b.composition().construction().name().replace('_', ' ')).append(". ");
            }
            if (b.composition().plyCount() != null) {
                sb.append(b.composition().plyCount()).append(" plies. ");
            }
            if (!b.composition().plies().isEmpty()) {
                sb.append("Plies: ").append(String.join(", ", b.composition().plies())).append(". ");
            } else if (b.composition().pliesSummary() != null) {
                sb.append("Plies: ").append(b.composition().pliesSummary()).append(". ");
            }
            if (b.weightGrams() != null) {
                sb.append("Weight: ").append(b.weightGrams()).append("g. ");
            }
            if (b.thicknessMm() != null) {
                sb.append("Thickness: ").append(b.thicknessMm()).append("mm. ");
            }
            PlyMaterialResolver.ResolvedBladePlies resolved = PlyMaterialResolver.resolveForBlade(b, reviews, plyMaterials);
            if (!resolved.isEmpty()) {
                sb.append(resolved.buildEmbeddingEnrichment()).append(' ');
            }
        } else if (eq instanceof Rubber r) {
            sb.append("Table tennis rubber ").append(r.brand()).append(' ').append(r.name()).append(". ");
            sb.append("Type: ").append(r.type().name().replace('_', ' ')).append(". ");
            if (r.playStyleCategory() != null) {
                sb.append("Category: ").append(r.playStyleCategory().name().replace("_MINUS", "-").replace("_PLUS", "+")).append(". ");
            }
            if (r.hardness() != null) {
                sb.append("Hardness: ").append(r.hardness()).append(". ");
            }
            if (r.tacky()) {
                sb.append("Tacky sticky topsheet. ");
            }
            if (!r.availableThicknesses().isEmpty()) {
                sb.append("Sponge thicknesses: ").append(String.join(", ", r.availableThicknesses())).append(". ");
            }
        }
        if (eq.metadata() != null && !eq.metadata().isEmpty()) {
            eq.metadata().forEach((k, v) -> {
                if (v != null && !v.isBlank()
                        && !k.toLowerCase().contains("url")
                        && !Equipment.METADATA_ESTIMATED_SALES.equalsIgnoreCase(k)
                        && !Equipment.METADATA_RECENT_POPULARITY.equalsIgnoreCase(k)) {
                    sb.append(k).append(": ").append(v).append(". ");
                }
            });
        }
        if (reviews != null) {
            for (ExpertReview rev : reviews) {
                if (rev.recommendedPlayStyle() != null && !rev.recommendedPlayStyle().isBlank()) {
                    sb.append("Recommended style: ").append(rev.recommendedPlayStyle()).append(". ");
                }
                if (rev.content() != null && !rev.content().isBlank()) {
                    sb.append(rev.content()).append(' ');
                }
            }
        }
        String result = sb.toString().replaceAll("\\s+", " ").trim();
        // Keep passage concise for E5 512-token window (~1600 chars)
        return result.length() > 1600 ? result.substring(0, 1600) : result;
    }

    private static String sha256(String content) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
