package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeComposition;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentRatings;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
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
public class BladePersistenceAdapter implements BladeRepository {

    private final SpringDataBladeRepository jpaRepo;
    private final PersistenceJsonCodec codec;

    public BladePersistenceAdapter(SpringDataBladeRepository jpaRepo, ObjectMapper objectMapper) {
        this.jpaRepo = jpaRepo;
        this.codec = new PersistenceJsonCodec(objectMapper);
    }

    @Override
    public Blade save(Blade blade) {
        BladeJpaEntity saved = jpaRepo.save(toEntity(blade));
        return toDomain(saved);
    }

    @Override
    public Optional<Blade> findById(BladeId id) {
        return jpaRepo.findById(id.value()).map(this::toDomain);
    }

    @Override
    public Optional<Blade> findBySlug(String slug) {
        return jpaRepo.findBySlug(slug).map(this::toDomain);
    }

    @Override
    public boolean existsBySlugAndIdNot(String slug, BladeId excludedId) {
        return jpaRepo.existsBySlugAndIdNot(slug, excludedId.value());
    }

    @Override
    public PageResult<Blade> search(
            String queryText,
            String brand,
            EquipmentCategory category,
            BladeConstruction construction,
            Integer maxWeightGrams,
            int page,
            int size
    ) {
        Specification<BladeJpaEntity> spec = (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (queryText != null && !queryText.isBlank()) {
                String pattern = "%" + queryText.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("brand")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("pliesSummary"), "")), pattern)
                ));
            }
            if (brand != null && !brand.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("brand")), brand.trim().toLowerCase(Locale.ROOT)));
            }
            if (category != null) {
                predicates.add(cb.equal(root.get("playStyleCategory"), category));
            }
            if (construction != null) {
                predicates.add(cb.equal(root.get("construction"), construction));
            }
            if (maxWeightGrams != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("weightGrams"), maxWeightGrams));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(page, size, Sort.by("brand").ascending().and(Sort.by("name").ascending()));
        Page<BladeJpaEntity> result = jpaRepo.findAll(spec, pageable);

        return new PageResult<>(
                result.getContent().stream().map(this::toDomain).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Override
    public List<Blade> findAll() {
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

    private BladeJpaEntity toEntity(Blade b) {
        BladeJpaEntity e = new BladeJpaEntity();
        e.setId(b.id().value());
        e.setSlug(b.slug());
        e.setBrand(b.brand());
        e.setName(b.name());
        e.setGripCategory(b.gripCategory());
        e.setPlayStyleCategory(b.playStyleCategory());
        e.setConstruction(b.composition().construction());
        e.setPlyCount(b.composition().plyCount());
        e.setPliesJson(codec.writeList(b.composition().plies()));
        e.setPliesSummary(b.composition().pliesSummary());
        e.setRatingSpeed(b.ratings().speed());
        e.setRatingControl(b.ratings().control());
        e.setRatingStiffness(b.ratings().stiffness());
        e.setWeightGrams(b.weightGrams());
        e.setThicknessMm(b.thicknessMm());
        e.setHandlesJson(codec.writeList(b.availableHandles()));
        e.setImagePath(b.imagePath());
        e.setMetadataJson(codec.writeMap(b.metadata()));
        return e;
    }

    private Blade toDomain(BladeJpaEntity e) {
        List<String> plies = codec.readList(e.getPliesJson());
        Integer plyCount = !plies.isEmpty() ? Integer.valueOf(plies.size()) : e.getPlyCount();
        return new Blade(
                BladeId.of(e.getId()),
                e.getSlug(),
                e.getBrand(),
                e.getName(),
                e.getGripCategory(),
                e.getPlayStyleCategory(),
                new BladeComposition(e.getConstruction(), plyCount, plies, e.getPliesSummary()),
                new EquipmentRatings(e.getRatingSpeed(), null, e.getRatingControl(), e.getRatingStiffness()),
                e.getWeightGrams(),
                e.getThicknessMm(),
                codec.readList(e.getHandlesJson()),
                e.getImagePath(),
                codec.readMap(e.getMetadataJson())
        );
    }
}
