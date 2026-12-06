package com.smartquote.module.customer.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 跟进记录视图。
 */
@Getter
@Setter
public class FollowUpVO {

    private Long id;
    private String type;
    private String content;
    private LocalDateTime nextTime;
    private String userName;
    private LocalDateTime createdAt;
}
