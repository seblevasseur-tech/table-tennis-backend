package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterial;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Résout de manière fiable les plis (bois naturels & composites) associés à un bois de tennis de table
 * ainsi que ceux mentionnés dans une requête utilisateur (y compris synonymes/aliases : Abachi -> Ayous, etc.).
 */
public final class PlyMaterialResolver {

    // Generic words too noisy to treat as standalone aliases
    private static final Set<String> IGNORED_TERMS = Set.of(
            "wood", "fiber", "fibre", "carbon", "composite", "cloth", "soft", "hard", "black", "white", "red", "blue"
    );

    private PlyMaterialResolver() {}

    public static ResolvedBladePlies resolveForBlade(
            Blade blade,
            List<ExpertReview> reviews,
            List<PlyMaterial> catalog
    ) {
        if (blade == null || catalog == null || catalog.isEmpty()) {
            return ResolvedBladePlies.EMPTY;
        }

        Map<String, PlyMaterial> outerMap = new LinkedHashMap<>();
        Map<String, PlyMaterial> allMap = new LinkedHashMap<>();

        // 1. Explicit ply-by-ply composition (highest precision, preserves outer vs inner position)
        List<String> explicitPlies = blade.composition().plies();
        if (explicitPlies != null && !explicitPlies.isEmpty()) {
            for (int i = 0; i < explicitPlies.size(); i++) {
                String plyText = TableTennisQueryAnalyzer.normalize(explicitPlies.get(i));
                boolean isOuter = (i == 0 || i == explicitPlies.size() - 1);
                for (PlyMaterial mat : matchMaterialsInText(plyText, catalog)) {
                    allMap.putIfAbsent(mat.slug(), mat);
                    if (isOuter) outerMap.putIfAbsent(mat.slug(), mat);
                }
            }
        }

        // 2. Scan blade identity, pliesSummary, metadata and reviews
        StringBuilder fullText = new StringBuilder();
        fullText.append(blade.name()).append(' ');
        if (blade.composition().pliesSummary() != null) fullText.append(blade.composition().pliesSummary()).append(' ');
        blade.metadata().forEach((k, v) -> {
            if (v != null && !k.toLowerCase().contains("url")) {
                fullText.append(v).append(' ');
            }
        });
        if (reviews != null) {
            for (ExpertReview rev : reviews) {
                if (rev.content() != null) fullText.append(rev.content()).append(' ');
            }
        }

        String normFull = TableTennisQueryAnalyzer.normalize(fullText.toString());
        List<PlyMaterial> detected = matchMaterialsInText(normFull, catalog);
        for (PlyMaterial mat : detected) {
            allMap.putIfAbsent(mat.slug(), mat);
            if (outerMap.isEmpty() && mentionsAsOuterPly(normFull, mat)) {
                outerMap.putIfAbsent(mat.slug(), mat);
            }
        }

        return new ResolvedBladePlies(new ArrayList<>(outerMap.values()), new ArrayList<>(allMap.values()));
    }

    public static List<PlyMaterial> findMentionedInQuery(String normalizedQuery, List<PlyMaterial> catalog) {
        if (normalizedQuery == null || normalizedQuery.isBlank() || catalog == null || catalog.isEmpty()) {
            return List.of();
        }
        return matchMaterialsInText(normalizedQuery, catalog);
    }

    private static List<PlyMaterial> matchMaterialsInText(String normalizedText, List<PlyMaterial> catalog) {
        if (normalizedText == null || normalizedText.isBlank()) return List.of();
        List<PlyMaterial> exactNameMatches = new ArrayList<>();
        List<PlyMaterial> aliasMatches = new ArrayList<>();
        for (PlyMaterial mat : catalog) {
            String normName = TableTennisQueryAnalyzer.normalize(mat.name());
            if (isMatchableTerm(normName) && containsWholeTerm(normalizedText, normName)) {
                exactNameMatches.add(mat);
            } else if (matchesAlias(normalizedText, mat)) {
                aliasMatches.add(mat);
            }
        }
        exactNameMatches.addAll(aliasMatches);
        return exactNameMatches;
    }

    private static boolean matchesAlias(String normalizedText, PlyMaterial mat) {
        for (String alias : mat.aliases()) {
            String normAlias = TableTennisQueryAnalyzer.normalize(alias);
            if (isMatchableTerm(normAlias) && containsWholeTerm(normalizedText, normAlias)) {
                return true;
            }
        }
        return false;
    }

    private static boolean mentionsAsOuterPly(String normalizedText, PlyMaterial mat) {
        List<String> terms = new ArrayList<>();
        terms.add(TableTennisQueryAnalyzer.normalize(mat.name()));
        for (String a : mat.aliases()) terms.add(TableTennisQueryAnalyzer.normalize(a));

        for (String term : terms) {
            if (!isMatchableTerm(term)) continue;
            String q = Pattern.quote(term);
            if (Pattern.compile("\\b" + q + "\\s+(?:outer|surface|top|externe)\\b").matcher(normalizedText).find()
                    || Pattern.compile("\\b(?:outer|surface|top|pli\\s+externe)\\s+(?:ply\\s+|veneer\\s+|layer\\s+)?+" + q + "\\b").matcher(normalizedText).find()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isMatchableTerm(String normTerm) {
        if (normTerm == null || normTerm.length() < 3) return false;
        return !IGNORED_TERMS.contains(normTerm);
    }

    private static boolean containsWholeTerm(String text, String term) {
        Pattern p = Pattern.compile("(?<![a-z0-9])" + Pattern.quote(term) + "(?![a-z0-9])");
        return p.matcher(text).find();
    }

    public record ResolvedBladePlies(
            List<PlyMaterial> outerPlies,
            List<PlyMaterial> allPlies
    ) {
        public static final ResolvedBladePlies EMPTY = new ResolvedBladePlies(List.of(), List.of());

        public boolean isEmpty() {
            return allPlies.isEmpty();
        }

        public boolean hasOuter(PlyMaterial target) {
            return outerPlies.stream().anyMatch(m -> m.slug().equals(target.slug()));
        }

        public boolean hasAny(PlyMaterial target) {
            return allPlies.stream().anyMatch(m -> m.slug().equals(target.slug()));
        }

        public String buildKnowledgeCorpus() {
            if (allPlies.isEmpty()) return "";
            StringBuilder sb = new StringBuilder();
            for (PlyMaterial m : allPlies) {
                sb.append(m.name()).append(' ');
                for (String a : m.aliases()) sb.append(a).append(' ');
                sb.append(m.summaryForEmbedding()).append(' ');
            }
            return TableTennisQueryAnalyzer.normalize(sb.toString());
        }

        public String buildEmbeddingEnrichment() {
            if (allPlies.isEmpty()) return "";
            Set<String> added = new LinkedHashSet<>();
            StringBuilder sb = new StringBuilder("Ply material knowledge: ");
            for (PlyMaterial m : outerPlies) {
                if (added.add(m.slug())) {
                    sb.append("Outer ply ").append(m.summaryForEmbedding()).append(" | ");
                }
            }
            for (PlyMaterial m : allPlies) {
                if (added.add(m.slug())) {
                    sb.append("Ply ").append(m.summaryForEmbedding()).append(" | ");
                }
                if (sb.length() >= 560) break;
            }
            String out = sb.toString().trim();
            return out.length() > 600 ? out.substring(0, 600) : out;
        }
    }
}
