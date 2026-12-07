package com.smartquote.module.notification.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 通知视图。
 */
@Getter
@Setter
public class NotificationVO {

    private Long id;
    private String title;
    private String content;
    private String type;
    private String bizType;
    private Long bizId;
    private Integer readFlag;
    private LocalDateTime createdAt;
}
