package com.tabletennisbusiness.app.infrastructure.adapter.in.web;

import com.tabletennisbusiness.app.application.service.PlyMaterialResolver;
import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeComposition;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.discovery.EquipmentCardMatch;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentRatings;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterial;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.review.ReviewAuthorType;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;
import com.tabletennisbusiness.app.domain.port.in.BladeAdminUseCase;
import com.tabletennisbusiness.app.domain.port.in.RubberAdminUseCase;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class EquipmentWebDtos {

    private EquipmentWebDtos() {}

    public record RatingsDto(Double speed, Double spin, Double control, Double stiffness) {
        public static RatingsDto from(EquipmentRatings r) {
            return r == null ? new RatingsDto(null, null, null, null)
                    : new RatingsDto(r.speed(), r.spin(), r.control(), r.stiffness());
        }

        public EquipmentRatings toDomain() {
            return new EquipmentRatings(speed, spin, control, stiffness);
        }
    }

    public record BladeCompositionDto(
            BladeConstruction construction,
            Integer plyCount,
            List<String> plies,
            List<String> detectedPlies,
            String pliesSummary
    ) {
        public static BladeCompositionDto from(BladeComposition c) {
            return from(c, List.of());
        }

        public static BladeCompositionDto from(BladeComposition c, List<String> detectedPlies) {
            return new BladeCompositionDto(
                    c.construction(),
                    c.plyCount(),
                    c.plies(),
                    detectedPlies == null ? List.of() : List.copyOf(detectedPlies),
                    c.pliesSummary()
            );
        }

        public BladeComposition toDomain() {
            return new BladeComposition(construction, plyCount, plies, pliesSummary);
        }
    }

    public record ReviewDto(
            UUID id,
            ReviewAuthorType authorType,
            String authorDisplayName,
            String authorCredentials,
            String recommendedPlayStyle,
            String content,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static ReviewDto from(ExpertReview r) {
            return new ReviewDto(
                    r.id().value(),
                    r.authorType(),
                    r.authorDisplayName(),
                    r.authorCredentials(),
                    r.recommendedPlayStyle(),
                    r.content(),
                    r.createdAt(),
                    r.updatedAt()
            );
        }

        public BladeAdminUseCase.ReviewInput toInput() {
            return new BladeAdminUseCase.ReviewInput(
                    id,
                    authorType,
                    authorDisplayName,
                    authorCredentials,
                    recommendedPlayStyle,
                    content
            );
        }
    }

    public record BladeSummaryResponse(
            UUID id,
            String slug,
            String brand,
            String name,
            String gripCategory,
            EquipmentCategory playStyleCategory,
            BladeConstruction construction,
            Integer plyCount,
            Integer weightGrams,
            String imagePath,
            boolean hasManufacturerReview,
            int expertReviewCount
    ) {
        public static BladeSummaryResponse from(BladeAdminUseCase.BladeListItem item) {
            Blade b = item.blade();
            return new BladeSummaryResponse(
                    b.id().value(),
                    b.slug(),
                    b.brand(),
                    b.name(),
                    b.gripCategory(),
                    b.playStyleCategory(),
                    b.composition().construction(),
                    b.composition().plyCount(),
                    b.weightGrams(),
                    b.imagePath(),
                    item.hasManufacturerReview(),
                    item.expertReviewCount()
            );
        }
    }

    public record BladeDetailResponse(
            UUID id,
            String slug,
            String brand,
            String name,
            String gripCategory,
            EquipmentCategory playStyleCategory,
            BladeCompositionDto composition,
            RatingsDto ratings,
            Integer weightGrams,
            BigDecimal thicknessMm,
            List<String> availableHandles,
            String imagePath,
            Map<String, String> metadata,
            List<ReviewDto> reviews
    ) {
        public static BladeDetailResponse from(BladeAdminUseCase.BladeDetail detail) {
            return from(detail, List.of());
        }

        public static BladeDetailResponse from(BladeAdminUseCase.BladeDetail detail, List<PlyMaterial> plyCatalog) {
            Blade b = detail.blade();
            List<String> detected = resolvePlyNames(b, detail.reviews(), plyCatalog);
            return new BladeDetailResponse(
                    b.id().value(),
                    b.slug(),
                    b.brand(),
                    b.name(),
                    b.gripCategory(),
                    b.playStyleCategory(),
                    BladeCompositionDto.from(b.composition(), detected),
                    RatingsDto.from(b.ratings()),
                    b.weightGrams(),
                    b.thicknessMm(),
                    b.availableHandles(),
                    b.imagePath(),
                    b.metadata(),
                    detail.reviews().stream().map(ReviewDto::from).toList()
            );
        }

        private static List<String> resolvePlyNames(Blade b, List<ExpertReview> reviews, List<PlyMaterial> plyCatalog) {
            if (!b.composition().plies().isEmpty() || plyCatalog == null || plyCatalog.isEmpty()) {
                return List.of();
            }
            PlyMaterialResolver.ResolvedBladePlies resolved = PlyMaterialResolver.resolveForBlade(b, reviews, plyCatalog);
            if (resolved.isEmpty()) return List.of();
            java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<>();
            resolved.outerPlies().forEach(m -> names.add(m.name()));
            resolved.allPlies().forEach(m -> names.add(m.name()));
            return List.copyOf(names);
        }
    }

    public record SaveBladeRequest(
            String slug,
            String brand,
            String name,
            String gripCategory,
            EquipmentCategory playStyleCategory,
            BladeCompositionDto composition,
            RatingsDto ratings,
            Integer weightGrams,
            BigDecimal thicknessMm,
            List<String> availableHandles,
            String imagePath,
            Map<String, String> metadata,
            List<ReviewDto> reviews
    ) {
        public BladeAdminUseCase.SaveBladeCommand toCommand(UUID id) {
            return new BladeAdminUseCase.SaveBladeCommand(
                    id,
                    slug,
                    brand,
                    name,
                    gripCategory,
                    playStyleCategory,
                    composition == null ? BladeComposition.empty() : composition.toDomain(),
                    ratings == null ? EquipmentRatings.empty() : ratings.toDomain(),
                    weightGrams,
                    thicknessMm,
                    availableHandles,
                    imagePath,
                    metadata,
                    reviews == null ? List.of() : reviews.stream().map(ReviewDto::toInput).toList()
            );
        }
    }

    public record RubberSummaryResponse(
            UUID id,
            String slug,
            String brand,
            String name,
            RubberType type,
            EquipmentCategory playStyleCategory,
            String hardness,
            boolean tacky,
            String imagePath,
            boolean hasManufacturerReview,
            int expertReviewCount
    ) {
        public static RubberSummaryResponse from(RubberAdminUseCase.RubberListItem item) {
            Rubber r = item.rubber();
            return new RubberSummaryResponse(
                    r.id().value(),
                    r.slug(),
                    r.brand(),
                    r.name(),
                    r.type(),
                    r.playStyleCategory(),
                    r.hardness(),
                    r.tacky(),
                    r.imagePath(),
                    item.hasManufacturerReview(),
                    item.expertReviewCount()
            );
        }
    }

    public record RubberDetailResponse(
            UUID id,
            String slug,
            String brand,
            String name,
            RubberType type,
            EquipmentCategory playStyleCategory,
            String hardness,
            RatingsDto ratings,
            List<String> availableThicknesses,
            boolean tacky,
            String imagePath,
            Map<String, String> metadata,
            List<ReviewDto> reviews
    ) {
        public static RubberDetailResponse from(RubberAdminUseCase.RubberDetail detail) {
            Rubber r = detail.rubber();
            return new RubberDetailResponse(
                    r.id().value(),
                    r.slug(),
                    r.brand(),
                    r.name(),
                    r.type(),
                    r.playStyleCategory(),
                    r.hardness(),
                    RatingsDto.from(r.ratings()),
                    r.availableThicknesses(),
                    r.tacky(),
                    r.imagePath(),
                    r.metadata(),
                    detail.reviews().stream().map(ReviewDto::from).toList()
            );
        }
    }

    public record SaveRubberRequest(
            String slug,
            String brand,
            String name,
            RubberType type,
            EquipmentCategory playStyleCategory,
            String hardness,
            RatingsDto ratings,
            List<String> availableThicknesses,
            boolean tacky,
            String imagePath,
            Map<String, String> metadata,
            List<ReviewDto> reviews
    ) {
        public RubberAdminUseCase.SaveRubberCommand toCommand(UUID id) {
            return new RubberAdminUseCase.SaveRubberCommand(
                    id,
                    slug,
                    brand,
                    name,
                    type,
                    playStyleCategory,
                    hardness,
                    ratings == null ? EquipmentRatings.empty() : ratings.toDomain(),
                    availableThicknesses,
                    tacky,
                    imagePath,
                    metadata,
                    reviews == null ? List.of() : reviews.stream().map(ReviewDto::toInput).toList()
            );
        }
    }

    public record MatchInfoResponse(int matchPercentage, List<String> matchedHighlights) {}

    public record EquipmentCardMatchResponse(
            EquipmentTargetType targetType,
            BladeDetailResponse blade,
            RubberDetailResponse rubber,
            List<ReviewDto> reviews,
            MatchInfoResponse matchInfo
    ) {
        public static EquipmentCardMatchResponse from(EquipmentCardMatch match) {
            return from(match, List.of());
        }

        public static EquipmentCardMatchResponse from(EquipmentCardMatch match, List<PlyMaterial> plyCatalog) {
            List<ReviewDto> reviewDtos = match.reviews().stream().map(ReviewDto::from).toList();
            MatchInfoResponse info = new MatchInfoResponse(
                    match.matchInfo().matchPercentage(),
                    match.matchInfo().matchedHighlights()
            );
            if (match.equipment() instanceof Blade b) {
                BladeDetailResponse bladeDto = BladeDetailResponse.from(
                        new BladeAdminUseCase.BladeDetail(b, match.reviews()), plyCatalog
                );
                return new EquipmentCardMatchResponse(EquipmentTargetType.BLADE, bladeDto, null, reviewDtos, info);
            } else if (match.equipment() instanceof Rubber r) {
                RubberDetailResponse rubberDto = RubberDetailResponse.from(new RubberAdminUseCase.RubberDetail(r, match.reviews()));
                return new EquipmentCardMatchResponse(EquipmentTargetType.RUBBER, null, rubberDto, reviewDtos, info);
            }
            throw new IllegalStateException("Unsupported equipment type");
        }
    }
}
