package com.tabletennisbusiness.app.infrastructure.seed;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterial;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterialId;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterialKind;
import com.tabletennisbusiness.app.domain.port.out.PlyMaterialRepository;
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
import java.util.List;

@Component
@Order(5)
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class PlyMaterialDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PlyMaterialDataSeeder.class);

    private final PlyMaterialRepository repository;
    private final ObjectMapper objectMapper;

    public PlyMaterialDataSeeder(PlyMaterialRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        if (repository.count() > 0) {
            log.info("Ply material seed skipped (database already populated: {} ply materials).", repository.count());
            return;
        }

        ClassPathResource resource = new ClassPathResource("data/ply-materials.json");
        if (!resource.exists()) {
            log.warn("data/ply-materials.json not found on classpath; skipping ply material seed.");
            return;
        }

        List<PlyMaterial> materials = new ArrayList<>();
        try (InputStream is = resource.getInputStream()) {
            JsonNode array = objectMapper.readTree(is);
            for (JsonNode node : array) {
                List<String> aliases = new ArrayList<>();
                JsonNode aliasNode = node.get("aliases");
                if (aliasNode != null && aliasNode.isArray()) {
                    for (JsonNode a : aliasNode) {
                        if (a.isTextual() && !a.asText().isBlank()) aliases.add(a.asText().trim());
                    }
                }
                PlyMaterialKind kind = "COMPOSITE".equalsIgnoreCase(node.path("kind").asText())
                        ? PlyMaterialKind.COMPOSITE
                        : PlyMaterialKind.WOOD;

                materials.add(new PlyMaterial(
                        PlyMaterialId.newId(),
                        node.path("slug").asText(),
                        node.path("name").asText(),
                        aliases,
                        kind,
                        node.path("description").asText(""),
                        node.hasNonNull("specificGravity") ? node.get("specificGravity").asDouble() : null,
                        node.hasNonNull("monninHardness") ? node.get("monninHardness").asDouble() : null,
                        node.hasNonNull("elasticityMpa") ? node.get("elasticityMpa").asInt() : null,
                        node.hasNonNull("jankaLbf") ? node.get("jankaLbf").asInt() : null
                ));
            }
        }

        repository.saveAll(materials);
        long woods = materials.stream().filter(m -> m.kind() == PlyMaterialKind.WOOD).count();
        long composites = materials.size() - woods;
        log.info("Seeded {} ply materials ({} woods, {} composites) from stervinou glossary.",
                materials.size(), woods, composites);
    }
}
