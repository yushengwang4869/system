package com.smartquote.module.customer.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 客户 360 中的报价摘要。
 */
@Getter
@Setter
public class CustomerQuotationVO {

    private Long id;
    private String quoteNo;
    private String title;
    private String status;
    private BigDecimal finalAmount;
    private LocalDateTime updatedAt;
}
