package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.exception.DuplicateEquipmentException;
import com.tabletennisbusiness.app.domain.exception.ResourceNotFoundException;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;
import com.tabletennisbusiness.app.domain.port.in.RubberAdminUseCase;
import com.tabletennisbusiness.app.domain.port.out.ExpertReviewRepository;
import com.tabletennisbusiness.app.domain.port.out.RubberRepository;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class RubberApplicationService implements RubberAdminUseCase {

    private final RubberRepository rubberRepository;
    private final ExpertReviewRepository reviewRepository;

    public RubberApplicationService(RubberRepository rubberRepository, ExpertReviewRepository reviewRepository) {
        this.rubberRepository = rubberRepository;
        this.reviewRepository = reviewRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<RubberListItem> search(RubberSearchQuery query) {
        int safePage = Math.max(0, query.page());
        int safeSize = Math.min(100, Math.max(1, query.size()));

        PageResult<Rubber> page = rubberRepository.search(
                query.queryText(),
                query.brand(),
                query.type(),
                query.category(),
                safePage,
                safeSize
        );

        List<UUID> ids = page.items().stream().map(r -> r.id().value()).toList();
        Map<UUID, ExpertReviewRepository.ReviewCounts> counts =
                reviewRepository.countByTargets(EquipmentTargetType.RUBBER, ids);

        List<RubberListItem> items = page.items().stream()
                .map(r -> {
                    ExpertReviewRepository.ReviewCounts rc = counts.getOrDefault(
                            r.id().value(), new ExpertReviewRepository.ReviewCounts(false, 0));
                    return new RubberListItem(r, rc.hasManufacturerReview(), rc.expertReviewCount());
                })
                .toList();

        return new PageResult<>(items, page.page(), page.size(), page.totalElements(), page.totalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public RubberDetail getDetail(RubberId id) {
        Rubber rubber = rubberRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rubber not found: " + id.value()));
        List<ExpertReview> reviews = ReviewSynchronizer.sortReviews(
                reviewRepository.findByTarget(EquipmentTargetType.RUBBER, rubber.id().value()));
        return new RubberDetail(rubber, reviews);
    }

    @Override
    @Transactional(readOnly = true)
    public RubberDetail getDetailBySlug(String slug) {
        Rubber rubber = rubberRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Rubber not found for slug: " + slug));
        List<ExpertReview> reviews = ReviewSynchronizer.sortReviews(
                reviewRepository.findByTarget(EquipmentTargetType.RUBBER, rubber.id().value()));
        return new RubberDetail(rubber, reviews);
    }

    @Override
    @Transactional
    public RubberDetail save(SaveRubberCommand command) {
        boolean isUpdate = command.id() != null;
        RubberId rubberId = isUpdate ? RubberId.of(command.id()) : RubberId.newId();
        if (isUpdate && rubberRepository.findById(rubberId).isEmpty()) {
            throw new ResourceNotFoundException("Rubber not found: " + rubberId.value());
        }

        String slug = (command.slug() != null && !command.slug().isBlank())
                ? slugify(command.slug())
                : slugify(command.brand() + "-" + command.name());

        if (rubberRepository.existsBySlugAndIdNot(slug, rubberId)) {
            throw new DuplicateEquipmentException("A rubber with slug '" + slug + "' already exists");
        }

        Rubber rubber = new Rubber(
                rubberId,
                slug,
                command.brand(),
                command.name(),
                command.type(),
                command.playStyleCategory(),
                command.hardness(),
                command.ratings(),
                command.availableThicknesses(),
                command.tacky(),
                command.imagePath(),
                command.metadata()
        );

        Rubber savedRubber = rubberRepository.save(rubber);
        List<ExpertReview> syncedReviews = ReviewSynchronizer.synchronize(
                reviewRepository,
                EquipmentTargetType.RUBBER,
                savedRubber.id().value(),
                command.reviews()
        );
        return new RubberDetail(savedRubber, syncedReviews);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> listBrands() {
        return rubberRepository.findDistinctBrands();
    }

    private static String slugify(String raw) {
        if (raw == null) return "";
        String noAccents = Normalizer.normalize(raw, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return noAccents.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }
}
