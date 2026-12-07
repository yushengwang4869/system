package com.smartquote.module.approval.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 审批流节点视图。
 */
@Getter
@Setter
public class ApprovalFlowTaskVO {

    private Long id;
    private Integer stepNo;
    private String approverRole;
    private Long approverId;
    private String approverName;
    private String action;
    private String comment;
    private LocalDateTime deadline;
    private LocalDateTime actedAt;
    private LocalDateTime createdAt;
}
