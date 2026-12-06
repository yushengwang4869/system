package com.smartquote.module.quotation.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报价明细 quotation_item。
 */
@Getter
@Setter
@TableName("quotation_item")
public class QuotationItem {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long quotationId;
    private Long productId;
    private String productName;
    private String unit;
    private Integer qty;
    private BigDecimal listPrice;
    private BigDecimal discountRate;
    private BigDecimal unitPrice;
    private BigDecimal subtotal;
    private Integer sort;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
