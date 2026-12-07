package com.smartquote.module.approval.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 审批任务 approval_task。
 */
@Getter
@Setter
@TableName("approval_task")
public class ApprovalTask {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long flowId;
    private Integer stepNo;
    private String approverRole;
    private Long approverId;
    private String action;
    private String comment;
    private LocalDateTime deadline;
    private LocalDateTime actedAt;
    private LocalDateTime createdAt;
}
