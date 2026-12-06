package com.smartquote.module.customer.vo;

import lombok.Getter;
import lombok.Setter;

/**
 * 客户最近跟进时间。
 */
@Getter
@Setter
public class CustomerLastFollowVO {

    private Long customerId;
    private java.time.LocalDateTime lastFollowAt;
}
