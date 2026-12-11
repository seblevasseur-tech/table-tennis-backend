package com.tabletennisbusiness.app.domain.port.out;

import com.tabletennisbusiness.app.domain.model.discovery.SavedMatch;
import com.tabletennisbusiness.app.domain.model.discovery.SavedMatchId;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.user.UserId;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SavedMatchRepository {

    SavedMatch save(SavedMatch match);

    List<SavedMatch> findByUserId(UserId userId);

    Optional<SavedMatch> findById(SavedMatchId id);

    Optional<SavedMatch> findExisting(UserId userId, String searchQuery, EquipmentTargetType targetType, UUID targetId);

    void deleteById(SavedMatchId id);
}
