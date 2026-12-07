package com.smartquote.module.approval.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 审批待办/已办列表项。
 */
@Getter
@Setter
public class ApprovalTaskVO {

    private Long id;
    private Long flowId;
    private Long quotationId;
    private String quoteNo;
    private String customerName;
    private String applicantName;
    private BigDecimal discountRate;
    private BigDecimal finalAmount;
    private String action;
    private String comment;
    private LocalDateTime deadline;
    private LocalDateTime createdAt;
}
