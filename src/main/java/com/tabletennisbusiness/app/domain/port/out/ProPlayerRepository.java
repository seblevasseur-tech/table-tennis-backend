package com.tabletennisbusiness.app.domain.port.out;

import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.player.ProGrip;
import com.tabletennisbusiness.app.domain.model.player.ProPlayer;
import com.tabletennisbusiness.app.domain.model.player.ProPlayerId;
import com.tabletennisbusiness.app.domain.model.player.ProPlayingStyle;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;

import java.util.List;
import java.util.Optional;

public interface ProPlayerRepository {

    List<ProPlayer> saveAll(List<ProPlayer> players);

    Optional<ProPlayer> findById(ProPlayerId id);

    Optional<ProPlayer> findBySlug(String slug);

    List<ProPlayer> findAll();

    PageResult<ProPlayer> search(
            String queryText,
            String gender,
            ProPlayingStyle playingStyle,
            ProGrip grip,
            String country,
            int page,
            int size
    );

    List<String> findDistinctCountries();

    List<ProPlayer> findByLinkedBladeId(BladeId bladeId);

    List<ProPlayer> findByLinkedRubberId(RubberId rubberId);

    long count();
}
