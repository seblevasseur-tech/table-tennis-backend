package com.tabletennisbusiness.app.domain.model.player;

import java.util.UUID;

/**
 * Représente un élément de la raquette d'un joueur pro (bois, revêtement CD ou RV)
 * avec son lien optionnel vers une fiche réelle du catalogue PingMatch.
 */
public record ProEquipmentLink(
        String name,
        UUID catalogId,
        String catalogSlug
) {
    public boolean isLinked() {
        return catalogSlug != null && !catalogSlug.isBlank();
    }
}
