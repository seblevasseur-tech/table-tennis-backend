package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpringDataRubberRepository extends JpaRepository<RubberJpaEntity, UUID>, JpaSpecificationExecutor<RubberJpaEntity> {

    Optional<RubberJpaEntity> findBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);

    @Query("SELECT DISTINCT r.brand FROM RubberJpaEntity r ORDER BY r.brand ASC")
    List<String> findDistinctBrands();
}
