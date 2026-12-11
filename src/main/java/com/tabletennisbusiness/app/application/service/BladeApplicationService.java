package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.exception.DuplicateEquipmentException;
import com.tabletennisbusiness.app.domain.exception.ResourceNotFoundException;
import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.port.in.BladeAdminUseCase;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
import com.tabletennisbusiness.app.domain.port.out.ExpertReviewRepository;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class BladeApplicationService implements BladeAdminUseCase {

    private final BladeRepository bladeRepository;
    private final ExpertReviewRepository reviewRepository;

    public BladeApplicationService(BladeRepository bladeRepository, ExpertReviewRepository reviewRepository) {
        this.bladeRepository = bladeRepository;
        this.reviewRepository = reviewRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<BladeListItem> search(BladeSearchQuery query) {
        int safePage = Math.max(0, query.page());
        int safeSize = Math.min(100, Math.max(1, query.size()));

        PageResult<Blade> page = bladeRepository.search(
                query.queryText(),
                query.brand(),
                query.category(),
                query.construction(),
                query.maxWeightGrams(),
                safePage,
                safeSize
        );

        List<UUID> ids = page.items().stream().map(b -> b.id().value()).toList();
        Map<UUID, ExpertReviewRepository.ReviewCounts> counts =
                reviewRepository.countByTargets(EquipmentTargetType.BLADE, ids);

        List<BladeListItem> items = page.items().stream()
                .map(b -> {
                    ExpertReviewRepository.ReviewCounts rc = counts.getOrDefault(
                            b.id().value(), new ExpertReviewRepository.ReviewCounts(false, 0));
                    return new BladeListItem(b, rc.hasManufacturerReview(), rc.expertReviewCount());
                })
                .toList();

        return new PageResult<>(items, page.page(), page.size(), page.totalElements(), page.totalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public BladeDetail getDetail(BladeId id) {
        Blade blade = bladeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Blade not found: " + id.value()));
        List<ExpertReview> reviews = ReviewSynchronizer.sortReviews(
                reviewRepository.findByTarget(EquipmentTargetType.BLADE, blade.id().value()));
        return new BladeDetail(blade, reviews);
    }

    @Override
    @Transactional(readOnly = true)
    public BladeDetail getDetailBySlug(String slug) {
        Blade blade = bladeRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Blade not found for slug: " + slug));
        List<ExpertReview> reviews = ReviewSynchronizer.sortReviews(
                reviewRepository.findByTarget(EquipmentTargetType.BLADE, blade.id().value()));
        return new BladeDetail(blade, reviews);
    }

    @Override
    @Transactional
    public BladeDetail save(SaveBladeCommand command) {
        boolean isUpdate = command.id() != null;
        BladeId bladeId = isUpdate ? BladeId.of(command.id()) : BladeId.newId();
        if (isUpdate && bladeRepository.findById(bladeId).isEmpty()) {
            throw new ResourceNotFoundException("Blade not found: " + bladeId.value());
        }

        String slug = (command.slug() != null && !command.slug().isBlank())
                ? slugify(command.slug())
                : slugify(command.brand() + "-" + command.name());

        if (bladeRepository.existsBySlugAndIdNot(slug, bladeId)) {
            throw new DuplicateEquipmentException("A blade with slug '" + slug + "' already exists");
        }

        Blade blade = new Blade(
                bladeId,
                slug,
                command.brand(),
                command.name(),
                command.gripCategory(),
                command.playStyleCategory(),
                command.composition(),
                command.ratings(),
                command.weightGrams(),
                command.thicknessMm(),
                command.availableHandles(),
                command.imagePath(),
                command.metadata()
        );

        Blade savedBlade = bladeRepository.save(blade);
        List<ExpertReview> syncedReviews = ReviewSynchronizer.synchronize(
                reviewRepository,
                EquipmentTargetType.BLADE,
                savedBlade.id().value(),
                command.reviews()
        );
        return new BladeDetail(savedBlade, syncedReviews);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> listBrands() {
        return bladeRepository.findDistinctBrands();
    }

    private static String slugify(String raw) {
        if (raw == null) return "";
        String noAccents = Normalizer.normalize(raw, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return noAccents.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }
}
