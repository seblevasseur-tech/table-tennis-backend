package com.tabletennisbusiness.app.infrastructure.seed;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeComposition;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.equipment.Equipment;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentRatings;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.review.ReviewAuthorType;
import com.tabletennisbusiness.app.domain.model.review.ReviewId;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
import com.tabletennisbusiness.app.domain.port.out.ExpertReviewRepository;
import com.tabletennisbusiness.app.domain.port.out.RubberRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Order(10)
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class EquipmentDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(EquipmentDataSeeder.class);
    private static final Pattern NUMBER_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)");

    private final BladeRepository bladeRepository;
    private final RubberRepository rubberRepository;
    private final ExpertReviewRepository reviewRepository;
    private final ObjectMapper objectMapper;

    public EquipmentDataSeeder(
            BladeRepository bladeRepository,
            RubberRepository rubberRepository,
            ExpertReviewRepository reviewRepository,
            ObjectMapper objectMapper
    ) {
        this.bladeRepository = bladeRepository;
        this.rubberRepository = rubberRepository;
        this.reviewRepository = reviewRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ClassPathResource equipmentResource = new ClassPathResource("data/equipment.json");
        if (!equipmentResource.exists()) {
            log.warn("data/equipment.json not found on classpath; skipping initial seed.");
            return;
        }

        try {
            JsonNode root;
            try (InputStream is = equipmentResource.getInputStream()) {
                root = objectMapper.readTree(is);
            }

            if (root.has("blades")) {
                List<Blade> existingBlades = bladeRepository.findAll();
                Set<String> existingBladeSlugs = new HashSet<>();
                for (Blade b : existingBlades) {
                    if (b.slug() != null) existingBladeSlugs.add(b.slug().toLowerCase(Locale.ROOT));
                }

                if (!existingBlades.isEmpty()) {
                    int backfilled = backfillBladePopularityMetadata(root.get("blades"), existingBlades);
                    if (backfilled > 0) {
                        log.info("Backfilled popularity metadata on {} existing blades.", backfilled);
                    }
                }

                if (hasMissingSlugs(root.get("blades"), existingBladeSlugs)) {
                    Map<String, JsonNode> enrichedBladesBySlug = loadEnrichedBlades();
                    int seeded = seedBlades(root.get("blades"), enrichedBladesBySlug, existingBladeSlugs);
                    if (seeded > 0) {
                        log.info("Seeded {} new blades with manufacturer reviews.", seeded);
                    }
                }
            }

            if (root.has("rubbers")) {
                List<Rubber> existingRubbers = rubberRepository.findAll();
                Set<String> existingRubberSlugs = new HashSet<>();
                for (Rubber r : existingRubbers) {
                    if (r.slug() != null) existingRubberSlugs.add(r.slug().toLowerCase(Locale.ROOT));
                }

                if (!existingRubbers.isEmpty()) {
                    int backfilled = backfillRubberPopularityMetadata(root.get("rubbers"), existingRubbers);
                    if (backfilled > 0) {
                        log.info("Backfilled popularity metadata on {} existing rubbers.", backfilled);
                    }
                }

                if (hasMissingSlugs(root.get("rubbers"), existingRubberSlugs)) {
                    int seeded = seedRubbers(root.get("rubbers"), existingRubberSlugs);
                    if (seeded > 0) {
                        log.info("Seeded {} new rubbers with manufacturer reviews.", seeded);
                    }
                }
            }
        } catch (Exception e) {
            log.error("Failed to seed initial equipment data", e);
        }
    }

    private static boolean hasMissingSlugs(JsonNode itemsNode, Set<String> existingSlugs) {
        if (itemsNode == null || !itemsNode.isArray()) return false;
        for (JsonNode node : itemsNode) {
            String slug = textOrNull(node, "slug");
            if (slug != null && !existingSlugs.contains(slug.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private int backfillBladePopularityMetadata(JsonNode bladesNode, List<Blade> existingBlades) {
        Map<String, String> salesBySlug = extractEstimatedSalesBySlug(bladesNode);
        Map<String, String> recentBySlug = extractRecentPopularityBySlug(bladesNode);
        if (salesBySlug.isEmpty() && recentBySlug.isEmpty()) return 0;
        int updated = 0;
        for (Blade existing : existingBlades) {
            boolean needSales = !existing.metadata().containsKey(Equipment.METADATA_ESTIMATED_SALES)
                    && salesBySlug.containsKey(existing.slug());
            boolean needRecent = !existing.metadata().containsKey(Equipment.METADATA_RECENT_POPULARITY)
                    && recentBySlug.containsKey(existing.slug());
            if (!needSales && !needRecent) continue;
            Map<String, String> mergedMeta = new LinkedHashMap<>(existing.metadata());
            if (needSales) mergedMeta.put(Equipment.METADATA_ESTIMATED_SALES, salesBySlug.get(existing.slug()));
            if (needRecent) mergedMeta.put(Equipment.METADATA_RECENT_POPULARITY, recentBySlug.get(existing.slug()));
            bladeRepository.save(new Blade(
                    existing.id(),
                    existing.slug(),
                    existing.brand(),
                    existing.name(),
                    existing.gripCategory(),
                    existing.playStyleCategory(),
                    existing.composition(),
                    existing.ratings(),
                    existing.weightGrams(),
                    existing.thicknessMm(),
                    existing.availableHandles(),
                    existing.imagePath(),
                    mergedMeta
            ));
            updated++;
        }
        return updated;
    }

    private int backfillRubberPopularityMetadata(JsonNode rubbersNode, List<Rubber> existingRubbers) {
        Map<String, String> salesBySlug = extractEstimatedSalesBySlug(rubbersNode);
        Map<String, String> recentBySlug = extractRecentPopularityBySlug(rubbersNode);
        if (salesBySlug.isEmpty() && recentBySlug.isEmpty()) return 0;
        int updated = 0;
        for (Rubber existing : existingRubbers) {
            boolean needSales = !existing.metadata().containsKey(Equipment.METADATA_ESTIMATED_SALES)
                    && salesBySlug.containsKey(existing.slug());
            boolean needRecent = !existing.metadata().containsKey(Equipment.METADATA_RECENT_POPULARITY)
                    && recentBySlug.containsKey(existing.slug());
            if (!needSales && !needRecent) continue;
            Map<String, String> mergedMeta = new LinkedHashMap<>(existing.metadata());
            if (needSales) mergedMeta.put(Equipment.METADATA_ESTIMATED_SALES, salesBySlug.get(existing.slug()));
            if (needRecent) mergedMeta.put(Equipment.METADATA_RECENT_POPULARITY, recentBySlug.get(existing.slug()));
            rubberRepository.save(new Rubber(
                    existing.id(),
                    existing.slug(),
                    existing.brand(),
                    existing.name(),
                    existing.type(),
                    existing.playStyleCategory(),
                    existing.hardness(),
                    existing.ratings(),
                    existing.availableThicknesses(),
                    existing.tacky(),
                    existing.imagePath(),
                    mergedMeta
            ));
            updated++;
        }
        return updated;
    }

    private static Map<String, String> extractEstimatedSalesBySlug(JsonNode itemsNode) {
        Map<String, String> map = new HashMap<>();
        if (itemsNode == null || !itemsNode.isArray()) return map;
        for (JsonNode node : itemsNode) {
            String slug = textOrNull(node, "slug");
            String sales = estimatedSalesText(node);
            if (slug != null && sales != null) {
                map.put(slug.toLowerCase(), sales);
            }
        }
        return map;
    }

    private static Map<String, String> extractRecentPopularityBySlug(JsonNode itemsNode) {
        Map<String, String> map = new HashMap<>();
        if (itemsNode == null || !itemsNode.isArray()) return map;
        for (JsonNode node : itemsNode) {
            String slug = textOrNull(node, "slug");
            String recent = recentPopularityText(node);
            if (slug != null && recent != null) {
                map.put(slug.toLowerCase(), recent);
            }
        }
        return map;
    }

    private static String estimatedSalesText(JsonNode node) {
        if (node == null || !node.has(Equipment.METADATA_ESTIMATED_SALES)) return null;
        JsonNode salesNode = node.get(Equipment.METADATA_ESTIMATED_SALES);
        if (salesNode == null || salesNode.isNull()) return null;
        if (salesNode.isIntegralNumber()) {
            long val = salesNode.longValue();
            return val > 0 ? String.valueOf(val) : null;
        }
        String raw = salesNode.asText("").trim();
        return raw.isEmpty() ? null : raw;
    }

    private static String recentPopularityText(JsonNode node) {
        if (node == null || !node.has(Equipment.METADATA_RECENT_POPULARITY)) return null;
        JsonNode popNode = node.get(Equipment.METADATA_RECENT_POPULARITY);
        if (popNode == null || popNode.isNull()) return null;
        if (popNode.isNumber()) {
            double val = popNode.doubleValue();
            if (val < 0.0 || val > 10.0) return null;
            return String.format(Locale.ROOT, "%.1f", val);
        }
        Double parsed = Equipment.parseRecentPopularity(popNode.asText(""));
        return parsed != null ? String.format(Locale.ROOT, "%.1f", parsed) : null;
    }

    private Map<String, JsonNode> loadEnrichedBlades() {
        Map<String, JsonNode> map = new HashMap<>();
        ClassPathResource enriched = new ClassPathResource("static/assets/blades/blades.json");
        if (!enriched.exists()) {
            return map;
        }
        try (InputStream is = enriched.getInputStream()) {
            JsonNode root = objectMapper.readTree(is);
            JsonNode blades = root.get("blades");
            if (blades != null && blades.isArray()) {
                for (JsonNode b : blades) {
                    String slug = textOrNull(b, "slug");
                    if (slug != null) {
                        map.put(slug, b);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Could not read enriched blades.json: {}", e.getMessage());
        }
        return map;
    }

    private int seedBlades(JsonNode bladesNode, Map<String, JsonNode> enrichedBySlug, Set<String> existingSlugs) {
        int count = 0;
        List<ExpertReview> reviewsToSave = new ArrayList<>();
        Instant now = Instant.now();

        for (JsonNode node : bladesNode) {
            String slug = textOrNull(node, "slug");
            String brand = textOrNull(node, "brand");
            String name = textOrNull(node, "name");
            if (slug == null || brand == null || name == null) continue;
            String normalizedSlug = slug.toLowerCase(Locale.ROOT);
            if (existingSlugs.contains(normalizedSlug)) continue;

            JsonNode enriched = enrichedBySlug.get(slug);
            JsonNode specs = node.get("specs");

            String gripCategory = textOrNull(node, "category");
            EquipmentCategory playStyle = EquipmentCategory.fromStringOrNull(
                    firstNonBlank(
                            enriched != null ? textOrNull(enriched, "playStyleCategory") : null,
                            specs != null ? textOrNull(specs, "class") : null,
                            inferCategoryFromText(name)
                    )
            );

            List<String> plies = readStringArray(enriched != null ? enriched.get("plies") : null);
            Integer plyCount = !plies.isEmpty() ? Integer.valueOf(plies.size()) : intOrNull(enriched != null ? enriched.get("plyCount") : null);
            if (plyCount == null && specs != null) {
                plyCount = parsePlyCount(textOrNull(specs, "plies"));
            }
            String pliesSummary = firstNonBlank(
                    enriched != null ? textOrNull(enriched, "pliesSummary") : null,
                    specs != null ? textOrNull(specs, "plies") : null
            );
            BladeConstruction construction = parseConstruction(
                    enriched != null ? textOrNull(enriched, "construction") : null,
                    specs != null ? textOrNull(specs, "material") : null,
                    pliesSummary,
                    name
            );

            Integer weightGrams = intOrNull(enriched != null ? enriched.get("weightGrams") : null);
            if (weightGrams == null && specs != null) {
                weightGrams = parseWeight(textOrNull(specs, "weight"));
            }
            if (weightGrams != null && (weightGrams < 30 || weightGrams > 220)) {
                weightGrams = null;
            }

            BigDecimal thicknessMm = decimalOrNull(enriched != null ? enriched.get("thicknessMm") : null);
            if (thicknessMm == null && specs != null) {
                thicknessMm = parseThickness(textOrNull(specs, "thickness"));
            }
            if (thicknessMm != null && (thicknessMm.doubleValue() < 2.5 || thicknessMm.doubleValue() > 20.0)) {
                thicknessMm = null;
            }

            Double speed = firstDouble(
                    enriched != null && enriched.has("ratings") ? enriched.get("ratings").get("speed") : null,
                    specs != null ? specs.get("speed") : null
            );
            Double control = firstDouble(
                    enriched != null && enriched.has("ratings") ? enriched.get("ratings").get("control") : null,
                    specs != null ? specs.get("control") : null
            );

            List<String> handles = readStringArray(node.get("handles"));
            String imageFile = textOrNull(node, "imageFile");
            String imagePath = imageFile != null ? "/api/images/blades/" + imageFile : null;

            Map<String, String> metadata = new LinkedHashMap<>();
            if (specs != null && specs.isObject()) {
                Iterator<Map.Entry<String, JsonNode>> fields = specs.fields();
                while (fields.hasNext()) {
                    Map.Entry<String, JsonNode> entry = fields.next();
                    String val = entry.getValue().asText("").trim();
                    if (!val.isEmpty()) {
                        metadata.put(entry.getKey(), val);
                    }
                }
            }
            String sourceUrl = textOrNull(node, "sourceUrl");
            if (sourceUrl != null) metadata.put("sourceUrl", sourceUrl);
            if (enriched != null && enriched.has("composition") && !enriched.get("composition").isNull()) {
                metadata.put("ttbdbComposition", enriched.get("composition").asText());
            }
            String estimatedSales = estimatedSalesText(node);
            if (estimatedSales != null) {
                metadata.put(Equipment.METADATA_ESTIMATED_SALES, estimatedSales);
            }
            String recentPopularity = recentPopularityText(node);
            if (recentPopularity != null) {
                metadata.put(Equipment.METADATA_RECENT_POPULARITY, recentPopularity);
            }

            BladeId id = BladeId.newId();
            Blade blade = new Blade(
                    id,
                    slug,
                    brand,
                    name,
                    gripCategory,
                    playStyle,
                    new BladeComposition(construction, plyCount, plies, pliesSummary),
                    new EquipmentRatings(speed, null, control, null),
                    weightGrams,
                    thicknessMm,
                    handles,
                    imagePath,
                    metadata
            );
            bladeRepository.save(blade);
            existingSlugs.add(normalizedSlug);

            String manufacturerContent = buildManufacturerBulletReview(node);
            if (manufacturerContent != null) {
                reviewsToSave.add(new ExpertReview(
                        ReviewId.newId(),
                        EquipmentTargetType.BLADE,
                        id.value(),
                        ReviewAuthorType.MANUFACTURER,
                        brand + " (Constructeur)",
                        "Fiche constructeur",
                        specs != null ? textOrNull(specs, "recommendedFor") : null,
                        manufacturerContent,
                        now,
                        now
                ));
            }
            count++;
        }

        if (!reviewsToSave.isEmpty()) {
            reviewRepository.saveAll(reviewsToSave);
        }
        return count;
    }

    private int seedRubbers(JsonNode rubbersNode, Set<String> existingSlugs) {
        int count = 0;
        List<ExpertReview> reviewsToSave = new ArrayList<>();
        Instant now = Instant.now();

        for (JsonNode node : rubbersNode) {
            String slug = textOrNull(node, "slug");
            String brand = textOrNull(node, "brand");
            String name = textOrNull(node, "name");
            if (slug == null || brand == null || name == null) continue;
            String normalizedSlug = slug.toLowerCase(Locale.ROOT);
            if (existingSlugs.contains(normalizedSlug)) continue;

            JsonNode specs = node.get("specs");
            RubberType type = RubberType.fromStringOrDefault(textOrNull(node, "category"));
            EquipmentCategory playStyle = EquipmentCategory.fromStringOrNull(
                    firstNonBlank(
                            specs != null ? textOrNull(specs, "class") : null,
                            specs != null ? textOrNull(specs, "style") : null,
                            inferCategoryFromText(name + " " + (specs != null ? specs.toString() : ""))
                    )
            );
            String hardness = specs != null ? firstNonBlank(
                    textOrNull(specs, "hardness"),
                    textOrNull(specs, "spongeHardness"),
                    textOrNull(specs, "sponge")
            ) : null;

            Double speed = specs != null ? parseDouble(specs.get("speed")) : null;
            Double spin = specs != null ? parseDouble(specs.get("spin")) : null;
            Double control = specs != null ? parseDouble(specs.get("control")) : null;

            List<String> thicknesses = readStringArray(node.get("thicknesses"));
            if (type == RubberType.BACKSIDE) {
                thicknesses = thicknesses.stream().filter(t -> !"OX".equalsIgnoreCase(t)).toList();
            }

            String textForTacky = (name + " " + textOrNull(node, "description")).toLowerCase();
            boolean tacky = textForTacky.contains("tacky") || textForTacky.contains("sticky");

            String imageFile = textOrNull(node, "imageFile");
            String imagePath = imageFile != null ? "/api/images/rubbers/" + imageFile : null;

            Map<String, String> metadata = new LinkedHashMap<>();
            if (specs != null && specs.isObject()) {
                Iterator<Map.Entry<String, JsonNode>> fields = specs.fields();
                while (fields.hasNext()) {
                    Map.Entry<String, JsonNode> entry = fields.next();
                    String val = entry.getValue().asText("").trim();
                    if (!val.isEmpty()) {
                        metadata.put(entry.getKey(), val);
                    }
                }
            }
            List<String> colors = readStringArray(node.get("colors"));
            if (!colors.isEmpty()) metadata.put("colors", String.join(", ", colors));
            String sourceUrl = textOrNull(node, "sourceUrl");
            if (sourceUrl != null) metadata.put("sourceUrl", sourceUrl);
            String estimatedSales = estimatedSalesText(node);
            if (estimatedSales != null) {
                metadata.put(Equipment.METADATA_ESTIMATED_SALES, estimatedSales);
            }
            String recentPopularity = recentPopularityText(node);
            if (recentPopularity != null) {
                metadata.put(Equipment.METADATA_RECENT_POPULARITY, recentPopularity);
            }

            RubberId id = RubberId.newId();
            Rubber rubber = new Rubber(
                    id,
                    slug,
                    brand,
                    name,
                    type,
                    playStyle,
                    hardness,
                    new EquipmentRatings(speed, spin, control, null),
                    thicknesses,
                    tacky,
                    imagePath,
                    metadata
            );
            rubberRepository.save(rubber);
            existingSlugs.add(normalizedSlug);

            String manufacturerContent = buildManufacturerBulletReview(node);
            if (manufacturerContent != null) {
                reviewsToSave.add(new ExpertReview(
                        ReviewId.newId(),
                        EquipmentTargetType.RUBBER,
                        id.value(),
                        ReviewAuthorType.MANUFACTURER,
                        brand + " (Constructeur)",
                        "Fiche constructeur",
                        specs != null ? textOrNull(specs, "recommendedFor") : null,
                        manufacturerContent,
                        now,
                        now
                ));
            }
            count++;
        }

        if (!reviewsToSave.isEmpty()) {
            reviewRepository.saveAll(reviewsToSave);
        }
        return count;
    }

    private String buildManufacturerBulletReview(JsonNode node) {
        List<String> highlights = readStringArray(node.get("highlights"));
        if (!highlights.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (String h : highlights.stream().limit(8).toList()) {
                if (sb.length() > 0) sb.append('\n');
                sb.append("- ").append(h);
            }
            return truncate(sb.toString(), 3800);
        }
        String desc = textOrNull(node, "description");
        if (desc == null) return null;
        String[] paragraphs = desc.split("\\n\\n+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(paragraphs.length, 3); i++) {
            String p = paragraphs[i].trim();
            if (!p.isEmpty()) {
                if (sb.length() > 0) sb.append('\n');
                sb.append("- ").append(p);
            }
        }
        return sb.isEmpty() ? null : truncate(sb.toString(), 3800);
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }

    private static BladeConstruction parseConstruction(String enriched, String material, String pliesSummary, String name) {
        if (enriched != null) {
            try { return BladeConstruction.valueOf(enriched); } catch (IllegalArgumentException ignored) {}
        }
        String combined = ((material == null ? "" : material) + " "
                + (pliesSummary == null ? "" : pliesSummary) + " "
                + (name == null ? "" : name)).toLowerCase(Locale.ROOT);
        if (combined.contains("balsa") && !combined.contains("carbon")) return BladeConstruction.ALL_WOOD_BALSA;
        if (combined.contains("inner")) return BladeConstruction.INNER_COMPOSITE;
        if (combined.contains("outer")) return BladeConstruction.OUTER_COMPOSITE;
        if (combined.contains("carbon") || combined.contains("alc") || combined.contains("zlc")
                || combined.contains("zlf") || combined.contains("tmx") || combined.contains("cfz")
                || combined.contains("afc") || combined.contains("sal") || combined.contains("hybrid ac")
                || combined.contains("fiber") || combined.contains("composite") || combined.contains("+")) {
            return BladeConstruction.COMPOSITE;
        }
        if (combined.contains("wood") || (pliesSummary != null && pliesSummary.toLowerCase(Locale.ROOT).contains("w"))) {
            return BladeConstruction.ALL_WOOD;
        }
        return null;
    }

    private static BigDecimal parseThickness(String raw) {
        if (raw == null) return null;
        Matcher m = NUMBER_PATTERN.matcher(raw);
        if (m.find()) {
            try { return new BigDecimal(m.group(1)); } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private static Integer parsePlyCount(String raw) {
        if (raw == null) return null;
        Matcher m = Pattern.compile("(\\d+)").matcher(raw);
        int sum = 0;
        while (m.find()) {
            sum += Integer.parseInt(m.group(1));
        }
        return (sum >= 1 && sum <= 15) ? sum : null;
    }

    private static Integer parseWeight(String raw) {
        if (raw == null) return null;
        Matcher m = NUMBER_PATTERN.matcher(raw);
        if (m.find()) {
            return (int) Math.round(Double.parseDouble(m.group(1)));
        }
        return null;
    }

    private static String inferCategoryFromText(String text) {
        if (text == null) return null;
        String lower = text.toLowerCase();
        if (lower.contains("off+") || lower.contains("offensive plus")) return "OFF+";
        if (lower.contains("off-") || lower.contains("offensive minus")) return "OFF-";
        if (lower.contains("all+") || lower.contains("allround plus")) return "ALL+";
        if (lower.contains("all-") || lower.contains("allround minus")) return "ALL-";
        if (lower.contains("defensive") || lower.matches(".*\\bdef\\b.*")) return "DEF";
        if (lower.contains("offensive") || lower.matches(".*\\boff\\b.*")) return "OFF";
        if (lower.contains("allround") || lower.matches(".*\\ball\\b.*")) return "ALL";
        return null;
    }

    private static String textOrNull(JsonNode node, String field) {
        if (node == null || !node.has(field) || node.get(field).isNull()) return null;
        String val = node.get(field).asText("").trim();
        return val.isEmpty() ? null : val;
    }

    private static Integer intOrNull(JsonNode node) {
        if (node == null || node.isNull()) return null;
        if (node.isNumber()) return node.intValue();
        try { return Integer.parseInt(node.asText().trim()); } catch (NumberFormatException e) { return null; }
    }

    private static BigDecimal decimalOrNull(JsonNode node) {
        if (node == null || node.isNull()) return null;
        if (node.isNumber()) return BigDecimal.valueOf(node.doubleValue());
        try { return new BigDecimal(node.asText().trim()); } catch (NumberFormatException e) { return null; }
    }

    private static Double firstDouble(JsonNode a, JsonNode b) {
        Double d1 = parseDouble(a);
        return d1 != null ? d1 : parseDouble(b);
    }

    private static Double parseDouble(JsonNode node) {
        if (node == null || node.isNull()) return null;
        if (node.isNumber()) return node.doubleValue();
        String s = node.asText("").trim();
        Matcher m = NUMBER_PATTERN.matcher(s);
        if (m.find()) {
            try { return Double.parseDouble(m.group(1)); } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private static List<String> readStringArray(JsonNode node) {
        if (node == null || !node.isArray()) return List.of();
        List<String> list = new ArrayList<>();
        for (JsonNode item : node) {
            String val = item.asText("").trim();
            if (!val.isEmpty()) list.add(val);
        }
        return list;
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }
}
