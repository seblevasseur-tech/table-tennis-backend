package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence;

import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "blades", indexes = {
        @Index(name = "idx_blades_brand", columnList = "brand"),
        @Index(name = "idx_blades_category", columnList = "play_style_category"),
        @Index(name = "idx_blades_construction", columnList = "construction")
})
public class BladeJpaEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 180)
    private String slug;

    @Column(nullable = false, length = 120)
    private String brand;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(name = "grip_category", length = 80)
    private String gripCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "play_style_category", length = 30)
    private EquipmentCategory playStyleCategory;

    @Enumerated(EnumType.STRING)
    @Column(length = 40)
    private BladeConstruction construction;

    @Column(name = "ply_count")
    private Integer plyCount;

    @Column(name = "plies_json", columnDefinition = "TEXT")
    private String pliesJson;

    @Column(name = "plies_summary", length = 500)
    private String pliesSummary;

    @Column(name = "rating_speed")
    private Double ratingSpeed;

    @Column(name = "rating_control")
    private Double ratingControl;

    @Column(name = "rating_stiffness")
    private Double ratingStiffness;

    @Column(name = "weight_grams")
    private Integer weightGrams;

    @Column(name = "thickness_mm", precision = 4, scale = 1)
    private BigDecimal thicknessMm;

    @Column(name = "handles_json", columnDefinition = "TEXT")
    private String handlesJson;

    @Column(name = "image_path", length = 500)
    private String imagePath;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getGripCategory() { return gripCategory; }
    public void setGripCategory(String gripCategory) { this.gripCategory = gripCategory; }
    public EquipmentCategory getPlayStyleCategory() { return playStyleCategory; }
    public void setPlayStyleCategory(EquipmentCategory playStyleCategory) { this.playStyleCategory = playStyleCategory; }
    public BladeConstruction getConstruction() { return construction; }
    public void setConstruction(BladeConstruction construction) { this.construction = construction; }
    public Integer getPlyCount() { return plyCount; }
    public void setPlyCount(Integer plyCount) { this.plyCount = plyCount; }
    public String getPliesJson() { return pliesJson; }
    public void setPliesJson(String pliesJson) { this.pliesJson = pliesJson; }
    public String getPliesSummary() { return pliesSummary; }
    public void setPliesSummary(String pliesSummary) { this.pliesSummary = pliesSummary; }
    public Double getRatingSpeed() { return ratingSpeed; }
    public void setRatingSpeed(Double ratingSpeed) { this.ratingSpeed = ratingSpeed; }
    public Double getRatingControl() { return ratingControl; }
    public void setRatingControl(Double ratingControl) { this.ratingControl = ratingControl; }
    public Double getRatingStiffness() { return ratingStiffness; }
    public void setRatingStiffness(Double ratingStiffness) { this.ratingStiffness = ratingStiffness; }
    public Integer getWeightGrams() { return weightGrams; }
    public void setWeightGrams(Integer weightGrams) { this.weightGrams = weightGrams; }
    public BigDecimal getThicknessMm() { return thicknessMm; }
    public void setThicknessMm(BigDecimal thicknessMm) { this.thicknessMm = thicknessMm; }
    public String getHandlesJson() { return handlesJson; }
    public void setHandlesJson(String handlesJson) { this.handlesJson = handlesJson; }
    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }
    public String getMetadataJson() { return metadataJson; }
    public void setMetadataJson(String metadataJson) { this.metadataJson = metadataJson; }
}
