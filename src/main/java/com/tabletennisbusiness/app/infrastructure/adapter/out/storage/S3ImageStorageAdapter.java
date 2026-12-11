package com.tabletennisbusiness.app.infrastructure.adapter.out.storage;

import com.tabletennisbusiness.app.domain.model.storage.StoredImage;
import com.tabletennisbusiness.app.domain.port.out.ImageStoragePort;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.time.Duration;
import java.util.Optional;

public class S3ImageStorageAdapter implements ImageStoragePort, AutoCloseable {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final String bucket;

    public S3ImageStorageAdapter(S3Client s3Client, S3Presigner s3Presigner, String bucket) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
        this.bucket = bucket;
    }

    @Override
    public Optional<StoredImage> download(String key) {
        String normalizedKey = normalizeKey(key);
        try {
            GetObjectRequest request = GetObjectRequest.builder()
                    .bucket(bucket)
                    .key(normalizedKey)
                    .build();
            ResponseBytes<GetObjectResponse> response = s3Client.getObjectAsBytes(request);
            byte[] bytes = response.asByteArray();
            String contentType = resolveContentType(normalizedKey, response.response().contentType());
            return Optional.of(new StoredImage(normalizedKey, bytes, contentType, bytes.length));
        } catch (NoSuchKeyException e) {
            return Optional.empty();
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @Override
    public String upload(String key, byte[] content, String contentType) {
        String normalizedKey = normalizeKey(key);
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(normalizedKey)
                .contentType(resolveContentType(normalizedKey, contentType))
                .build();
        s3Client.putObject(request, RequestBody.fromBytes(content));
        return normalizedKey;
    }

    @Override
    public void delete(String key) {
        String normalizedKey = normalizeKey(key);
        DeleteObjectRequest request = DeleteObjectRequest.builder()
                .bucket(bucket)
                .key(normalizedKey)
                .build();
        s3Client.deleteObject(request);
    }

    @Override
    public Optional<String> generatePresignedUrl(String key, Duration expiration) {
        String normalizedKey = normalizeKey(key);
        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(bucket)
                .key(normalizedKey)
                .build();
        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(expiration)
                .getObjectRequest(getObjectRequest)
                .build();
        return Optional.of(s3Presigner.presignGetObject(presignRequest).url().toString());
    }

    @Override
    public void close() {
        s3Presigner.close();
        s3Client.close();
    }

    private String normalizeKey(String key) {
        String cleaned = key.trim();
        while (cleaned.startsWith("/")) {
            cleaned = cleaned.substring(1);
        }
        if (cleaned.startsWith("assets/")) {
            cleaned = cleaned.substring("assets/".length());
        }
        return cleaned;
    }

    private String resolveContentType(String key, String providedType) {
        if (providedType != null && !providedType.isBlank() && !"application/octet-stream".equals(providedType)) {
            return providedType;
        }
        String lower = key.toLowerCase();
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".gif")) return "image/gif";
        return "application/octet-stream";
    }
}
