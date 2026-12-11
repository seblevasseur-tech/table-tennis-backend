package com.tabletennisbusiness.app.infrastructure.adapter.in.web;

import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.user.UserAccount;
import com.tabletennisbusiness.app.domain.port.in.MatchHistoryUseCase;
import com.tabletennisbusiness.app.infrastructure.adapter.in.web.EquipmentWebDtos.EquipmentCardMatchResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/matches")
public class MatchHistoryController {

    private final MatchHistoryUseCase matchHistoryUseCase;
    private final AuthRequestContext authContext;

    public MatchHistoryController(MatchHistoryUseCase matchHistoryUseCase, AuthRequestContext authContext) {
        this.matchHistoryUseCase = matchHistoryUseCase;
        this.authContext = authContext;
    }

    public record SaveMatchRequest(
            String searchQuery,
            EquipmentTargetType targetType,
            UUID targetId,
            int matchPercentage,
            List<String> matchedHighlights
    ) {}

    public record SavedMatchResponse(
            UUID id,
            String searchQuery,
            Instant savedAt,
            EquipmentCardMatchResponse card
    ) {
        static SavedMatchResponse from(MatchHistoryUseCase.SavedMatchView view) {
            return new SavedMatchResponse(
                    view.id(),
                    view.searchQuery(),
                    view.savedAt(),
                    EquipmentCardMatchResponse.from(view.card())
            );
        }
    }

    @GetMapping
    public List<SavedMatchResponse> listMine(HttpServletRequest request) {
        UserAccount user = authContext.requireAuthenticated(request);
        return matchHistoryUseCase.listUserMatches(user.id()).stream()
                .map(SavedMatchResponse::from)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SavedMatchResponse save(HttpServletRequest request, @RequestBody SaveMatchRequest body) {
        UserAccount user = authContext.requireAuthenticated(request);
        MatchHistoryUseCase.SavedMatchView view = matchHistoryUseCase.saveMatch(
                new MatchHistoryUseCase.SaveMatchCommand(
                        user.id(),
                        body.searchQuery(),
                        body.targetType(),
                        body.targetId(),
                        body.matchPercentage(),
                        body.matchedHighlights()
                )
        );
        return SavedMatchResponse.from(view);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(HttpServletRequest request, @PathVariable UUID id) {
        UserAccount user = authContext.requireAuthenticated(request);
        matchHistoryUseCase.deleteMatch(user.id(), id);
    }
}
