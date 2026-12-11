package com.tabletennisbusiness.app.infrastructure.seed;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.player.DominantHand;
import com.tabletennisbusiness.app.domain.model.player.ProEquipmentLink;
import com.tabletennisbusiness.app.domain.model.player.ProGrip;
import com.tabletennisbusiness.app.domain.model.player.ProPlayer;
import com.tabletennisbusiness.app.domain.model.player.ProPlayerId;
import com.tabletennisbusiness.app.domain.model.player.ProPlayingStyle;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
import com.tabletennisbusiness.app.domain.port.out.ProPlayerRepository;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@Order(15)
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class ProPlayerDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ProPlayerDataSeeder.class);

    private final ProPlayerRepository proPlayerRepository;
    private final BladeRepository bladeRepository;
    private final RubberRepository rubberRepository;
    private final ObjectMapper objectMapper;

    public ProPlayerDataSeeder(
            ProPlayerRepository proPlayerRepository,
            BladeRepository bladeRepository,
            RubberRepository rubberRepository,
            ObjectMapper objectMapper
    ) {
        this.proPlayerRepository = proPlayerRepository;
        this.bladeRepository = bladeRepository;
        this.rubberRepository = rubberRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (proPlayerRepository.count() > 0) {
            log.info("Pro player seed skipped (database already populated: {} pro players).", proPlayerRepository.count());
            return;
        }

        ClassPathResource resource = new ClassPathResource("data/pro-players.json");
        if (!resource.exists()) {
            log.warn("data/pro-players.json not found on classpath; skipping pro player seed.");
            return;
        }

        try {
            Map<String, Blade> bladesBySlug = new HashMap<>();
            for (Blade b : bladeRepository.findAll()) {
                bladesBySlug.put(b.slug(), b);
            }
            Map<String, Rubber> rubbersBySlug = new HashMap<>();
            for (Rubber r : rubberRepository.findAll()) {
                rubbersBySlug.put(r.slug(), r);
            }

            JsonNode root;
            try (InputStream is = resource.getInputStream()) {
                root = objectMapper.readTree(is);
            }
            JsonNode playersNode = root.get("players");
            if (playersNode == null || !playersNode.isArray()) {
                return;
            }

            List<ProPlayer> toSave = new ArrayList<>();
            int linkedBlades = 0;
            int linkedRubbers = 0;

            for (JsonNode node : playersNode) {
                String slug = textOrNull(node, "slug");
                String name = textOrNull(node, "name");
                if (slug == null || name == null) continue;

                String imageFile = textOrNull(node, "imageFile");
                String imagePath = imageFile != null ? "/api/images/players/" + imageFile : null;

                JsonNode racket = node.path("racket");
                ProEquipmentLink bladeLink = buildBladeLink(racket.path("blade"), bladesBySlug);
                ProEquipmentLink fhLink = buildRubberLink(racket.path("forehandRubber"), rubbersBySlug);
                ProEquipmentLink bhLink = buildRubberLink(racket.path("backhandRubber"), rubbersBySlug);
                if (bladeLink != null && bladeLink.catalogId() != null) linkedBlades++;
                if (fhLink != null && fhLink.catalogId() != null) linkedRubbers++;
                if (bhLink != null && bhLink.catalogId() != null) linkedRubbers++;

                JsonNode verification = node.path("verification");
                JsonNode metadata = node.path("metadata");

                toSave.add(new ProPlayer(
                        ProPlayerId.newId(),
                        slug,
                        name,
                        textOrNull(node, "gender"),
                        textOrNull(node, "country"),
                        intOrNull(node, "birthYear"),
                        DominantHand.fromStringOrNull(textOrNull(node, "dominantHand")),
                        ProGrip.fromStringOrNull(textOrNull(node, "grip")),
                        ProPlayingStyle.fromStringOrNull(textOrNull(node, "playingStyle")),
                        readStringList(node.get("playStyleTags")),
                        intOrNull(node, "worldRanking"),
                        intOrNull(node, "bestWorldRanking"),
                        imagePath,
                        bladeLink,
                        fhLink,
                        bhLink,
                        textOrNull(verification, "confidence"),
                        verification.path("sourceCount").asInt(1),
                        readStringList(verification.get("sources")),
                        textOrNull(metadata, "tacticalSummary")
                ));
            }

            proPlayerRepository.saveAll(toSave);
            log.info("Seeded {} pro players (linked {} blades, {} rubber slots to catalog).",
                    toSave.size(), linkedBlades, linkedRubbers);
        } catch (Exception e) {
            log.error("Failed to seed pro players dataset", e);
        }
    }

    private ProEquipmentLink buildBladeLink(JsonNode node, Map<String, Blade> bladesBySlug) {
        if (node == null || node.isMissingNode() || node.isNull()) return null;
        String name = textOrNull(node, "name");
        if (name == null) return null;
        String slug = textOrNull(node, "catalogSlug");
        Blade matched = slug != null ? bladesBySlug.get(slug) : null;
        return new ProEquipmentLink(
                name,
                matched != null ? matched.id().value() : null,
                matched != null ? matched.slug() : null
        );
    }

    private ProEquipmentLink buildRubberLink(JsonNode node, Map<String, Rubber> rubbersBySlug) {
        if (node == null || node.isMissingNode() || node.isNull()) return null;
        String name = textOrNull(node, "name");
        if (name == null) return null;
        String slug = textOrNull(node, "catalogSlug");
        Rubber matched = slug != null ? rubbersBySlug.get(slug) : null;
        return new ProEquipmentLink(
                name,
                matched != null ? matched.id().value() : null,
                matched != null ? matched.slug() : null
        );
    }

    private static String textOrNull(JsonNode node, String field) {
        if (node == null || !node.hasNonNull(field)) return null;
        String val = node.get(field).asText().trim();
        return val.isEmpty() ? null : val;
    }

    private static Integer intOrNull(JsonNode node, String field) {
        if (node == null || !node.hasNonNull(field)) return null;
        return node.get(field).isNumber() ? node.get(field).asInt() : null;
    }

    private static List<String> readStringList(JsonNode arrayNode) {
        if (arrayNode == null || !arrayNode.isArray()) return List.of();
        List<String> list = new ArrayList<>();
        for (JsonNode item : arrayNode) {
            if (item.isTextual() && !item.asText().isBlank()) {
                list.add(item.asText().trim());
            }
        }
        return list;
    }
}
