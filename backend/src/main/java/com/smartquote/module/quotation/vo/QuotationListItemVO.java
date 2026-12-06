package com.smartquote.module.quotation.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报价列表项。
 */
@Getter
@Setter
public class QuotationListItemVO {

    private Long id;
    private String quoteNo;
    private String title;
    private String customerName;
    private String status;
    private BigDecimal finalAmount;
    private String ownerName;
    private LocalDateTime updatedAt;
}
