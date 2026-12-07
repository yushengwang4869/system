package com.smartquote.module.order.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单列表项。
 */
@Getter
@Setter
public class OrderListItemVO {

    private Long id;
    private String orderNo;
    private String customerName;
    private String quoteNo;
    private BigDecimal totalAmount;
    private String status;
    private LocalDateTime createdAt;
}
