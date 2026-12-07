package com.smartquote.module.dashboard.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 大屏核心指标。
 */
@Getter
@Setter
public class OverviewVO {

    private BigDecimal quoteAmount;
    private BigDecimal dealAmount;
    private BigDecimal conversionRate;
    private BigDecimal avgCustomerValue;
    private BigDecimal avgApprovalHours;
    private BigDecimal aiAdoptionRate;
}
