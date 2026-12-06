package com.smartquote.module.customer.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 客户 360 中的订单摘要。
 */
@Getter
@Setter
public class CustomerOrderVO {

    private Long id;
    private String orderNo;
    private BigDecimal totalAmount;
    private String status;
    private LocalDateTime createdAt;
}
