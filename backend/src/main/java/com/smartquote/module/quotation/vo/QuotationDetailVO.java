package com.smartquote.module.quotation.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 报价详情视图。
 */
@Getter
@Setter
public class QuotationDetailVO {

    private Long id;
    private String quoteNo;
    private String title;
    private String status;
    private Long customerId;
    private String customerName;
    private Long ownerId;
    private String ownerName;
    private BigDecimal discountRate;
    private BigDecimal taxRate;
    private BigDecimal totalAmount;
    private BigDecimal finalAmount;
    private LocalDate validUntil;
    private Integer currentVersion;
    private LocalDateTime lockedAt;
    private LocalDateTime updatedAt;
    private List<QuotationItemVO> items;
}
