package com.tabletennisbusiness.app.infrastructure.adapter.out.storage;

import com.tabletennisbusiness.app.domain.model.storage.StoredImage;
import com.tabletennisbusiness.app.domain.port.out.ImageStoragePort;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.Optional;

public class ClasspathImageStorageAdapter implements ImageStoragePort {

    @Override
    public Optional<StoredImage> download(String key) {
        String normalized = key.startsWith("/") ? key.substring(1) : key;
        if (normalized.startsWith("assets/")) {
            normalized = normalized.substring("assets/".length());
        }
        ClassPathResource resource = new ClassPathResource("static/assets/" + normalized);
        if (!resource.exists()) {
            return Optional.empty();
        }
        try {
            byte[] bytes = resource.getContentAsByteArray();
            return Optional.of(new StoredImage(normalized, bytes, guessContentType(normalized), bytes.length));
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read classpath image: " + normalized, e);
        }
    }

    @Override
    public String upload(String key, byte[] content, String contentType) {
        throw new UnsupportedOperationException("Upload requires S3 storage to be configured (STORAGE_S3_* / BUCKET env vars).");
    }

    @Override
    public void delete(String key) {
        throw new UnsupportedOperationException("Delete requires S3 storage to be configured (STORAGE_S3_* / BUCKET env vars).");
    }

    @Override
    public Optional<String> generatePresignedUrl(String key, Duration expiration) {
        return Optional.empty();
    }

    private String guessContentType(String key) {
        String lower = key.toLowerCase();
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".gif")) return "image/gif";
        return "application/octet-stream";
    }
}
