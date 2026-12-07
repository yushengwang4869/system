package com.smartquote.module.approval.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 提交审批返回的审批流视图。
 */
@Getter
@Setter
public class ApprovalFlowVO {

    private Long flowId;
    private String status;
    private Integer totalSteps;
    private Integer currentStep;
    private List<ApprovalFlowTaskVO> tasks;
}
