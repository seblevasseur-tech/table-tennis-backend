package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence.adapter;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterial;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterialId;
import com.tabletennisbusiness.app.domain.port.out.PlyMaterialRepository;
import com.tabletennisbusiness.app.infrastructure.adapter.out.persistence.entity.PlyMaterialJpaEntity;
import com.tabletennisbusiness.app.infrastructure.adapter.out.persistence.repository.PlyMaterialSpringDataRepository;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PlyMaterialPersistenceAdapter implements PlyMaterialRepository {

    private static final TypeReference<List<String>> LIST_TYPE = new TypeReference<>() {};

    private final PlyMaterialSpringDataRepository repository;
    private final ObjectMapper objectMapper;

    public PlyMaterialPersistenceAdapter(PlyMaterialSpringDataRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<PlyMaterial> findAll() {
        return repository.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public List<PlyMaterial> saveAll(List<PlyMaterial> materials) {
        List<PlyMaterialJpaEntity> entities = materials.stream().map(this::toEntity).toList();
        return repository.saveAll(entities).stream().map(this::toDomain).toList();
    }

    @Override
    public long count() {
        return repository.count();
    }

    private PlyMaterial toDomain(PlyMaterialJpaEntity e) {
        List<String> aliases = List.of();
        if (e.getAliasesJson() != null && !e.getAliasesJson().isBlank()) {
            try {
                aliases = objectMapper.readValue(e.getAliasesJson(), LIST_TYPE);
            } catch (Exception ignored) {
                aliases = List.of();
            }
        }
        return new PlyMaterial(
                PlyMaterialId.of(e.getId()),
                e.getSlug(),
                e.getName(),
                aliases,
                e.getKind(),
                e.getDescription(),
                e.getSpecificGravity(),
                e.getMonninHardness(),
                e.getElasticityMpa(),
                e.getJankaLbf()
        );
    }

    private PlyMaterialJpaEntity toEntity(PlyMaterial m) {
        PlyMaterialJpaEntity e = new PlyMaterialJpaEntity();
        e.setId(m.id().value());
        e.setSlug(m.slug());
        e.setName(m.name());
        try {
            e.setAliasesJson(objectMapper.writeValueAsString(m.aliases()));
        } catch (Exception ex) {
            e.setAliasesJson("[]");
        }
        e.setKind(m.kind());
        e.setDescription(m.description());
        e.setSpecificGravity(m.specificGravity());
        e.setMonninHardness(m.monninHardness());
        e.setElasticityMpa(m.elasticityMpa());
        e.setJankaLbf(m.jankaLbf());
        return e;
    }
}
