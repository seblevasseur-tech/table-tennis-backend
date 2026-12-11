package com.tabletennisbusiness.app.domain.port.out;

import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.rubber.Rubber;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;

import java.util.List;
import java.util.Optional;

public interface RubberRepository {

    Rubber save(Rubber rubber);

    Optional<Rubber> findById(RubberId id);

    Optional<Rubber> findBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, RubberId excludedId);

    PageResult<Rubber> search(
            String queryText,
            String brand,
            RubberType type,
            EquipmentCategory category,
            int page,
            int size
    );

    List<Rubber> findAll();

    List<String> findDistinctBrands();

    long count();
}
