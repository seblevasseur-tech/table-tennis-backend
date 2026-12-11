package com.tabletennisbusiness.app.domain.port.in;

import com.tabletennisbusiness.app.domain.model.discovery.EquipmentCardMatch;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.user.UserId;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface MatchHistoryUseCase {

    SavedMatchView saveMatch(SaveMatchCommand command);

    List<SavedMatchView> listUserMatches(UserId userId);

    void deleteMatch(UserId userId, UUID savedMatchId);

    record SaveMatchCommand(
            UserId userId,
            String searchQuery,
            EquipmentTargetType targetType,
            UUID targetId,
            int matchPercentage,
            List<String> matchedHighlights
    ) {}

    record SavedMatchView(
            UUID id,
            String searchQuery,
            Instant savedAt,
            EquipmentCardMatch card
    ) {}
}
