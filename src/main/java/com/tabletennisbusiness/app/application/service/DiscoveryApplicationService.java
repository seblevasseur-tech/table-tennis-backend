package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.application.service.TableTennisQueryAnalyzer.AnalyzedQuery;
import com.tabletennisbusiness.app.application.service.TableTennisQueryAnalyzer.ConceptDef;
import com.tabletennisbusiness.app.domain.exception.ResourceNotFoundException;
import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.discovery.EquipmentCardMatch;
import com.tabletennisbusiness.app.domain.model.discovery.MatchInfo;
import com.tabletennisbusiness.app.domain.model.discovery.SimilarityModifier;
import com.tabletennisbusiness.app.domain.model.equipment.Equipment;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterial;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.review.ReviewAuthorType;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;
import com.tabletennisbusiness.app.domain.port.in.DiscoverEquipmentCardsUseCase;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
import com.tabletennisbusiness.app.domain.port.out.EquipmentVectorIndexPort;
import com.tabletennisbusiness.app.domain.port.out.ExpertReviewRepository;
import com.tabletennisbusiness.app.domain.port.out.PlyMaterialRepository;
import com.tabletennisbusiness.app.domain.port.out.RubberRepository;
import com.tabletennisbusiness.app.domain.port.out.TextEmbeddingPort;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Moteur de recherche hybride Niveau 1 + Niveau 2 :
 * - Niveau 1 : Analyse linguistique ping FR/EN (lexique métier, négations, plages de poids, dureté, fuzzy/typos)
 * - Niveau 2 : Similarité sémantique locale via ONNX (e5-small-v2 quantifié 384d) + pgvector (cosine HNSW)
 */
public class DiscoveryApplicationService implements DiscoverEquipmentCardsUseCase {

    private final BladeRepository bladeRepository;
    private final RubberRepository rubberRepository;
    private final ExpertReviewRepository reviewRepository;
    private final PlyMaterialRepository plyMaterialRepository;
    private final TextEmbeddingPort embeddingPort;
    private final EquipmentVectorIndexPort vectorIndexPort;

    public DiscoveryApplicationService(
            BladeRepository bladeRepository,
            RubberRepository rubberRepository,
            ExpertReviewRepository reviewRepository
    ) {
        this(bladeRepository, rubberRepository, reviewRepository,
                PlyMaterialRepository.empty(), TextEmbeddingPort.disabled(), EquipmentVectorIndexPort.noop());
    }

    public DiscoveryApplicationService(
            BladeRepository bladeRepository,
            RubberRepository rubberRepository,
            ExpertReviewRepository reviewRepository,
            TextEmbeddingPort embeddingPort,
            EquipmentVectorIndexPort vectorIndexPort
    ) {
        this(bladeRepository, rubberRepository, reviewRepository,
                PlyMaterialRepository.empty(), embeddingPort, vectorIndexPort);
    }

    public DiscoveryApplicationService(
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
        this.embeddingPort = embeddingPort != null ? embeddingPort : TextEmbeddingPort.disabled();
        this.vectorIndexPort = vectorIndexPort != null ? vectorIndexPort : EquipmentVectorIndexPort.noop();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EquipmentCardMatch> discover(DiscoverQuery query) {
        int limit = Math.min(50, Math.max(1, query.limit() > 0 ? query.limit() : 15));
        Set<UUID> excluded = query.excludeIds() == null ? Set.of() : query.excludeIds();

        EquipmentTargetType targetType = query.targetType();
        AnalyzedQuery analyzed = TableTennisQueryAnalyzer.analyze(query.queryText(), targetType);

        List<PlyMaterial> plyCatalog = targetType == EquipmentTargetType.BLADE
                ? plyMaterialRepository.findAll() : List.of();
        List<PlyMaterial> queryPlies = targetType == EquipmentTargetType.BLADE
                ? PlyMaterialResolver.findMentionedInQuery(analyzed.normalizedQuery(), plyCatalog) : List.of();

        // Level 2: compute local ONNX embedding & query pgvector top-K cosine similarity (graceful fallback if unavailable)
        String semanticQuery = analyzed.semanticQuery();
        if (!queryPlies.isEmpty()) {
            StringBuilder enriched = new StringBuilder(semanticQuery);
            for (PlyMaterial qp : queryPlies) {
                enriched.append(' ').append(qp.summaryForEmbedding());
            }
            semanticQuery = enriched.toString().trim();
        }
        Map<UUID, Double> vectorSimilarities = Map.of();
        if (!semanticQuery.isBlank() && embeddingPort.isEnabled() && vectorIndexPort.isAvailable()) {
            float[] queryVector = embeddingPort.embedQuery(semanticQuery);
            if (queryVector.length > 0) {
                vectorSimilarities = vectorIndexPort.searchSimilar(targetType, queryVector, 250);
            }
        }
        boolean hasVectorSignal = !vectorSimilarities.isEmpty();

        List<Equipment> candidates = new ArrayList<>();
        if (targetType == EquipmentTargetType.BLADE) {
            for (Blade b : bladeRepository.findAll()) {
                if (excluded.contains(b.id().value())) continue;
                if (query.brand() != null && !query.brand().isBlank() && !b.brand().equalsIgnoreCase(query.brand())) continue;
                if (query.category() != null && b.playStyleCategory() != query.category()) continue;
                if (query.construction() != null && b.composition().construction() != query.construction()) continue;
                if (query.maxWeightGrams() != null && b.weightGrams() != null && b.weightGrams() > query.maxWeightGrams()) continue;
                candidates.add(b);
            }
        } else {
            for (Rubber r : rubberRepository.findAll()) {
                if (excluded.contains(r.id().value())) continue;
                if (query.brand() != null && !query.brand().isBlank() && !r.brand().equalsIgnoreCase(query.brand())) continue;
                if (query.category() != null && r.playStyleCategory() != query.category()) continue;
                if (query.rubberType() != null && r.type() != query.rubberType()) continue;
                candidates.add(r);
            }
        }

        List<UUID> ids = candidates.stream().map(Equipment::equipmentId).toList();
        Map<UUID, List<ExpertReview>> reviewsByTarget = ids.isEmpty()
                ? Map.of() : reviewRepository.findByTargets(targetType, ids);

        // Detect if the user explicitly requested a known brand in the query
        Set<String> requestedBrands = detectRequestedBrands(analyzed.residualTokens(), candidates);

        List<ScoredMatch> scored = new ArrayList<>(candidates.size());
        for (Equipment eq : candidates) {
            List<ExpertReview> reviews = ReviewSynchronizer.sortReviews(
                    reviewsByTarget.getOrDefault(eq.equipmentId(), List.of())
            );
            Double vectorSim = vectorSimilarities.get(eq.equipmentId());
            PlyMaterialResolver.ResolvedBladePlies resolvedPlies = eq instanceof Blade b
                    ? PlyMaterialResolver.resolveForBlade(b, reviews, plyCatalog)
                    : PlyMaterialResolver.ResolvedBladePlies.EMPTY;
            scored.add(scoreEquipment(
                    eq, reviews, analyzed, vectorSim, hasVectorSignal, resolvedPlies, queryPlies, requestedBrands
            ));
        }

        return scored.stream()
                .sorted(Comparator
                        .comparingDouble(ScoredMatch::rawScore).reversed()
                        .thenComparing(m -> m.card.equipment().brand())
                        .thenComparing(m -> m.card.equipment().name()))
                .limit(limit)
                .map(ScoredMatch::card)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EquipmentCardMatch> findSimilar(SimilarQuery query) {
        int limit = Math.min(50, Math.max(1, query.limit() > 0 ? query.limit() : 20));
        EquipmentTargetType targetType = query.targetType();
        SimilarityModifier modifier = query.modifier();

        Equipment source;
        List<Equipment> candidates = new ArrayList<>();
        if (targetType == EquipmentTargetType.BLADE) {
            source = bladeRepository.findById(BladeId.of(query.sourceId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Bois introuvable : " + query.sourceId()));
            for (Blade b : bladeRepository.findAll()) {
                if (!b.id().value().equals(query.sourceId())) candidates.add(b);
            }
        } else {
            source = rubberRepository.findById(RubberId.of(query.sourceId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Revêtement introuvable : " + query.sourceId()));
            for (Rubber r : rubberRepository.findAll()) {
                if (!r.id().value().equals(query.sourceId())) candidates.add(r);
            }
        }

        List<PlyMaterial> plyCatalog = targetType == EquipmentTargetType.BLADE
                ? plyMaterialRepository.findAll() : List.of();

        List<UUID> allIds = new ArrayList<>(candidates.size() + 1);
        allIds.add(source.equipmentId());
        candidates.forEach(c -> allIds.add(c.equipmentId()));
        Map<UUID, List<ExpertReview>> reviewsByTarget = reviewRepository.findByTargets(targetType, allIds);

        List<ExpertReview> sourceReviews = ReviewSynchronizer.sortReviews(
                reviewsByTarget.getOrDefault(source.equipmentId(), List.of())
        );
        PlyMaterialResolver.ResolvedBladePlies sourcePlies = source instanceof Blade sb
                ? PlyMaterialResolver.resolveForBlade(sb, sourceReviews, plyCatalog)
                : PlyMaterialResolver.ResolvedBladePlies.EMPTY;

        // Reuse stored pgvector embedding of source equipment (or compute on the fly if missing)
        Map<UUID, Double> vectorSimilarities = Map.of();
        if (vectorIndexPort.isAvailable()) {
            float[] sourceVec = vectorIndexPort.findEmbedding(targetType, source.equipmentId())
                    .orElseGet(() -> {
                        if (!embeddingPort.isEnabled()) return new float[0];
                        String doc = EquipmentEmbeddingIndexer.buildDocument(source, sourceReviews, plyCatalog);
                        return embeddingPort.embedPassage(doc);
                    });
            if (sourceVec.length > 0) {
                vectorSimilarities = vectorIndexPort.searchSimilar(targetType, sourceVec, 250);
            }
        }
        boolean hasVectorSignal = !vectorSimilarities.isEmpty();

        List<ScoredMatch> scored = new ArrayList<>(candidates.size());
        for (Equipment cand : candidates) {
            List<ExpertReview> candReviews = ReviewSynchronizer.sortReviews(
                    reviewsByTarget.getOrDefault(cand.equipmentId(), List.of())
            );
            PlyMaterialResolver.ResolvedBladePlies candPlies = cand instanceof Blade cb
                    ? PlyMaterialResolver.resolveForBlade(cb, candReviews, plyCatalog)
                    : PlyMaterialResolver.ResolvedBladePlies.EMPTY;
            Double vecSim = vectorSimilarities.get(cand.equipmentId());
            scored.add(scoreSimilarCandidate(
                    source, sourcePlies, cand, candReviews, candPlies, modifier, vecSim, hasVectorSignal
            ));
        }

        return scored.stream()
                .sorted(Comparator
                        .comparingDouble(ScoredMatch::rawScore).reversed()
                        .thenComparing(m -> m.card.equipment().brand())
                        .thenComparing(m -> m.card.equipment().name()))
                .limit(limit)
                .map(ScoredMatch::card)
                .toList();
    }

    private ScoredMatch scoreSimilarCandidate(
            Equipment source,
            PlyMaterialResolver.ResolvedBladePlies sourcePlies,
            Equipment cand,
            List<ExpertReview> candReviews,
            PlyMaterialResolver.ResolvedBladePlies candPlies,
            SimilarityModifier modifier,
            Double vectorSimilarity,
            boolean hasVectorSignal
    ) {
        LinkedHashSet<String> highlights = new LinkedHashSet<>();
        double earned = 0.0;
        double possible = 0.0;
        double penalty = 0.0;

        // 1. pgvector cosine similarity (strong backbone for equivalent feel/profile)
        double calibratedVec = 0.0;
        if (hasVectorSignal) {
            double vecWeight = modifier == SimilarityModifier.SIMILAR ? 42.0 : 30.0;
            possible += vecWeight;
            if (vectorSimilarity != null) {
                calibratedVec = Math.max(0.0, Math.min(1.0, (vectorSimilarity - 0.74) / 0.20));
                earned += calibratedVec * vecWeight;
            }
        }

        // 2. Equipment-specific similarity + modifier adjustment
        if (source instanceof Blade sb && cand instanceof Blade cb) {
            // Construction & shared PlyMaterials
            if (sb.composition().construction() != null) {
                possible += 12;
                BladeConstruction sc = sb.composition().construction();
                BladeConstruction cc = cb.composition().construction();
                if (modifier == SimilarityModifier.SIMILAR) {
                    if (cc == sc) {
                        earned += 12;
                    } else if (isComposite(sc) && isComposite(cc)) {
                        earned += 7;
                    }
                } else if (modifier == SimilarityModifier.MORE_CONTROL) {
                    if (cc == BladeConstruction.ALL_WOOD || cc == BladeConstruction.INNER_COMPOSITE) {
                        earned += 12;
                        if (isComposite(sc) && cc == BladeConstruction.ALL_WOOD) highlights.add("Tout bois (+ contrôle)");
                    } else if (cc == sc) {
                        earned += 6;
                    }
                } else if (modifier == SimilarityModifier.FASTER) {
                    if (isComposite(cc)) {
                        earned += 12;
                        if (!isComposite(sc)) highlights.add(formatConstruction(cc));
                    } else if (cc == sc) {
                        earned += 6;
                    }
                } else {
                    if (cc == sc || cc == BladeConstruction.ALL_WOOD_BALSA) earned += 10;
                }
            }

            // Shared plies from PlyMaterial knowledge base
            if (!sourcePlies.isEmpty()) {
                possible += 14;
                boolean matchedOuter = false;
                for (PlyMaterial op : sourcePlies.outerPlies()) {
                    if (candPlies.hasOuter(op)) {
                        earned += 14;
                        matchedOuter = true;
                        highlights.add("Même pli ext. " + op.name());
                        break;
                    }
                }
                if (!matchedOuter) {
                    for (PlyMaterial sp : sourcePlies.allPlies()) {
                        if (candPlies.hasAny(sp)) {
                            earned += 9;
                            highlights.add("Pli commun : " + sp.name());
                            break;
                        }
                    }
                }
            }

            // Category comparison adapted to modifier
            possible += 16;
            earned += scoreCategoryForModifier(sb.playStyleCategory(), cb.playStyleCategory(), modifier, highlights);
            penalty += penalizeCategoryForModifier(sb.playStyleCategory(), cb.playStyleCategory(), modifier);

            // Ratings & weight comparison adapted to modifier
            if (modifier == SimilarityModifier.MORE_CONTROL) {
                possible += 24;
                boolean improved = false;
                if (sb.ratings().control() != null && cb.ratings().control() != null) {
                    double diff = cb.ratings().control() - sb.ratings().control();
                    if (diff >= 2) {
                        earned += Math.min(24, 12 + diff);
                        highlights.add("Contrôle +" + Math.round(diff));
                        improved = true;
                    } else if (diff <= -4) {
                        penalty += 18;
                    }
                }
                if (!improved && sb.ratings().speed() != null && cb.ratings().speed() != null) {
                    double diff = sb.ratings().speed() - cb.ratings().speed();
                    if (diff >= 3) {
                        earned += Math.min(18, 8 + diff * 0.8);
                        highlights.add("Plus maîtrisé");
                    } else if (diff <= -5) {
                        penalty += 16;
                    }
                }
                if (candPlies.outerPlies().stream().anyMatch(PlyMaterial::isSoft)) {
                    earned += 5;
                }
            } else if (modifier == SimilarityModifier.FASTER) {
                possible += 24;
                if (sb.ratings().speed() != null && cb.ratings().speed() != null) {
                    double diff = cb.ratings().speed() - sb.ratings().speed();
                    if (diff >= 2) {
                        earned += Math.min(24, 12 + diff);
                        highlights.add("Vitesse +" + Math.round(diff));
                    } else if (diff <= -3) {
                        penalty += 20;
                    }
                }
                if (candPlies.outerPlies().stream().anyMatch(p -> p.isHard() || p.isRigid())) {
                    earned += 5;
                }
            } else if (modifier == SimilarityModifier.LIGHTER) {
                possible += 28;
                if (sb.weightGrams() != null && cb.weightGrams() != null) {
                    int saved = sb.weightGrams() - cb.weightGrams();
                    if (saved >= 2) {
                        earned += Math.min(28, 14 + saved * 1.4);
                        highlights.add("-" + saved + "g (" + cb.weightGrams() + "g)");
                    } else if (saved < 0) {
                        penalty += Math.min(30, 12 + (-saved) * 2.0);
                    } else {
                        penalty += 8;
                    }
                } else if (cb.weightGrams() != null && cb.weightGrams() <= 83) {
                    earned += 20;
                    highlights.add("Léger (" + cb.weightGrams() + "g)");
                }
                if (candPlies.allPlies().stream().anyMatch(PlyMaterial::isLightweight)) {
                    earned += 6;
                }
            } else {
                // SIMILAR: reward close weight
                if (sb.weightGrams() != null && cb.weightGrams() != null) {
                    possible += 10;
                    int diff = Math.abs(sb.weightGrams() - cb.weightGrams());
                    if (diff <= 3) { earned += 10; highlights.add("Poids proche (" + cb.weightGrams() + "g)"); }
                    else if (diff <= 6) { earned += 6; }
                }
            }
        } else if (source instanceof Rubber sr && cand instanceof Rubber cr) {
            // RubberType must match for true equivalents
            possible += 26;
            if (cr.type() == sr.type()) {
                earned += 26;
                highlights.add(formatRubberType(cr.type()));
            } else {
                penalty += 45;
            }

            possible += 16;
            earned += scoreCategoryForModifier(sr.playStyleCategory(), cr.playStyleCategory(), modifier, highlights);
            penalty += penalizeCategoryForModifier(sr.playStyleCategory(), cr.playStyleCategory(), modifier);

            Double srcHard = TableTennisQueryAnalyzer.estimateHardnessDegrees(sr.hardness());
            Double candHard = TableTennisQueryAnalyzer.estimateHardnessDegrees(cr.hardness());

            if (modifier == SimilarityModifier.MORE_CONTROL) {
                possible += 24;
                if (sr.ratings().control() != null && cr.ratings().control() != null) {
                    double diff = cr.ratings().control() - sr.ratings().control();
                    if (diff >= 2) {
                        earned += Math.min(20, 10 + diff);
                        highlights.add("Contrôle +" + Math.round(diff));
                    } else if (diff <= -4) {
                        penalty += 16;
                    }
                }
                if (srcHard != null && candHard != null && candHard < srcHard - 1.5) {
                    earned += 10;
                    highlights.add("Plus tendre (" + cr.hardness() + ")");
                }
            } else if (modifier == SimilarityModifier.FASTER) {
                possible += 24;
                if (sr.ratings().speed() != null && cr.ratings().speed() != null) {
                    double diff = cr.ratings().speed() - sr.ratings().speed();
                    if (diff >= 2) {
                        earned += Math.min(22, 11 + diff);
                        highlights.add("Vitesse +" + Math.round(diff));
                    } else if (diff <= -3) {
                        penalty += 18;
                    }
                }
            } else if (modifier == SimilarityModifier.LIGHTER) {
                possible += 24;
                if (srcHard != null && candHard != null) {
                    double softer = srcHard - candHard;
                    if (softer >= 2.0) {
                        earned += Math.min(22, 12 + softer * 1.5);
                        highlights.add("Mousse plus légère (" + cr.hardness() + ")");
                    } else if (softer < -1.0) {
                        penalty += 18;
                    }
                }
                boolean mentionsLight = candReviews.stream()
                        .anyMatch(r -> r.content() != null && r.content().toLowerCase().contains("light"));
                if (mentionsLight) {
                    earned += 8;
                    highlights.add("Profil léger");
                }
            } else {
                if (sr.tacky() == cr.tacky()) {
                    possible += 8;
                    earned += 8;
                }
                if (srcHard != null && candHard != null) {
                    possible += 10;
                    double diff = Math.abs(srcHard - candHard);
                    if (diff <= 2.5) { earned += 10; highlights.add("Dureté proche (" + cr.hardness() + ")"); }
                    else if (diff <= 5.0) { earned += 5; }
                }
            }
        }

        if (calibratedVec >= 0.55 && highlights.size() < 4) {
            highlights.add("Profil très proche");
        }
        if (candReviews.stream().anyMatch(r -> r.authorType() != ReviewAuthorType.MANUFACTURER) && highlights.size() < 4) {
            earned += 3;
            possible += 3;
            highlights.add("Avis expert");
        }
        if (cand.playStyleCategory() != null && highlights.size() < 4) {
            highlights.add(formatCategory(cand.playStyleCategory()));
        }

        double netEarned = Math.max(0.0, earned - penalty);
        double ratio = possible > 0 ? (netEarned / possible) : 0.5;
        int pct = (int) Math.max(15, Math.min(98, Math.round(ratio * 100.0)));
        double rankScore = (ratio * 100.0) + (calibratedVec * 8.0) - (penalty * 0.5);

        return new ScoredMatch(rankScore, new EquipmentCardMatch(cand, candReviews, new MatchInfo(pct, new ArrayList<>(highlights))));
    }

    private static boolean isComposite(BladeConstruction c) {
        return c == BladeConstruction.COMPOSITE
                || c == BladeConstruction.INNER_COMPOSITE
                || c == BladeConstruction.OUTER_COMPOSITE;
    }

    private static double scoreCategoryForModifier(
            EquipmentCategory src,
            EquipmentCategory cand,
            SimilarityModifier modifier,
            LinkedHashSet<String> highlights
    ) {
        if (src == null || cand == null) return 0.0;
        int diff = cand.ordinal() - src.ordinal();
        return switch (modifier) {
            case SIMILAR, LIGHTER -> diff == 0 ? 16.0 : (Math.abs(diff) == 1 ? 10.0 : 0.0);
            case MORE_CONTROL -> {
                if (diff == -1 || diff == -2) {
                    highlights.add("Plus contrôlable (" + formatCategory(cand) + ")");
                    yield 16.0;
                }
                yield diff == 0 ? 7.0 : 0.0;
            }
            case FASTER -> {
                if (diff == 1 || diff == 2) {
                    highlights.add("Plus rapide (" + formatCategory(cand) + ")");
                    yield 16.0;
                }
                yield diff == 0 ? 7.0 : 0.0;
            }
        };
    }

    private static double penalizeCategoryForModifier(
            EquipmentCategory src,
            EquipmentCategory cand,
            SimilarityModifier modifier
    ) {
        if (src == null || cand == null) return 0.0;
        int diff = cand.ordinal() - src.ordinal();
        return switch (modifier) {
            case MORE_CONTROL -> diff > 0 ? 20.0 * diff : 0.0;
            case FASTER -> diff < 0 ? 20.0 * (-diff) : 0.0;
            case SIMILAR, LIGHTER -> Math.abs(diff) >= 3 ? 14.0 : 0.0;
        };
    }

    private ScoredMatch scoreEquipment(
            Equipment eq,
            List<ExpertReview> reviews,
            AnalyzedQuery analyzed,
            Double vectorSimilarity,
            boolean hasVectorSignal,
            PlyMaterialResolver.ResolvedBladePlies resolvedPlies,
            List<PlyMaterial> queryPlies,
            Set<String> requestedBrands
    ) {
        LinkedHashSet<String> highlights = new LinkedHashSet<>();

        if (analyzed.normalizedQuery().isBlank()) {
            return scoreWithoutQuery(eq, reviews, highlights);
        }

        StringBuilder specCorpus = new StringBuilder();
        specCorpus.append(eq.brand()).append(' ').append(eq.name()).append(' ');
        if (eq.playStyleCategory() != null) specCorpus.append(eq.playStyleCategory().name()).append(' ');
        eq.metadata().forEach((k, v) -> {
            if (!Equipment.METADATA_ESTIMATED_SALES.equalsIgnoreCase(k)
                    && !Equipment.METADATA_RECENT_POPULARITY.equalsIgnoreCase(k)) {
                specCorpus.append(k).append(' ').append(v).append(' ');
            }
        });
        if (eq instanceof Blade b) {
            if (b.composition().construction() != null) specCorpus.append(b.composition().construction().name()).append(' ');
            if (b.composition().pliesSummary() != null) specCorpus.append(b.composition().pliesSummary()).append(' ');
            b.composition().plies().forEach(p -> specCorpus.append(p).append(' '));
            if (b.weightGrams() != null) specCorpus.append(b.weightGrams()).append("g ");
        } else if (eq instanceof Rubber r) {
            specCorpus.append(r.type().name()).append(' ');
            if (r.hardness() != null) specCorpus.append(r.hardness()).append(' ');
            if (r.tacky()) specCorpus.append("tacky collant sticky ");
            r.availableThicknesses().forEach(t -> specCorpus.append(t).append(' '));
        }

        StringBuilder reviewCorpus = new StringBuilder();
        for (ExpertReview rev : reviews) {
            reviewCorpus.append(rev.content()).append(' ');
            if (rev.recommendedPlayStyle() != null) reviewCorpus.append(rev.recommendedPlayStyle()).append(' ');
        }

        String normSpec = TableTennisQueryAnalyzer.normalize(specCorpus.toString());
        String normRev = TableTennisQueryAnalyzer.normalize(reviewCorpus.toString());
        String normPlyKnowledge = resolvedPlies.buildKnowledgeCorpus();
        String normAll = normSpec + " " + normRev + " " + normPlyKnowledge;
        List<String> specWords = TableTennisQueryAnalyzer.tokenize(normSpec + " " + normPlyKnowledge);
        List<String> revWords = TableTennisQueryAnalyzer.tokenize(normRev);

        double earned = 0.0;
        double possible = 0.0;
        double penalty = 0.0;
        int missingHardCriteria = 0;

        // --- 0. Explicit brand constraint (if query names a specific brand in catalog) ---
        if (!requestedBrands.isEmpty()) {
            possible += 24;
            String eqNormBrand = TableTennisQueryAnalyzer.normalize(eq.brand());
            boolean brandHit = requestedBrands.stream()
                    .anyMatch(rb -> eqNormBrand.equals(rb) || eqNormBrand.contains(rb));
            if (brandHit) {
                earned += 24;
                highlights.add(eq.brand());
            } else {
                penalty += 24;
                missingHardCriteria++;
            }
        }

        // --- 1. Blade structured constraints (weight exact/range/bounds & construction + negations) ---
        if (eq instanceof Blade b) {
            if (analyzed.minWeightGrams() != null || analyzed.maxWeightGrams() != null) {
                possible += 22;
                if (b.weightGrams() != null) {
                    int w = b.weightGrams();
                    boolean meetsMin = analyzed.minWeightGrams() == null || w >= analyzed.minWeightGrams();
                    boolean meetsMax = analyzed.maxWeightGrams() == null || w <= analyzed.maxWeightGrams();
                    if (meetsMin && meetsMax) {
                        earned += 22;
                        highlights.add(formatWeightBadge(w, analyzed.minWeightGrams(), analyzed.maxWeightGrams()));
                    } else {
                        int over = 0;
                        if (!meetsMin) over = analyzed.minWeightGrams() - w;
                        if (!meetsMax) over = Math.max(over, w - analyzed.maxWeightGrams());
                        if (over <= 3) earned += 10;
                        else penalty += Math.min(20, over * 1.5);
                    }
                }
            } else if (analyzed.targetWeightGrams() != null) {
                possible += 20;
                if (b.weightGrams() != null) {
                    int diff = Math.abs(b.weightGrams() - analyzed.targetWeightGrams());
                    if (diff <= 3) { earned += 20; highlights.add(b.weightGrams() + "g (poids idéal)"); }
                    else if (diff <= 6) { earned += 13; highlights.add(b.weightGrams() + "g"); }
                    else if (diff <= 10) { earned += 6; }
                }
            }

            BladeConstruction actualConstruction = b.composition().construction();
            if (!analyzed.negatedConstructions().isEmpty()) {
                possible += 20;
                if (actualConstruction != null && analyzed.negatedConstructions().contains(actualConstruction)) {
                    penalty += 38;
                    missingHardCriteria++;
                } else if (actualConstruction == BladeConstruction.ALL_WOOD
                        || actualConstruction == BladeConstruction.ALL_WOOD_BALSA
                        || actualConstruction == BladeConstruction.SINGLE_PLY) {
                    earned += 20;
                    highlights.add("Sans carbone");
                }
            } else if (analyzed.construction() != null) {
                possible += 24;
                if (actualConstruction == analyzed.construction()) {
                    earned += 24;
                    highlights.add(formatConstruction(actualConstruction));
                } else if (analyzed.construction() == BladeConstruction.COMPOSITE
                        && (actualConstruction == BladeConstruction.INNER_COMPOSITE
                        || actualConstruction == BladeConstruction.OUTER_COMPOSITE)) {
                    earned += 20;
                    highlights.add(formatConstruction(actualConstruction));
                } else if (actualConstruction != null) {
                    penalty += 18;
                    missingHardCriteria++;
                }
            }

            // --- 1b. PlyMaterial knowledge base matching (explicit ply is a primary criterion!) ---
            for (PlyMaterial requestedPly : queryPlies) {
                possible += 32;
                if (resolvedPlies.hasOuter(requestedPly)) {
                    earned += 32;
                    if (highlights.size() < 4) highlights.add("Pli ext. " + requestedPly.name());
                } else if (resolvedPlies.hasAny(requestedPly)) {
                    earned += 28;
                    if (highlights.size() < 4) highlights.add("Pli " + requestedPly.name());
                } else {
                    penalty += 26;
                    missingHardCriteria++;
                }
            }
            if (!resolvedPlies.isEmpty()) {
                Set<String> conceptIds = analyzed.matchedConcepts().stream().map(ConceptDef::id).collect(java.util.stream.Collectors.toSet());
                boolean wantsSoftTouch = conceptIds.contains("SOFT") || conceptIds.contains("DWELL") || conceptIds.contains("TOPSPIN");
                boolean wantsHardCrisp = conceptIds.contains("HARD") || conceptIds.contains("FLAT_HIT") || conceptIds.contains("LOW_THROW");
                boolean wantsLight = conceptIds.contains("LIGHTWEIGHT");
                boolean wantsFlex = conceptIds.contains("FLEXIBLE");

                if (wantsSoftTouch) {
                    possible += 8;
                    if (resolvedPlies.outerPlies().stream().anyMatch(PlyMaterial::isSoft)) {
                        earned += 8;
                    } else if (resolvedPlies.allPlies().stream().anyMatch(PlyMaterial::isSoft)) {
                        earned += 5;
                    }
                }
                if (wantsHardCrisp) {
                    possible += 8;
                    if (resolvedPlies.outerPlies().stream().anyMatch(p -> p.isHard() || p.isRigid())) {
                        earned += 8;
                    } else if (resolvedPlies.allPlies().stream().anyMatch(p -> p.isHard() || p.isRigid())) {
                        earned += 5;
                    }
                }
                if (wantsLight) {
                    possible += 8;
                    if (resolvedPlies.allPlies().stream().anyMatch(PlyMaterial::isLightweight)) {
                        earned += 8;
                    } else if (resolvedPlies.allPlies().stream().anyMatch(PlyMaterial::isHeavy)) {
                        penalty += 8;
                    }
                }
                if (wantsFlex) {
                    possible += 8;
                    if (resolvedPlies.allPlies().stream().anyMatch(PlyMaterial::isFlexible)) {
                        earned += 8;
                    } else if (resolvedPlies.allPlies().stream().anyMatch(PlyMaterial::isRigid)) {
                        penalty += 6;
                    }
                }
                if (analyzed.negatedConcepts().contains("HARD")
                        && resolvedPlies.outerPlies().stream().anyMatch(p -> p.isHard() || p.isRigid())) {
                    penalty += 12;
                }
            }
        }

        // --- 2. Rubber structured constraints (type, OX, hardness degrees, tacky negation) ---
        if (eq instanceof Rubber r) {
            if (analyzed.rubberType() != null) {
                possible += 28;
                if (r.type() == analyzed.rubberType()) {
                    earned += 28;
                    highlights.add(formatRubberType(r.type()));
                } else {
                    penalty += 30;
                    missingHardCriteria++;
                }
            }
            if (analyzed.oxPreferred()) {
                possible += 14;
                boolean hasOx = r.availableThicknesses().stream().anyMatch(t -> t.equalsIgnoreCase("OX"))
                        || normAll.contains(" ox");
                if (hasOx) {
                    earned += 14;
                    highlights.add("OX (sans mousse)");
                }
            }
            if (analyzed.targetHardnessDegrees() != null) {
                possible += 18;
                Double est = TableTennisQueryAnalyzer.estimateHardnessDegrees(r.hardness());
                if (est != null) {
                    double diff = Math.abs(est - analyzed.targetHardnessDegrees());
                    if (diff <= 2.5) {
                        earned += 18;
                        highlights.add("Dureté " + r.hardness());
                    } else if (diff <= 5.0) {
                        earned += 10;
                        highlights.add("Dureté " + r.hardness());
                    }
                }
            }
            if (analyzed.negateTacky()) {
                possible += 16;
                if (r.tacky()) {
                    penalty += 32;
                    missingHardCriteria++;
                } else {
                    earned += 16;
                    highlights.add("Non collant");
                }
            }
        }

        // --- 3. Category match & speed negation (with metadata/title fallback when playStyleCategory is null) ---
        EquipmentCategory effectiveCategory = inferEffectiveCategory(eq, reviews);
        if (analyzed.category() != null) {
            possible += 18;
            if (effectiveCategory == analyzed.category()) {
                earned += 18;
                highlights.add(formatCategory(analyzed.category()));
            } else if (isAdjacentCategory(effectiveCategory, analyzed.category())) {
                earned += 9;
            } else if (effectiveCategory != null) {
                int dist = Math.abs(effectiveCategory.ordinal() - analyzed.category().ordinal());
                if (dist >= 2) {
                    penalty += Math.min(22, dist * 7.0);
                }
                if (dist >= 3) {
                    missingHardCriteria++;
                }
            } else {
                // Unknown category should never score as high as a confirmed match
                penalty += 5;
            }
        }
        if (analyzed.negatedConcepts().contains("SPEED")) {
            possible += 16;
            if (effectiveCategory == EquipmentCategory.OFF_PLUS) {
                penalty += 32;
                missingHardCriteria++;
            } else if (effectiveCategory == EquipmentCategory.OFF) {
                penalty += 18;
            } else if (effectiveCategory == EquipmentCategory.DEF
                    || effectiveCategory == EquipmentCategory.ALL_MINUS
                    || effectiveCategory == EquipmentCategory.ALL
                    || effectiveCategory == EquipmentCategory.ALL_PLUS
                    || effectiveCategory == EquipmentCategory.OFF_MINUS) {
                earned += 16;
                highlights.add("Vitesse maîtrisée");
            }
        }

        // --- 4. Other negated concepts penalties (HARD, SOFT, CATAPULT, FLEXIBLE) ---
        if (analyzed.negatedConcepts().contains("HARD") && (normAll.contains("hard") || normAll.contains("stiff"))) {
            penalty += 18;
        }
        if (analyzed.negatedConcepts().contains("SOFT") && normAll.contains("soft")) {
            penalty += 18;
        }
        if (analyzed.negatedConcepts().contains("CATAPULT") && (normAll.contains("catapult") || normAll.contains("tensor") || normAll.contains("bouncy"))) {
            penalty += 18;
        }
        if (analyzed.negatedConcepts().contains("FLEXIBLE") && (normAll.contains("vibrat") || normAll.contains("flexible"))) {
            penalty += 14;
        }

        // --- 5. Level 1 rich FR <-> EN concepts (specs + reviews + ply material knowledge) ---
        for (ConceptDef concept : analyzed.matchedConcepts()) {
            possible += 12;
            boolean hitSpec = matchesAnyTerm(concept.corpusTerms(), normSpec);
            boolean hitRev = matchesAnyTerm(concept.corpusTerms(), normRev);
            boolean hitPly = !normPlyKnowledge.isBlank() && matchesAnyTerm(concept.corpusTerms(), normPlyKnowledge);
            if (hitSpec && hitRev) {
                earned += 12;
                if (highlights.size() < 4) highlights.add(concept.displayLabel());
            } else if (hitSpec) {
                earned += 11;
                if (highlights.size() < 4) highlights.add(concept.displayLabel());
            } else if (hitRev) {
                earned += 9;
                if (highlights.size() < 4) highlights.add(concept.displayLabel());
            } else if (hitPly) {
                earned += 7.5;
                if (highlights.size() < 4) highlights.add(concept.displayLabel());
            }
        }

        // --- 6. Level 1 residual tokens (models, extra terms not already covered by ply/brand) ---
        for (String token : analyzed.residualTokens()) {
            if (isTokenCoveredByPliesOrBrands(token, queryPlies, requestedBrands)) continue;
            possible += 11;
            boolean hitSpec = TableTennisQueryAnalyzer.fuzzyMatchesCorpus(token, normSpec, specWords);
            boolean hitRev = !hitSpec && TableTennisQueryAnalyzer.fuzzyMatchesCorpus(token, normRev, revWords);
            if (hitSpec) {
                earned += 11;
                if (highlights.size() < 4 && token.length() >= 3) highlights.add(capitalize(token));
            } else if (hitRev) {
                earned += 8;
                if (highlights.size() < 4 && token.length() >= 3) highlights.add("Avis: " + token);
            }
        }

        // --- 7. Level 2 semantic vector similarity (ONNX E5 + pgvector cosine) ---
        double calibratedVec = 0.0;
        if (hasVectorSignal) {
            double vectorWeight = 22.0;
            possible += vectorWeight;
            if (vectorSimilarity != null) {
                // E5-small-v2 cosine similarities for real text pairs span roughly [0.72 .. 0.90]
                calibratedVec = Math.max(0.0, Math.min(1.0, (vectorSimilarity - 0.72) / 0.18));
                double vecDamping = missingHardCriteria > 0 ? 0.45 : 1.0;
                earned += calibratedVec * vectorWeight * vecDamping;
                if (missingHardCriteria == 0 && calibratedVec >= 0.58 && highlights.size() < 4) {
                    highlights.add("Pertinence sémantique");
                }
            }
        }

        // --- 8. Curated expert review bonus ---
        boolean hasExpert = reviews.stream().anyMatch(r -> r.authorType() != ReviewAuthorType.MANUFACTURER);
        if (hasExpert) {
            earned += 4;
            possible += 4;
            highlights.add("Avis expert");
        }

        // --- 8b. Combined popularity signal (cumulative estimated sales + last-12-month trend 0..10) ---
        Double salesRatio = computeSalesRatio(eq);
        Double recentRatio = computeRecentPopularityRatio(eq);
        Double popularityRatio = combinePopularitySignals(salesRatio, recentRatio);
        double popularityRankBonus = 0.0;
        if (popularityRatio != null) {
            double salesWeight = analyzed.popularityPreferred() ? 16.0 : 8.0;
            double penaltyDamping = penalty > 0.0 ? Math.max(0.15, 1.0 - (penalty / 30.0)) : 1.0;
            possible += salesWeight;
            earned += popularityRatio * salesWeight * penaltyDamping;
            popularityRankBonus = popularityRatio * (analyzed.popularityPreferred() ? 10.0 : 5.5) * penaltyDamping;
            if (penalty == 0.0) {
                addPopularityHighlight(highlights, salesRatio, recentRatio, popularityRatio);
            }
        }

        // --- 9. Enrich highlights with key spec badges if fewer than 4 ---
        if (eq instanceof Blade b) {
            if (highlights.size() < 4 && b.weightGrams() != null) highlights.add(b.weightGrams() + "g");
            if (highlights.size() < 4 && b.composition().construction() != null) highlights.add(formatConstruction(b.composition().construction()));
        } else if (eq instanceof Rubber r) {
            if (highlights.size() < 4) highlights.add(formatRubberType(r.type()));
        }

        double netEarned = Math.max(0.0, earned - penalty);
        double ratio = possible > 0 ? (netEarned / possible) : 0.5;
        int pct = (int) Math.max(12, Math.min(99, Math.round(ratio * 100.0)));
        if (missingHardCriteria == 1) {
            pct = Math.min(pct, 52);
        } else if (missingHardCriteria >= 2) {
            pct = Math.min(pct, 36);
        }
        double rankScore = (ratio * 100.0) + (netEarned * 0.06) + (calibratedVec * 3.0)
                + popularityRankBonus - (penalty * 0.4) - (missingHardCriteria * 22.0);

        return new ScoredMatch(rankScore, new EquipmentCardMatch(eq, reviews, new MatchInfo(pct, new ArrayList<>(highlights))));
    }

    private static EquipmentCategory inferEffectiveCategory(Equipment eq, List<ExpertReview> reviews) {
        if (eq.playStyleCategory() != null) {
            return eq.playStyleCategory();
        }
        // 1. Check structured metadata fields first (bladeType, class, playStyle, speed, category, style)
        for (String key : List.of("bladeType", "class", "playStyle", "speed", "category", "style")) {
            for (Map.Entry<String, String> entry : eq.metadata().entrySet()) {
                if (entry.getKey().equalsIgnoreCase(key) && entry.getValue() != null) {
                    EquipmentCategory parsed = parseCategoryFromStructuredText(entry.getValue());
                    if (parsed != null) return parsed;
                }
            }
        }
        // 2. Check equipment name
        EquipmentCategory fromName = parseCategoryFromStructuredText(eq.name());
        if (fromName != null) return fromName;

        // 3. Check explicit label lines in manufacturer/expert reviews (e.g. "Status: OFF+", "Blade: ALL", "Play Style: Offensive")
        for (ExpertReview rev : reviews) {
            if (rev.content() == null) continue;
            for (String line : rev.content().split("\\r?\\n")) {
                String lower = line.toLowerCase(java.util.Locale.ROOT);
                if (lower.contains("status:") || lower.contains("blade:") || lower.contains("class:")
                        || lower.contains("play style:") || lower.contains("playstyle:") || lower.contains("speed:")) {
                    EquipmentCategory parsed = parseCategoryFromStructuredText(line);
                    if (parsed != null) return parsed;
                }
            }
        }
        return null;
    }

    private static EquipmentCategory parseCategoryFromStructuredText(String raw) {
        if (raw == null || raw.isBlank()) return null;
        EquipmentCategory direct = EquipmentCategory.fromStringOrNull(raw);
        if (direct != null) return direct;
        String lower = " " + raw.toLowerCase(java.util.Locale.ROOT).replaceAll("[–—]", "-") + " ";
        if (lower.matches(".*(\\boff\\+\\+?|\\boffensive\\s+plus\\b|\\boffensive\\+).*")) return EquipmentCategory.OFF_PLUS;
        if (lower.matches(".*(\\boff-|\\boffensive\\s+minus\\b|\\boffensive-).*")) return EquipmentCategory.OFF_MINUS;
        if (lower.matches(".*(\\ball\\+|\\ballround\\s+plus\\b|\\ballround\\+).*")) return EquipmentCategory.ALL_PLUS;
        if (lower.matches(".*(\\ball-|\\ballround\\s+minus\\b|\\ballround-).*")) return EquipmentCategory.ALL_MINUS;
        if (lower.matches(".*(\\ballround\\b|\\ball-round\\b|\\bblade:\\s*all\\b|\\bstatus:\\s*all\\b).*")) return EquipmentCategory.ALL;
        if (lower.matches(".*(\\bdefensive\\b|\\bdef\\+|\\bdef-|\\bstatus:\\s*def\\b|\\bblade:\\s*def\\b).*")) return EquipmentCategory.DEF;
        if (lower.matches(".*(\\boffensive\\b|\\bstatus:\\s*off\\b|\\bblade:\\s*off\\b).*")) return EquipmentCategory.OFF;
        return null;
    }

    private static Set<String> detectRequestedBrands(List<String> residualTokens, List<Equipment> candidates) {
        if (residualTokens == null || residualTokens.isEmpty() || candidates.isEmpty()) return Set.of();
        Set<String> knownBrands = new LinkedHashSet<>();
        for (Equipment eq : candidates) {
            if (eq.brand() != null && !eq.brand().isBlank()) {
                knownBrands.add(TableTennisQueryAnalyzer.normalize(eq.brand()));
            }
        }
        Set<String> matched = new LinkedHashSet<>();
        for (String tok : residualTokens) {
            if (tok.length() < 3) continue;
            for (String brand : knownBrands) {
                if (brand.equals(tok) || (tok.length() >= 4 && brand.startsWith(tok + " "))) {
                    matched.add(brand);
                }
            }
        }
        return matched;
    }

    private static boolean isTokenCoveredByPliesOrBrands(
            String token,
            List<PlyMaterial> queryPlies,
            Set<String> requestedBrands
    ) {
        for (String rb : requestedBrands) {
            if (rb.equals(token) || rb.startsWith(token + " ")) return true;
        }
        for (PlyMaterial ply : queryPlies) {
            if (TableTennisQueryAnalyzer.normalize(ply.name()).equals(token)) return true;
            for (String alias : ply.aliases()) {
                if (TableTennisQueryAnalyzer.normalize(alias).contains(token)) return true;
            }
        }
        return false;
    }

    private ScoredMatch scoreWithoutQuery(Equipment eq, List<ExpertReview> reviews, LinkedHashSet<String> highlights) {
        double base = 75.0;
        if (eq instanceof Blade b) {
            if (b.weightGrams() != null) { base += 5; highlights.add(b.weightGrams() + "g"); }
            if (b.composition().construction() != null) { base += 5; highlights.add(formatConstruction(b.composition().construction())); }
            if (!b.composition().plies().isEmpty()) { base += 8; highlights.add("Pli ext. " + b.composition().plies().get(0)); }
        } else if (eq instanceof Rubber r) {
            base += 8;
            highlights.add(formatRubberType(r.type()));
            if (r.hardness() != null) highlights.add("Dureté " + r.hardness());
        }
        if (eq.playStyleCategory() != null) highlights.add(formatCategory(eq.playStyleCategory()));
        boolean hasExpert = reviews.stream().anyMatch(r -> r.authorType() != ReviewAuthorType.MANUFACTURER);
        if (hasExpert) { base += 7; highlights.add("Avis expert"); }
        Double salesRatio = computeSalesRatio(eq);
        Double recentRatio = computeRecentPopularityRatio(eq);
        Double popularityRatio = combinePopularitySignals(salesRatio, recentRatio);
        if (popularityRatio != null) {
            base += popularityRatio * 8.0;
            addPopularityHighlight(highlights, salesRatio, recentRatio, popularityRatio);
        }
        int pct = (int) Math.min(98, Math.round(base));
        return new ScoredMatch(base, new EquipmentCardMatch(eq, reviews, new MatchInfo(pct, new ArrayList<>(highlights))));
    }

    private static void addPopularityHighlight(
            LinkedHashSet<String> highlights,
            Double salesRatio,
            Double recentRatio,
            double combinedRatio
    ) {
        if (recentRatio != null && recentRatio >= 0.88 && (salesRatio == null || salesRatio < 0.84)) {
            highlights.add("Tendance 12m");
        } else if (combinedRatio >= 0.84 || (salesRatio != null && salesRatio >= 0.84)) {
            highlights.add("Best-seller");
        } else if (combinedRatio >= 0.72) {
            highlights.add("Très populaire");
        }
    }

    /**
     * Combines cumulative estimated global sales (45%) with last-12-month popularity score (55%).
     */
    static Double combinePopularitySignals(Double salesRatio, Double recentRatio) {
        if (salesRatio != null && recentRatio != null) {
            return (0.45 * salesRatio) + (0.55 * recentRatio);
        }
        return recentRatio != null ? recentRatio : salesRatio;
    }

    /**
     * Converts last-12-month popularity score (0.0 .. 10.0) into [0.0 .. 1.0].
     */
    static Double computeRecentPopularityRatio(Equipment eq) {
        Double recent = eq.recentPopularity();
        if (recent == null) return null;
        return Math.max(0.0, Math.min(1.0, recent / 10.0));
    }

    /**
     * Converts cumulative estimated global sales into a normalized [0.0 .. 1.0] popularity score
     * using a logarithmic scale calibrated separately for blades (durables) and rubbers (consumables).
     */
    static Double computeSalesRatio(Equipment eq) {
        Long sales = eq.estimatedSales();
        if (sales == null || sales <= 0) return null;
        double minLog;
        double maxLog;
        if (eq.targetType() == EquipmentTargetType.BLADE) {
            minLog = Math.log10(2_000.0);
            maxLog = Math.log10(1_200_000.0);
        } else {
            minLog = Math.log10(5_000.0);
            maxLog = Math.log10(12_000_000.0);
        }
        double logVal = Math.log10(sales.doubleValue());
        return Math.max(0.0, Math.min(1.0, (logVal - minLog) / (maxLog - minLog)));
    }

    private static boolean matchesAnyTerm(List<String> terms, String normalizedCorpus) {
        for (String term : terms) {
            if (normalizedCorpus.contains(term)) return true;
        }
        return false;
    }

    private static boolean isAdjacentCategory(EquipmentCategory actual, EquipmentCategory expected) {
        if (actual == null || expected == null) return false;
        return Math.abs(actual.ordinal() - expected.ordinal()) == 1;
    }

    private static String formatWeightBadge(int weight, Integer min, Integer max) {
        if (min != null && max != null) return weight + "g (" + min + "–" + max + "g)";
        if (max != null) return weight + "g (≤ " + max + "g)";
        if (min != null) return weight + "g (≥ " + min + "g)";
        return weight + "g";
    }

    private static String formatCategory(EquipmentCategory c) {
        return c.name().replace("_MINUS", "-").replace("_PLUS", "+");
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String formatConstruction(BladeConstruction c) {
        return switch (c) {
            case ALL_WOOD -> "Tout bois";
            case ALL_WOOD_BALSA -> "Balsa";
            case INNER_COMPOSITE -> "Carbone interne";
            case OUTER_COMPOSITE -> "Carbone externe";
            case COMPOSITE -> "Composite";
            case SINGLE_PLY -> "Monoplis";
        };
    }

    private static String formatRubberType(RubberType t) {
        return switch (t) {
            case BACKSIDE -> "Backside";
            case SHORT_PIPS -> "Picot court";
            case MEDIUM_PIPS -> "Picot mi-long";
            case LONG_PIPS -> "Picot long";
            case ANTI_SPIN -> "Antitop";
        };
    }

    private record ScoredMatch(double rawScore, EquipmentCardMatch card) {}
}
