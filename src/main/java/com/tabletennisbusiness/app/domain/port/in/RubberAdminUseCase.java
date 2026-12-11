package com.tabletennisbusiness.app.domain.port.in;

import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentRatings;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface RubberAdminUseCase {

    PageResult<RubberListItem> search(RubberSearchQuery query);

    RubberDetail getDetail(RubberId id);

    RubberDetail getDetailBySlug(String slug);

    RubberDetail save(SaveRubberCommand command);

    List<String> listBrands();

    record RubberSearchQuery(
            String queryText,
            String brand,
            RubberType type,
            EquipmentCategory category,
            int page,
            int size
    ) {}

    record RubberListItem(
            Rubber rubber,
            boolean hasManufacturerReview,
            int expertReviewCount
    ) {}

    record RubberDetail(
            Rubber rubber,
            List<ExpertReview> reviews
    ) {}

    record SaveRubberCommand(
            UUID id,
            String slug,
            String brand,
            String name,
            RubberType type,
            EquipmentCategory playStyleCategory,
            String hardness,
            EquipmentRatings ratings,
            List<String> availableThicknesses,
            boolean tacky,
            String imagePath,
            Map<String, String> metadata,
            List<BladeAdminUseCase.ReviewInput> reviews
    ) {}
}
