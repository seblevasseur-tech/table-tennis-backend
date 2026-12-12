package com.tabletennisbusiness.app.domain.port.in;

import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.player.ProGrip;
import com.tabletennisbusiness.app.domain.model.player.ProPlayer;
import com.tabletennisbusiness.app.domain.model.player.ProPlayingStyle;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;

import java.util.List;

public interface ProPlayerQueryUseCase {

    PageResult<ProPlayer> search(SearchProPlayersQuery query);

    ProPlayerDetail getBySlug(String slug);

    List<String> listCountries();

    record SearchProPlayersQuery(
            String queryText,
            String gender,
            ProPlayingStyle playingStyle,
            ProGrip grip,
            String country,
            int page,
            int size
    ) {}

    record ProPlayerDetail(
            ProPlayer player,
            Blade linkedBlade,
            Rubber linkedForehandRubber,
            Rubber linkedBackhandRubber
    ) {}
}
