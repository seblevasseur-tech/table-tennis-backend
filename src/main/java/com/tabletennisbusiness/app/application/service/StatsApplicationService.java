package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.equipment.Equipment;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.player.ProEquipmentLink;
import com.tabletennisbusiness.app.domain.model.player.ProGrip;
import com.tabletennisbusiness.app.domain.model.player.ProPlayer;
import com.tabletennisbusiness.app.domain.model.player.ProPlayingStyle;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterial;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;
import com.tabletennisbusiness.app.domain.model.stats.ChartHint;
import com.tabletennisbusiness.app.domain.model.stats.ProStatDimension;
import com.tabletennisbusiness.app.domain.model.stats.ProStatsFacets;
import com.tabletennisbusiness.app.domain.model.stats.ProStatsKpis;
import com.tabletennisbusiness.app.domain.model.stats.ProStatsPlayerItem;
import com.tabletennisbusiness.app.domain.model.stats.ProStatsSummary;
import com.tabletennisbusiness.app.domain.model.stats.StatBucket;
import com.tabletennisbusiness.app.domain.model.stats.StatDimension;
import com.tabletennisbusiness.app.domain.model.stats.StatEquipmentItem;
import com.tabletennisbusiness.app.domain.model.stats.StatMetric;
import com.tabletennisbusiness.app.domain.model.stats.StatsFacets;
import com.tabletennisbusiness.app.domain.model.stats.StatsKpis;
import com.tabletennisbusiness.app.domain.model.stats.StatsSummary;
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
import com.tabletennisbusiness.app.domain.port.out.ExpertReviewRepository;
import com.tabletennisbusiness.app.domain.port.out.PlyMaterialRepository;
import com.tabletennisbusiness.app.domain.port.out.ProPlayerRepository;
import com.tabletennisbusiness.app.domain.port.out.RubberRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class StatsApplicationService implements EquipmentStatsUseCase {

    public static final String OTHER_BUCKET_KEY = "__OTHER__";

    private static final List<String> WEIGHT_BUCKET_ORDER = List.of(
            "<80", "80-84", "85-89", "90-94", "95+"
    );
    private static final List<String> HARDNESS_BUCKET_ORDER = List.of(
            "<40", "40-43", "44-47", "48-50", "51+"
    );
    private static final List<String> PLY_COUNT_ORDER = List.of(
            "1", "3", "5", "7", "9+"
    );
    private static final List<String> POPULARITY_TIER_ORDER = List.of(
            "8.5+", "7.0-8.4", "5.0-6.9", "<5.0"
    );

    private final BladeRepository bladeRepository;
    private final RubberRepository rubberRepository;
    private final ExpertReviewRepository reviewRepository;
    private final PlyMaterialRepository plyMaterialRepository;
    private final ProPlayerRepository proPlayerRepository;

    public StatsApplicationService(
            BladeRepository bladeRepository,
            RubberRepository rubberRepository,
            ExpertReviewRepository reviewRepository,
            PlyMaterialRepository plyMaterialRepository
    ) {
        this(bladeRepository, rubberRepository, reviewRepository, plyMaterialRepository, null);
    }

    public StatsApplicationService(
            BladeRepository bladeRepository,
            RubberRepository rubberRepository,
            ExpertReviewRepository reviewRepository,
            PlyMaterialRepository plyMaterialRepository,
            ProPlayerRepository proPlayerRepository
    ) {
        this.bladeRepository = bladeRepository;
        this.rubberRepository = rubberRepository;
        this.reviewRepository = reviewRepository;
        this.plyMaterialRepository = plyMaterialRepository != null ? plyMaterialRepository : PlyMaterialRepository.empty();
        this.proPlayerRepository = proPlayerRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public StatsFacets getFacets(EquipmentTargetType targetType) {
        if (targetType == null) {
            throw new IllegalArgumentException("targetType must not be null");
        }
        if (targetType == EquipmentTargetType.BLADE) {
            List<Blade> blades = bladeRepository.findAll();
            Map<String, Integer> brandCounts = new HashMap<>();
            Map<String, Integer> gripCounts = new HashMap<>();
            Map<String, Integer> outerPlyCounts = new HashMap<>();
            Integer minW = null;
            Integer maxW = null;

            List<PlyMaterial> plyCatalog = plyMaterialRepository.findAll();
            Map<UUID, List<ExpertReview>> reviewsById = plyCatalog.isEmpty() || blades.isEmpty()
                    ? Map.of()
                    : reviewRepository.findByTargets(EquipmentTargetType.BLADE, blades.stream().map(b -> b.id().value()).toList());

            for (Blade b : blades) {
                brandCounts.merge(b.brand(), 1, Integer::sum);
                if (b.gripCategory() != null && !b.gripCategory().isBlank()) {
                    gripCounts.merge(b.gripCategory(), 1, Integer::sum);
                }
                if (b.weightGrams() != null) {
                    minW = minW == null ? b.weightGrams() : Math.min(minW, b.weightGrams());
                    maxW = maxW == null ? b.weightGrams() : Math.max(maxW, b.weightGrams());
                }
                String outer = resolveOuterPlyName(b, reviewsById.getOrDefault(b.id().value(), List.of()), plyCatalog);
                if (outer != null) {
                    outerPlyCounts.merge(outer, 1, Integer::sum);
                }
            }

            return new StatsFacets(
                    EquipmentTargetType.BLADE,
                    sortKeysByCountDesc(brandCounts),
                    sortKeysByCountDesc(gripCounts),
                    sortKeysByCountDesc(outerPlyCounts).stream().limit(20).toList(),
                    minW,
                    maxW,
                    null,
                    null
            );
        }

        List<Rubber> rubbers = rubberRepository.findAll();
        Map<String, Integer> brandCounts = new HashMap<>();
        Double minH = null;
        Double maxH = null;
        for (Rubber r : rubbers) {
            brandCounts.merge(r.brand(), 1, Integer::sum);
            Double h = TableTennisQueryAnalyzer.estimateHardnessDegrees(r.hardness());
            if (h != null) {
                minH = minH == null ? h : Math.min(minH, h);
                maxH = maxH == null ? h : Math.max(maxH, h);
            }
        }
        return new StatsFacets(
                EquipmentTargetType.RUBBER,
                sortKeysByCountDesc(brandCounts),
                List.of(),
                List.of(),
                null,
                null,
                minH,
                maxH
        );
    }

    @Override
    @Transactional(readOnly = true)
    public StatsSummary computeStats(StatsQuery query) {
        List<EnrichedEquipment> filtered = loadFilteredEquipment(query.filter(), needsOuterPly(query.filter(), query.groupBy()));
        StatsKpis kpis = computeKpis(filtered);

        List<BucketAccumulator> grouped = groupByDimension(filtered, query.groupBy());
        List<StatBucket> buckets = finalizeBuckets(grouped, query.groupBy(), query.metric(), query.maxBuckets());
        ChartHint recommendedChart = recommendChart(query.groupBy(), buckets.size());

        Comparator<EnrichedEquipment> topComparator = query.metric() == StatMetric.ESTIMATED_SALES
                ? Comparator.comparingLong((EnrichedEquipment e) -> e.estimatedSales != null ? e.estimatedSales : 0L).reversed()
                : Comparator.comparingDouble((EnrichedEquipment e) -> e.recentPopularity != null ? e.recentPopularity : -1.0).reversed()
                        .thenComparing(Comparator.comparingLong((EnrichedEquipment e) -> e.estimatedSales != null ? e.estimatedSales : 0L).reversed());

        List<StatEquipmentItem> topItems = filtered.stream()
                .sorted(topComparator.thenComparing(e -> e.equipment.name()))
                .limit(5)
                .map(this::toItem)
                .toList();

        return new StatsSummary(
                query.filter().targetType(),
                query.groupBy(),
                query.metric(),
                recommendedChart,
                filtered.size(),
                kpis,
                buckets,
                topItems
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<StatEquipmentItem> drillDown(DrillDownQuery query) {
        List<EnrichedEquipment> filtered = loadFilteredEquipment(query.filter(), needsOuterPly(query.filter(), query.groupBy()));
        List<EnrichedEquipment> matching;

        if (query.bucketKey() == null || query.bucketKey().isBlank()) {
            matching = filtered;
        } else if (OTHER_BUCKET_KEY.equals(query.bucketKey())) {
            List<BucketAccumulator> grouped = groupByDimension(filtered, query.groupBy());
            Set<String> topKeys = resolveTopBucketKeys(grouped, query.groupBy(), query.metric(), query.maxBuckets());
            matching = filtered.stream()
                    .filter(e -> {
                        BucketKeyLabel kl = extractBucket(e, query.groupBy());
                        return kl != null && !topKeys.contains(kl.key());
                    })
                    .toList();
        } else {
            String wanted = query.bucketKey().trim();
            matching = filtered.stream()
                    .filter(e -> {
                        BucketKeyLabel kl = extractBucket(e, query.groupBy());
                        return kl != null && kl.key().equalsIgnoreCase(wanted);
                    })
                    .toList();
        }

        Comparator<EnrichedEquipment> comparator = switch (query.sortBy()) {
            case ESTIMATED_SALES -> Comparator
                    .comparingLong((EnrichedEquipment e) -> e.estimatedSales != null ? e.estimatedSales : 0L).reversed()
                    .thenComparing(e -> e.equipment.name());
            case NAME -> Comparator
                    .comparing((EnrichedEquipment e) -> e.equipment.brand(), String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(e -> e.equipment.name(), String.CASE_INSENSITIVE_ORDER);
            case RECENT_POPULARITY -> Comparator
                    .comparingDouble((EnrichedEquipment e) -> e.recentPopularity != null ? e.recentPopularity : -1.0).reversed()
                    .thenComparing(Comparator.comparingLong((EnrichedEquipment e) -> e.estimatedSales != null ? e.estimatedSales : 0L).reversed())
                    .thenComparing(e -> e.equipment.name());
        };

        List<EnrichedEquipment> sorted = matching.stream().sorted(comparator).toList();
        int total = sorted.size();
        int from = Math.min(total, query.page() * query.size());
        int to = Math.min(total, from + query.size());
        List<StatEquipmentItem> items = sorted.subList(from, to).stream().map(this::toItem).toList();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / query.size());

        return new PageResult<>(items, query.page(), query.size(), total, totalPages);
    }

    // =========================================================================
    // PRO PLAYERS STATISTICS (with playStyleTags & racket brand aggregation)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public ProStatsFacets getProFacets() {
        List<EnrichedProPlayer> players = loadAllEnrichedProPlayers();
        Map<String, Integer> tagCounts = new HashMap<>();
        Map<String, Integer> countryCounts = new HashMap<>();
        Map<String, Integer> brandCounts = new HashMap<>();
        Map<String, Integer> bladeModelCounts = new HashMap<>();
        Map<String, Integer> fhModelCounts = new HashMap<>();
        Map<String, Integer> bhModelCounts = new HashMap<>();

        for (EnrichedProPlayer ep : players) {
            for (String tag : ep.player.playStyleTags()) {
                tagCounts.merge(tag, 1, Integer::sum);
            }
            if (ep.player.country() != null && !ep.player.country().isBlank()) {
                countryCounts.merge(ep.player.country(), 1, Integer::sum);
            }
            for (String brand : ep.distinctBrands()) {
                brandCounts.merge(brand, 1, Integer::sum);
            }
            if (ep.player.blade() != null && ep.player.blade().name() != null && !ep.player.blade().name().isBlank()) {
                bladeModelCounts.merge(ep.player.blade().name(), 1, Integer::sum);
            }
            if (ep.player.forehandRubber() != null && ep.player.forehandRubber().name() != null && !ep.player.forehandRubber().name().isBlank()) {
                fhModelCounts.merge(ep.player.forehandRubber().name(), 1, Integer::sum);
            }
            if (ep.player.backhandRubber() != null && ep.player.backhandRubber().name() != null && !ep.player.backhandRubber().name().isBlank()) {
                bhModelCounts.merge(ep.player.backhandRubber().name(), 1, Integer::sum);
            }
        }

        return new ProStatsFacets(
                sortKeysByCountDesc(tagCounts),
                sortKeysByCountDesc(countryCounts),
                sortKeysByCountDesc(brandCounts),
                sortKeysByCountDesc(bladeModelCounts),
                sortKeysByCountDesc(fhModelCounts),
                sortKeysByCountDesc(bhModelCounts)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ProStatsSummary computeProStats(ProStatsQuery query) {
        List<EnrichedProPlayer> filtered = filterProPlayers(loadAllEnrichedProPlayers(), query.filter());
        ProStatsKpis kpis = computeProKpis(filtered);

        List<ProBucketAcc> grouped = groupProPlayers(filtered, query.groupBy());
        boolean multiValueDimension = query.groupBy() == ProStatDimension.PLAY_STYLE_TAG
                || query.groupBy() == ProStatDimension.ALL_BRANDS;
        List<StatBucket> buckets = finalizeProBuckets(grouped, query.maxBuckets(), multiValueDimension, filtered.size());
        ChartHint chart = recommendProChart(query.groupBy(), buckets.size());

        List<ProStatsPlayerItem> topPlayers = filtered.stream()
                .sorted(proRankingComparator())
                .limit(5)
                .map(this::toProPlayerItem)
                .toList();

        return new ProStatsSummary(
                query.groupBy(),
                chart,
                filtered.size(),
                kpis,
                buckets,
                topPlayers
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<ProStatsPlayerItem> drillDownPro(ProDrillDownQuery query) {
        List<EnrichedProPlayer> filtered = filterProPlayers(loadAllEnrichedProPlayers(), query.filter());
        List<EnrichedProPlayer> matching;

        if (query.bucketKey() == null || query.bucketKey().isBlank()) {
            matching = filtered;
        } else if (OTHER_BUCKET_KEY.equals(query.bucketKey())) {
            List<ProBucketAcc> grouped = groupProPlayers(filtered, query.groupBy());
            Set<String> topKeys = resolveTopProKeys(grouped, query.maxBuckets());
            matching = filtered.stream()
                    .filter(ep -> extractProBuckets(ep, query.groupBy()).stream()
                            .anyMatch(kl -> !topKeys.contains(kl.key())))
                    .toList();
        } else {
            String wanted = query.bucketKey().trim();
            matching = filtered.stream()
                    .filter(ep -> extractProBuckets(ep, query.groupBy()).stream()
                            .anyMatch(kl -> kl.key().equalsIgnoreCase(wanted)))
                    .toList();
        }

        List<EnrichedProPlayer> sorted = matching.stream().sorted(proRankingComparator()).toList();
        int total = sorted.size();
        int from = Math.min(total, query.page() * query.size());
        int to = Math.min(total, from + query.size());
        List<ProStatsPlayerItem> items = sorted.subList(from, to).stream().map(this::toProPlayerItem).toList();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / query.size());

        return new PageResult<>(items, query.page(), query.size(), total, totalPages);
    }

    private List<EnrichedProPlayer> loadAllEnrichedProPlayers() {
        if (proPlayerRepository == null) return List.of();
        List<ProPlayer> all = proPlayerRepository.findAll();
        if (all.isEmpty()) return List.of();

        Map<String, String> bladeBrandBySlug = new HashMap<>();
        for (Blade b : bladeRepository.findAll()) {
            bladeBrandBySlug.put(b.slug(), b.brand());
        }
        Map<String, String> rubberBrandBySlug = new HashMap<>();
        for (Rubber r : rubberRepository.findAll()) {
            rubberBrandBySlug.put(r.slug(), r.brand());
        }

        List<EnrichedProPlayer> out = new ArrayList<>(all.size());
        for (ProPlayer p : all) {
            String bladeBrand = extractBrand(p.blade(), bladeBrandBySlug);
            String fhBrand = extractBrand(p.forehandRubber(), rubberBrandBySlug);
            String bhBrand = extractBrand(p.backhandRubber(), rubberBrandBySlug);
            out.add(new EnrichedProPlayer(p, bladeBrand, fhBrand, bhBrand));
        }
        return out;
    }

    private List<EnrichedProPlayer> filterProPlayers(List<EnrichedProPlayer> all, ProStatsFilter filter) {
        if (filter == null) return all;
        Set<String> countryFilter = toLowerSet(filter.countries());
        Set<String> brandFilter = toLowerSet(filter.brands());
        Set<String> bladeBrandFilter = toLowerSet(filter.bladeBrands());
        Set<String> fhBrandFilter = toLowerSet(filter.fhBrands());
        Set<String> bhBrandFilter = toLowerSet(filter.bhBrands());
        Set<String> bladeModelFilter = toLowerSet(filter.bladeModels());
        Set<String> fhModelFilter = toLowerSet(filter.fhRubberModels());
        Set<String> bhModelFilter = toLowerSet(filter.bhRubberModels());
        List<String> normalizedSelectedTags = filter.tags().stream()
                .map(TableTennisQueryAnalyzer::normalize)
                .toList();
        List<String> tagQueryTokens = filter.tagQuery() != null
                ? TableTennisQueryAnalyzer.tokenize(TableTennisQueryAnalyzer.normalize(filter.tagQuery()))
                : List.of();

        List<EnrichedProPlayer> out = new ArrayList<>();
        for (EnrichedProPlayer ep : all) {
            ProPlayer p = ep.player;
            if (filter.gender() != null && (p.gender() == null || !p.gender().equalsIgnoreCase(filter.gender()))) continue;
            if (!countryFilter.isEmpty() && (p.country() == null || !countryFilter.contains(p.country().toLowerCase(Locale.ROOT)))) continue;
            if (filter.playingStyle() != null && p.playingStyle() != filter.playingStyle()) continue;
            if (filter.grip() != null && p.grip() != filter.grip()) continue;
            if (filter.dominantHand() != null && p.dominantHand() != filter.dominantHand()) continue;
            if (filter.maxWorldRanking() != null && (p.worldRanking() == null || p.worldRanking() > filter.maxWorldRanking())) continue;

            if (!brandFilter.isEmpty()) {
                boolean playsBrand = ep.distinctBrands().stream()
                        .anyMatch(b -> brandFilter.contains(b.toLowerCase(Locale.ROOT)));
                if (!playsBrand) continue;
            }
            if (!bladeBrandFilter.isEmpty() && (ep.bladeBrand == null || !bladeBrandFilter.contains(ep.bladeBrand.toLowerCase(Locale.ROOT)))) continue;
            if (!fhBrandFilter.isEmpty() && (ep.fhBrand == null || !fhBrandFilter.contains(ep.fhBrand.toLowerCase(Locale.ROOT)))) continue;
            if (!bhBrandFilter.isEmpty() && (ep.bhBrand == null || !bhBrandFilter.contains(ep.bhBrand.toLowerCase(Locale.ROOT)))) continue;

            if (!bladeModelFilter.isEmpty() && !matchesModelFilter(p.blade(), bladeModelFilter)) continue;
            if (!fhModelFilter.isEmpty() && !matchesModelFilter(p.forehandRubber(), fhModelFilter)) continue;
            if (!bhModelFilter.isEmpty() && !matchesModelFilter(p.backhandRubber(), bhModelFilter)) continue;

            if (!normalizedSelectedTags.isEmpty()) {
                Set<String> playerNormTags = new HashSet<>();
                for (String t : p.playStyleTags()) playerNormTags.add(TableTennisQueryAnalyzer.normalize(t));
                boolean matchesAll = true;
                for (String req : normalizedSelectedTags) {
                    if (!playerNormTags.contains(req)) {
                        matchesAll = false;
                        break;
                    }
                }
                if (!matchesAll) continue;
            }

            if (!tagQueryTokens.isEmpty() && !matchesPlayerTagQuery(p, tagQueryTokens)) {
                continue;
            }

            out.add(ep);
        }
        return out;
    }

    private static Set<String> toLowerSet(List<String> values) {
        Set<String> set = new HashSet<>();
        if (values != null) {
            for (String v : values) set.add(v.toLowerCase(Locale.ROOT));
        }
        return set;
    }

    private static boolean matchesModelFilter(ProEquipmentLink link, Set<String> lowerWantedModels) {
        if (link == null || link.name() == null || link.name().isBlank()) return false;
        String lowerName = link.name().trim().toLowerCase(Locale.ROOT);
        if (lowerWantedModels.contains(lowerName)) return true;
        for (String wanted : lowerWantedModels) {
            if (lowerName.contains(wanted)) return true;
        }
        return false;
    }

    /**
     * Flexible FR/EN tag search across a player's playStyleTags (e.g. "rotation coup droit" matches
     * players with tags like "Topspin forte rotation" + "Plaque collante / hybride CD" or "Topspin coup droit puissant").
     */
    private static boolean matchesPlayerTagQuery(ProPlayer p, List<String> queryTokens) {
        if (p.playStyleTags().isEmpty()) return false;
        StringBuilder corpus = new StringBuilder();
        for (String tag : p.playStyleTags()) {
            String norm = TableTennisQueryAnalyzer.normalize(tag);
            corpus.append(norm).append(' ');
            // Expand common FR table tennis abbreviations & synonyms for tag search
            if (norm.contains(" cd") || norm.endsWith("cd") || norm.contains("coup droit")) {
                corpus.append("coup droit cd forehand fh ");
            }
            if (norm.contains(" rv") || norm.endsWith("rv") || norm.contains("revers")) {
                corpus.append("revers rv backhand bh ");
            }
            if (norm.contains("topspin") || norm.contains("rotation")) {
                corpus.append("topspin rotation effet spin loop ");
            }
            if (norm.contains("collante") || norm.contains("hybride")) {
                corpus.append("collant collante tacky hybride chinois rotation ");
            }
            if (norm.contains("picot")) {
                corpus.append("picot picots pips ");
            }
            if (norm.contains("porte-plume") || norm.contains("porte plume")) {
                corpus.append("penhold porte-plume porte plume ");
            }
        }
        String normCorpus = corpus.toString();
        List<String> corpusWords = TableTennisQueryAnalyzer.tokenize(normCorpus);
        for (String token : queryTokens) {
            if (!TableTennisQueryAnalyzer.fuzzyMatchesCorpus(token, normCorpus, corpusWords)) {
                return false;
            }
        }
        return true;
    }

    private ProStatsKpis computeProKpis(List<EnrichedProPlayer> players) {
        int ranked = 0;
        int fullRacket = 0;
        int ageSum = 0;
        int ageCount = 0;
        int currentYear = Year.now().getValue();

        for (EnrichedProPlayer ep : players) {
            ProPlayer p = ep.player;
            if (p.worldRanking() != null) ranked++;
            if (p.blade() != null && p.forehandRubber() != null && p.backhandRubber() != null) fullRacket++;
            if (p.birthYear() != null && p.birthYear() > 1950 && p.birthYear() <= currentYear) {
                ageSum += (currentYear - p.birthYear());
                ageCount++;
            }
        }

        int fullPct = players.isEmpty() ? 0 : (int) Math.round((fullRacket * 100.0) / players.size());
        Double avgAge = ageCount > 0 ? round1((double) ageSum / ageCount) : null;
        return new ProStatsKpis(players.size(), ranked, fullPct, avgAge);
    }

    private List<ProBucketAcc> groupProPlayers(List<EnrichedProPlayer> players, ProStatDimension dimension) {
        Map<String, ProBucketAcc> map = new LinkedHashMap<>();
        for (EnrichedProPlayer ep : players) {
            for (BucketKeyLabel kl : extractProBuckets(ep, dimension)) {
                ProBucketAcc acc = map.computeIfAbsent(kl.key(), k -> new ProBucketAcc(kl.key(), kl.label()));
                acc.count++;
            }
        }
        return new ArrayList<>(map.values());
    }

    private List<StatBucket> finalizeProBuckets(
            List<ProBucketAcc> raw,
            int maxBuckets,
            boolean multiValueDimension,
            int totalPlayers
    ) {
        if (raw.isEmpty()) return List.of();
        List<ProBucketAcc> sorted = new ArrayList<>(raw);
        sorted.sort(Comparator.comparingInt((ProBucketAcc b) -> b.count).reversed().thenComparing(b -> b.label));

        List<ProBucketAcc> finalAccs;
        if (sorted.size() > maxBuckets) {
            int keep = Math.max(1, maxBuckets - 1);
            finalAccs = new ArrayList<>(sorted.subList(0, keep));
            if (!multiValueDimension) {
                int otherCount = sorted.size() - keep;
                ProBucketAcc other = new ProBucketAcc(OTHER_BUCKET_KEY, "Autres (" + otherCount + ")");
                other.isOther = true;
                for (int i = keep; i < sorted.size(); i++) {
                    other.count += sorted.get(i).count;
                }
                finalAccs.add(other);
            }
        } else {
            finalAccs = sorted;
        }

        int denom = multiValueDimension
                ? Math.max(1, totalPlayers)
                : finalAccs.stream().mapToInt(b -> b.count).sum();
        List<StatBucket> out = new ArrayList<>(finalAccs.size());
        for (ProBucketAcc b : finalAccs) {
            double pct = denom > 0 ? Math.min(100.0, round1((b.count * 100.0) / denom)) : 0.0;
            out.add(new StatBucket(b.key, b.label, b.count, b.count, pct, null, 0L, b.isOther));
        }
        return out;
    }

    private Set<String> resolveTopProKeys(List<ProBucketAcc> raw, int maxBuckets) {
        if (raw.size() <= maxBuckets) {
            Set<String> all = new HashSet<>();
            for (ProBucketAcc b : raw) all.add(b.key);
            return all;
        }
        List<ProBucketAcc> sorted = new ArrayList<>(raw);
        sorted.sort(Comparator.comparingInt((ProBucketAcc b) -> b.count).reversed().thenComparing(b -> b.label));
        int keep = Math.max(1, maxBuckets - 1);
        Set<String> top = new HashSet<>();
        for (int i = 0; i < keep; i++) top.add(sorted.get(i).key);
        return top;
    }

    private static List<BucketKeyLabel> extractProBuckets(EnrichedProPlayer ep, ProStatDimension dimension) {
        ProPlayer p = ep.player;
        return switch (dimension) {
            case ALL_BRANDS -> ep.distinctBrands().stream().map(b -> new BucketKeyLabel(b, b)).toList();
            case BLADE_BRAND -> ep.bladeBrand == null ? List.of() : List.of(new BucketKeyLabel(ep.bladeBrand, ep.bladeBrand));
            case BLADE_MODEL -> (p.blade() == null || p.blade().name() == null) ? List.of()
                    : List.of(new BucketKeyLabel(p.blade().name(), p.blade().name()));
            case FH_RUBBER_BRAND -> ep.fhBrand == null ? List.of() : List.of(new BucketKeyLabel(ep.fhBrand, ep.fhBrand));
            case FH_RUBBER_MODEL -> (p.forehandRubber() == null || p.forehandRubber().name() == null) ? List.of()
                    : List.of(new BucketKeyLabel(p.forehandRubber().name(), p.forehandRubber().name()));
            case BH_RUBBER_BRAND -> ep.bhBrand == null ? List.of() : List.of(new BucketKeyLabel(ep.bhBrand, ep.bhBrand));
            case BH_RUBBER_MODEL -> (p.backhandRubber() == null || p.backhandRubber().name() == null) ? List.of()
                    : List.of(new BucketKeyLabel(p.backhandRubber().name(), p.backhandRubber().name()));
            case PLAY_STYLE_TAG -> p.playStyleTags().stream().map(t -> new BucketKeyLabel(t, t)).toList();
            case COUNTRY -> (p.country() == null || p.country().isBlank()) ? List.of()
                    : List.of(new BucketKeyLabel(p.country(), p.country()));
            case PLAYING_STYLE -> p.playingStyle() == null ? List.of()
                    : List.of(new BucketKeyLabel(p.playingStyle().name(), p.playingStyle() == ProPlayingStyle.DEFENSE ? "Défenseur" : "Attaquant"));
            case GRIP -> p.grip() == null ? List.of()
                    : List.of(new BucketKeyLabel(p.grip().name(), p.grip() == ProGrip.PENHOLD ? "Porte-plume" : "Shakehand"));
            case GENDER -> (p.gender() == null || p.gender().isBlank()) ? List.of()
                    : List.of(new BucketKeyLabel(p.gender().toUpperCase(Locale.ROOT),
                            "FEMALE".equalsIgnoreCase(p.gender()) ? "Femme" : "Homme"));
        };
    }

    private static ChartHint recommendProChart(ProStatDimension dimension, int bucketCount) {
        return switch (dimension) {
            case PLAYING_STYLE, GRIP, GENDER -> ChartHint.DONUT;
            case BLADE_BRAND, FH_RUBBER_BRAND, BH_RUBBER_BRAND ->
                    bucketCount <= 6 ? ChartHint.DONUT : ChartHint.HORIZONTAL_BAR;
            // Multi-value dimensions (ALL_BRANDS, PLAY_STYLE_TAG) can sum > 100% -> always horizontal bars
            default -> ChartHint.HORIZONTAL_BAR;
        };
    }

    private static Comparator<EnrichedProPlayer> proRankingComparator() {
        return Comparator
                .comparingInt((EnrichedProPlayer ep) -> ep.player.worldRanking() != null ? ep.player.worldRanking() : Integer.MAX_VALUE)
                .thenComparing(ep -> ep.player.name(), String.CASE_INSENSITIVE_ORDER);
    }

    private ProStatsPlayerItem toProPlayerItem(EnrichedProPlayer ep) {
        ProPlayer p = ep.player;
        return new ProStatsPlayerItem(
                p.id().value(),
                p.slug(),
                p.name(),
                p.gender(),
                p.country(),
                p.worldRanking(),
                p.imagePath(),
                p.playingStyle(),
                p.grip(),
                p.playStyleTags(),
                p.blade() != null ? p.blade().name() : null,
                p.blade() != null ? p.blade().catalogSlug() : null,
                p.forehandRubber() != null ? p.forehandRubber().name() : null,
                p.forehandRubber() != null ? p.forehandRubber().catalogSlug() : null,
                p.backhandRubber() != null ? p.backhandRubber().name() : null,
                p.backhandRubber() != null ? p.backhandRubber().catalogSlug() : null
        );
    }

    private static String extractBrand(ProEquipmentLink link, Map<String, String> catalogBrandBySlug) {
        if (link == null) return null;
        if (link.catalogSlug() != null) {
            String catalogBrand = catalogBrandBySlug.get(link.catalogSlug());
            if (catalogBrand != null && !catalogBrand.isBlank()) return catalogBrand;
        }
        String name = link.name();
        if (name == null || name.isBlank()) return null;
        String lower = name.trim().toLowerCase(Locale.ROOT);
        if (lower.startsWith("butterfly") || lower.startsWith("viscaria") || lower.startsWith("tenergy")
                || lower.startsWith("dignics") || lower.startsWith("flarestorm") || lower.startsWith("joo sae")) return "Butterfly";
        if (lower.startsWith("dhs") || lower.startsWith("hurricane") || lower.startsWith("skyline")) return "DHS";
        if (lower.startsWith("tibhar") || lower.startsWith("evolution") || lower.startsWith("iv-l") || lower.startsWith("nuytinck")) return "Tibhar";
        if (lower.startsWith("stiga") || lower.startsWith("cybershape") || lower.startsWith("clipper")) return "Stiga";
        if (lower.startsWith("victas") || lower.startsWith("curl") || lower.startsWith("carl")) return "Victas";
        if (lower.startsWith("nittaku") || lower.startsWith("fastarc") || lower.startsWith("narucross")) return "Nittaku";
        if (lower.startsWith("donic") || lower.startsWith("bluegrip") || lower.startsWith("ovtcharov")) return "Donic";
        if (lower.startsWith("andro") || lower.startsWith("rasanter") || lower.startsWith("nuzn")) return "Andro";
        if (lower.startsWith("xiom") || lower.startsWith("vega") || lower.startsWith("omega")) return "XIOM";
        if (lower.startsWith("yasaka") || lower.startsWith("rakza")) return "Yasaka";
        if (lower.startsWith("joola") || lower.startsWith("dynaryz")) return "JOOLA";
        if (lower.startsWith("gewo")) return "GEWO";
        if (lower.startsWith("tsp") || lower.startsWith("superspinpips")) return "TSP";
        if (lower.startsWith("dr. neubauer") || lower.startsWith("dr neubauer")) return "Dr. Neubauer";
        if (lower.startsWith("sauer")) return "Sauer & Troger";
        if (lower.startsWith("der-material") || lower.startsWith("materialspezialist")) return "der-materialspezialist";
        if (lower.startsWith("729") || lower.startsWith("friendship")) return "729 Friendship RITC";
        if (lower.startsWith("yinhe") || lower.startsWith("galaxy")) return "Yinhe";
        if (lower.startsWith("cornilleau")) return "Cornilleau";
        if (lower.startsWith("armstrong") || lower.startsWith("attack 8")) return "Armstrong";
        if (lower.startsWith("loki")) return "Loki";
        if (lower.startsWith("double fish")) return "Double Fish";
        if (lower.startsWith("sanwei")) return "Sanwei";
        if (lower.startsWith("darker")) return "Darker";
        if (lower.startsWith("juic")) return "Juic";
        return null;
    }

    private boolean needsOuterPly(StatsFilter filter, StatDimension groupBy) {
        return filter.targetType() == EquipmentTargetType.BLADE
                && (groupBy == StatDimension.OUTER_PLY || filter.outerPly() != null);
    }

    private List<EnrichedEquipment> loadFilteredEquipment(StatsFilter filter, boolean resolveOuterPly) {
        List<EnrichedEquipment> out = new ArrayList<>();
        Set<String> brandFilter = new HashSet<>();
        for (String b : filter.brands()) brandFilter.add(b.toLowerCase(Locale.ROOT));
        Set<String> gripFilter = new HashSet<>();
        for (String g : filter.gripCategories()) gripFilter.add(g.toLowerCase(Locale.ROOT));

        if (filter.targetType() == EquipmentTargetType.BLADE) {
            List<Blade> allBlades = bladeRepository.findAll();
            List<UUID> ids = allBlades.stream().map(b -> b.id().value()).toList();
            Map<UUID, ExpertReviewRepository.ReviewCounts> counts = ids.isEmpty()
                    ? Map.of() : reviewRepository.countByTargets(EquipmentTargetType.BLADE, ids);
            List<PlyMaterial> plyCatalog = resolveOuterPly ? plyMaterialRepository.findAll() : List.of();
            Map<UUID, List<ExpertReview>> reviewsById = (resolveOuterPly && !plyCatalog.isEmpty() && !ids.isEmpty())
                    ? reviewRepository.findByTargets(EquipmentTargetType.BLADE, ids) : Map.of();

            for (Blade b : allBlades) {
                if (!brandFilter.isEmpty() && !brandFilter.contains(b.brand().toLowerCase(Locale.ROOT))) continue;
                if (!filter.categories().isEmpty() && (b.playStyleCategory() == null || !filter.categories().contains(b.playStyleCategory()))) continue;
                if (!filter.constructions().isEmpty() && (b.composition().construction() == null || !filter.constructions().contains(b.composition().construction()))) continue;
                if (!gripFilter.isEmpty() && (b.gripCategory() == null || !gripFilter.contains(b.gripCategory().toLowerCase(Locale.ROOT)))) continue;
                if (filter.minWeightGrams() != null && (b.weightGrams() == null || b.weightGrams() < filter.minWeightGrams())) continue;
                if (filter.maxWeightGrams() != null && (b.weightGrams() == null || b.weightGrams() > filter.maxWeightGrams())) continue;

                Double recentPop = b.recentPopularity();
                if (filter.minRecentPopularity() != null && (recentPop == null || recentPop < filter.minRecentPopularity())) continue;

                boolean hasExpert = counts.getOrDefault(b.id().value(), new ExpertReviewRepository.ReviewCounts(false, 0)).expertReviewCount() > 0;
                if (Boolean.TRUE.equals(filter.onlyWithExpertReviews()) && !hasExpert) continue;

                String outerPly = resolveOuterPly
                        ? resolveOuterPlyName(b, reviewsById.getOrDefault(b.id().value(), List.of()), plyCatalog)
                        : null;
                if (filter.outerPly() != null && (outerPly == null || !outerPly.equalsIgnoreCase(filter.outerPly()))) continue;

                out.add(new EnrichedEquipment(b, b.estimatedSales(), recentPop, hasExpert, outerPly, null));
            }
            return out;
        }

        List<Rubber> allRubbers = rubberRepository.findAll();
        List<UUID> ids = allRubbers.stream().map(r -> r.id().value()).toList();
        Map<UUID, ExpertReviewRepository.ReviewCounts> counts = ids.isEmpty()
                ? Map.of() : reviewRepository.countByTargets(EquipmentTargetType.RUBBER, ids);

        for (Rubber r : allRubbers) {
            if (!brandFilter.isEmpty() && !brandFilter.contains(r.brand().toLowerCase(Locale.ROOT))) continue;
            if (!filter.categories().isEmpty() && (r.playStyleCategory() == null || !filter.categories().contains(r.playStyleCategory()))) continue;
            if (!filter.rubberTypes().isEmpty() && !filter.rubberTypes().contains(r.type())) continue;
            if (filter.tacky() != null && r.tacky() != filter.tacky()) continue;

            Double hardness = TableTennisQueryAnalyzer.estimateHardnessDegrees(r.hardness());
            if (filter.minHardnessDegrees() != null && (hardness == null || hardness < filter.minHardnessDegrees())) continue;
            if (filter.maxHardnessDegrees() != null && (hardness == null || hardness > filter.maxHardnessDegrees())) continue;

            Double recentPop = r.recentPopularity();
            if (filter.minRecentPopularity() != null && (recentPop == null || recentPop < filter.minRecentPopularity())) continue;

            boolean hasExpert = counts.getOrDefault(r.id().value(), new ExpertReviewRepository.ReviewCounts(false, 0)).expertReviewCount() > 0;
            if (Boolean.TRUE.equals(filter.onlyWithExpertReviews()) && !hasExpert) continue;

            out.add(new EnrichedEquipment(r, r.estimatedSales(), recentPop, hasExpert, null, hardness));
        }
        return out;
    }

    private StatsKpis computeKpis(List<EnrichedEquipment> items) {
        long totalSales = 0L;
        double popSum = 0.0;
        int popCount = 0;
        double weightSum = 0.0;
        int weightCount = 0;
        double hardnessSum = 0.0;
        int hardnessCount = 0;
        int expertCount = 0;

        for (EnrichedEquipment e : items) {
            if (e.estimatedSales != null) totalSales += e.estimatedSales;
            if (e.recentPopularity != null) {
                popSum += e.recentPopularity;
                popCount++;
            }
            if (e.hasExpertReview) expertCount++;
            if (e.equipment instanceof Blade b && b.weightGrams() != null) {
                weightSum += b.weightGrams();
                weightCount++;
            }
            if (e.hardnessDegrees != null) {
                hardnessSum += e.hardnessDegrees;
                hardnessCount++;
            }
        }

        Double avgPop = popCount > 0 ? round1(popSum / popCount) : null;
        Double avgWeight = weightCount > 0 ? round1(weightSum / weightCount) : null;
        Double avgHardness = hardnessCount > 0 ? round1(hardnessSum / hardnessCount) : null;
        int expertPct = items.isEmpty() ? 0 : (int) Math.round((expertCount * 100.0) / items.size());

        return new StatsKpis(totalSales, avgPop, avgWeight, avgHardness, expertPct);
    }

    private List<BucketAccumulator> groupByDimension(List<EnrichedEquipment> items, StatDimension dimension) {
        Map<String, BucketAccumulator> map = new LinkedHashMap<>();
        for (EnrichedEquipment e : items) {
            BucketKeyLabel kl = extractBucket(e, dimension);
            if (kl == null) continue;
            BucketAccumulator acc = map.computeIfAbsent(kl.key(), k -> new BucketAccumulator(kl.key(), kl.label()));
            acc.add(e);
        }
        return new ArrayList<>(map.values());
    }

    private List<StatBucket> finalizeBuckets(
            List<BucketAccumulator> raw,
            StatDimension dimension,
            StatMetric metric,
            int maxBuckets
    ) {
        if (raw.isEmpty()) return List.of();

        boolean orderedDimension = isOrderedDimension(dimension);
        List<BucketAccumulator> sorted = new ArrayList<>(raw);
        if (orderedDimension) {
            sorted.sort(Comparator.comparingInt(b -> orderedRank(dimension, b.key)));
        } else {
            sorted.sort(Comparator
                    .comparingDouble((BucketAccumulator b) -> b.metricValue(metric)).reversed()
                    .thenComparing(Comparator.comparingInt((BucketAccumulator b) -> b.count).reversed())
                    .thenComparing(b -> b.label));
        }

        List<BucketAccumulator> finalAccs;
        if (!orderedDimension && sorted.size() > maxBuckets) {
            int keep = Math.max(1, maxBuckets - 1);
            finalAccs = new ArrayList<>(sorted.subList(0, keep));
            int otherCount = sorted.size() - keep;
            BucketAccumulator other = new BucketAccumulator(OTHER_BUCKET_KEY, "Autres (" + otherCount + ")");
            other.isOther = true;
            for (int i = keep; i < sorted.size(); i++) {
                other.merge(sorted.get(i));
            }
            finalAccs.add(other);
        } else {
            finalAccs = sorted;
        }

        double totalForPct = 0.0;
        if (metric == StatMetric.AVG_RECENT_POPULARITY) {
            totalForPct = 10.0;
        } else {
            for (BucketAccumulator b : finalAccs) {
                totalForPct += b.metricValue(metric);
            }
        }

        List<StatBucket> out = new ArrayList<>(finalAccs.size());
        for (BucketAccumulator b : finalAccs) {
            double mv = b.metricValue(metric);
            double pct = metric == StatMetric.AVG_RECENT_POPULARITY
                    ? round1((mv / 10.0) * 100.0)
                    : (totalForPct > 0.0 ? round1((mv * 100.0) / totalForPct) : 0.0);
            out.add(new StatBucket(
                    b.key,
                    b.label,
                    b.count,
                    metric == StatMetric.AVG_RECENT_POPULARITY ? round1(mv) : Math.round(mv),
                    pct,
                    b.avgRecentPopularity(),
                    b.totalSales,
                    b.isOther
            ));
        }
        return out;
    }

    private Set<String> resolveTopBucketKeys(
            List<BucketAccumulator> raw,
            StatDimension dimension,
            StatMetric metric,
            int maxBuckets
    ) {
        if (isOrderedDimension(dimension) || raw.size() <= maxBuckets) {
            Set<String> all = new HashSet<>();
            for (BucketAccumulator b : raw) all.add(b.key);
            return all;
        }
        List<BucketAccumulator> sorted = new ArrayList<>(raw);
        sorted.sort(Comparator
                .comparingDouble((BucketAccumulator b) -> b.metricValue(metric)).reversed()
                .thenComparing(Comparator.comparingInt((BucketAccumulator b) -> b.count).reversed())
                .thenComparing(b -> b.label));
        int keep = Math.max(1, maxBuckets - 1);
        Set<String> top = new HashSet<>();
        for (int i = 0; i < keep; i++) {
            top.add(sorted.get(i).key);
        }
        return top;
    }

    private static ChartHint recommendChart(StatDimension dimension, int bucketCount) {
        return switch (dimension) {
            case CONSTRUCTION, GRIP_CATEGORY, RUBBER_TYPE, TACKY, HAS_EXPERT_REVIEW ->
                    bucketCount <= 6 ? ChartHint.DONUT : ChartHint.HORIZONTAL_BAR;
            case CATEGORY -> bucketCount <= 7 ? ChartHint.DONUT : ChartHint.HORIZONTAL_BAR;
            default -> ChartHint.HORIZONTAL_BAR;
        };
    }

    private static boolean isOrderedDimension(StatDimension dimension) {
        return dimension == StatDimension.CATEGORY
                || dimension == StatDimension.WEIGHT_BUCKET
                || dimension == StatDimension.HARDNESS_BUCKET
                || dimension == StatDimension.PLY_COUNT
                || dimension == StatDimension.POPULARITY_TIER;
    }

    private static int orderedRank(StatDimension dimension, String key) {
        return switch (dimension) {
            case CATEGORY -> {
                try { yield EquipmentCategory.valueOf(key).ordinal(); }
                catch (IllegalArgumentException ex) { yield 99; }
            }
            case WEIGHT_BUCKET -> indexOrLast(WEIGHT_BUCKET_ORDER, key);
            case HARDNESS_BUCKET -> indexOrLast(HARDNESS_BUCKET_ORDER, key);
            case PLY_COUNT -> indexOrLast(PLY_COUNT_ORDER, key);
            case POPULARITY_TIER -> indexOrLast(POPULARITY_TIER_ORDER, key);
            default -> 0;
        };
    }

    private static int indexOrLast(List<String> order, String key) {
        int idx = order.indexOf(key);
        return idx >= 0 ? idx : order.size();
    }

    private static BucketKeyLabel extractBucket(EnrichedEquipment e, StatDimension dimension) {
        return switch (dimension) {
            case BRAND -> new BucketKeyLabel(e.equipment.brand(), e.equipment.brand());
            case CATEGORY -> {
                EquipmentCategory c = e.equipment.playStyleCategory();
                yield c == null ? null : new BucketKeyLabel(c.name(), formatCategory(c));
            }
            case CONSTRUCTION -> {
                if (!(e.equipment instanceof Blade b) || b.composition().construction() == null) yield null;
                BladeConstruction c = b.composition().construction();
                yield new BucketKeyLabel(c.name(), formatConstruction(c));
            }
            case GRIP_CATEGORY -> {
                if (!(e.equipment instanceof Blade b) || b.gripCategory() == null || b.gripCategory().isBlank()) yield null;
                yield new BucketKeyLabel(b.gripCategory(), formatGrip(b.gripCategory()));
            }
            case PLY_COUNT -> {
                if (!(e.equipment instanceof Blade b) || b.composition().plyCount() == null) yield null;
                int p = b.composition().plyCount();
                if (p == 1) yield new BucketKeyLabel("1", "1 pli (Monoplis)");
                if (p <= 3) yield new BucketKeyLabel("3", "3 plis");
                if (p <= 5) yield new BucketKeyLabel("5", "5 plis");
                if (p <= 7) yield new BucketKeyLabel("7", "7 plis");
                yield new BucketKeyLabel("9+", "9+ plis");
            }
            case OUTER_PLY -> e.outerPly == null ? null : new BucketKeyLabel(e.outerPly, e.outerPly);
            case WEIGHT_BUCKET -> {
                if (!(e.equipment instanceof Blade b) || b.weightGrams() == null) yield null;
                int w = b.weightGrams();
                if (w < 80) yield new BucketKeyLabel("<80", "< 80 g (Très léger)");
                if (w <= 84) yield new BucketKeyLabel("80-84", "80 – 84 g (Léger)");
                if (w <= 89) yield new BucketKeyLabel("85-89", "85 – 89 g (Standard)");
                if (w <= 94) yield new BucketKeyLabel("90-94", "90 – 94 g (Lourd)");
                yield new BucketKeyLabel("95+", "95 g+ (Très lourd)");
            }
            case RUBBER_TYPE -> {
                if (!(e.equipment instanceof Rubber r)) yield null;
                yield new BucketKeyLabel(r.type().name(), formatRubberType(r.type()));
            }
            case HARDNESS_BUCKET -> {
                if (e.hardnessDegrees == null) yield null;
                double h = e.hardnessDegrees;
                if (h < 40.0) yield new BucketKeyLabel("<40", "< 40° (Tendre)");
                if (h < 44.0) yield new BucketKeyLabel("40-43", "40° – 43,5° (Mi-tendre)");
                if (h < 48.0) yield new BucketKeyLabel("44-47", "44° – 47,5° (Médium)");
                if (h < 51.0) yield new BucketKeyLabel("48-50", "48° – 50,5° (Dur)");
                yield new BucketKeyLabel("51+", "51°+ (Très dur)");
            }
            case TACKY -> {
                if (!(e.equipment instanceof Rubber r)) yield null;
                yield r.tacky()
                        ? new BucketKeyLabel("TACKY", "Surface collante (Tacky)")
                        : new BucketKeyLabel("NON_TACKY", "Non collante (Euro/Jap)");
            }
            case POPULARITY_TIER -> {
                if (e.recentPopularity == null) yield null;
                double p = e.recentPopularity;
                if (p >= 8.5) yield new BucketKeyLabel("8.5+", "8,5+ / 10 (Très tendance)");
                if (p >= 7.0) yield new BucketKeyLabel("7.0-8.4", "7,0 – 8,4 / 10 (Populaire)");
                if (p >= 5.0) yield new BucketKeyLabel("5.0-6.9", "5,0 – 6,9 / 10 (Régulier)");
                yield new BucketKeyLabel("<5.0", "< 5,0 / 10 (Niche / Ancien)");
            }
            case HAS_EXPERT_REVIEW -> e.hasExpertReview
                    ? new BucketKeyLabel("EXPERT", "Avec avis expert")
                    : new BucketKeyLabel("MANUFACTURER_ONLY", "Constructeur seul");
        };
    }

    private static String resolveOuterPlyName(Blade b, List<ExpertReview> reviews, List<PlyMaterial> plyCatalog) {
        if (!plyCatalog.isEmpty()) {
            PlyMaterialResolver.ResolvedBladePlies resolved = PlyMaterialResolver.resolveForBlade(b, reviews, plyCatalog);
            if (!resolved.outerPlies().isEmpty()) {
                return resolved.outerPlies().get(0).name();
            }
        }
        if (b.composition().plies() != null && !b.composition().plies().isEmpty()) {
            return b.composition().plies().get(0);
        }
        return null;
    }

    private StatEquipmentItem toItem(EnrichedEquipment e) {
        String subtitle;
        if (e.equipment instanceof Blade b) {
            List<String> parts = new ArrayList<>();
            if (b.composition().construction() != null) parts.add(formatConstruction(b.composition().construction()));
            if (b.weightGrams() != null) parts.add(b.weightGrams() + "g");
            if (e.outerPly != null) parts.add(e.outerPly);
            subtitle = String.join(" · ", parts);
        } else if (e.equipment instanceof Rubber r) {
            List<String> parts = new ArrayList<>();
            parts.add(formatRubberType(r.type()));
            if (r.hardness() != null && !r.hardness().isBlank()) parts.add(r.hardness());
            subtitle = String.join(" · ", parts);
        } else {
            subtitle = "";
        }

        return new StatEquipmentItem(
                e.equipment.equipmentId(),
                e.equipment.targetType(),
                e.equipment.slug(),
                e.equipment.brand(),
                e.equipment.name(),
                e.equipment.playStyleCategory(),
                subtitle,
                e.equipment.imagePath(),
                e.estimatedSales,
                e.recentPopularity,
                e.hasExpertReview
        );
    }

    private static List<String> sortKeysByCountDesc(Map<String, Integer> counts) {
        return counts.entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed()
                        .thenComparing(Map.Entry::getKey, String.CASE_INSENSITIVE_ORDER))
                .map(Map.Entry::getKey)
                .toList();
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private static String formatCategory(EquipmentCategory c) {
        return c.name().replace("_MINUS", "-").replace("_PLUS", "+");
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

    private static String formatGrip(String raw) {
        return switch (raw) {
            case "Shakehand" -> "Shakehand (Européen)";
            case "Chinese Penhold" -> "Porte-plume chinois";
            case "Japanese Penhold" -> "Porte-plume japonais";
            case "Oversized" -> "Grande palette (DEF)";
            default -> raw;
        };
    }

    private record BucketKeyLabel(String key, String label) {}

    private record EnrichedProPlayer(
            ProPlayer player,
            String bladeBrand,
            String fhBrand,
            String bhBrand
    ) {
        List<String> distinctBrands() {
            Set<String> set = new LinkedHashSet<>();
            if (bladeBrand != null) set.add(bladeBrand);
            if (fhBrand != null) set.add(fhBrand);
            if (bhBrand != null) set.add(bhBrand);
            return new ArrayList<>(set);
        }
    }

    private static final class ProBucketAcc {
        final String key;
        final String label;
        int count = 0;
        boolean isOther = false;

        ProBucketAcc(String key, String label) {
            this.key = key;
            this.label = label;
        }
    }

    private record EnrichedEquipment(
            Equipment equipment,
            Long estimatedSales,
            Double recentPopularity,
            boolean hasExpertReview,
            String outerPly,
            Double hardnessDegrees
    ) {}

    private static final class BucketAccumulator {
        final String key;
        final String label;
        int count = 0;
        long totalSales = 0L;
        double popSum = 0.0;
        int popCount = 0;
        boolean isOther = false;

        BucketAccumulator(String key, String label) {
            this.key = key;
            this.label = label;
        }

        void add(EnrichedEquipment e) {
            count++;
            if (e.estimatedSales != null) totalSales += e.estimatedSales;
            if (e.recentPopularity != null) {
                popSum += e.recentPopularity;
                popCount++;
            }
        }

        void merge(BucketAccumulator other) {
            this.count += other.count;
            this.totalSales += other.totalSales;
            this.popSum += other.popSum;
            this.popCount += other.popCount;
        }

        Double avgRecentPopularity() {
            return popCount > 0 ? round1(popSum / popCount) : null;
        }

        double metricValue(StatMetric metric) {
            return switch (metric) {
                case COUNT -> count;
                case ESTIMATED_SALES -> totalSales;
                case AVG_RECENT_POPULARITY -> popCount > 0 ? (popSum / popCount) : 0.0;
            };
        }
    }
}
