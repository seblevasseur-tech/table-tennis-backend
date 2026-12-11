package com.tabletennisbusiness.app.domain.port.in;

import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.discovery.EquipmentCardMatch;
import com.tabletennisbusiness.app.domain.model.discovery.SimilarityModifier;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface DiscoverEquipmentCardsUseCase {

    List<EquipmentCardMatch> discover(DiscoverQuery query);

    List<EquipmentCardMatch> findSimilar(SimilarQuery query);

    record DiscoverQuery(
            String queryText,
            EquipmentTargetType targetType,
            String brand,
            EquipmentCategory category,
            BladeConstruction construction,
            RubberType rubberType,
            Integer maxWeightGrams,
            Set<UUID> excludeIds,
            int limit
    ) {
        public DiscoverQuery {
            if (targetType == null) {
                throw new IllegalArgumentException("targetType is required (BLADE or RUBBER)");
            }
        }
    }

    record SimilarQuery(
            EquipmentTargetType targetType,
            UUID sourceId,
            SimilarityModifier modifier,
            int limit
    ) {
        public SimilarQuery {
            if (targetType == null) {
                throw new IllegalArgumentException("targetType is required (BLADE or RUBBER)");
            }
            if (sourceId == null) {
                throw new IllegalArgumentException("sourceId is required");
            }
            if (modifier == null) {
                modifier = SimilarityModifier.SIMILAR;
            }
        }
    }
}
