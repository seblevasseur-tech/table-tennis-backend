package com.tabletennisbusiness.app.infrastructure.config;

import com.tabletennisbusiness.app.application.service.ImageApplicationService;
import com.tabletennisbusiness.app.domain.port.in.GetImageUseCase;
import com.tabletennisbusiness.app.domain.port.out.ImageStoragePort;
import com.tabletennisbusiness.app.infrastructure.adapter.out.storage.ClasspathImageStorageAdapter;
import com.tabletennisbusiness.app.infrastructure.adapter.out.storage.S3ImageStorageAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

@Configuration
@EnableConfigurationProperties(StorageProperties.class)
public class S3StorageConfig {

    private static final Logger log = LoggerFactory.getLogger(S3StorageConfig.class);

    @Bean
    public ImageStoragePort imageStoragePort(StorageProperties properties) {
        if (!properties.isConfigured()) {
            log.warn("S3 bucket credentials not configured — falling back to local classpath static/assets/ storage.");
            return new ClasspathImageStorageAdapter();
        }

        String regionName = (properties.region() == null || properties.region().isBlank()) ? "auto" : properties.region();
        Region region = Region.of(regionName);
        URI endpoint = URI.create(properties.endpoint());
        StaticCredentialsProvider credentials = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(properties.accessKey(), properties.secretKey())
        );
        S3Configuration s3Configuration = S3Configuration.builder()
                .pathStyleAccessEnabled(properties.pathStyleAccess())
                .build();

        S3Client s3Client = S3Client.builder()
                .endpointOverride(endpoint)
                .region(region)
                .credentialsProvider(credentials)
                .serviceConfiguration(s3Configuration)
                .build();

        S3Presigner s3Presigner = S3Presigner.builder()
                .endpointOverride(endpoint)
                .region(region)
                .credentialsProvider(credentials)
                .serviceConfiguration(s3Configuration)
                .build();

        log.info("S3 image storage enabled: endpoint={}, bucket={}, region={}",
                properties.endpoint(), properties.bucket(), regionName);
        return new S3ImageStorageAdapter(s3Client, s3Presigner, properties.bucket());
    }

    @Bean
    public GetImageUseCase getImageUseCase(ImageStoragePort imageStoragePort) {
        return new ImageApplicationService(imageStoragePort);
    }
}
