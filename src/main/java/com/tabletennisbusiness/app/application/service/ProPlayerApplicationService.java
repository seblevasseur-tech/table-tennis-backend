package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.exception.ResourceNotFoundException;
import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.player.ProEquipmentLink;
import com.tabletennisbusiness.app.domain.model.player.ProPlayer;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;
import com.tabletennisbusiness.app.domain.port.in.ProPlayerQueryUseCase;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
import com.tabletennisbusiness.app.domain.port.out.ProPlayerRepository;
import com.tabletennisbusiness.app.domain.port.out.RubberRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public class ProPlayerApplicationService implements ProPlayerQueryUseCase {

    private final ProPlayerRepository proPlayerRepository;
    private final BladeRepository bladeRepository;
    private final RubberRepository rubberRepository;

    public ProPlayerApplicationService(
            ProPlayerRepository proPlayerRepository,
            BladeRepository bladeRepository,
            RubberRepository rubberRepository
    ) {
        this.proPlayerRepository = proPlayerRepository;
        this.bladeRepository = bladeRepository;
        this.rubberRepository = rubberRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<ProPlayer> search(SearchProPlayersQuery query) {
        int page = Math.max(0, query.page());
        int size = Math.max(1, Math.min(100, query.size()));
        return proPlayerRepository.search(
                query.queryText(),
                query.gender(),
                query.playingStyle(),
                query.grip(),
                query.country(),
                page,
                size
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ProPlayerDetail getBySlug(String slug) {
        ProPlayer player = proPlayerRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("ProPlayer not found: " + slug));

        Blade linkedBlade = resolveBlade(player.blade());
        Rubber linkedFh = resolveRubber(player.forehandRubber());
        Rubber linkedBh = resolveRubber(player.backhandRubber());

        return new ProPlayerDetail(player, linkedBlade, linkedFh, linkedBh);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> listCountries() {
        return proPlayerRepository.findDistinctCountries();
    }

    private Blade resolveBlade(ProEquipmentLink link) {
        if (link == null) return null;
        if (link.catalogId() != null) {
            Blade byId = bladeRepository.findById(BladeId.of(link.catalogId())).orElse(null);
            if (byId != null) return byId;
        }
        if (link.catalogSlug() != null && !link.catalogSlug().isBlank()) {
            return bladeRepository.findBySlug(link.catalogSlug()).orElse(null);
        }
        return null;
    }

    private Rubber resolveRubber(ProEquipmentLink link) {
        if (link == null) return null;
        if (link.catalogId() != null) {
            Rubber byId = rubberRepository.findById(RubberId.of(link.catalogId())).orElse(null);
            if (byId != null) return byId;
        }
        if (link.catalogSlug() != null && !link.catalogSlug().isBlank()) {
            return rubberRepository.findBySlug(link.catalogSlug()).orElse(null);
        }
        return null;
    }
}
