package com.smartquote.module.file.storage;

import org.springframework.web.multipart.MultipartFile;

/**
 * 文件存储抽象：MinIO 与本地磁盘两种实现，由 smartquote.storage.type 切换。
 */
public interface FileStorage {

    /**
     * 保存文件并返回可直接访问的 URL。
     */
    String store(String objectName, MultipartFile file, String contentType);
}
