package com.tabletennisbusiness.app.domain.model.storage;

import java.util.Objects;

public record StoredImage(
        String key,
        byte[] content,
        String contentType,
        long contentLength
) {
    public StoredImage {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(content, "content must not be null");
        if (contentType == null || contentType.isBlank()) {
            contentType = "application/octet-stream";
        }
        if (contentLength < 0) {
            contentLength = content.length;
        }
    }
}
