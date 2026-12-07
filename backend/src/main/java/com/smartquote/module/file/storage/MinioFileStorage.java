package com.smartquote.module.file.storage;

import com.smartquote.config.MinioProperties;
import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.SetBucketPolicyArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;

/**
 * MinIO 对象存储：首次上传时创建桶并开放匿名只读。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "smartquote.storage.type", havingValue = "minio", matchIfMissing = true)
public class MinioFileStorage implements FileStorage {

    private final MinioClient minioClient;
    private final MinioProperties properties;

    private volatile boolean bucketInitialized;

    @Override
    public String store(String objectName, MultipartFile file, String contentType) {
        ensureBucket();
        try (InputStream stream = file.getInputStream()) {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(properties.getBucket())
                    .object(objectName)
                    .stream(stream, file.getSize(), -1)
                    .contentType(contentType)
                    .build());
        } catch (Exception ex) {
            log.error("MinIO 上传失败: object={}", objectName, ex);
            throw new IllegalStateException("MinIO 上传失败", ex);
        }
        return buildPublicUrl(objectName);
    }

    private String buildPublicUrl(String objectName) {
        String endpoint = properties.getEndpoint();
        if (StringUtils.hasText(endpoint) && endpoint.endsWith("/")) {
            endpoint = endpoint.substring(0, endpoint.length() - 1);
        }
        return endpoint + "/" + properties.getBucket() + "/" + objectName;
    }

    private void ensureBucket() {
        if (bucketInitialized) {
            return;
        }
        synchronized (this) {
            if (bucketInitialized) {
                return;
            }
            String bucket = properties.getBucket();
            try {
                boolean exists = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
                if (!exists) {
                    minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
                }
                minioClient.setBucketPolicy(SetBucketPolicyArgs.builder()
                        .bucket(bucket)
                        .config(readOnlyPolicy(bucket))
                        .build());
                bucketInitialized = true;
            } catch (Exception ex) {
                log.error("MinIO 桶初始化失败: bucket={}", bucket, ex);
                throw new IllegalStateException("文件存储不可用", ex);
            }
        }
    }

    private String readOnlyPolicy(String bucket) {
        return """
                {"Version":"2012-10-17","Statement":[{"Effect":"Allow","Principal":{"AWS":["*"]},
                "Action":["s3:GetObject"],"Resource":["arn:aws:s3:::%s/*"]}]}""".formatted(bucket);
    }
}
