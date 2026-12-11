package com.tabletennisbusiness.app.domain.model.blade;

import com.tabletennisbusiness.app.domain.exception.InvalidDomainValueException;

import java.util.List;

public record BladeComposition(
        BladeConstruction construction,
        Integer plyCount,
        List<String> plies,
        String pliesSummary
) {
    public BladeComposition {
        List<String> cleanedPlies = plies == null
                ? List.of()
                : plies.stream().filter(p -> p != null && !p.isBlank()).map(String::trim).toList();
        plies = List.copyOf(cleanedPlies);
        if (!plies.isEmpty()) {
            if (plyCount == null) {
                plyCount = plies.size();
            } else if (!plyCount.equals(plies.size())) {
                throw new InvalidDomainValueException(
                        "plyCount (" + plyCount + ") must match plies list size (" + plies.size() + ")");
            }
        }
        if (plyCount != null && (plyCount < 1 || plyCount > 21)) {
            throw new InvalidDomainValueException("plyCount must be between 1 and 21");
        }
        if ((pliesSummary == null || pliesSummary.isBlank()) && !plies.isEmpty()) {
            pliesSummary = plyCount + " plies (" + String.join(" - ", plies) + ")";
        } else if (pliesSummary != null) {
            pliesSummary = pliesSummary.trim();
            if (pliesSummary.isEmpty()) {
                pliesSummary = null;
            }
        }
    }

    public static BladeComposition empty() {
        return new BladeComposition(null, null, List.of(), null);
    }

    public String formattedPlies() {
        return plies.isEmpty() ? null : String.join(" - ", plies);
    }
}
