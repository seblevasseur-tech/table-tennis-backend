package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence;

import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface SpringDataExpertReviewRepository extends JpaRepository<ExpertReviewJpaEntity, UUID> {

    List<ExpertReviewJpaEntity> findByTargetTypeAndTargetId(EquipmentTargetType targetType, UUID targetId);

    List<ExpertReviewJpaEntity> findByTargetTypeAndTargetIdIn(EquipmentTargetType targetType, Collection<UUID> targetIds);
}
