package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence.repository;

import com.tabletennisbusiness.app.infrastructure.adapter.out.persistence.entity.PlyMaterialJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PlyMaterialSpringDataRepository extends JpaRepository<PlyMaterialJpaEntity, UUID> {
}
