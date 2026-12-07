package com.smartquote.module.dashboard.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 个人看板中的最近报价。
 */
@Getter
@Setter
public class RecentQuotationVO {

    private Long id;
    private String quoteNo;
    private String title;
    private String customerName;
    private String status;
    private BigDecimal finalAmount;
    private LocalDateTime createdAt;
}
