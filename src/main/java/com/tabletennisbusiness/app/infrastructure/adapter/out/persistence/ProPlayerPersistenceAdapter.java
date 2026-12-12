package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.player.ProEquipmentLink;
import com.tabletennisbusiness.app.domain.model.player.ProGrip;
import com.tabletennisbusiness.app.domain.model.player.ProPlayer;
import com.tabletennisbusiness.app.domain.model.player.ProPlayerId;
import com.tabletennisbusiness.app.domain.model.player.ProPlayingStyle;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;
import com.tabletennisbusiness.app.domain.port.out.ProPlayerRepository;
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
public class ProPlayerPersistenceAdapter implements ProPlayerRepository {

    private final SpringDataProPlayerRepository jpaRepo;
    private final PersistenceJsonCodec codec;

    public ProPlayerPersistenceAdapter(SpringDataProPlayerRepository jpaRepo, ObjectMapper objectMapper) {
        this.jpaRepo = jpaRepo;
        this.codec = new PersistenceJsonCodec(objectMapper);
    }

    @Override
    public List<ProPlayer> saveAll(List<ProPlayer> players) {
        List<ProPlayerJpaEntity> entities = players.stream().map(this::toEntity).toList();
        return jpaRepo.saveAll(entities).stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<ProPlayer> findById(ProPlayerId id) {
        return jpaRepo.findById(id.value()).map(this::toDomain);
    }

    @Override
    public Optional<ProPlayer> findBySlug(String slug) {
        return jpaRepo.findBySlug(slug).map(this::toDomain);
    }

    @Override
    public List<ProPlayer> findAll() {
        return jpaRepo.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public PageResult<ProPlayer> search(
            String queryText,
            String gender,
            ProPlayingStyle playingStyle,
            ProGrip grip,
            String country,
            int page,
            int size
    ) {
        Specification<ProPlayerJpaEntity> spec = (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (queryText != null && !queryText.isBlank()) {
                String pattern = "%" + queryText.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("country"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("bladeName"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("forehandRubberName"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("backhandRubberName"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("playStyleTagsJson"), "")), pattern)
                ));
            }
            if (gender != null && !gender.isBlank()) {
                predicates.add(cb.equal(cb.upper(root.get("gender")), gender.trim().toUpperCase(Locale.ROOT)));
            }
            if (playingStyle != null) {
                predicates.add(cb.equal(root.get("playingStyle"), playingStyle));
            }
            if (grip != null) {
                predicates.add(cb.equal(root.get("grip"), grip));
            }
            if (country != null && !country.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("country")), country.trim().toLowerCase(Locale.ROOT)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Sort sort = Sort.by(
                Sort.Order.asc("worldRanking").nullsLast(),
                Sort.Order.asc("bestWorldRanking").nullsLast(),
                Sort.Order.asc("name")
        );
        Page<ProPlayerJpaEntity> result = jpaRepo.findAll(spec, PageRequest.of(page, size, sort));
        return new PageResult<>(
                result.getContent().stream().map(this::toDomain).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Override
    public List<String> findDistinctCountries() {
        return jpaRepo.findDistinctCountries();
    }

    @Override
    public List<ProPlayer> findByLinkedBladeId(BladeId bladeId) {
        return jpaRepo.findByBladeId(bladeId.value()).stream().map(this::toDomain).toList();
    }

    @Override
    public List<ProPlayer> findByLinkedRubberId(RubberId rubberId) {
        return jpaRepo.findByForehandRubberIdOrBackhandRubberId(rubberId.value(), rubberId.value())
                .stream().map(this::toDomain).toList();
    }

    @Override
    public long count() {
        return jpaRepo.count();
    }

    private ProPlayerJpaEntity toEntity(ProPlayer p) {
        ProPlayerJpaEntity e = new ProPlayerJpaEntity();
        e.setId(p.id().value());
        e.setSlug(p.slug());
        e.setName(p.name());
        e.setGender(p.gender());
        e.setCountry(p.country());
        e.setBirthYear(p.birthYear());
        e.setDominantHand(p.dominantHand());
        e.setGrip(p.grip());
        e.setPlayingStyle(p.playingStyle());
        e.setPlayStyleTagsJson(codec.writeList(p.playStyleTags()));
        e.setWorldRanking(p.worldRanking());
        e.setBestWorldRanking(p.bestWorldRanking());
        e.setImagePath(p.imagePath());
        if (p.blade() != null) {
            e.setBladeName(p.blade().name());
            e.setBladeId(p.blade().catalogId());
            e.setBladeSlug(p.blade().catalogSlug());
        }
        if (p.forehandRubber() != null) {
            e.setForehandRubberName(p.forehandRubber().name());
            e.setForehandRubberId(p.forehandRubber().catalogId());
            e.setForehandRubberSlug(p.forehandRubber().catalogSlug());
        }
        if (p.backhandRubber() != null) {
            e.setBackhandRubberName(p.backhandRubber().name());
            e.setBackhandRubberId(p.backhandRubber().catalogId());
            e.setBackhandRubberSlug(p.backhandRubber().catalogSlug());
        }
        e.setVerificationConfidence(p.verificationConfidence());
        e.setSourceCount(p.sourceCount());
        e.setSourcesJson(codec.writeList(p.sources()));
        e.setTacticalSummary(p.tacticalSummary());
        return e;
    }

    private ProPlayer toDomain(ProPlayerJpaEntity e) {
        ProEquipmentLink blade = e.getBladeName() != null
                ? new ProEquipmentLink(e.getBladeName(), e.getBladeId(), e.getBladeSlug()) : null;
        ProEquipmentLink fh = e.getForehandRubberName() != null
                ? new ProEquipmentLink(e.getForehandRubberName(), e.getForehandRubberId(), e.getForehandRubberSlug()) : null;
        ProEquipmentLink bh = e.getBackhandRubberName() != null
                ? new ProEquipmentLink(e.getBackhandRubberName(), e.getBackhandRubberId(), e.getBackhandRubberSlug()) : null;
        return new ProPlayer(
                ProPlayerId.of(e.getId()),
                e.getSlug(),
                e.getName(),
                e.getGender(),
                e.getCountry(),
                e.getBirthYear(),
                e.getDominantHand(),
                e.getGrip(),
                e.getPlayingStyle(),
                codec.readList(e.getPlayStyleTagsJson()),
                e.getWorldRanking(),
                e.getBestWorldRanking(),
                e.getImagePath(),
                blade,
                fh,
                bh,
                e.getVerificationConfidence(),
                e.getSourceCount(),
                codec.readList(e.getSourcesJson()),
                e.getTacticalSummary()
        );
    }
}
