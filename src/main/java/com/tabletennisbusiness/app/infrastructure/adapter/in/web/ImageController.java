package com.tabletennisbusiness.app.infrastructure.adapter.in.web;

import com.tabletennisbusiness.app.domain.model.storage.StoredImage;
import com.tabletennisbusiness.app.domain.port.in.GetImageUseCase;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/images")
public class ImageController {

    private static final Duration PRESIGNED_URL_TTL = Duration.ofMinutes(15);

    private final GetImageUseCase getImageUseCase;

    public ImageController(GetImageUseCase getImageUseCase) {
        this.getImageUseCase = getImageUseCase;
    }

    @GetMapping("/{folder}/{filename:.+}")
    public ResponseEntity<byte[]> getImage(
            @PathVariable String folder,
            @PathVariable String filename
    ) {
        try {
            return getImageUseCase.getImage(folder, filename)
                    .map(this::toImageResponse)
                    .orElseGet(() -> ResponseEntity.notFound().build());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @GetMapping("/{folder}/{filename:.+}/presigned-url")
    public ResponseEntity<Map<String, String>> getPresignedUrl(
            @PathVariable String folder,
            @PathVariable String filename
    ) {
        try {
            return getImageUseCase.getPresignedUrl(folder, filename, PRESIGNED_URL_TTL)
                    .map(url -> ResponseEntity.ok(Map.of("url", url)))
                    .orElseGet(() -> ResponseEntity.notFound().build());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    private ResponseEntity<byte[]> toImageResponse(StoredImage image) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .contentLength(image.contentLength())
                .cacheControl(CacheControl.maxAge(Duration.ofHours(24)).cachePublic())
                .body(image.content());
    }
}
