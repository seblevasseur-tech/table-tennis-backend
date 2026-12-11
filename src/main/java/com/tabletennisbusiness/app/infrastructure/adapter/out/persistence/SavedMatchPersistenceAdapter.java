package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tabletennisbusiness.app.domain.model.discovery.SavedMatch;
import com.tabletennisbusiness.app.domain.model.discovery.SavedMatchId;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.user.UserId;
import com.tabletennisbusiness.app.domain.port.out.SavedMatchRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class SavedMatchPersistenceAdapter implements SavedMatchRepository {

    private final SpringDataSavedMatchRepository jpaRepo;
    private final PersistenceJsonCodec codec;

    public SavedMatchPersistenceAdapter(SpringDataSavedMatchRepository jpaRepo, ObjectMapper objectMapper) {
        this.jpaRepo = jpaRepo;
        this.codec = new PersistenceJsonCodec(objectMapper);
    }

    @Override
    public SavedMatch save(SavedMatch match) {
        return toDomain(jpaRepo.save(toEntity(match)));
    }

    @Override
    public List<SavedMatch> findByUserId(UserId userId) {
        return jpaRepo.findByUserIdOrderBySavedAtDesc(userId.value()).stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<SavedMatch> findById(SavedMatchId id) {
        return jpaRepo.findById(id.value()).map(this::toDomain);
    }

    @Override
    public Optional<SavedMatch> findExisting(UserId userId, String searchQuery, EquipmentTargetType targetType, UUID targetId) {
        return jpaRepo.findFirstByUserIdAndSearchQueryAndTargetTypeAndTargetId(
                userId.value(), searchQuery, targetType, targetId
        ).map(this::toDomain);
    }

    @Override
    public void deleteById(SavedMatchId id) {
        jpaRepo.deleteById(id.value());
    }

    private SavedMatchJpaEntity toEntity(SavedMatch m) {
        SavedMatchJpaEntity e = new SavedMatchJpaEntity();
        e.setId(m.id().value());
        e.setUserId(m.userId().value());
        e.setSearchQuery(m.searchQuery());
        e.setTargetType(m.targetType());
        e.setTargetId(m.targetId());
        e.setMatchPercentage(m.matchPercentage());
        e.setHighlightsJson(codec.writeList(m.matchedHighlights()));
        e.setSavedAt(m.savedAt());
        return e;
    }

    private SavedMatch toDomain(SavedMatchJpaEntity e) {
        return new SavedMatch(
                SavedMatchId.of(e.getId()),
                UserId.of(e.getUserId()),
                e.getSearchQuery(),
                e.getTargetType(),
                e.getTargetId(),
                e.getMatchPercentage(),
                codec.readList(e.getHighlightsJson()),
                e.getSavedAt()
        );
    }
}
