package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpringDataBladeRepository extends JpaRepository<BladeJpaEntity, UUID>, JpaSpecificationExecutor<BladeJpaEntity> {

    Optional<BladeJpaEntity> findBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);

    @Query("SELECT DISTINCT b.brand FROM BladeJpaEntity b ORDER BY b.brand ASC")
    List<String> findDistinctBrands();
}
