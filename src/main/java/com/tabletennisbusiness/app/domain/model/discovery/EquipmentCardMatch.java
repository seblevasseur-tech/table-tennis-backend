package com.tabletennisbusiness.app.domain.model.discovery;

import com.tabletennisbusiness.app.domain.model.equipment.Equipment;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;

import java.util.List;
import java.util.Objects;

public record EquipmentCardMatch(
        Equipment equipment,
        List<ExpertReview> reviews,
        MatchInfo matchInfo
) {
    public EquipmentCardMatch {
        Objects.requireNonNull(equipment, "equipment must not be null");
        reviews = reviews == null ? List.of() : List.copyOf(reviews);
        matchInfo = matchInfo == null ? new MatchInfo(100, List.of()) : matchInfo;
    }
}
