package com.tabletennisbusiness.app.domain.port.in;

import com.tabletennisbusiness.app.domain.model.storage.StoredImage;

import java.time.Duration;
import java.util.Optional;

public interface GetImageUseCase {

    Optional<StoredImage> getImage(String folder, String filename);

    Optional<String> getPresignedUrl(String folder, String filename, Duration expiration);
}
