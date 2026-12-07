package com.smartquote.module.order.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 订单明细项。
 */
@Getter
@Setter
public class OrderItemVO {

    private Long id;
    private Long productId;
    private String productName;
    private String unit;
    private Integer qty;
    private BigDecimal unitPrice;
    private BigDecimal subtotal;
}
