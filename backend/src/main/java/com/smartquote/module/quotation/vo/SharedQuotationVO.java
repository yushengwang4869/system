package com.smartquote.module.quotation.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 公开分享视图，仅包含 schema.md 白名单字段。
 */
@Getter
@Setter
public class SharedQuotationVO {

    private String quoteNo;
    private String title;
    private String companyName;
    private String companyPhone;
    private String customerName;
    private List<QuotationItemVO> items;
    private BigDecimal discountRate;
    private BigDecimal finalAmount;
    private LocalDate validUntil;
}
