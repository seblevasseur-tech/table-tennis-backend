package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentRatings;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;
import com.tabletennisbusiness.app.domain.port.out.RubberRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Component
public class RubberPersistenceAdapter implements RubberRepository {

    private final SpringDataRubberRepository jpaRepo;
    private final PersistenceJsonCodec codec;

    public RubberPersistenceAdapter(SpringDataRubberRepository jpaRepo, ObjectMapper objectMapper) {
        this.jpaRepo = jpaRepo;
        this.codec = new PersistenceJsonCodec(objectMapper);
    }

    @Override
    public Rubber save(Rubber rubber) {
        RubberJpaEntity saved = jpaRepo.save(toEntity(rubber));
        return toDomain(saved);
    }

    @Override
    public Optional<Rubber> findById(RubberId id) {
        return jpaRepo.findById(id.value()).map(this::toDomain);
    }

    @Override
    public Optional<Rubber> findBySlug(String slug) {
        return jpaRepo.findBySlug(slug).map(this::toDomain);
    }

    @Override
    public boolean existsBySlugAndIdNot(String slug, RubberId excludedId) {
        return jpaRepo.existsBySlugAndIdNot(slug, excludedId.value());
    }

    @Override
    public PageResult<Rubber> search(
            String queryText,
            String brand,
            RubberType type,
            EquipmentCategory category,
            int page,
            int size
    ) {
        Specification<RubberJpaEntity> spec = (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (queryText != null && !queryText.isBlank()) {
                String pattern = "%" + queryText.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("brand")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("hardness"), "")), pattern)
                ));
            }
            if (brand != null && !brand.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("brand")), brand.trim().toLowerCase(Locale.ROOT)));
            }
            if (type != null) {
                predicates.add(cb.equal(root.get("type"), type));
            }
            if (category != null) {
                predicates.add(cb.equal(root.get("playStyleCategory"), category));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(page, size, Sort.by("brand").ascending().and(Sort.by("name").ascending()));
        Page<RubberJpaEntity> result = jpaRepo.findAll(spec, pageable);

        return new PageResult<>(
                result.getContent().stream().map(this::toDomain).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Override
    public List<Rubber> findAll() {
        return jpaRepo.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public List<String> findDistinctBrands() {
        return jpaRepo.findDistinctBrands();
    }

    @Override
    public long count() {
        return jpaRepo.count();
    }

    private RubberJpaEntity toEntity(Rubber r) {
        RubberJpaEntity e = new RubberJpaEntity();
        e.setId(r.id().value());
        e.setSlug(r.slug());
        e.setBrand(r.brand());
        e.setName(r.name());
        e.setType(r.type());
        e.setPlayStyleCategory(r.playStyleCategory());
        e.setHardness(r.hardness());
        e.setRatingSpeed(r.ratings().speed());
        e.setRatingSpin(r.ratings().spin());
        e.setRatingControl(r.ratings().control());
        e.setThicknessesJson(codec.writeList(r.availableThicknesses()));
        e.setTacky(r.tacky());
        e.setImagePath(r.imagePath());
        e.setMetadataJson(codec.writeMap(r.metadata()));
        return e;
    }

    private Rubber toDomain(RubberJpaEntity e) {
        return new Rubber(
                RubberId.of(e.getId()),
                e.getSlug(),
                e.getBrand(),
                e.getName(),
                e.getType(),
                e.getPlayStyleCategory(),
                e.getHardness(),
                new EquipmentRatings(e.getRatingSpeed(), e.getRatingSpin(), e.getRatingControl(), null),
                codec.readList(e.getThicknessesJson()),
                e.isTacky(),
                e.getImagePath(),
                codec.readMap(e.getMetadataJson())
        );
    }
}
