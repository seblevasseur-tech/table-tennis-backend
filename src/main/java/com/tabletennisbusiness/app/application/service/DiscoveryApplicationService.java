package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.discovery.EquipmentCardMatch;
import com.tabletennisbusiness.app.domain.model.discovery.MatchInfo;
import com.tabletennisbusiness.app.domain.model.equipment.Equipment;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.review.ReviewAuthorType;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;
import com.tabletennisbusiness.app.domain.port.in.DiscoverEquipmentCardsUseCase;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
import com.tabletennisbusiness.app.domain.port.out.ExpertReviewRepository;
import com.tabletennisbusiness.app.domain.port.out.RubberRepository;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DiscoveryApplicationService implements DiscoverEquipmentCardsUseCase {

    private static final Pattern WEIGHT_PATTERN = Pattern.compile("\\b(\\d{2,3})\\s*g(?:r|rams?)?\\b");
    private static final Set<String> STOP_WORDS = Set.of(
            "le", "la", "les", "un", "une", "des", "de", "du", "et", "ou", "en", "pour", "avec", "sans",
            "je", "tu", "il", "mon", "ma", "mes", "qui", "que", "quel", "quelle", "quels", "quelles",
            "cherche", "veux", "voudrais", "bon", "bonne", "meilleur", "meilleurs", "tres", "plus", "moins",
            "autour", "environ", "bois", "revetement", "plaque", "table", "tennis", "blade", "rubber",
            "the", "and", "for", "with", "about", "around", "looking"
    );

    private static final Map<String, List<String>> SYNONYMS = Map.ofEntries(
            Map.entry("controle", List.of("control", "controlled", "controle", "precision", "safe", "forgiving")),
            Map.entry("puissance", List.of("power", "powerful", "fast", "speed", "offensive", "explosive")),
            Map.entry("rapide", List.of("fast", "speed", "offensive", "off+", "power")),
            Map.entry("vitesse", List.of("speed", "fast", "tempo", "power")),
            Map.entry("rotation", List.of("spin", "topspin", "loop", "spinny", "grip", "dwell")),
            Map.entry("topspin", List.of("topspin", "loop", "spin", "offensive", "dwell")),
            Map.entry("bloc", List.of("block", "blocking", "counter", "direct", "stable", "crisp")),
            Map.entry("defense", List.of("defensive", "chop", "chopping", "defense", "def", "control")),
            Map.entry("defenseur", List.of("defensive", "chop", "chopping", "def")),
            Map.entry("toucher", List.of("feel", "touch", "dwell", "feedback", "soft", "limba", "wood")),
            Map.entry("carbone", List.of("carbon", "alc", "zlc", "composite", "salc", "szlc")),
            Map.entry("tendre", List.of("soft", "medium-soft", "dwell", "touch")),
            Map.entry("dur", List.of("hard", "stiff", "crisp", "direct")),
            Map.entry("collant", List.of("tacky", "sticky", "chinese", "hybrid")),
            Map.entry("leger", List.of("light", "lightweight", "balsa")),
            Map.entry("mi-distance", List.of("mid-distance", "mid distance", "power", "loop"))
    );

    private final BladeRepository bladeRepository;
    private final RubberRepository rubberRepository;
    private final ExpertReviewRepository reviewRepository;

    public DiscoveryApplicationService(
            BladeRepository bladeRepository,
            RubberRepository rubberRepository,
            ExpertReviewRepository reviewRepository
    ) {
        this.bladeRepository = bladeRepository;
        this.rubberRepository = rubberRepository;
        this.reviewRepository = reviewRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EquipmentCardMatch> discover(DiscoverQuery query) {
        int limit = Math.min(50, Math.max(1, query.limit() > 0 ? query.limit() : 15));
        Set<UUID> excluded = query.excludeIds() == null ? Set.of() : query.excludeIds();

        String normalizedQuery = normalize(query.queryText());
        QueryHints hints = extractHints(normalizedQuery);

        EquipmentTargetType effectiveType = query.targetType() != null ? query.targetType() : hints.inferredType;

        List<Equipment> candidates = new ArrayList<>();
        if (effectiveType == null || effectiveType == EquipmentTargetType.BLADE) {
            for (Blade b : bladeRepository.findAll()) {
                if (excluded.contains(b.id().value())) continue;
                if (query.brand() != null && !query.brand().isBlank() && !b.brand().equalsIgnoreCase(query.brand())) continue;
                if (query.category() != null && b.playStyleCategory() != query.category()) continue;
                if (query.construction() != null && b.composition().construction() != query.construction()) continue;
                if (query.maxWeightGrams() != null && b.weightGrams() != null && b.weightGrams() > query.maxWeightGrams()) continue;
                candidates.add(b);
            }
        }
        if (effectiveType == null || effectiveType == EquipmentTargetType.RUBBER) {
            for (Rubber r : rubberRepository.findAll()) {
                if (excluded.contains(r.id().value())) continue;
                if (query.brand() != null && !query.brand().isBlank() && !r.brand().equalsIgnoreCase(query.brand())) continue;
                if (query.category() != null && r.playStyleCategory() != query.category()) continue;
                if (query.rubberType() != null && r.type() != query.rubberType()) continue;
                candidates.add(r);
            }
        }

        List<UUID> bladeIds = candidates.stream()
                .filter(e -> e.targetType() == EquipmentTargetType.BLADE)
                .map(Equipment::equipmentId).toList();
        List<UUID> rubberIds = candidates.stream()
                .filter(e -> e.targetType() == EquipmentTargetType.RUBBER)
                .map(Equipment::equipmentId).toList();

        Map<UUID, List<ExpertReview>> bladeReviews = bladeIds.isEmpty()
                ? Map.of() : reviewRepository.findByTargets(EquipmentTargetType.BLADE, bladeIds);
        Map<UUID, List<ExpertReview>> rubberReviews = rubberIds.isEmpty()
                ? Map.of() : reviewRepository.findByTargets(EquipmentTargetType.RUBBER, rubberIds);

        List<ScoredMatch> scored = new ArrayList<>();
        for (Equipment eq : candidates) {
            List<ExpertReview> reviews = ReviewSynchronizer.sortReviews(
                    eq.targetType() == EquipmentTargetType.BLADE
                            ? bladeReviews.getOrDefault(eq.equipmentId(), List.of())
                            : rubberReviews.getOrDefault(eq.equipmentId(), List.of())
            );
            ScoredMatch match = scoreEquipment(eq, reviews, normalizedQuery, hints);
            scored.add(match);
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

    private ScoredMatch scoreEquipment(Equipment eq, List<ExpertReview> reviews, String normalizedQuery, QueryHints hints) {
        LinkedHashSet<String> highlights = new LinkedHashSet<>();

        // If no free-text query, score by data richness + expert reviews
        if (normalizedQuery.isBlank()) {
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
            if (eq.playStyleCategory() != null) highlights.add(eq.playStyleCategory().name().replace("_MINUS", "-").replace("_PLUS", "+"));
            boolean hasExpert = reviews.stream().anyMatch(r -> r.authorType() != ReviewAuthorType.MANUFACTURER);
            if (hasExpert) { base += 7; highlights.add("Avis expert"); }
            int pct = (int) Math.min(98, Math.round(base));
            return new ScoredMatch(base, new EquipmentCardMatch(eq, reviews, new MatchInfo(pct, new ArrayList<>(highlights))));
        }

        StringBuilder corpus = new StringBuilder();
        corpus.append(eq.brand()).append(' ').append(eq.name()).append(' ');
        if (eq.playStyleCategory() != null) corpus.append(eq.playStyleCategory().name()).append(' ');
        eq.metadata().forEach((k, v) -> corpus.append(k).append(' ').append(v).append(' '));
        if (eq instanceof Blade b) {
            if (b.composition().construction() != null) corpus.append(b.composition().construction().name()).append(' ');
            if (b.composition().pliesSummary() != null) corpus.append(b.composition().pliesSummary()).append(' ');
            b.composition().plies().forEach(p -> corpus.append(p).append(' '));
            if (b.weightGrams() != null) corpus.append(b.weightGrams()).append("g ");
        } else if (eq instanceof Rubber r) {
            corpus.append(r.type().name()).append(' ');
            if (r.hardness() != null) corpus.append(r.hardness()).append(' ');
            if (r.tacky()) corpus.append("tacky collant sticky ");
        }
        StringBuilder reviewCorpus = new StringBuilder();
        for (ExpertReview rev : reviews) {
            reviewCorpus.append(rev.content()).append(' ');
            if (rev.recommendedPlayStyle() != null) reviewCorpus.append(rev.recommendedPlayStyle()).append(' ');
        }

        String normSpec = normalize(corpus.toString());
        String normRev = normalize(reviewCorpus.toString());
        String normAll = normSpec + " " + normRev;

        double earned = 0.0;
        double possible = 0.0;

        // 1. Structured hints from natural language
        if (hints.targetWeight != null && eq instanceof Blade b) {
            possible += 20;
            if (b.weightGrams() != null) {
                int diff = Math.abs(b.weightGrams() - hints.targetWeight);
                if (diff <= 3) { earned += 20; highlights.add(b.weightGrams() + "g (poids idéal)"); }
                else if (diff <= 6) { earned += 13; highlights.add(b.weightGrams() + "g"); }
                else if (diff <= 10) { earned += 6; }
            }
        }
        if (hints.construction != null && eq instanceof Blade b) {
            possible += 22;
            if (b.composition().construction() == hints.construction) {
                earned += 22;
                highlights.add(formatConstruction(hints.construction));
            } else if (hints.construction == BladeConstruction.COMPOSITE
                    && (b.composition().construction() == BladeConstruction.INNER_COMPOSITE
                    || b.composition().construction() == BladeConstruction.OUTER_COMPOSITE)) {
                earned += 18;
                highlights.add(formatConstruction(b.composition().construction()));
            }
        }
        if (hints.rubberType != null && eq instanceof Rubber r) {
            possible += 25;
            if (r.type() == hints.rubberType) {
                earned += 25;
                highlights.add(formatRubberType(r.type()));
            }
        }
        if (hints.category != null) {
            possible += 16;
            if (eq.playStyleCategory() == hints.category) {
                earned += 16;
                highlights.add(hints.category.name().replace("_MINUS", "-").replace("_PLUS", "+"));
            }
        }

        // 2. Semantic tokens + FR/EN synonyms matching across specs & reviews
        for (String token : hints.tokens) {
            possible += 10;
            List<String> expanded = SYNONYMS.getOrDefault(token, List.of(token));
            boolean hitSpec = normSpec.contains(token) || expanded.stream().anyMatch(normSpec::contains);
            boolean hitRev = normRev.contains(token) || expanded.stream().anyMatch(normRev::contains);
            if (hitSpec) {
                earned += 10;
                if (highlights.size() < 4 && token.length() >= 3) {
                    highlights.add(capitalize(token));
                }
            } else if (hitRev) {
                earned += 7.5;
                if (highlights.size() < 4 && token.length() >= 3) {
                    highlights.add("Avis: " + token);
                }
            } else if (normAll.contains(token)) {
                earned += 5;
            }
        }

        // Bonus for curated expert review
        boolean hasExpert = reviews.stream().anyMatch(r -> r.authorType() != ReviewAuthorType.MANUFACTURER);
        if (hasExpert) {
            earned += 4;
            possible += 4;
            highlights.add("Avis expert");
        }

        // Enrich highlights with key spec badges if few matched
        if (eq instanceof Blade b) {
            if (highlights.size() < 4 && b.weightGrams() != null) highlights.add(b.weightGrams() + "g");
            if (highlights.size() < 4 && b.composition().construction() != null) highlights.add(formatConstruction(b.composition().construction()));
        } else if (eq instanceof Rubber r) {
            if (highlights.size() < 4) highlights.add(formatRubberType(r.type()));
        }

        double ratio = possible > 0 ? (earned / possible) : 0.5;
        int pct = (int) Math.max(15, Math.min(99, Math.round(ratio * 100.0)));

        return new ScoredMatch(ratio * 100.0 + (earned * 0.05), new EquipmentCardMatch(eq, reviews, new MatchInfo(pct, new ArrayList<>(highlights))));
    }

    private QueryHints extractHints(String norm) {
        if (norm.isBlank()) {
            return new QueryHints(null, null, null, null, null, List.of());
        }
        EquipmentTargetType inferredType = null;
        if (norm.contains("picot") || norm.contains("pips") || norm.contains("antitop") || norm.contains("anti spin")
                || norm.contains("backside") || norm.contains("revetement") || norm.contains("plaque") || norm.contains("mousse")) {
            inferredType = EquipmentTargetType.RUBBER;
        } else if (norm.contains("bois") || norm.contains("blade") || norm.contains("plis") || norm.contains("limba")
                || norm.contains("koto") || norm.contains("hinoki") || norm.contains("ayous") || norm.contains("carbone")) {
            inferredType = EquipmentTargetType.BLADE;
        }

        Integer targetWeight = null;
        Matcher wm = WEIGHT_PATTERN.matcher(norm);
        if (wm.find()) {
            int w = Integer.parseInt(wm.group(1));
            if (w >= 45 && w <= 150) targetWeight = w;
        }

        BladeConstruction construction = null;
        if (norm.contains("carbone interne") || norm.contains("inner carbon") || norm.contains("innerforce") || norm.contains("inner")) {
            construction = BladeConstruction.INNER_COMPOSITE;
        } else if (norm.contains("carbone externe") || norm.contains("outer carbon") || norm.contains("outer")) {
            construction = BladeConstruction.OUTER_COMPOSITE;
        } else if (norm.contains("balsa")) {
            construction = BladeConstruction.ALL_WOOD_BALSA;
        } else if (norm.contains("tout bois") || norm.contains("all wood") || norm.contains("all-wood")) {
            construction = BladeConstruction.ALL_WOOD;
        } else if (norm.contains("carbone") || norm.contains("carbon") || norm.contains("alc") || norm.contains("zlc")) {
            construction = BladeConstruction.COMPOSITE;
        }

        RubberType rubberType = null;
        if (norm.contains("picot long") || norm.contains("long pips")) rubberType = RubberType.LONG_PIPS;
        else if (norm.contains("picot court") || norm.contains("short pips")) rubberType = RubberType.SHORT_PIPS;
        else if (norm.contains("mi-long") || norm.contains("mi long") || norm.contains("medium pips")) rubberType = RubberType.MEDIUM_PIPS;
        else if (norm.contains("antitop") || norm.contains("anti-spin") || norm.contains("anti spin")) rubberType = RubberType.ANTI_SPIN;
        else if (norm.contains("backside") || norm.contains("inverted")) rubberType = RubberType.BACKSIDE;

        EquipmentCategory category = null;
        if (norm.contains("off+")) category = EquipmentCategory.OFF_PLUS;
        else if (norm.contains("off-")) category = EquipmentCategory.OFF_MINUS;
        else if (norm.contains("all+")) category = EquipmentCategory.ALL_PLUS;
        else if (norm.contains("all-")) category = EquipmentCategory.ALL_MINUS;
        else if (norm.matches(".*\\b(def|defensif|defenseur|defense)\\b.*")) category = EquipmentCategory.DEF;
        else if (norm.matches(".*\\b(off|offensif|attaquant)\\b.*")) category = EquipmentCategory.OFF;
        else if (norm.matches(".*\\b(all|allround|polyvalent)\\b.*")) category = EquipmentCategory.ALL;

        List<String> tokens = new ArrayList<>();
        for (String raw : norm.split("[^a-z0-9+-]+")) {
            if (raw.length() < 2) continue;
            if (STOP_WORDS.contains(raw)) continue;
            if (raw.matches("\\d+g?")) continue;
            if (!tokens.contains(raw)) tokens.add(raw);
        }

        return new QueryHints(inferredType, targetWeight, construction, rubberType, category, tokens);
    }

    private static String normalize(String input) {
        if (input == null) return "";
        return Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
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

    private record QueryHints(
            EquipmentTargetType inferredType,
            Integer targetWeight,
            BladeConstruction construction,
            RubberType rubberType,
            EquipmentCategory category,
            List<String> tokens
    ) {}

    private record ScoredMatch(double rawScore, EquipmentCardMatch card) {}
}
