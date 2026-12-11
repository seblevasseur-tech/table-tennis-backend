package com.tabletennisbusiness.app.domain.port.out;

import com.tabletennisbusiness.app.domain.model.blade.Blade;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;

import java.util.List;
import java.util.Optional;

public interface BladeRepository {

    Blade save(Blade blade);

    Optional<Blade> findById(BladeId id);

    Optional<Blade> findBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, BladeId excludedId);

    PageResult<Blade> search(
            String queryText,
            String brand,
            EquipmentCategory category,
            BladeConstruction construction,
            Integer maxWeightGrams,
            int page,
            int size
    );

    List<Blade> findAll();

    List<String> findDistinctBrands();

    long count();
}
