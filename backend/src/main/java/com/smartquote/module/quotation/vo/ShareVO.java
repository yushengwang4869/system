package com.smartquote.module.quotation.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 分享链接创建结果。
 */
@Getter
@Setter
public class ShareVO {

    private String token;
    private String url;
    private LocalDateTime expiresAt;
    private Integer maxVisits;
}
