package com.tabletennisbusiness.app.domain.port.out;

import com.tabletennisbusiness.app.domain.model.storage.StoredImage;

import java.time.Duration;
import java.util.Optional;

public interface ImageStoragePort {

    Optional<StoredImage> download(String key);

    String upload(String key, byte[] content, String contentType);

    void delete(String key);

    Optional<String> generatePresignedUrl(String key, Duration expiration);
}
