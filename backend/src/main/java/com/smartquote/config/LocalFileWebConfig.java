package com.smartquote.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 本地文件访问：把 /files/** 映射到本地存储目录，便于开发环境与 Nginx 反代使用。
 */
@Configuration
@ConditionalOnProperty(name = "smartquote.storage.type", havingValue = "local")
public class LocalFileWebConfig implements WebMvcConfigurer {

    private final String publicPrefix;
    private final String location;

    public LocalFileWebConfig(@Value("${smartquote.storage.local.root:/data/files}") String root,
                              @Value("${smartquote.storage.local.public-prefix:/files}") String publicPrefix) {
        this.publicPrefix = publicPrefix.endsWith("/")
                ? publicPrefix.substring(0, publicPrefix.length() - 1)
                : publicPrefix;
        Path path = Paths.get(root).toAbsolutePath().normalize();
        this.location = path.toUri().toString();
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String pattern = publicPrefix + "/**";
        registry.addResourceHandler(pattern).addResourceLocations(location);
    }
}
