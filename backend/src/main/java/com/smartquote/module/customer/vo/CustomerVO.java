package com.smartquote.module.customer.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 客户列表视图。
 */
@Getter
@Setter
public class CustomerVO {

    private Long id;
    private String name;
    private String contactName;
    private String phone;
    private String region;
    private String level;
    private String tags;
    private Long ownerId;
    private String ownerName;
    private LocalDateTime lastFollowAt;
}
