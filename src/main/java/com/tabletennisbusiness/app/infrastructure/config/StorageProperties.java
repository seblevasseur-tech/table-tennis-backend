package com.tabletennisbusiness.app.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "storage.s3")
public record StorageProperties(
        String endpoint,
        String bucket,
        String accessKey,
        String secretKey,
        String region,
        boolean pathStyleAccess
) {
    public boolean isConfigured() {
        return isNotBlank(endpoint)
                && isNotBlank(bucket)
                && isNotBlank(accessKey)
                && isNotBlank(secretKey);
    }

    private static boolean isNotBlank(String value) {
        return value != null && !value.isBlank();
    }
}
