package com.tabletennisbusiness.app.infrastructure.adapter.in.web;

import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.ply.PlyMaterial;
import com.tabletennisbusiness.app.domain.model.user.UserAccount;
import com.tabletennisbusiness.app.domain.port.in.MatchHistoryUseCase;
import com.tabletennisbusiness.app.domain.port.out.PlyMaterialRepository;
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
    private final PlyMaterialRepository plyMaterialRepository;

    public MatchHistoryController(
            MatchHistoryUseCase matchHistoryUseCase,
            AuthRequestContext authContext,
            PlyMaterialRepository plyMaterialRepository
    ) {
        this.matchHistoryUseCase = matchHistoryUseCase;
        this.authContext = authContext;
        this.plyMaterialRepository = plyMaterialRepository;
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
        static SavedMatchResponse from(MatchHistoryUseCase.SavedMatchView view, List<PlyMaterial> plyCatalog) {
            return new SavedMatchResponse(
                    view.id(),
                    view.searchQuery(),
                    view.savedAt(),
                    EquipmentCardMatchResponse.from(view.card(), plyCatalog)
            );
        }
    }

    @GetMapping
    public List<SavedMatchResponse> listMine(HttpServletRequest request) {
        UserAccount user = authContext.requireAuthenticated(request);
        List<PlyMaterial> plyCatalog = plyMaterialRepository.findAll();
        return matchHistoryUseCase.listUserMatches(user.id()).stream()
                .map(v -> SavedMatchResponse.from(v, plyCatalog))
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
        return SavedMatchResponse.from(view, plyMaterialRepository.findAll());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(HttpServletRequest request, @PathVariable UUID id) {
        UserAccount user = authContext.requireAuthenticated(request);
        matchHistoryUseCase.deleteMatch(user.id(), id);
    }
}
