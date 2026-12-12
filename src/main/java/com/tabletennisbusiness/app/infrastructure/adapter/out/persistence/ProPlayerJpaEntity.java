package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence;

import com.tabletennisbusiness.app.domain.model.player.DominantHand;
import com.tabletennisbusiness.app.domain.model.player.ProGrip;
import com.tabletennisbusiness.app.domain.model.player.ProPlayingStyle;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "pro_players", indexes = {
        @Index(name = "idx_pro_players_gender", columnList = "gender"),
        @Index(name = "idx_pro_players_world_ranking", columnList = "world_ranking"),
        @Index(name = "idx_pro_players_style", columnList = "playing_style"),
        @Index(name = "idx_pro_players_grip", columnList = "grip"),
        @Index(name = "idx_pro_players_country", columnList = "country"),
        @Index(name = "idx_pro_players_blade_id", columnList = "blade_id"),
        @Index(name = "idx_pro_players_fh_rubber_id", columnList = "forehand_rubber_id"),
        @Index(name = "idx_pro_players_bh_rubber_id", columnList = "backhand_rubber_id")
})
public class ProPlayerJpaEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 180)
    private String slug;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 20)
    private String gender;

    @Column(length = 120)
    private String country;

    @Column(name = "birth_year")
    private Integer birthYear;

    @Enumerated(EnumType.STRING)
    @Column(name = "dominant_hand", length = 20)
    private DominantHand dominantHand;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private ProGrip grip;

    @Enumerated(EnumType.STRING)
    @Column(name = "playing_style", length = 30)
    private ProPlayingStyle playingStyle;

    @Column(name = "play_style_tags_json", columnDefinition = "TEXT")
    private String playStyleTagsJson;

    @Column(name = "world_ranking")
    private Integer worldRanking;

    @Column(name = "best_world_ranking")
    private Integer bestWorldRanking;

    @Column(name = "image_path", length = 500)
    private String imagePath;

    // Blade link
    @Column(name = "blade_name", length = 255)
    private String bladeName;

    @Column(name = "blade_id")
    private UUID bladeId;

    @Column(name = "blade_slug", length = 180)
    private String bladeSlug;

    // Forehand rubber link
    @Column(name = "forehand_rubber_name", length = 255)
    private String forehandRubberName;

    @Column(name = "forehand_rubber_id")
    private UUID forehandRubberId;

    @Column(name = "forehand_rubber_slug", length = 180)
    private String forehandRubberSlug;

    // Backhand rubber link
    @Column(name = "backhand_rubber_name", length = 255)
    private String backhandRubberName;

    @Column(name = "backhand_rubber_id")
    private UUID backhandRubberId;

    @Column(name = "backhand_rubber_slug", length = 180)
    private String backhandRubberSlug;

    @Column(name = "verification_confidence", length = 20)
    private String verificationConfidence;

    @Column(name = "source_count", nullable = false)
    private int sourceCount;

    @Column(name = "sources_json", columnDefinition = "TEXT")
    private String sourcesJson;

    @Column(name = "tactical_summary", columnDefinition = "TEXT")
    private String tacticalSummary;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public Integer getBirthYear() { return birthYear; }
    public void setBirthYear(Integer birthYear) { this.birthYear = birthYear; }
    public DominantHand getDominantHand() { return dominantHand; }
    public void setDominantHand(DominantHand dominantHand) { this.dominantHand = dominantHand; }
    public ProGrip getGrip() { return grip; }
    public void setGrip(ProGrip grip) { this.grip = grip; }
    public ProPlayingStyle getPlayingStyle() { return playingStyle; }
    public void setPlayingStyle(ProPlayingStyle playingStyle) { this.playingStyle = playingStyle; }
    public String getPlayStyleTagsJson() { return playStyleTagsJson; }
    public void setPlayStyleTagsJson(String playStyleTagsJson) { this.playStyleTagsJson = playStyleTagsJson; }
    public Integer getWorldRanking() { return worldRanking; }
    public void setWorldRanking(Integer worldRanking) { this.worldRanking = worldRanking; }
    public Integer getBestWorldRanking() { return bestWorldRanking; }
    public void setBestWorldRanking(Integer bestWorldRanking) { this.bestWorldRanking = bestWorldRanking; }
    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }
    public String getBladeName() { return bladeName; }
    public void setBladeName(String bladeName) { this.bladeName = bladeName; }
    public UUID getBladeId() { return bladeId; }
    public void setBladeId(UUID bladeId) { this.bladeId = bladeId; }
    public String getBladeSlug() { return bladeSlug; }
    public void setBladeSlug(String bladeSlug) { this.bladeSlug = bladeSlug; }
    public String getForehandRubberName() { return forehandRubberName; }
    public void setForehandRubberName(String forehandRubberName) { this.forehandRubberName = forehandRubberName; }
    public UUID getForehandRubberId() { return forehandRubberId; }
    public void setForehandRubberId(UUID forehandRubberId) { this.forehandRubberId = forehandRubberId; }
    public String getForehandRubberSlug() { return forehandRubberSlug; }
    public void setForehandRubberSlug(String forehandRubberSlug) { this.forehandRubberSlug = forehandRubberSlug; }
    public String getBackhandRubberName() { return backhandRubberName; }
    public void setBackhandRubberName(String backhandRubberName) { this.backhandRubberName = backhandRubberName; }
    public UUID getBackhandRubberId() { return backhandRubberId; }
    public void setBackhandRubberId(UUID backhandRubberId) { this.backhandRubberId = backhandRubberId; }
    public String getBackhandRubberSlug() { return backhandRubberSlug; }
    public void setBackhandRubberSlug(String backhandRubberSlug) { this.backhandRubberSlug = backhandRubberSlug; }
    public String getVerificationConfidence() { return verificationConfidence; }
    public void setVerificationConfidence(String verificationConfidence) { this.verificationConfidence = verificationConfidence; }
    public int getSourceCount() { return sourceCount; }
    public void setSourceCount(int sourceCount) { this.sourceCount = sourceCount; }
    public String getSourcesJson() { return sourcesJson; }
    public void setSourcesJson(String sourcesJson) { this.sourcesJson = sourcesJson; }
    public String getTacticalSummary() { return tacticalSummary; }
    public void setTacticalSummary(String tacticalSummary) { this.tacticalSummary = tacticalSummary; }
}
