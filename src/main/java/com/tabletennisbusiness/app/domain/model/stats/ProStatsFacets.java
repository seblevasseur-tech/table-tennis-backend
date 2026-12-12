package com.tabletennisbusiness.app.domain.model.stats;

import java.util.List;

public record ProStatsFacets(
        List<String> tags,
        List<String> countries,
        List<String> brands,
        List<String> bladeModels,
        List<String> fhRubberModels,
        List<String> bhRubberModels
) {}
