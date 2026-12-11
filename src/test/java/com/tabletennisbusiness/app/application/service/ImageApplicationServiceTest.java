package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.model.storage.StoredImage;
import com.tabletennisbusiness.app.domain.port.out.ImageStoragePort;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageApplicationServiceTest {

    private final ImageStoragePort stubPort = new ImageStoragePort() {
        @Override
        public Optional<StoredImage> download(String key) {
            if ("blades/butterfly-viscaria.jpg".equals(key)) {
                return Optional.of(new StoredImage(key, new byte[]{1, 2, 3}, "image/jpeg", 3));
            }
            return Optional.empty();
        }

        @Override
        public String upload(String key, byte[] content, String contentType) {
            return key;
        }

        @Override
        public void delete(String key) {
        }

        @Override
        public Optional<String> generatePresignedUrl(String key, Duration expiration) {
            return Optional.of("https://t3.storageapi.dev/signed/" + key);
        }
    };

    private final ImageApplicationService service = new ImageApplicationService(stubPort);

    @Test
    void returnsImageForValidFolderAndFilename() {
        Optional<StoredImage> image = service.getImage("blades", "butterfly-viscaria.jpg");
        assertTrue(image.isPresent());
        assertEquals("image/jpeg", image.get().contentType());
        assertEquals(3, image.get().contentLength());
    }

    @Test
    void rejectsUnsupportedFolder() {
        assertThrows(IllegalArgumentException.class, () -> service.getImage("secrets", "test.jpg"));
    }

    @Test
    void rejectsPathTraversalFilename() {
        assertThrows(IllegalArgumentException.class, () -> service.getImage("blades", "../application.yml"));
        assertThrows(IllegalArgumentException.class, () -> service.getImage("blades", "sub/file.jpg"));
    }
}
