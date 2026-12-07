package com.smartquote.config;

import io.minio.MinioClient;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MinIO 客户端配置，仅创建客户端，不主动建立连接。本地存储模式下不加载。
 */
@Configuration
@RequiredArgsConstructor
@ConditionalOnProperty(name = "smartquote.storage.type", havingValue = "minio", matchIfMissing = true)
public class MinioConfig {

    private final MinioProperties properties;

    @Bean
    public MinioClient minioClient() {
        return MinioClient.builder()
                .endpoint(properties.getEndpoint())
                .credentials(properties.getAccessKey(), properties.getSecretKey())
                .build();
    }
}
