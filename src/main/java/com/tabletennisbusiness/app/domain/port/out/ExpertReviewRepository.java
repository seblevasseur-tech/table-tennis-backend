package com.tabletennisbusiness.app.domain.port.out;

import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.review.ReviewId;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface ExpertReviewRepository {

    List<ExpertReview> findByTarget(EquipmentTargetType targetType, UUID targetId);

    Map<UUID, List<ExpertReview>> findByTargets(EquipmentTargetType targetType, Collection<UUID> targetIds);

    Map<UUID, ReviewCounts> countByTargets(EquipmentTargetType targetType, Collection<UUID> targetIds);

    List<ExpertReview> saveAll(List<ExpertReview> reviews);

    void deleteByIds(Collection<ReviewId> ids);

    record ReviewCounts(boolean hasManufacturerReview, int expertReviewCount) {}
}
