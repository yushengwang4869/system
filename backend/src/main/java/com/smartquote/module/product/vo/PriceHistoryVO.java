package com.smartquote.module.product.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品价格变更历史视图。
 */
@Getter
@Setter
public class PriceHistoryVO {

    private BigDecimal oldPrice;
    private BigDecimal newPrice;
    private String operatorName;
    private String reason;
    private LocalDateTime createdAt;
}
