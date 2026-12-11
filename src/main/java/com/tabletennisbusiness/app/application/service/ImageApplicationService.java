package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.model.storage.StoredImage;
import com.tabletennisbusiness.app.domain.port.in.GetImageUseCase;
import com.tabletennisbusiness.app.domain.port.out.ImageStoragePort;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

public class ImageApplicationService implements GetImageUseCase {

    private static final Set<String> ALLOWED_FOLDERS = Set.of("blades", "rubbers", "players");
    private static final Pattern SAFE_FILENAME = Pattern.compile("^[a-zA-Z0-9._-]+$");

    private final ImageStoragePort imageStoragePort;

    public ImageApplicationService(ImageStoragePort imageStoragePort) {
        this.imageStoragePort = imageStoragePort;
    }

    @Override
    public Optional<StoredImage> getImage(String folder, String filename) {
        String key = buildValidatedKey(folder, filename);
        return imageStoragePort.download(key);
    }

    @Override
    public Optional<String> getPresignedUrl(String folder, String filename, Duration expiration) {
        String key = buildValidatedKey(folder, filename);
        return imageStoragePort.generatePresignedUrl(key, expiration);
    }

    private String buildValidatedKey(String folder, String filename) {
        if (folder == null || !ALLOWED_FOLDERS.contains(folder)) {
            throw new IllegalArgumentException("Unsupported image folder: " + folder);
        }
        if (filename == null || filename.isBlank() || filename.contains("..") || !SAFE_FILENAME.matcher(filename).matches()) {
            throw new IllegalArgumentException("Invalid image filename: " + filename);
        }
        return folder + "/" + filename;
    }
}
