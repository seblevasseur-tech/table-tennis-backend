package com.tabletennisbusiness.app.domain.port.in;

import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeComposition;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentRatings;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.review.ReviewAuthorType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface BladeAdminUseCase {

    PageResult<BladeListItem> search(BladeSearchQuery query);

    BladeDetail getDetail(BladeId id);

    BladeDetail getDetailBySlug(String slug);

    BladeDetail save(SaveBladeCommand command);

    List<String> listBrands();

    record BladeSearchQuery(
            String queryText,
            String brand,
            EquipmentCategory category,
            BladeConstruction construction,
            Integer maxWeightGrams,
            int page,
            int size
    ) {}

    record BladeListItem(
            Blade blade,
            boolean hasManufacturerReview,
            int expertReviewCount
    ) {}

    record BladeDetail(
            Blade blade,
            List<ExpertReview> reviews
    ) {}

    record ReviewInput(
            UUID id,
            ReviewAuthorType authorType,
            String authorDisplayName,
            String authorCredentials,
            String recommendedPlayStyle,
            String content
    ) {}

    record SaveBladeCommand(
            UUID id,
            String slug,
            String brand,
            String name,
            String gripCategory,
            EquipmentCategory playStyleCategory,
            BladeComposition composition,
            EquipmentRatings ratings,
            Integer weightGrams,
            BigDecimal thicknessMm,
            List<String> availableHandles,
            String imagePath,
            Map<String, String> metadata,
            List<ReviewInput> reviews
    ) {}
}
