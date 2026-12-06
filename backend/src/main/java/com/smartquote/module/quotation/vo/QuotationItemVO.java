package com.smartquote.module.quotation.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 报价明细视图。
 */
@Getter
@Setter
public class QuotationItemVO {

    private Long id;
    private Long productId;
    private String productName;
    private String unit;
    private Integer qty;
    private BigDecimal listPrice;
    private BigDecimal discountRate;
    private BigDecimal unitPrice;
    private BigDecimal subtotal;
}
