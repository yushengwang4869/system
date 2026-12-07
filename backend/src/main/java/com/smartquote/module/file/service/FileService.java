package com.smartquote.module.file.service;

import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.file.storage.FileStorage;
import com.smartquote.module.file.vo.FileVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * 文件上传：图片 ≤5MB、文档 ≤20MB，返回可直接访问的 URL。
 *
 * <p>默认使用 MinIO；设置 smartquote.storage.type=local 时写入本地磁盘。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileService {

    private static final long MB = 1024L * 1024L;
    private static final long IMAGE_MAX_SIZE = 5 * MB;
    private static final long DOCUMENT_MAX_SIZE = 20 * MB;
    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> DOCUMENT_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv");
    private static final String DEFAULT_BIZ_TYPE = "product-image";
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyyMM");

    private final FileStorage fileStorage;

    public FileVO upload(MultipartFile file, String bizType) {
        String originalName = resolveOriginalName(file);
        String extension = resolveExtension(originalName);
        boolean image = IMAGE_EXTENSIONS.contains(extension);
        if (!image && !DOCUMENT_EXTENSIONS.contains(extension)) {
            throw new BizException(ErrorCode.FILE_TYPE_UNSUPPORTED,
                    "仅支持 jpg/png/webp 图片或 pdf/doc/xls/ppt/txt 等文档");
        }
        long maxSize = image ? IMAGE_MAX_SIZE : DOCUMENT_MAX_SIZE;
        if (file.getSize() > maxSize) {
            throw new BizException(ErrorCode.FILE_TOO_LARGE,
                    image ? "图片不能超过 5MB" : "文档不能超过 20MB");
        }

        String objectName = buildObjectName(bizType, extension);
        String contentType = StringUtils.hasText(file.getContentType())
                ? file.getContentType()
                : defaultContentType(extension);

        String url;
        try {
            url = fileStorage.store(objectName, file, contentType);
        } catch (Exception ex) {
            log.error("文件上传失败: object={}", objectName, ex);
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件上传失败，请稍后重试");
        }

        FileVO vo = new FileVO();
        vo.setFileId(objectName);
        vo.setUrl(url);
        vo.setName(originalName);
        vo.setSize(file.getSize());
        vo.setContentType(contentType);
        return vo;
    }

    private String resolveOriginalName(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "上传文件不能为空");
        }
        String name = StringUtils.cleanPath(Objects.requireNonNullElse(file.getOriginalFilename(), ""));
        if (!StringUtils.hasText(name)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "文件名不能为空");
        }
        return name;
    }

    private String resolveExtension(String originalName) {
        int dotIndex = originalName.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == originalName.length() - 1) {
            throw new BizException(ErrorCode.FILE_TYPE_UNSUPPORTED, "文件缺少扩展名");
        }
        return originalName.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
    }

    private String buildObjectName(String bizType, String extension) {
        String prefix = sanitizeBizType(bizType);
        return prefix + "/" + LocalDate.now().format(MONTH_FORMAT) + "/"
                + UUID.randomUUID().toString().replace("-", "") + "." + extension;
    }

    private String sanitizeBizType(String bizType) {
        if (!StringUtils.hasText(bizType)) {
            return DEFAULT_BIZ_TYPE;
        }
        String normalized = bizType.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "");
        return normalized.isEmpty() ? DEFAULT_BIZ_TYPE : normalized;
    }

    private String defaultContentType(String extension) {
        return switch (extension) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            case "pdf" -> "application/pdf";
            default -> "application/octet-stream";
        };
    }
}
