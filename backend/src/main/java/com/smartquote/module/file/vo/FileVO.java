package com.smartquote.module.file.vo;

import lombok.Getter;
import lombok.Setter;

/**
 * 文件上传结果视图；fileId 为 MinIO 对象名。
 */
@Getter
@Setter
public class FileVO {

    private String fileId;
    private String url;
    private String name;
    private Long size;
    private String contentType;
}
