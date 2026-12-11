package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence;

import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "rubbers", indexes = {
        @Index(name = "idx_rubbers_brand", columnList = "brand"),
        @Index(name = "idx_rubbers_type", columnList = "type"),
        @Index(name = "idx_rubbers_category", columnList = "play_style_category")
})
public class RubberJpaEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 180)
    private String slug;

    @Column(nullable = false, length = 120)
    private String brand;

    @Column(nullable = false, length = 255)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RubberType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "play_style_category", length = 30)
    private EquipmentCategory playStyleCategory;

    @Column(length = 80)
    private String hardness;

    @Column(name = "rating_speed")
    private Double ratingSpeed;

    @Column(name = "rating_spin")
    private Double ratingSpin;

    @Column(name = "rating_control")
    private Double ratingControl;

    @Column(name = "thicknesses_json", columnDefinition = "TEXT")
    private String thicknessesJson;

    @Column(nullable = false)
    private boolean tacky;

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
    public RubberType getType() { return type; }
    public void setType(RubberType type) { this.type = type; }
    public EquipmentCategory getPlayStyleCategory() { return playStyleCategory; }
    public void setPlayStyleCategory(EquipmentCategory playStyleCategory) { this.playStyleCategory = playStyleCategory; }
    public String getHardness() { return hardness; }
    public void setHardness(String hardness) { this.hardness = hardness; }
    public Double getRatingSpeed() { return ratingSpeed; }
    public void setRatingSpeed(Double ratingSpeed) { this.ratingSpeed = ratingSpeed; }
    public Double getRatingSpin() { return ratingSpin; }
    public void setRatingSpin(Double ratingSpin) { this.ratingSpin = ratingSpin; }
    public Double getRatingControl() { return ratingControl; }
    public void setRatingControl(Double ratingControl) { this.ratingControl = ratingControl; }
    public String getThicknessesJson() { return thicknessesJson; }
    public void setThicknessesJson(String thicknessesJson) { this.thicknessesJson = thicknessesJson; }
    public boolean isTacky() { return tacky; }
    public void setTacky(boolean tacky) { this.tacky = tacky; }
    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }
    public String getMetadataJson() { return metadataJson; }
    public void setMetadataJson(String metadataJson) { this.metadataJson = metadataJson; }
}
