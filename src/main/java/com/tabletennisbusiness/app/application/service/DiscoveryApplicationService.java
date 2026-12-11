package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.application.service.TableTennisQueryAnalyzer.AnalyzedQuery;
import com.tabletennisbusiness.app.application.service.TableTennisQueryAnalyzer.ConceptDef;
import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.discovery.EquipmentCardMatch;
import com.tabletennisbusiness.app.domain.model.discovery.MatchInfo;
import com.tabletennisbusiness.app.domain.model.equipment.Equipment;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterial;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.review.ReviewAuthorType;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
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

        List<ScoredMatch> scored = new ArrayList<>(candidates.size());
        for (Equipment eq : candidates) {
            List<ExpertReview> reviews = ReviewSynchronizer.sortReviews(
                    reviewsByTarget.getOrDefault(eq.equipmentId(), List.of())
            );
            Double vectorSim = vectorSimilarities.get(eq.equipmentId());
            PlyMaterialResolver.ResolvedBladePlies resolvedPlies = eq instanceof Blade b
                    ? PlyMaterialResolver.resolveForBlade(b, reviews, plyCatalog)
                    : PlyMaterialResolver.ResolvedBladePlies.EMPTY;
            scored.add(scoreEquipment(eq, reviews, analyzed, vectorSim, hasVectorSignal, resolvedPlies, queryPlies));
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

    private ScoredMatch scoreEquipment(
            Equipment eq,
            List<ExpertReview> reviews,
            AnalyzedQuery analyzed,
            Double vectorSimilarity,
            boolean hasVectorSignal,
            PlyMaterialResolver.ResolvedBladePlies resolvedPlies,
            List<PlyMaterial> queryPlies
    ) {
        LinkedHashSet<String> highlights = new LinkedHashSet<>();

        if (analyzed.normalizedQuery().isBlank()) {
            return scoreWithoutQuery(eq, reviews, highlights);
        }

        StringBuilder specCorpus = new StringBuilder();
        specCorpus.append(eq.brand()).append(' ').append(eq.name()).append(' ');
        if (eq.playStyleCategory() != null) specCorpus.append(eq.playStyleCategory().name()).append(' ');
        eq.metadata().forEach((k, v) -> specCorpus.append(k).append(' ').append(v).append(' '));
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
                } else if (actualConstruction == BladeConstruction.ALL_WOOD
                        || actualConstruction == BladeConstruction.ALL_WOOD_BALSA
                        || actualConstruction == BladeConstruction.SINGLE_PLY) {
                    earned += 20;
                    highlights.add("Sans carbone");
                }
            } else if (analyzed.construction() != null) {
                possible += 22;
                if (actualConstruction == analyzed.construction()) {
                    earned += 22;
                    highlights.add(formatConstruction(actualConstruction));
                } else if (analyzed.construction() == BladeConstruction.COMPOSITE
                        && (actualConstruction == BladeConstruction.INNER_COMPOSITE
                        || actualConstruction == BladeConstruction.OUTER_COMPOSITE)) {
                    earned += 18;
                    highlights.add(formatConstruction(actualConstruction));
                }
            }

            // --- 1b. PlyMaterial knowledge base matching (aliases + mechanical properties: density, hardness, elasticity) ---
            for (PlyMaterial requestedPly : queryPlies) {
                possible += 20;
                if (resolvedPlies.hasOuter(requestedPly)) {
                    earned += 20;
                    if (highlights.size() < 4) highlights.add("Pli ext. " + requestedPly.name());
                } else if (resolvedPlies.hasAny(requestedPly)) {
                    earned += 17;
                    if (highlights.size() < 4) highlights.add("Pli " + requestedPly.name());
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
                possible += 26;
                if (r.type() == analyzed.rubberType()) {
                    earned += 26;
                    highlights.add(formatRubberType(r.type()));
                } else {
                    penalty += 18;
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
                } else {
                    earned += 16;
                    highlights.add("Non collant");
                }
            }
        }

        // --- 3. Category match & speed negation ---
        if (analyzed.category() != null) {
            possible += 16;
            if (eq.playStyleCategory() == analyzed.category()) {
                earned += 16;
                highlights.add(formatCategory(analyzed.category()));
            } else if (isAdjacentCategory(eq.playStyleCategory(), analyzed.category())) {
                earned += 8;
            }
        }
        if (analyzed.negatedConcepts().contains("SPEED")) {
            possible += 16;
            if (eq.playStyleCategory() == EquipmentCategory.OFF_PLUS) {
                penalty += 32;
            } else if (eq.playStyleCategory() == EquipmentCategory.OFF) {
                penalty += 16;
            } else if (eq.playStyleCategory() == EquipmentCategory.DEF
                    || eq.playStyleCategory() == EquipmentCategory.ALL_MINUS
                    || eq.playStyleCategory() == EquipmentCategory.ALL
                    || eq.playStyleCategory() == EquipmentCategory.ALL_PLUS
                    || eq.playStyleCategory() == EquipmentCategory.OFF_MINUS) {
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

        // --- 6. Level 1 residual tokens (brands, models, woods) with stemming & typo tolerance ---
        for (String token : analyzed.residualTokens()) {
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
            double vectorWeight = 28.0;
            possible += vectorWeight;
            if (vectorSimilarity != null) {
                // E5-small-v2 cosine similarities for real text pairs span roughly [0.72 .. 0.90]
                calibratedVec = Math.max(0.0, Math.min(1.0, (vectorSimilarity - 0.72) / 0.18));
                earned += calibratedVec * vectorWeight;
                if (calibratedVec >= 0.58 && highlights.size() < 4) {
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
        double rankScore = (ratio * 100.0) + (netEarned * 0.06) + (calibratedVec * 3.0) - (penalty * 0.4);

        return new ScoredMatch(rankScore, new EquipmentCardMatch(eq, reviews, new MatchInfo(pct, new ArrayList<>(highlights))));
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
        int pct = (int) Math.min(98, Math.round(base));
        return new ScoredMatch(base, new EquipmentCardMatch(eq, reviews, new MatchInfo(pct, new ArrayList<>(highlights))));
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
