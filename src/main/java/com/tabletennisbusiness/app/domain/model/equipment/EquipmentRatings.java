package com.tabletennisbusiness.app.domain.model.equipment;

public record EquipmentRatings(
        Double speed,
        Double spin,
        Double control,
        Double stiffness
) {
    public static EquipmentRatings empty() {
        return new EquipmentRatings(null, null, null, null);
    }

    public boolean isEmpty() {
        return speed == null && spin == null && control == null && stiffness == null;
    }
}
