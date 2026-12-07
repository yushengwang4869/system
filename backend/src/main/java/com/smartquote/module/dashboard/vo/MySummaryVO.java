package com.smartquote.module.dashboard.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

/**
 * 当前用户的个人看板摘要。
 */
@Getter
@Setter
public class MySummaryVO {

    private long myQuotationCount;
    private long pendingApprovalCount;
    private BigDecimal monthDealAmount;
    private List<RecentQuotationVO> recentQuotations;
}
