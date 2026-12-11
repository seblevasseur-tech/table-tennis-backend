package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.exception.InvalidDomainValueException;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.review.ReviewAuthorType;
import com.tabletennisbusiness.app.domain.model.review.ReviewId;
import com.tabletennisbusiness.app.domain.port.in.BladeAdminUseCase;
import com.tabletennisbusiness.app.domain.port.out.ExpertReviewRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class ReviewSynchronizer {

    private ReviewSynchronizer() {}

    static List<ExpertReview> synchronize(
            ExpertReviewRepository reviewRepository,
            EquipmentTargetType targetType,
            UUID targetId,
            List<BladeAdminUseCase.ReviewInput> desiredInputs
    ) {
        if (desiredInputs == null) {
            return sortReviews(reviewRepository.findByTarget(targetType, targetId));
        }

        List<ExpertReview> existing = reviewRepository.findByTarget(targetType, targetId);
        Map<UUID, ExpertReview> existingById = new HashMap<>();
        for (ExpertReview r : existing) {
            existingById.put(r.id().value(), r);
        }

        long manufacturerCount = desiredInputs.stream()
                .filter(i -> i.authorType() == ReviewAuthorType.MANUFACTURER && i.content() != null && !i.content().isBlank())
                .count();
        if (manufacturerCount > 1) {
            throw new InvalidDomainValueException("At most one MANUFACTURER review is allowed per equipment");
        }

        Instant now = Instant.now();
        Set<UUID> keptIds = new HashSet<>();
        List<ExpertReview> toSave = new ArrayList<>();

        for (BladeAdminUseCase.ReviewInput input : desiredInputs) {
            if (input.content() == null || input.content().isBlank()) {
                continue;
            }
            UUID id = input.id() != null ? input.id() : UUID.randomUUID();
            ExpertReview prev = existingById.get(id);
            keptIds.add(id);

            toSave.add(new ExpertReview(
                    ReviewId.of(id),
                    targetType,
                    targetId,
                    input.authorType(),
                    input.authorDisplayName(),
                    input.authorCredentials(),
                    input.recommendedPlayStyle(),
                    input.content(),
                    prev != null ? prev.createdAt() : now,
                    now
            ));
        }

        List<ReviewId> toDelete = existing.stream()
                .map(ExpertReview::id)
                .filter(id -> !keptIds.contains(id.value()))
                .toList();

        if (!toDelete.isEmpty()) {
            reviewRepository.deleteByIds(toDelete);
        }
        List<ExpertReview> saved = toSave.isEmpty() ? List.of() : reviewRepository.saveAll(toSave);
        return sortReviews(saved);
    }

    static List<ExpertReview> sortReviews(List<ExpertReview> reviews) {
        return reviews.stream()
                .sorted(Comparator
                        .comparingInt((ExpertReview r) -> r.authorType() == ReviewAuthorType.MANUFACTURER ? 1 : 0)
                        .thenComparing(ExpertReview::updatedAt, Comparator.reverseOrder()))
                .toList();
    }
}
