package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpringDataProPlayerRepository extends
        JpaRepository<ProPlayerJpaEntity, UUID>,
        JpaSpecificationExecutor<ProPlayerJpaEntity> {

    Optional<ProPlayerJpaEntity> findBySlug(String slug);

    @Query("SELECT DISTINCT p.country FROM ProPlayerJpaEntity p WHERE p.country IS NOT NULL AND p.country <> '' ORDER BY p.country ASC")
    List<String> findDistinctCountries();

    List<ProPlayerJpaEntity> findByBladeId(UUID bladeId);

    List<ProPlayerJpaEntity> findByForehandRubberIdOrBackhandRubberId(UUID forehandRubberId, UUID backhandRubberId);
}
