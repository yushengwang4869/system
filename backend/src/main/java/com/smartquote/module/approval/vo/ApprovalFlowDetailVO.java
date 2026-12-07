package com.smartquote.module.approval.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

/**
 * 审批流详情视图。
 */
@Getter
@Setter
public class ApprovalFlowDetailVO {

    private Long flowId;
    private String status;
    private Integer totalSteps;
    private Integer currentStep;
    private Long quotationId;
    private String quoteNo;
    private String title;
    private String customerName;
    private String applicantName;
    private BigDecimal discountRate;
    private BigDecimal finalAmount;
    private List<ApprovalFlowTaskVO> tasks;
}
