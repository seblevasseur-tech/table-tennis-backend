package com.tabletennisbusiness.app.domain.model.equipment;

import java.util.List;

public record PageResult<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    public PageResult {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
