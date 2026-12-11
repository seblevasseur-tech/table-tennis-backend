package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.exception.ForbiddenException;
import com.tabletennisbusiness.app.domain.exception.ResourceNotFoundException;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.discovery.EquipmentCardMatch;
import com.tabletennisbusiness.app.domain.model.discovery.MatchInfo;
import com.tabletennisbusiness.app.domain.model.discovery.SavedMatch;
import com.tabletennisbusiness.app.domain.model.discovery.SavedMatchId;
import com.tabletennisbusiness.app.domain.model.equipment.Equipment;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.review.ExpertReview;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;
import com.tabletennisbusiness.app.domain.model.user.UserId;
import com.tabletennisbusiness.app.domain.port.in.MatchHistoryUseCase;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
import com.tabletennisbusiness.app.domain.port.out.ExpertReviewRepository;
import com.tabletennisbusiness.app.domain.port.out.RubberRepository;
import com.tabletennisbusiness.app.domain.port.out.SavedMatchRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class MatchHistoryApplicationService implements MatchHistoryUseCase {

    private final SavedMatchRepository savedMatchRepository;
    private final BladeRepository bladeRepository;
    private final RubberRepository rubberRepository;
    private final ExpertReviewRepository reviewRepository;

    public MatchHistoryApplicationService(
            SavedMatchRepository savedMatchRepository,
            BladeRepository bladeRepository,
            RubberRepository rubberRepository,
            ExpertReviewRepository reviewRepository
    ) {
        this.savedMatchRepository = savedMatchRepository;
        this.bladeRepository = bladeRepository;
        this.rubberRepository = rubberRepository;
        this.reviewRepository = reviewRepository;
    }

    @Override
    @Transactional
    public SavedMatchView saveMatch(SaveMatchCommand command) {
        Equipment equipment = loadEquipmentOrThrow(command.targetType(), command.targetId());
        String cleanQuery = command.searchQuery() == null ? "" : command.searchQuery().trim();

        SavedMatch match = savedMatchRepository
                .findExisting(command.userId(), cleanQuery, command.targetType(), command.targetId())
                .orElseGet(() -> savedMatchRepository.save(new SavedMatch(
                        SavedMatchId.newId(),
                        command.userId(),
                        cleanQuery,
                        command.targetType(),
                        command.targetId(),
                        command.matchPercentage(),
                        command.matchedHighlights(),
                        Instant.now()
                )));

        return toView(match, equipment);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SavedMatchView> listUserMatches(UserId userId) {
        List<SavedMatch> matches = savedMatchRepository.findByUserId(userId);
        List<SavedMatchView> views = new ArrayList<>();
        for (SavedMatch m : matches) {
            Optional<Equipment> eq = findEquipment(m.targetType(), m.targetId());
            eq.ifPresent(equipment -> views.add(toView(m, equipment)));
        }
        return views;
    }

    @Override
    @Transactional
    public void deleteMatch(UserId userId, UUID savedMatchId) {
        SavedMatch match = savedMatchRepository.findById(SavedMatchId.of(savedMatchId))
                .orElseThrow(() -> new ResourceNotFoundException("Match introuvable"));
        if (!match.userId().equals(userId)) {
            throw new ForbiddenException("Vous ne pouvez supprimer que vos propres matchs");
        }
        savedMatchRepository.deleteById(match.id());
    }

    private SavedMatchView toView(SavedMatch match, Equipment equipment) {
        List<ExpertReview> reviews = ReviewSynchronizer.sortReviews(
                reviewRepository.findByTarget(match.targetType(), match.targetId())
        );
        EquipmentCardMatch card = new EquipmentCardMatch(
                equipment,
                reviews,
                new MatchInfo(match.matchPercentage(), match.matchedHighlights())
        );
        return new SavedMatchView(match.id().value(), match.searchQuery(), match.savedAt(), card);
    }

    private Equipment loadEquipmentOrThrow(EquipmentTargetType type, UUID id) {
        return findEquipment(type, id)
                .orElseThrow(() -> new ResourceNotFoundException("Matériel introuvable : " + id));
    }

    private Optional<Equipment> findEquipment(EquipmentTargetType type, UUID id) {
        if (type == EquipmentTargetType.BLADE) {
            return bladeRepository.findById(BladeId.of(id)).map(b -> b);
        }
        return rubberRepository.findById(RubberId.of(id)).map(r -> r);
    }
}
