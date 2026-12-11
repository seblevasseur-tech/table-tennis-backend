package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence.entity;

import com.tabletennisbusiness.app.domain.model.ply.PlyMaterialKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "ply_materials")
public class PlyMaterialJpaEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 120)
    private String slug;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "aliases_json", columnDefinition = "TEXT")
    private String aliasesJson;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PlyMaterialKind kind;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "specific_gravity")
    private Double specificGravity;

    @Column(name = "monnin_hardness")
    private Double monninHardness;

    @Column(name = "elasticity_mpa")
    private Integer elasticityMpa;

    @Column(name = "janka_lbf")
    private Integer jankaLbf;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getAliasesJson() { return aliasesJson; }
    public void setAliasesJson(String aliasesJson) { this.aliasesJson = aliasesJson; }

    public PlyMaterialKind getKind() { return kind; }
    public void setKind(PlyMaterialKind kind) { this.kind = kind; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Double getSpecificGravity() { return specificGravity; }
    public void setSpecificGravity(Double specificGravity) { this.specificGravity = specificGravity; }

    public Double getMonninHardness() { return monninHardness; }
    public void setMonninHardness(Double monninHardness) { this.monninHardness = monninHardness; }

    public Integer getElasticityMpa() { return elasticityMpa; }
    public void setElasticityMpa(Integer elasticityMpa) { this.elasticityMpa = elasticityMpa; }

    public Integer getJankaLbf() { return jankaLbf; }
    public void setJankaLbf(Integer jankaLbf) { this.jankaLbf = jankaLbf; }
}
