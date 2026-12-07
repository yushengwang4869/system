package com.smartquote.module.file.storage;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 本地磁盘存储，适合 2C4G/2C2G 单机部署；文件通过 /files/** 提供访问。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "smartquote.storage.type", havingValue = "local")
public class LocalFileStorage implements FileStorage {

    private final Path root;
    private final String publicPrefix;

    public LocalFileStorage(@Value("${smartquote.storage.local.root:/data/files}") String root,
                            @Value("${smartquote.storage.local.public-prefix:/files}") String publicPrefix) {
        this.root = Paths.get(root).toAbsolutePath().normalize();
        this.publicPrefix = publicPrefix.endsWith("/")
                ? publicPrefix.substring(0, publicPrefix.length() - 1)
                : publicPrefix;
    }

    @Override
    public String store(String objectName, MultipartFile file, String contentType) {
        Path target = root.resolve(objectName).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("非法文件路径");
        }
        try {
            Files.createDirectories(target.getParent());
            try (InputStream stream = file.getInputStream()) {
                Files.copy(stream, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            log.error("本地文件写入失败: object={}", objectName, ex);
            throw new IllegalStateException("文件写入失败", ex);
        }
        return publicPrefix + "/" + objectName;
    }
}
