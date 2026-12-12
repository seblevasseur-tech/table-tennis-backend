package com.tabletennisbusiness.app.infrastructure.adapter.in.web;

import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.player.DominantHand;
import com.tabletennisbusiness.app.domain.model.player.ProEquipmentLink;
import com.tabletennisbusiness.app.domain.model.player.ProGrip;
import com.tabletennisbusiness.app.domain.model.player.ProPlayer;
import com.tabletennisbusiness.app.domain.model.player.ProPlayingStyle;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.port.in.ProPlayerQueryUseCase;
import com.tabletennisbusiness.app.domain.port.in.ProPlayerQueryUseCase.ProPlayerDetail;
import com.tabletennisbusiness.app.domain.port.in.ProPlayerQueryUseCase.SearchProPlayersQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/players")
public class ProPlayerController {

    private final ProPlayerQueryUseCase proPlayerQueryUseCase;

    public ProPlayerController(ProPlayerQueryUseCase proPlayerQueryUseCase) {
        this.proPlayerQueryUseCase = proPlayerQueryUseCase;
    }

    @GetMapping
    public PageResult<ProPlayerSummaryResponse> search(
            @RequestParam(name = "q", required = false) String queryText,
            @RequestParam(name = "gender", required = false) String gender,
            @RequestParam(name = "style", required = false) ProPlayingStyle playingStyle,
            @RequestParam(name = "grip", required = false) ProGrip grip,
            @RequestParam(name = "country", required = false) String country,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size
    ) {
        PageResult<ProPlayer> result = proPlayerQueryUseCase.search(
                new SearchProPlayersQuery(queryText, gender, playingStyle, grip, country, page, size)
        );
        return new PageResult<>(
                result.items().stream().map(ProPlayerSummaryResponse::from).toList(),
                result.page(),
                result.size(),
                result.totalElements(),
                result.totalPages()
        );
    }

    @GetMapping("/{slug}")
    public ProPlayerDetailResponse getBySlug(@PathVariable String slug) {
        return ProPlayerDetailResponse.from(proPlayerQueryUseCase.getBySlug(slug));
    }

    @GetMapping("/countries")
    public List<String> listCountries() {
        return proPlayerQueryUseCase.listCountries();
    }

    public record ProPlayerSummaryResponse(
            UUID id,
            String slug,
            String name,
            String gender,
            String country,
            ProPlayingStyle playingStyle,
            ProGrip grip,
            Integer worldRanking,
            Integer bestWorldRanking,
            String imagePath,
            String bladeName,
            String forehandRubberName,
            String backhandRubberName,
            String verificationConfidence,
            int sourceCount
    ) {
        static ProPlayerSummaryResponse from(ProPlayer p) {
            return new ProPlayerSummaryResponse(
                    p.id().value(),
                    p.slug(),
                    p.name(),
                    p.gender(),
                    p.country(),
                    p.playingStyle(),
                    p.grip(),
                    p.worldRanking(),
                    p.bestWorldRanking(),
                    p.imagePath(),
                    p.blade() != null ? p.blade().name() : null,
                    p.forehandRubber() != null ? p.forehandRubber().name() : null,
                    p.backhandRubber() != null ? p.backhandRubber().name() : null,
                    p.verificationConfidence(),
                    p.sourceCount()
            );
        }
    }

    public record ProEquipmentSlotResponse(
            String name,
            boolean linked,
            EquipmentTargetType targetType,
            UUID catalogId,
            String catalogSlug,
            String catalogBrand,
            String catalogName,
            String catalogImagePath
    ) {
        static ProEquipmentSlotResponse fromBlade(ProEquipmentLink link, Blade resolved) {
            if (link == null) return null;
            if (resolved != null) {
                return new ProEquipmentSlotResponse(
                        link.name(), true, EquipmentTargetType.BLADE,
                        resolved.id().value(), resolved.slug(), resolved.brand(), resolved.name(), resolved.imagePath()
                );
            }
            return new ProEquipmentSlotResponse(
                    link.name(), false, EquipmentTargetType.BLADE,
                    null, null, null, null, null
            );
        }

        static ProEquipmentSlotResponse fromRubber(ProEquipmentLink link, Rubber resolved) {
            if (link == null) return null;
            if (resolved != null) {
                return new ProEquipmentSlotResponse(
                        link.name(), true, EquipmentTargetType.RUBBER,
                        resolved.id().value(), resolved.slug(), resolved.brand(), resolved.name(), resolved.imagePath()
                );
            }
            return new ProEquipmentSlotResponse(
                    link.name(), false, EquipmentTargetType.RUBBER,
                    null, null, null, null, null
            );
        }
    }

    public record ProPlayerDetailResponse(
            UUID id,
            String slug,
            String name,
            String gender,
            String country,
            Integer birthYear,
            DominantHand dominantHand,
            ProGrip grip,
            ProPlayingStyle playingStyle,
            List<String> playStyleTags,
            Integer worldRanking,
            Integer bestWorldRanking,
            String imagePath,
            ProEquipmentSlotResponse blade,
            ProEquipmentSlotResponse forehandRubber,
            ProEquipmentSlotResponse backhandRubber,
            String verificationConfidence,
            int sourceCount,
            List<String> sources,
            String tacticalSummary
    ) {
        static ProPlayerDetailResponse from(ProPlayerDetail d) {
            ProPlayer p = d.player();
            return new ProPlayerDetailResponse(
                    p.id().value(),
                    p.slug(),
                    p.name(),
                    p.gender(),
                    p.country(),
                    p.birthYear(),
                    p.dominantHand(),
                    p.grip(),
                    p.playingStyle(),
                    p.playStyleTags(),
                    p.worldRanking(),
                    p.bestWorldRanking(),
                    p.imagePath(),
                    ProEquipmentSlotResponse.fromBlade(p.blade(), d.linkedBlade()),
                    ProEquipmentSlotResponse.fromRubber(p.forehandRubber(), d.linkedForehandRubber()),
                    ProEquipmentSlotResponse.fromRubber(p.backhandRubber(), d.linkedBackhandRubber()),
                    p.verificationConfidence(),
                    p.sourceCount(),
                    p.sources(),
                    p.tacticalSummary()
            );
        }
    }
}
