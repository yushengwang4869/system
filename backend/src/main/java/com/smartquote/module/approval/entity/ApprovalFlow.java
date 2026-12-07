package com.smartquote.module.approval.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 审批流 approval_flow。
 */
@Getter
@Setter
@TableName("approval_flow")
public class ApprovalFlow {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String bizType;
    private Long bizId;
    private Long applicantId;
    private String status;
    private Integer currentStep;
    private Integer totalSteps;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
