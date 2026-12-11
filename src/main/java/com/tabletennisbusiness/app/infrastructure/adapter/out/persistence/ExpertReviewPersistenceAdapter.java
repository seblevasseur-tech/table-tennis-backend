package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence;

import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.review.ReviewAuthorType;
import com.tabletennisbusiness.app.domain.model.review.ReviewId;
import com.tabletennisbusiness.app.domain.port.out.ExpertReviewRepository;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class ExpertReviewPersistenceAdapter implements ExpertReviewRepository {

    private final SpringDataExpertReviewRepository jpaRepo;

    public ExpertReviewPersistenceAdapter(SpringDataExpertReviewRepository jpaRepo) {
        this.jpaRepo = jpaRepo;
    }

    @Override
    public List<ExpertReview> findByTarget(EquipmentTargetType targetType, UUID targetId) {
        return jpaRepo.findByTargetTypeAndTargetId(targetType, targetId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Map<UUID, List<ExpertReview>> findByTargets(EquipmentTargetType targetType, Collection<UUID> targetIds) {
        if (targetIds == null || targetIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, List<ExpertReview>> grouped = new HashMap<>();
        for (ExpertReviewJpaEntity entity : jpaRepo.findByTargetTypeAndTargetIdIn(targetType, targetIds)) {
            grouped.computeIfAbsent(entity.getTargetId(), k -> new ArrayList<>()).add(toDomain(entity));
        }
        return grouped;
    }

    @Override
    public Map<UUID, ReviewCounts> countByTargets(EquipmentTargetType targetType, Collection<UUID> targetIds) {
        Map<UUID, List<ExpertReview>> grouped = findByTargets(targetType, targetIds);
        Map<UUID, ReviewCounts> result = new HashMap<>();
        grouped.forEach((id, list) -> {
            boolean hasManuf = list.stream().anyMatch(r -> r.authorType() == ReviewAuthorType.MANUFACTURER);
            int expertCount = (int) list.stream().filter(r -> r.authorType() != ReviewAuthorType.MANUFACTURER).count();
            result.put(id, new ReviewCounts(hasManuf, expertCount));
        });
        return result;
    }

    @Override
    public List<ExpertReview> saveAll(List<ExpertReview> reviews) {
        List<ExpertReviewJpaEntity> entities = reviews.stream().map(this::toEntity).toList();
        return jpaRepo.saveAll(entities).stream().map(this::toDomain).toList();
    }

    @Override
    public void deleteByIds(Collection<ReviewId> ids) {
        if (ids == null || ids.isEmpty()) return;
        jpaRepo.deleteAllById(ids.stream().map(ReviewId::value).toList());
    }

    private ExpertReviewJpaEntity toEntity(ExpertReview r) {
        ExpertReviewJpaEntity e = new ExpertReviewJpaEntity();
        e.setId(r.id().value());
        e.setTargetType(r.targetType());
        e.setTargetId(r.targetId());
        e.setAuthorType(r.authorType());
        e.setAuthorDisplayName(r.authorDisplayName());
        e.setAuthorCredentials(r.authorCredentials());
        e.setRecommendedPlayStyle(r.recommendedPlayStyle());
        e.setContent(r.content());
        e.setCreatedAt(r.createdAt());
        e.setUpdatedAt(r.updatedAt());
        return e;
    }

    private ExpertReview toDomain(ExpertReviewJpaEntity e) {
        return new ExpertReview(
                ReviewId.of(e.getId()),
                e.getTargetType(),
                e.getTargetId(),
                e.getAuthorType(),
                e.getAuthorDisplayName(),
                e.getAuthorCredentials(),
                e.getRecommendedPlayStyle(),
                e.getContent(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }
}
