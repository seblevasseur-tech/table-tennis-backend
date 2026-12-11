package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence;

import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpringDataSavedMatchRepository extends JpaRepository<SavedMatchJpaEntity, UUID> {
    List<SavedMatchJpaEntity> findByUserIdOrderBySavedAtDesc(UUID userId);
    Optional<SavedMatchJpaEntity> findFirstByUserIdAndSearchQueryAndTargetTypeAndTargetId(
            UUID userId, String searchQuery, EquipmentTargetType targetType, UUID targetId);
}
