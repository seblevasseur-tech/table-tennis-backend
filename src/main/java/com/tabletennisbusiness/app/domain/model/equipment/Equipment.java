package com.tabletennisbusiness.app.domain.model.equipment;

import java.util.Map;
import java.util.UUID;

public interface Equipment {
    UUID equipmentId();
    EquipmentTargetType targetType();
    String slug();
    String brand();
    String name();
    EquipmentCategory playStyleCategory();
    EquipmentRatings ratings();
    String imagePath();
    Map<String, String> metadata();
}
